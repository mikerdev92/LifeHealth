package com.health.lifeplus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.ui.components.AnimatedProgressBar
import com.health.lifeplus.ui.components.GlowProgressRing
import com.health.lifeplus.ui.components.ProgressMode
import com.health.lifeplus.ui.components.UiImages
import com.health.lifeplus.ui.components.bakeFrostedSky
import com.health.lifeplus.ui.components.rememberSyncedProgress
import com.health.lifeplus.ui.theme.LocalEffectsLevel
import com.health.lifeplus.ui.theme.resolveLifePlusColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What keeps pages smooth: entrances that only redraw, and small pictures. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp", application = android.app.Application::class)
class SmoothScrollTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun aRowIsNotRebuiltOnEveryFrameOfItsEntrance() {
        var builds = 0
        var intro = -1f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalEffectsLevel provides EffectsLevel.MEDIUM) {
                Column(Modifier.fillMaxWidth()) {
                    val progress = rememberSyncedProgress(replayKey = "row")
                    SideEffect { builds++ }
                    AnimatedProgressBar(0.6f, Color.Red, ProgressMode.Filling, progress, "row", Modifier.fillMaxWidth())
                    GlowProgressRing(0.6f, Color.Red, Modifier.size(76.dp), animate = false, intro = progress)
                    ReadIntro({ progress.value }) { intro = it }
                }
            }
        }
        repeat(80) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("the entrance finished", 1f, intro, 0.001f)
        // About 50 frames long; a state or two settle around it.
        assertTrue("the row was built $builds times", builds <= 3)
    }

    @Test
    fun aRowScrolledBackIsFullAtOnce() {
        var shown by mutableStateOf(true)
        var first = -1f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalEffectsLevel provides EffectsLevel.MEDIUM) {
                val holder = rememberSaveableStateHolder()
                if (shown) {
                    holder.SaveableStateProvider("part") {
                        val progress = rememberSyncedProgress(replayKey = "row")
                        SideEffect { if (first < 0f) first = progress.value }
                        Box(Modifier.height(20.dp)) { BasicText("row") }
                    }
                }
            }
        }
        repeat(80) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(0f, first, 0.001f)
        rule.runOnUiThread { shown = false; Snapshot.sendApplyNotifications() }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        first = -1f
        rule.runOnUiThread { shown = true; Snapshot.sendApplyNotifications() }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(1f, first, 0.001f)
    }

    @Test
    fun picturesAreDecodedNearTheSizeTheyAreDrawn() {
        assertEquals(1, UiImages.sampleFor(192, 192, 256))
        assertEquals(2, UiImages.sampleFor(512, 512, 256))
        assertEquals(4, UiImages.sampleFor(1408, 1408, 300))
        assertEquals(1, UiImages.sampleFor(1408, 1408, 0))

        val resources = ApplicationProvider.getApplicationContext<android.app.Application>().resources
        val thumb = UiImages.raster(resources, R.drawable.bg_env_spring, 184)!!
        assertEquals(352, thumb.width)
        assertTrue("decoded once", thumb === UiImages.raster(resources, R.drawable.bg_env_spring, 184))
    }

    @Test
    fun theBlurredSkyIsSmallAndKeepsTheScreensShape() {
        val resources = ApplicationProvider.getApplicationContext<android.app.Application>().resources
        val colors = resolveLifePlusColors(LifePalette.SUNSET, false)
        val sky = bakeFrostedSky(resources, R.drawable.bg_env_spring, colors, IntSize(1080, 2400), blurPx = 24f)!!
        assertEquals(1080f / 2400f, sky.width.toFloat() / sky.height, 0.01f)
        assertTrue("${sky.width}x${sky.height}", sky.width * sky.height < 120_000)
        assertEquals(null, bakeFrostedSky(resources, R.drawable.bg_env_spring, colors, IntSize.Zero, 24f))
    }
}

@androidx.compose.runtime.Composable
private fun ReadIntro(read: () -> Float, onRead: (Float) -> Unit) {
    val value = read()
    SideEffect { onRead(value) }
}
