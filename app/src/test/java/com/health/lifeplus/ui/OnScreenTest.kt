package com.health.lifeplus.ui

import androidx.compose.runtime.CompositionLocalProvider
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.ui.theme.LocalEffectsLevel
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.health.lifeplus.ui.components.OnScreen
import com.health.lifeplus.ui.components.OnScreenStats
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A page of 12 tall parts in a scrolling Column, like Today or the habit page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp", application = android.app.Application::class)
class OnScreenTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var scroll: ScrollState

    private fun page(level: EffectsLevel = EffectsLevel.HIGH) {
        rule.setContent {
            scroll = rememberScrollState()
            CompositionLocalProvider(LocalEffectsLevel provides level) { Column(
                Modifier.fillMaxSize().verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                repeat(12) { i ->
                    OnScreen(placeholderHeight = 300.dp, eager = i == 0) {
                        var taps by rememberSaveable { mutableIntStateOf(0) }
                        Box(Modifier.fillMaxWidth().height(300.dp).testTag("part$i").clickable { taps++ }) {
                            BasicText("$taps", Modifier.testTag("taps$i"))
                        }
                    }
                }
            } }
        }
        rule.waitForIdle()
    }

    private fun scrollTo(px: Int) {
        rule.runOnIdle { runBlocking { scroll.scrollTo(px) } }
        rule.waitForIdle()
    }

    @Test
    fun onlyPartsOnScreenAreBuilt() {
        page()
        rule.onNodeWithTag("part0").assertExists()
        rule.onNodeWithTag("part1").assertExists() // 312 dp down, still on a 640 dp screen
        rule.onNodeWithTag("part3").assertDoesNotExist()
        rule.onNodeWithTag("part11").assertDoesNotExist()
        assertTrue("built ${OnScreenStats.built}", OnScreenStats.built in 2..3)
    }

    @Test
    fun scrolledAwayPartsAreRemovedAndComeBackWithTheirState() {
        page()
        rule.onNodeWithTag("part0").performClick().performClick()
        rule.onNodeWithTag("taps0", useUnmergedTree = true).assertTextEquals("2")

        scrollTo(scroll.maxValue)
        rule.onNodeWithTag("part0").assertDoesNotExist()
        rule.onNodeWithTag("part5").assertDoesNotExist()
        rule.onNodeWithTag("part11").assertExists()
        assertTrue("built ${OnScreenStats.built}", OnScreenStats.built in 2..3)

        scrollTo(0)
        rule.onNodeWithTag("part11").assertDoesNotExist()
        rule.onNodeWithTag("part0").assertExists()
        rule.onNodeWithTag("taps0", useUnmergedTree = true).assertTextEquals("2")
    }

    @Test
    fun lowEffectsBuildsOnePartPerFrameAndKeepsTheSameRules() {
        page(EffectsLevel.LOW)
        rule.onNodeWithTag("part0").assertExists()
        rule.onNodeWithTag("part2").assertExists()
        rule.onNodeWithTag("part3").assertDoesNotExist()
        assertTrue("built ${OnScreenStats.built}", OnScreenStats.built in 2..3)

        rule.onNodeWithTag("part0").performClick()
        scrollTo(scroll.maxValue)
        rule.onNodeWithTag("part0").assertDoesNotExist()
        rule.onNodeWithTag("part11").assertExists()
        scrollTo(0)
        rule.onNodeWithTag("taps0", useUnmergedTree = true).assertTextEquals("1")
    }

    @Test
    fun pageLengthStaysTheSameWhilePartsComeAndGo() {
        page()
        val before = scroll.maxValue
        scrollTo(scroll.maxValue)
        scrollTo(0)
        rule.runOnIdle { assertTrue("${scroll.maxValue} vs $before", scroll.maxValue == before) }
    }
}
