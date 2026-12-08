package com.jagica.cellar.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jagica.cellar.ui.CellarViewModel
import com.jagica.cellar.ui.ScreenScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ScanScreen(vm: CellarViewModel, onBack: () -> Unit, onScanned: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }

    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    }

    fun process(load: suspend () -> android.graphics.Bitmap) {
        busy = true; error = null
        scope.launch {
            try {
                val bmp = load()
                vm.setScanDraft(LabelScanner.toDraft(bmp, vm.repo.labelsDir))
                onScanned()
            } catch (e: Exception) {
                error = "Could not read the label: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) process { LabelScanner.load(context, uri) }
    }

    ScreenScaffold(title = "Scan a label", onBack = onBack) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(Color.Black)) {
            if (granted) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).also { view ->
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                val provider = future.get()
                                val preview = Preview.Builder().build()
                                preview.setSurfaceProvider(view.surfaceProvider)
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture,
                                )
                            }, ContextCompat.getMainExecutor(ctx))
                        }
                    },
                )
                DisposableEffect(Unit) {
                    onDispose {
                        runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
                    }
                }
                // Framing guide.
                Box(
                    Modifier.align(Alignment.Center).fillMaxWidth(0.85f).fillMaxHeight(0.5f)
                        .border(2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                )
            } else {
                Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("The camera is needed to scan labels.", color = Color.White)
                    Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                }
            }

            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                error?.let {
                    Text(
                        it, color = Color.White,
                        modifier = Modifier.background(Color(0xAA7B1E3A), RoundedCornerShape(8.dp)).padding(10.dp),
                    )
                }
                Text(
                    if (busy) "Reading the label…" else "Fill the frame with the front label, then tap the button.",
                    color = Color.White, style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, null, tint = Color.White)
                        Text("  Gallery", color = Color.White)
                    }
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(72.dp))
                    } else {
                        FilledIconButton(
                            enabled = granted,
                            onClick = {
                                imageCapture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val rotation = image.imageInfo.rotationDegrees
                                            val raw = image.toBitmap()
                                            image.close()
                                            process { withContext(Dispatchers.Default) { LabelScanner.prepare(raw, rotation) } }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            error = "Camera error: ${exception.message}"
                                        }
                                    },
                                )
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White),
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(Modifier.size(56.dp).border(3.dp, Color(0xFF7B1E3A), CircleShape))
                        }
                    }
                }
            }
        }
    }
}
