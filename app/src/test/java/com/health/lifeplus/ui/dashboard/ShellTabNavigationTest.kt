package com.health.lifeplus.ui.dashboard

import androidx.compose.foundation.text.BasicText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bottom-bar taps never land on Settings, and Today always lands on the dashboard. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ShellTabNavigationTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var nav: NavHostController

    private fun shell() {
        rule.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = ShellRoutes.TODAY) {
                composable(ShellRoutes.TODAY) { BasicText("today") }
                composable(ShellRoutes.STATS) { BasicText("stats") }
                composable(ShellRoutes.HABIT, arguments = ShellRoutes.habitArguments) { BasicText("habit") }
                composable(ShellRoutes.INSIGHTS) { BasicText("insights") }
                composable(ShellRoutes.ME) { BasicText("me") }
                composable(SettingsRoutes.HUB) { BasicText("settings") }
                composable(SettingsRoutes.PREFIX + "appearance") { BasicText("appearance") }
            }
        }
        rule.waitForIdle()
    }

    private fun tap(tab: ShellTab) = rule.runOnIdle { nav.selectShellTab(tab) }
    private fun open(route: String) = rule.runOnIdle { nav.navigate(route) { launchSingleTop = true } }
    private fun shown(): String? = rule.runOnIdle { nav.currentBackStackEntry?.destination?.route }

    @Test
    fun tabNeverReopensSettingsOpenedFromIt() {
        shell()
        tap(ShellTab.Stats)
        open(SettingsRoutes.HUB)
        open(SettingsRoutes.PREFIX + "appearance")
        tap(ShellTab.Me)
        assertEquals(ShellRoutes.ME, shown())
        tap(ShellTab.Stats)
        assertEquals(ShellRoutes.STATS, shown())
        tap(ShellTab.Me)
        tap(ShellTab.Stats)
        assertEquals(ShellRoutes.STATS, shown())
    }

    @Test
    fun everyTabFromSettingsGoesToThatTab() {
        shell()
        for (tab in listOf(ShellTab.Today, ShellTab.Stats, ShellTab.Insights, ShellTab.Me)) {
            open(SettingsRoutes.HUB)
            open(SettingsRoutes.PREFIX + "appearance")
            tap(tab)
            assertEquals(ShellRoutes.of(tab), shown())
        }
    }

    @Test
    fun todayAlwaysShowsDashboard() {
        shell()
        open(SettingsRoutes.HUB)
        tap(ShellTab.Today)
        assertEquals(ShellRoutes.TODAY, shown())
        tap(ShellTab.Stats)
        open(ShellRoutes.habit(3))
        tap(ShellTab.Today)
        assertEquals(ShellRoutes.TODAY, shown())
        tap(ShellTab.Today)
        assertEquals(ShellRoutes.TODAY, shown())
    }

    @Test
    fun tabKeepsHabitPageAndReTapGoesToItsFirstPage() {
        shell()
        tap(ShellTab.Stats)
        open(ShellRoutes.habit(3))
        tap(ShellTab.Insights)
        tap(ShellTab.Stats)
        assertEquals(ShellRoutes.HABIT, shown())
        tap(ShellTab.Stats)
        assertEquals(ShellRoutes.STATS, shown())
    }
}
