package com.health.lifeplus.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicInteger

/** How many [OnScreen] parts are built right now (read by tests). */
object OnScreenStats {
    private val count = AtomicInteger(0)
    val built: Int get() = count.get()
    internal fun enter() = count.incrementAndGet()
    internal fun leave() = count.decrementAndGet()
}

/**
 * A part of a scrolling page that is built and drawn only while it is on screen.
 *
 * - Off screen it is an empty box of the part's last measured height (or
 *   [placeholderHeight] before it was ever built), so the page length and scroll
 *   position stay the same while parts come and go.
 * - State kept with `rememberSaveable` inside [content] survives being scrolled away.
 * - [eager] builds the part straight away, before its position is known (use it for the
 *   parts at the top of a page so they never flash empty). After that, visibility rules.
 * - [modifier] stays on the outer box, so drag offsets and similar keep working while
 *   the part is not built.
 */
@Composable
fun OnScreen(
    modifier: Modifier = Modifier,
    placeholderHeight: Dp = 160.dp,
    eager: Boolean = false,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val holder = rememberSaveableStateHolder()
    var visible by remember { mutableStateOf(eager) }
    var lastHeightPx by remember { mutableIntStateOf(-1) }

    // Becoming eager (e.g. a part picked up for dragging) builds it at once.
    LaunchedEffect(eager) { if (eager) visible = true }

    Box(
        modifier.onGloballyPositioned { coordinates ->
            // Bounds are clipped by the scrolling parent: empty means fully off screen.
            val bounds = coordinates.boundsInWindow()
            val onScreen = bounds.width > 0f && bounds.height > 0f
            if (onScreen != visible) visible = onScreen
            if (visible) lastHeightPx = coordinates.size.height
        },
    ) {
        if (visible) {
            DisposableEffect(Unit) {
                OnScreenStats.enter()
                onDispose { OnScreenStats.leave() }
            }
            // One holder per part, so a fixed key is enough.
            holder.SaveableStateProvider("part", content)
        } else {
            val height = if (lastHeightPx >= 0) with(density) { lastHeightPx.toDp() } else placeholderHeight
            Box(Modifier.fillMaxWidth().height(height))
        }
    }
}
