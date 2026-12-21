package com.runai.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.runai.app.ui.screens.CoachScreen
import com.runai.app.ui.screens.HistoryScreen
import com.runai.app.ui.screens.HomeScreen
import com.runai.app.ui.screens.PlanScreen
import com.runai.app.ui.screens.ProfileScreen
import com.runai.app.ui.screens.RecordScreen
import com.runai.app.ui.screens.RunDetailScreen
import com.runai.app.ui.theme.Asphalt
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeLight

private data class Tab(val route: String, val label: String, val icon: ImageVector)

fun NavController.goTab(route: String) {
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Tab("home", "Home", Icons.Filled.Home),
        Tab("record", "Record", Icons.Filled.PlayArrow),
        Tab("plan", "Plan", Icons.Filled.DateRange),
        Tab("coach", "Coach", Icons.Filled.Face),
        Tab("profile", "Profile", Icons.Filled.Person)
    )

    Scaffold(
        containerColor = Asphalt,
        contentColor = Orange,
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = Color(0xFF0D0D0D), contentColor = Orange) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { nav.goTab(t.route) },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.Black,
                                selectedTextColor = Orange,
                                indicatorColor = Orange,
                                unselectedIconColor = OrangeLight,
                                unselectedTextColor = OrangeLight
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, nav) }
            composable("record") { RecordScreen(vm, nav) }
            composable("plan") { PlanScreen(vm, nav) }
            composable("coach") { CoachScreen(vm) }
            composable("profile") { ProfileScreen(vm) }
            composable("history") { HistoryScreen(vm, nav) }
            composable("run/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                RunDetailScreen(vm, nav, e.arguments?.getLong("id") ?: 0L)
            }
        }
    }
}
