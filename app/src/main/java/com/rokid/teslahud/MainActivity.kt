package com.rokid.teslahud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.rokid.teslahud.ui.*
import com.rokid.teslahud.ui.theme.RokidTeslaTheme
import com.rokid.teslahud.viewmodel.TeslaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RokidTeslaTheme {
                RokidTeslaApp()
            }
        }
    }
}

@Composable
fun RokidTeslaApp() {
    val navController = rememberNavController()
    val vm: TeslaViewModel = viewModel()

    val items = listOf(
        NavItem("dashboard", "Dashboard", Icons.Default.DirectionsCar),
        NavItem("glasses",   "Glasses",   Icons.Default.Visibility),
        NavItem("settings",  "Settings",  Icons.Default.Settings)
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                val backStack by navController.currentBackStackEntryAsState()
                val current   = backStack?.destination
                items.forEach { item ->
                    NavigationBarItem(
                        icon    = { Icon(item.icon, contentDescription = item.label) },
                        label   = { Text(item.label) },
                        selected = current?.hierarchy?.any { it.route == item.route } == true,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState    = true
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "dashboard") {
            composable("dashboard") { DashboardScreen(vm) }
            composable("glasses")   { GlassesPreviewScreen(vm) }
            composable("settings")  { SettingsScreen(vm) }
        }
    }
}

data class NavItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
