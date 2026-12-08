package com.health.lifeplus.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.health.lifeplus.ui.dashboard.LifePlusShell

object LifePlusDestination {
    const val Home = "home"
}

@Composable
fun LifePlusNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = LifePlusDestination.Home,
    ) {
        composable(LifePlusDestination.Home) {
            LifePlusShell()
        }
    }
}
