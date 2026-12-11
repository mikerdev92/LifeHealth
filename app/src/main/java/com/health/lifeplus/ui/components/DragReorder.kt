package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * The scrolling area a reorderable list lives in. Dragging near its top or bottom edge
 * scrolls it, so an item can be carried past what is on screen.
 */
@Stable
class ReorderViewport(val scrollState: ScrollState) {
    internal var top = 0f
    internal var bottom = 0f
}

@Composable
fun rememberReorderViewport(scrollState: ScrollState): ReorderViewport =
    remember(scrollState) { ReorderViewport(scrollState) }

/** Put on the fixed (non-scrolling) box that holds the scroll container. */
@Composable
fun Modifier.reorderViewport(viewport: ReorderViewport, bottomInset: Dp = 0.dp): Modifier {
    val insetPx = with(LocalDensity.current) { bottomInset.toPx() }
    return onGloballyPositioned { coords ->
        val bounds = coords.boundsInWindow()
        viewport.top = bounds.top
        viewport.bottom = bounds.bottom - insetPx
    }
}

/**
 * Drag-and-drop state for a short list laid out in a Column (no LazyColumn).
 *
 * While dragging, nothing is written: the item follows the finger exactly, its neighbours
 * glide out of the way, and the new order is saved once on release. The saved order is held
 * locally until the data source catches up, so the list never flashes back to the old order.
 */
@Stable
class ReorderState<K : Any> internal constructor(private val scope: CoroutineScope) {
    internal var viewport: ReorderViewport? = null
    internal var spacingPx = 0f
    internal var edgePx = 0f
    internal var maxStepPx = 0f
    internal var haptics: HapticFeedback? = null
    internal var onCommit: (List<K>) -> Unit = {}

    var draggingKey by mutableStateOf<K?>(null)
        private set
    private var pending by mutableStateOf<List<K>?>(null)
    private var dragDelta by mutableFloatStateOf(0f)
    private val shifts = mutableStateMapOf<K, Float>()

    private var dragOrder: List<K> = emptyList()
    private var lastShown: List<K> = emptyList()
    private val heights = HashMap<K, Float>()
    private val shiftJobs = HashMap<K, Job>()
    private val shiftTargets = HashMap<K, Float>()
    private var fromIndex = -1
    private var targetIndex = -1
    private var fingerTravel = 0f
    private var scrolled = 0f
    private var fingerStartY = 0f
    private var settling = false
    private var autoJob: Job? = null

    /** The order to draw: the frozen order mid-drag, a just-saved order, or the source. */
    fun displayed(source: List<K>): List<K> {
        val shown = when {
            draggingKey != null || settling -> dragOrder
            pending != null && pending!!.toSet() == source.toSet() -> pending!!
            else -> source
        }
        lastShown = shown
        return shown
    }

    internal fun onSource(source: List<K>) {
        val held = pending ?: return
        if (held == source || held.toSet() != source.toSet()) pending = null
    }

    internal fun measured(key: K, height: Float) {
        heights[key] = height
    }

    internal fun offsetOf(key: K): Float =
        if (key == draggingKey) dragDelta else shifts[key] ?: 0f

    internal fun start(key: K, fingerWindowY: Float) {
        if (draggingKey != null || settling) return
        val order = lastShown
        val index = order.indexOf(key)
        if (index < 0 || order.size < 2) return
        dragOrder = order
        fromIndex = index
        targetIndex = index
        fingerTravel = 0f
        scrolled = 0f
        fingerStartY = fingerWindowY
        dragDelta = 0f
        draggingKey = key
        haptics?.performHapticFeedback(HapticFeedbackType.LongPress)
        startAutoScroll()
    }

    internal fun drag(dy: Float) {
        if (draggingKey == null || settling) return
        fingerTravel += dy
        update()
    }

    private fun update() {
        dragDelta = fingerTravel + scrolled
        val next = computeTarget()
        if (next != targetIndex) {
            targetIndex = next
            haptics?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            animateShifts()
        }
    }

    private fun height(index: Int): Float = heights[dragOrder[index]] ?: 0f

    private fun tops(): FloatArray {
        val out = FloatArray(dragOrder.size)
        var y = 0f
        for (i in dragOrder.indices) {
            out[i] = y
            y += height(i) + spacingPx
        }
        return out
    }

    private fun computeTarget(): Int {
        val tops = tops()
        val f = fromIndex
        val top = tops[f] + dragDelta
        val bottom = top + height(f)
        var t = f
        for (j in f + 1..dragOrder.lastIndex) {
            if (bottom > tops[j] + height(j) / 2f) t = j else break
        }
        if (t == f) {
            for (j in f - 1 downTo 0) {
                if (top < tops[j] + height(j) / 2f) t = j else break
            }
        }
        return t
    }

