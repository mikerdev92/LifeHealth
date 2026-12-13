package com.health.lifeplus.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.domain.EffectsReason
import com.health.lifeplus.domain.EffectsRecommendation
import com.health.lifeplus.domain.allows
import com.health.lifeplus.domain.clamp
import com.health.lifeplus.ui.me.EffectsPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Levels above what the phone can run are greyed out, cannot be picked, and say why. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h900dp", application = android.app.Application::class)
class EffectsPanelLimitTest {
    @get:Rule val rule = createComposeRule()

    private fun panel(maxLevel: EffectsLevel, picks: MutableList<EffectsLevel>) {
        rule.setContent {
            EffectsPanel(selected = maxLevel, onSelect = { picks += it }, check = null, maxLevel = maxLevel)
        }
    }

    @Test
    fun weakPhoneTurnsOffMediumAndHigh() {
        val picks = mutableListOf<EffectsLevel>()
        panel(EffectsLevel.LOW, picks)
        rule.onNodeWithText("This phone is not powerful enough for Medium or High", substring = true).assertExists()
        rule.onNodeWithText("Medium").performClick()
        rule.onNodeWithText("High").performClick()
        rule.onNodeWithText("Low").performClick()
        assertEquals(listOf(EffectsLevel.LOW), picks)
    }

    @Test
    fun midPhoneTurnsOffHighOnly() {
        val picks = mutableListOf<EffectsLevel>()
        panel(EffectsLevel.MEDIUM, picks)
        rule.onNodeWithText("This phone is not powerful enough for High,", substring = true).assertExists()
        rule.onNodeWithText("High").performClick()
        rule.onNodeWithText("Medium").performClick()
        assertEquals(listOf(EffectsLevel.MEDIUM), picks)
    }

    @Test
    fun strongPhoneHasNoNotice() {
        panel(EffectsLevel.HIGH, mutableListOf())
        rule.onNodeWithText("not powerful enough", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Not available on this phone").assertDoesNotExist()
    }

    @Test
    fun storedChoiceIsCappedToDevice() {
        val weak = EffectsRecommendation(EffectsLevel.LOW, listOf(EffectsReason.RAM_LOW))
        assertEquals(EffectsLevel.LOW, weak.clamp(EffectsLevel.HIGH))
        assertEquals(EffectsLevel.LOW, weak.clamp(null))
        assertFalse(weak.allows(EffectsLevel.MEDIUM))
        val mid = EffectsRecommendation(EffectsLevel.MEDIUM, listOf(EffectsReason.CORES_MID))
        assertEquals(EffectsLevel.MEDIUM, mid.clamp(EffectsLevel.HIGH))
        assertEquals(EffectsLevel.LOW, mid.clamp(EffectsLevel.LOW))
        assertTrue(mid.allows(EffectsLevel.MEDIUM))
    }
}
