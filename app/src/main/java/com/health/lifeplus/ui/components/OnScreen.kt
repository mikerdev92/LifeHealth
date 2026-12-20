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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.ui.theme.LocalEffectsLevel
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How many [OnScreen] parts are built right now (read by tests). */
object OnScreenStats {
    private val count = AtomicInteger(0)
    val built: Int get() = count.get()
    internal fun enter() = count.incrementAndGet()
    internal fun leave() = count.decrementAndGet()
}

/**
 * How far around the screen parts live, as fractions of the window height, per effects level.
 * A part is built once it comes within [preload] of the screen and released once it is more
 * than [keep] away (the gap stops a part at the edge from being rebuilt on every nudge).
 * [staggered] builds at most one part per frame, so a fast scroll never builds several at once.
 */
internal data class OnScreenPolicy(val preload: Float, val keep: Float, val staggered: Boolean)

internal fun onScreenPolicy(level: EffectsLevel): OnScreenPolicy = when (level) {
    // Fast phones: ready a little early and keep more, so scrolling never shows a gap.
    EffectsLevel.HIGH -> OnScreenPolicy(preload = 0.25f, keep = 1.0f, staggered = true)
    EffectsLevel.MEDIUM -> OnScreenPolicy(preload = 0.2f, keep = 0.6f, staggered = true)
    // Slow phones: the fewest parts alive (memory, layout per frame).
    EffectsLevel.LOW -> OnScreenPolicy(preload = 0.1f, keep = 0.2f, staggered = true)
}

/** Lets staggered parts take turns: one build per frame across the whole screen. */
private object OnScreenGate {
    val turn = Mutex()
}

/**
 * A part of a scrolling page that is built and drawn only while it is on or near the screen.
 *
 * - Off screen it is an empty box of the part's last measured height (or
 *   [placeholderHeight] before it was ever built), so the page length and scroll
 *   position stay the same while parts come and go.
 * - How early parts are built and how long they are kept follows the effects level
 *   (Settings › Appearance): see [onScreenPolicy]. They are built one per frame.
 * - State kept with `rememberSaveable` inside [content] survives being scrolled away.
 * - [eager] builds the part straight away, before its position is known (use it for the
 *   parts at the top of a page so they never flash empty). After that, position rules.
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
    val policy = onScreenPolicy(LocalEffectsLevel.current)
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val holder = rememberSaveableStateHolder()
    // Wanted: within range of the screen. Built: actually composed (may wait for its turn).
    var wanted by remember { mutableStateOf(eager) }
    var built by remember { mutableStateOf(eager) }
    var lastHeightPx by remember { mutableIntStateOf(-1) }

    // Becoming eager (e.g. a part picked up for dragging) builds it at once.
    LaunchedEffect(eager) {
        if (eager) {
            wanted = true
            built = true
        }
    }
    LaunchedEffect(wanted, policy.staggered) {
        if (!wanted) {
            built = false
        } else if (!built) {
            if (policy.staggered) OnScreenGate.turn.withLock { withFrameNanos { } }
            built = true
        }
    }

    Box(
        modifier.onGloballyPositioned { coordinates ->
            val height = coordinates.size.height
            val inRange = if (windowHeight > 0) {
                // Distance from the window, unclipped: lets parts be built just before they show.
                val top = coordinates.positionInWindow().y
                val bottom = top + height
                val margin = windowHeight * (if (wanted) policy.keep else policy.preload)
                bottom > -margin && top < windowHeight + margin
            } else {
                // No window size (rare): bounds are clipped by the scrolling parent.
                val bounds = coordinates.boundsInWindow()
                bounds.width > 0f && bounds.height > 0f
            }
            if (inRange != wanted) wanted = inRange
            if (built) lastHeightPx = height
        },
    ) {
        if (built) {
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
