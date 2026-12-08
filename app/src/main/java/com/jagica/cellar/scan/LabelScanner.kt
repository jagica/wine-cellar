package com.jagica.cellar.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jagica.cellar.data.Wine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/** Photo -> saved JPEG + OCR lines -> draft wine. Everything runs on the phone. */
object LabelScanner {
    private const val MAX_SIDE = 1600

    /** Rotates upright and shrinks to at most MAX_SIDE pixels. */
    fun prepare(src: Bitmap, rotationDegrees: Int): Bitmap {
        val scale = MAX_SIDE.toFloat() / max(src.width, src.height)
        val m = Matrix()
        if (scale < 1f) m.postScale(scale, scale)
        if (rotationDegrees != 0) m.postRotate(rotationDegrees.toFloat())
        return if (m.isIdentity) src else Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    /** Loads a gallery image, reading EXIF rotation, without loading a huge bitmap. */
    suspend fun load(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Cannot read this image")
        val rotation = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
        prepare(bmp, rotation)
    }

    /** Saves the label photo; returns its file name. */
    suspend fun save(bitmap: Bitmap, dir: File): String = withContext(Dispatchers.IO) {
        val name = "label-${UUID.randomUUID()}.jpg"
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }

    suspend fun recognise(bitmap: Bitmap): List<OcrLine> = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                val lines = text.textBlocks.flatMap { it.lines }
                    .map { OcrLine(it.text, it.boundingBox?.height() ?: 0) }
                recognizer.close()
                cont.resume(lines)
            }
            .addOnFailureListener { e ->
                recognizer.close()
                cont.resumeWithException(e)
            }
    }

    /** Full pipeline for one photo. */
    suspend fun toDraft(bitmap: Bitmap, labelsDir: File): Wine {
        val photo = save(bitmap, labelsDir)
        val g = LabelParser.parse(recognise(bitmap))
        return Wine(
            producer = g.producer, name = g.name, vintage = g.vintage, colour = g.colour ?: "Red",
            appellation = g.appellation, region = g.region, country = g.country, grapes = g.grapes,
            photo = photo,
        )
    }
}
