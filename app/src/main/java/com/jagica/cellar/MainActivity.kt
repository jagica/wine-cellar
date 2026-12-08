package com.jagica.cellar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.WineBar
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jagica.cellar.scan.ScanScreen
import com.jagica.cellar.ui.BackupScreen
import com.jagica.cellar.ui.CellarScreen
import com.jagica.cellar.ui.CellarTheme
import com.jagica.cellar.ui.CellarViewModel
import com.jagica.cellar.ui.HistoryScreen
import com.jagica.cellar.ui.RackScreen
import com.jagica.cellar.ui.WineDetailScreen
import com.jagica.cellar.ui.WineEditScreen
import com.jagica.cellar.ui.WinesScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { CellarTheme { CellarNav() } }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("wines", "Wines", Icons.Filled.WineBar),
    Tab("cellar", "Cellar", Icons.Filled.GridView),
    Tab("history", "History", Icons.Filled.History),
    Tab("backup", "Backup", Icons.Filled.Backup),
)

@Composable
private fun CellarNav() {
    val nav = rememberNavController()
    val vm: CellarViewModel = viewModel()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showTabs = tabs.any { it.route == route }

    Scaffold(
        bottomBar = {
            if (showTabs) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.switchTab(t.route) },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { inner ->
        // Only the bottom inset here; each screen's top bar handles the status bar.
        NavHost(nav, startDestination = "wines", modifier = Modifier.padding(bottom = inner.calculateBottomPadding())) {
            composable("wines") {
                WinesScreen(
                    vm,
                    openWine = { nav.navigate("wine/$it") },
                    addWine = { nav.navigate("edit/0") },
                    scan = { nav.navigate("scan") },
                )
            }
            composable("cellar") {
                CellarScreen(vm, openRack = { nav.navigate("rack/$it") }, openWine = { nav.navigate("wine/$it") })
            }
            composable("history") { HistoryScreen(vm, openWine = { nav.navigate("wine/$it") }) }
            composable("backup") { BackupScreen(vm) }

            composable("scan") {
                ScanScreen(vm, onBack = { nav.popBackStack() }, onScanned = {
                    nav.navigate("edit/0") { popUpTo("scan") { inclusive = true } }
                })
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                WineEditScreen(vm, id, onBack = { nav.popBackStack() }, onSaved = { savedId ->
                    if (id == 0L) nav.navigate("wine/$savedId") { popUpTo("edit/{id}") { inclusive = true } }
                    else nav.popBackStack()
                })
            }
            composable("wine/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                WineDetailScreen(
                    vm, id,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("edit/$id") },
                    onPlace = { bottleId, rackId -> nav.navigate("rack/$rackId?place=$bottleId") },
                )
            }
            composable(
                "rack/{id}?place={place}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("place") { type = NavType.LongType; defaultValue = -1L },
                ),
            ) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                val place = e.arguments?.getLong("place")?.takeIf { it > 0 }
                RackScreen(vm, id, place, onBack = { nav.popBackStack() }, openWine = { nav.navigate("wine/$it") })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
