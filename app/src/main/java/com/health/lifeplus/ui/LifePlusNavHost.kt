package com.health.lifeplus.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.health.lifeplus.ui.hello.HelloRoute

object LifePlusDestination {
    const val Hello = "hello"
}

@Composable
fun LifePlusNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = LifePlusDestination.Hello,
    ) {
        composable(LifePlusDestination.Hello) {
            HelloRoute()
        }
    }
}