    private fun shiftFor(index: Int): Float {
        val gap = height(fromIndex) + spacingPx
        return when {
            index in (fromIndex + 1)..targetIndex -> -gap
            index in targetIndex until fromIndex -> gap
            else -> 0f
        }
    }

    private fun animateShifts() {
        dragOrder.forEachIndexed { i, key ->
            if (i == fromIndex) return@forEachIndexed
            val target = shiftFor(i)
            if (shiftTargets[key] == target) return@forEachIndexed
            shiftTargets[key] = target
            shiftJobs[key]?.cancel()
            val start = shifts[key] ?: 0f
            shiftJobs[key] = scope.launch {
                animate(
                    initialValue = start,
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                ) { value, _ -> shifts[key] = value }
            }
        }
    }

    internal fun end() {
        if (draggingKey == null || settling) return
        autoJob?.cancel()
        settling = true
        val f = fromIndex
        val t = targetIndex
        var slot = 0f
        if (t > f) for (i in f + 1..t) slot += height(i) + spacingPx
        if (t < f) for (i in t until f) slot -= height(i) + spacingPx
        scope.launch {
            animate(
                initialValue = dragDelta,
                targetValue = slot,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            ) { value, _ -> dragDelta = value }
            shiftJobs.values.toList().joinAll()
            val newOrder = dragOrder.toMutableList().apply { add(t, removeAt(f)) }
            Snapshot.withMutableSnapshot {
                shifts.clear()
                dragDelta = 0f
                if (t != f) pending = newOrder
                draggingKey = null
            }
            shiftJobs.clear()
            shiftTargets.clear()
            settling = false
            if (t != f) {
                haptics?.performHapticFeedback(HapticFeedbackType.LongPress)
                onCommit(newOrder)
            }
        }
    }

    private fun startAutoScroll() {
        val port = viewport ?: return
        autoJob?.cancel()
        autoJob = scope.launch {
            while (isActive && draggingKey != null) {
                withFrameNanos { }
                val y = fingerStartY + fingerTravel
                val step = when {
                    port.bottom <= port.top -> 0f
                    y < port.top + edgePx -> -maxStepPx * ((port.top + edgePx - y) / edgePx).coerceIn(0f, 1f)
                    y > port.bottom - edgePx -> maxStepPx * ((y - (port.bottom - edgePx)) / edgePx).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (step != 0f) {
                    val used = port.scrollState.scrollBy(step)
                    if (used != 0f) {
                        scrolled += used
                        update()
                    }
                }
            }
        }
    }
}

@Composable
fun <K : Any> rememberReorderState(
    source: List<K>,
    spacing: Dp,
    viewport: ReorderViewport? = null,
    onCommit: (List<K>) -> Unit,
): ReorderState<K> {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val state = remember(scope) { ReorderState<K>(scope) }
    state.viewport = viewport
    state.haptics = LocalHapticFeedback.current
    state.onCommit = onCommit
    with(density) {
        state.spacingPx = spacing.toPx()
        state.edgePx = 88.dp.toPx()
        state.maxStepPx = 16.dp.toPx()
    }
    LaunchedEffect(source) { state.onSource(source) }
    return state
}

/** Applied to each row: follows the drag, glides aside for others, lifts while held. */
@Composable
fun <K : Any> Modifier.reorderItem(
    state: ReorderState<K>,
    key: K,
    corner: Dp,
    highlight: Color,
): Modifier {
    val dragging = state.draggingKey == key
    val lift by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "reorderLift",
    )
    return this
        .zIndex(if (dragging) 2f else if (lift > 0.01f) 1f else 0f)
        .onSizeChanged { state.measured(key, it.height.toFloat()) }
        .graphicsLayer {
            translationY = state.offsetOf(key)
            val scale = 1f + 0.035f * lift
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (lift > 0.01f) {
                val r = corner.toPx()
                drawRoundRect(
                    color = highlight.copy(alpha = 0.85f * lift),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
}

/** Applied to the grip: a touch-and-move here starts the drag at once (no long press). */
@Composable
fun <K : Any> Modifier.reorderHandle(state: ReorderState<K>, key: K): Modifier {
    val origin = remember { FloatArray(1) }
    return this
        .onGloballyPositioned { origin[0] = it.positionInWindow().y }
        .pointerInput(state, key) {
            detectVerticalDragGestures(
                onDragStart = { offset -> state.start(key, origin[0] + offset.y) },
                onDragEnd = { state.end() },
                onDragCancel = { state.end() },
                onVerticalDrag = { change, dy ->
                    change.consume()
                    state.drag(dy)
                },
            )
        }
}
