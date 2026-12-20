package com.health.lifeplus.ui.widget

import com.health.lifeplus.ui.components.firePainter
import com.health.lifeplus.ui.components.artPainter
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.ImageBitmap
import com.health.lifeplus.ui.components.loopFloat
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.health.lifeplus.R
import com.health.lifeplus.ui.theme.LifePlusColors
import com.health.lifeplus.ui.theme.itemColor
import com.health.lifeplus.ui.theme.resolveLifePlusColors
import com.health.lifeplus.widget.WidgetBackgroundBitmap
import com.health.lifeplus.widget.WidgetDashboardChrome
import com.health.lifeplus.widget.WidgetFx
import com.health.lifeplus.widget.WidgetGeometry
import com.health.lifeplus.widget.WidgetItemLine
import com.health.lifeplus.widget.WidgetLayoutSize
import com.health.lifeplus.widget.WidgetRenderState
import com.health.lifeplus.widget.goalSummary
import com.health.lifeplus.widget.widgetPaletteColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** The three always-on effects, as states read only in the draw phase (no recomposition). */
private class FxClock(
    val glintDeg: State<Float>,
    val haloScale: State<Float>,
    val sheen: State<Float>,
    val fireDeg: State<Float>,
    val hotDeg: State<Float>,
    val fireGlow: State<Float>,
    val fireCore: State<Float>,
    /** High effects: loops shown. Otherwise the preview is still, like the home widget. */
    val motion: Boolean = true,
)

/** Launchers cannot load app font files in widgets, so the widget and preview both use system sans. */
private val Poppins = FontFamily.SansSerif

/** Android 12+ tints native rings/bars/halos per habit; older versions show the warm default. */
private val TINT_SUPPORTED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
private val DEFAULT_ARC = Color(0xFFE8A87C)
private val TRACK = Color(0x33808080)

private fun habitColor(line: WidgetItemLine): Color =
    if (line.aboveGoal) itemColor("coral") else itemColor(line.colorKey)

/**
 * Live Widget Designer preview: the same layouts (2×2, 4×2, 4×4), geometry and effects
 * as the home widget. Effects animate on the draw/GPU layer only; nothing is re-rendered
 * or reloaded per frame.
 */
@Composable
fun WidgetLivePreview(state: WidgetRenderState, widthDp: Float, heightDp: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val transition = rememberInfiniteTransition(label = "widgetFx")
    // Loops run on High only, exactly like the home widget.
    val previewMotion = com.health.lifeplus.ui.components.rememberAmbientMotion()
    val fx = FxClock(
        glintDeg = transition.loopFloat(
            0f, 360f, infiniteRepeatable(tween(WidgetFx.GLINT_MS, easing = LinearEasing)), label = "glint", enabled = previewMotion,
        ),
        haloScale = transition.loopFloat(
            WidgetFx.HALO_MIN_SCALE, 1f,
            infiniteRepeatable(tween(WidgetFx.HALO_MS / 2, easing = LinearEasing), RepeatMode.Reverse),
            label = "halo", enabled = previewMotion,
        ),
        sheen = transition.loopFloat(
            0f, 1f, infiniteRepeatable(tween(WidgetFx.SHEEN_MS, easing = LinearEasing)), label = "sheen", enabled = previewMotion,
        ),
        fireDeg = transition.loopFloat(
            0f, 360f, infiniteRepeatable(tween(WidgetFx.FIRE_SWEEP_MS, easing = LinearEasing)), label = "fire", enabled = previewMotion,
        ),
        hotDeg = transition.loopFloat(
            360f, 0f, infiniteRepeatable(tween(WidgetFx.FIRE_HOT_MS, easing = LinearEasing)), label = "hot", enabled = previewMotion,
        ),
        fireGlow = transition.loopFloat(
            WidgetFx.FIRE_GLOW_MIN, 1f,
            infiniteRepeatable(tween(WidgetFx.FIRE_GLOW_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "fireGlow", enabled = previewMotion,
        ),
        fireCore = transition.loopFloat(
            WidgetFx.FIRE_CORE_MIN, 1f,
            infiniteRepeatable(tween(WidgetFx.FIRE_CORE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "fireCore", enabled = previewMotion,
        ),
        motion = previewMotion,
    )
    val palette = widgetPaletteColors(state.environment, com.health.lifeplus.widget.effectiveWidgetStyle(state.style, state.effects))
    val veil = palette.background.copy(alpha = palette.background.alpha * state.opacityPercent.coerceIn(40, 100) / 100f)
    val bucket = WidgetGeometry.bucket(widthDp, heightDp)
    // Decoding the photo and baking its glass takes a while: in the background, keeping the
    // last picture up until the new one is ready.
    val background by produceState<ImageBitmap?>(null, state.environment, widthDp, heightDp, bucket, state.effects) {
        value = withContext(Dispatchers.Default) {
            WidgetBackgroundBitmap.render(
                context,
                state.environment,
                (widthDp * density).toInt(),
                (heightDp * density).toInt(),
                frosted = bucket == WidgetLayoutSize.SMALL,
                effects = state.effects,
            ).asImageBitmap()
        }
    }
    val theme = remember(state.environment) {
        resolveLifePlusColors(state.environment.palette, state.environment.usesDarkTheme)
    }
    Box(modifier.size(widthDp.dp, heightDp.dp).clip(RoundedCornerShape(22.dp))) {
        background?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().background(veil)) {
            // The widget's own living layer (same animated vector, same layout).
            val atmosLayout = WidgetFx.atmosphereLayout(state.ambientEffect, bucket == WidgetLayoutSize.MEDIUM)
            if (atmosLayout != null) {
                androidx.compose.runtime.key(atmosLayout) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx -> android.view.LayoutInflater.from(ctx).inflate(atmosLayout, null, false) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            when (bucket) {
                WidgetLayoutSize.LARGE -> PreviewLarge(state, theme, palette.ink, palette.muted, widthDp, heightDp, fx)
                WidgetLayoutSize.MEDIUM -> PreviewMedium(state, palette.ink, palette.muted, widthDp, heightDp, fx)
                WidgetLayoutSize.SMALL -> PreviewSmall(state, palette.ink, palette.muted, widthDp, heightDp, fx)
            }
        }
    }
}

// ------------------------------------------------------------------- 4×4

@Composable
private fun PreviewLarge(
    state: WidgetRenderState,
    theme: LifePlusColors,
    ink: Color,
    muted: Color,
    widthDp: Float,
    heightDp: Float,
    fx: FxClock,
) {
    Column(Modifier.fillMaxSize().padding(WidgetGeometry.PAD_DP.dp)) {
        PreviewHeader(state, ink, muted)
        PreviewTip(state.tip, ink, 12f, Modifier.padding(bottom = 6.dp))
        if (state.lines.isEmpty()) {
            EmptyText(muted)
            return@Column
        }
        val rowInnerDp = WidgetGeometry.rowInnerDp(widthDp)
        // Same pages as the home widget (WidgetPages): rows that fit, plus ‹ n / m ›.
        val pages = remember(heightDp, state.tip.isNotBlank(), state.lines.size) {
            com.health.lifeplus.widget.WidgetPages.layout(heightDp, state.tip.isNotBlank(), state.lines.size)
        }
        var pageState by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val page = pages.clamp(pageState)
        Column(Modifier.fillMaxWidth().weight(1f)) {
            state.lines.drop(page * pages.perPage).take(pages.perPage).forEach { line ->
                androidx.compose.runtime.key(line.itemId) {
                    PreviewRow(line, theme, rowInnerDp, state.showProgress, state.showActions, fx)
                    Spacer(Modifier.height(WidgetGeometry.ROW_GAP_DP.dp))
                }
            }
        }
        if (pages.paged) {
            PreviewPager(page, pages.pageCount, ink, muted) { pageState = it }
        }
    }
}

@Composable
private fun PreviewHeader(state: WidgetRenderState, ink: Color, muted: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = artPainter(R.drawable.ic_app_logo),
            contentDescription = null,
            modifier = Modifier.size(WidgetGeometry.LOGO_DP.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            com.health.lifeplus.ui.dashboard.FancyPageTitle(
                stringResource(R.string.app_name),
                startSp = 14f,
                environment = state.environment,
            )
            if (state.showDate) PreviewDate(muted)
        }
        if (state.showDate) {
            Spacer(Modifier.width(8.dp))
            PreviewBigClock(ink, com.health.lifeplus.widget.widgetClockAccent(state.environment, ink))
        }
        if (state.emergencyEnabled) {
            Spacer(Modifier.width(8.dp))
            Image(
                painter = artPainter(R.drawable.ic_emergency_call),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
        }
    }
    Spacer(Modifier.height(WidgetGeometry.DIVIDER_GAP_TOP_DP.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .height(WidgetGeometry.DIVIDER_DP.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(Color(0xE6E0B060)),
    )
    Spacer(Modifier.height(WidgetGeometry.DIVIDER_GAP_BOTTOM_DP.dp))
}

/** Same formats as the widget's TextClocks. */
@Composable
private fun PreviewDate(muted: Color) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000L - value % 60_000L)
        }
    }
    val date = remember(now / 60_000L) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now)) }
    BasicText(
        date,
        style = TextStyle(fontSize = 11.sp, color = muted),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PreviewBigClock(ink: Color, accent: Color) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            // Shows hours and minutes only.
            delay(60_000L - value % 60_000L)
        }
    }
    val minuteKey = now / 60_000L
    val hour = remember(minuteKey) { SimpleDateFormat("HH", Locale.getDefault()).format(Date(now)) }
    val minute = remember(minuteKey) { SimpleDateFormat("mm", Locale.getDefault()).format(Date(now)) }
    val shadow = androidx.compose.ui.graphics.Shadow(Color(0x33000000), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            hour,
            style = TextStyle(fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = ink, shadow = shadow),
            maxLines = 1,
        )
        BasicText(
            ":",
            style = TextStyle(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = accent),
            modifier = Modifier.padding(horizontal = 1.dp).padding(bottom = 3.dp),
        )
        BasicText(
            minute,
            style = TextStyle(fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light, letterSpacing = 0.7.sp, color = ink.copy(alpha = 0.82f), shadow = shadow),
            maxLines = 1,
        )
    }
}

@Composable
private fun PreviewRow(
    line: WidgetItemLine,
    theme: LifePlusColors,
    rowInnerDp: Float,
    showProgress: Boolean,
    showActions: Boolean,
    fx: FxClock,
) {
    val metrics = remember(rowInnerDp, showActions, showProgress, line.canAdjust, line.hasGoal) {
        WidgetDashboardChrome.rowMetrics(
            rowInnerDp = rowInnerDp,
            showActions = showActions && line.canAdjust,
            showRing = showProgress && line.hasGoal,
        )
    }
    val tint = habitColor(line)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PreviewIcon(line, metrics.iconDp, tint, fx)
        Spacer(Modifier.width(metrics.textPadDp.dp))
        Column(Modifier.width(metrics.textDp.dp)) {
            BasicText(
                line.title,
                style = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = metrics.titleSp.sp, color = theme.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            BasicText(
                line.totalText,
                style = TextStyle(
                    fontFamily = Poppins,
                    fontWeight = FontWeight.Medium,
                    fontSize = metrics.valueSp.sp,
                    color = if (line.hasData) theme.ink else theme.muted,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showProgress && line.hasGoal) {
                Spacer(Modifier.height(WidgetDashboardChrome.BAR_GAP_DP.dp))
                PreviewBar(line.barFraction, tint, metrics.textDp, fx)
            }
        }
        Spacer(Modifier.weight(1f))
        if (metrics.showActions) {
            StepButtonImage(plus = false, enabled = line.canDecrease, sizeDp = metrics.stepDp, fx = fx)
            Spacer(Modifier.width(metrics.stepGapDp.dp))
            StepButtonImage(plus = true, enabled = line.canIncrease, sizeDp = metrics.stepDp, fx = fx)
        }
        if (metrics.showRing) {
            Spacer(Modifier.width(metrics.ringGapDp.dp))
            PreviewRing(
                fraction = line.barFraction,
                tint = tint,
                diameterDp = metrics.ringDp,
                fx = fx,
            ) {
                BasicText(
                    "${line.percent ?: 0}%",
                    style = TextStyle(
                        fontFamily = Poppins,
                        fontWeight = FontWeight.Medium,
                        fontSize = (metrics.ringDp * 0.24f).coerceIn(8f, 12f).sp,
                        color = theme.ink,
                    ),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

/** Mirrors the widget pager: ‹ n / m › with wrap-around arrows. */
@Composable
private fun PreviewPager(page: Int, pageCount: Int, ink: Color, muted: Color, onPage: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(com.health.lifeplus.widget.PAGER_DP.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewPagerArrow(R.drawable.ic_widget_page_prev, stringResource(R.string.widget_page_prev), ink) {
            onPage((page - 1 + pageCount) % pageCount)
        }
        BasicText(
            "${page + 1} / $pageCount",
            style = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = muted, textAlign = TextAlign.Center),
            modifier = Modifier.width(64.dp),
        )
        PreviewPagerArrow(R.drawable.ic_widget_page_next, stringResource(R.string.widget_page_next), ink) {
            onPage((page + 1) % pageCount)
        }
    }
}

@Composable
private fun PreviewPagerArrow(icon: Int, description: String, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(com.health.lifeplus.widget.PAGER_DP.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(ink.copy(alpha = 0.10f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(icon),
            contentDescription = description,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(ink),
            modifier = Modifier.size(18.dp),
        )
    }
}

// ------------------------------------------------------------------- 4×2

@Composable
private fun PreviewMedium(state: WidgetRenderState, ink: Color, muted: Color, widthDp: Float, heightDp: Float, fx: FxClock) {
    val summary = remember(state.lines) { goalSummary(state.lines) }
    // Same as the home widget: the tip line along the bottom takes its height from the rest.
    val bodyDp = heightDp - (if (state.tip.isBlank()) 0f else PREVIEW_TIP_DP)
    val ringDp = WidgetGeometry.summaryRingDp(widthDp, bodyDp)
    val rowDp = WidgetGeometry.mediumRowDp(bodyDp)
    val rows = state.lines.take(WidgetGeometry.mediumRows(bodyDp))
    val scale = (ringDp / 120f).coerceIn(0.55f, 1.4f)
    Column(Modifier.fillMaxSize().padding(WidgetGeometry.PAD_DP.dp)) {
    Row(
        Modifier.fillMaxWidth().weight(1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(ringDp.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                // Matches widget_summary_ring_progress: inner radius S/2.6, thickness S/9.
                val s = size.minDimension
                val thickness = s / 9f
                val radius = s / 2.6f + thickness / 2f
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                drawCircle(Color(0x40FFFFFF), radius = radius, style = Stroke(thickness))
                rotate(-90f) {
                    drawArc(
                        Brush.sweepGradient(
                            0f to Color(0xFFF0A070),
                            0.5f to Color(0xFFF2D46B),
                            1f to Color(0xFF8FCB7E),
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f * summary.percent / 100f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(thickness),
                    )
                }
            }
            Glint(fx, summary.percent / 100f, innerRatio = 2.6f, thicknessRatio = 9f)
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(
                    stringResource(R.string.widget_today_progress),
                    style = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = (10f * scale).sp, color = muted),
                    maxLines = 1,
                )
                BasicText(
                    if (summary.totalCount == 0) "—" else "${summary.percent}%",
                    style = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = (24f * scale).sp, color = ink),
                    maxLines = 1,
                )
                BasicText(
                    stringResource(R.string.widget_goals_count, summary.metCount, summary.totalCount),
                    style = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = (10f * scale).sp, color = muted),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(
            Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(WidgetGeometry.MEDIUM_ROW_GAP_DP.dp, Alignment.CenterVertically),
        ) {
            if (rows.isEmpty()) EmptyText(muted)
            rows.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(iconPainter(line, rowDp), contentDescription = null, modifier = Modifier.size((rowDp * 0.86f).dp))
                    Spacer(Modifier.width(8.dp))
                    BasicText(
                        line.totalText,
                        style = TextStyle(
                            fontSize = (rowDp * 0.5f).coerceIn(10f, 15f).sp,
                            fontWeight = FontWeight.Medium,
                            color = if (line.hasData) ink else muted,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    PreviewTip(state.tip, ink, 11f, Modifier.padding(top = 4.dp))
    }
}

// ------------------------------------------------------------------- 2×2

@Composable
private fun PreviewSmall(state: WidgetRenderState, ink: Color, muted: Color, widthDp: Float, heightDp: Float, fx: FxClock) {
    val m = WidgetGeometry.tile(widthDp, heightDp)
    val line = state.lines.firstOrNull()
    if (line == null) {
        Box(Modifier.fillMaxSize().padding(m.padDp.dp), contentAlignment = Alignment.Center) { EmptyText(muted) }
        return
    }
    Column(Modifier.fillMaxSize().padding(m.padDp.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            // Mirrors widget_tile_ring_progress: inner radius S/2.9, thickness S/8.
            PreviewRing(line.barFraction, habitColor(line), m.ringDp, fx, innerRatio = 2.9f, thicknessRatio = 8f) {
                Image(
                    iconPainter(line, m.iconDp),
                    contentDescription = null,
                    modifier = Modifier.size(m.iconDp.dp).align(Alignment.Center),
                )
            }
            Spacer(Modifier.weight(1f))
            if (line.hasGoal) {
                BasicText(
                    "${line.percent ?: 0}%",
                    style = TextStyle(fontSize = m.percentSp.sp, fontWeight = FontWeight.Bold, color = ink),
                    maxLines = 1,
                )
            }
        }
        // The gap between the ring and the name carries today's tip.
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.CenterStart) {
            PreviewTip(state.tip, muted, (m.valueSp * 0.9f).coerceIn(9f, 11f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(line.title, style = TextStyle(fontSize = m.titleSp.sp, fontWeight = FontWeight.Bold, color = ink), maxLines = 1)
                BasicText(line.totalText, style = TextStyle(fontSize = m.valueSp.sp, fontWeight = FontWeight.Medium, color = muted), maxLines = 1)
            }
            if (state.showActions && line.canAdjust) {
                Spacer(Modifier.width(6.dp))
                StepButtonImage(plus = true, enabled = line.canIncrease, sizeDp = m.buttonDp, fx = fx)
            }
        }
    }
}

// ------------------------------------------------------------------- shared pieces

/** Height of the tip line plus its gap, matching the home widget (TIP_DP). */
private const val PREVIEW_TIP_DP = 22f

/** Today's tip sliding sideways, like the home widget's marquee line. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PreviewTip(tip: String, color: Color, sizeSp: Float, modifier: Modifier = Modifier) {
    if (tip.isBlank()) return
    BasicText(
        tip,
        style = TextStyle(fontWeight = FontWeight.Medium, fontSize = sizeSp.sp, color = color),
        maxLines = 1,
        modifier = modifier
            .fillMaxWidth()
            .basicMarquee(iterations = Int.MAX_VALUE),
    )
}

@Composable
private fun EmptyText(muted: Color) {
    BasicText(stringResource(R.string.quick_empty), style = TextStyle(fontSize = 13.sp, color = muted), maxLines = 2)
}

@Composable
private fun iconPainter(line: WidgetItemLine, sizeDp: Float): Painter {
    val context = LocalContext.current
    val res = WidgetGeometry.iconRes(line.iconKey)
    if (res != null) return artPainter(res)
    val custom = remember(line.iconKey, sizeDp) { WidgetGeometry.customIcon(context, line.iconKey, sizeDp) }
    return if (custom != null) remember(custom) { BitmapPainter(custom.asImageBitmap()) } else artPainter(R.drawable.ic_app_logo)
}

@Composable
private fun PreviewIcon(line: WidgetItemLine, sizeDp: Float, tint: Color, fx: FxClock) {
    val haloTint = if (TINT_SUPPORTED) tint else Color.White
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        if (fx.motion) Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = fx.haloScale.value
                    scaleX = s
                    scaleY = s
                }
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            0f to haloTint.copy(alpha = 0.55f),
                            0.5f to haloTint.copy(alpha = 0.20f),
                            1f to Color.Transparent,
                        ),
                    )
                },
        )
        Image(iconPainter(line, sizeDp), contentDescription = line.title, modifier = Modifier.size((sizeDp * 0.86f).dp))
    }
}

/** Mirrors widget_ring_progress: inner radius S/2.62, thickness S/11.8, flat ends. */
@Composable
private fun PreviewRing(
    fraction: Float,
    tint: Color,
    diameterDp: Float,
    fx: FxClock,
    innerRatio: Float = 2.62f,
    thicknessRatio: Float = 11.8f,
    content: @Composable BoxScope.() -> Unit,
) {
    val arcColor = if (TINT_SUPPORTED) tint else DEFAULT_ARC
    // Value changes ease in both directions; read in the Canvas only (redraw, no recompose).
    val shown = com.health.lifeplus.ui.components.rememberAnimatedFraction(fraction)
    Box(Modifier.size(diameterDp.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val thickness = s / thicknessRatio
            val radius = s / innerRatio + thickness / 2f
            drawCircle(TRACK, radius = radius, style = Stroke(thickness))
            drawArc(
                arcColor,
                startAngle = -90f,
                sweepAngle = 360f * shown.value,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(thickness),
            )
        }
        Glint(fx, fraction, innerRatio, thicknessRatio)
        content()
    }
}

/**
 * Mirrors the generated widget_shine_* vectors: a light that runs only along the filled arc
 * (rounded down to 5%), head over the first 70% of the cycle, tail a window behind.
 */
@Composable
private fun BoxScope.Glint(fx: FxClock, fraction: Float, innerRatio: Float, thicknessRatio: Float) {
    if (!fx.motion) return
    val steps = com.health.lifeplus.widget.WidgetRingShine.STEPS
    val step = (fraction.coerceIn(0f, 1f) * steps + 0.001f).toInt()
    if (step <= 0) return
    val arcDeg = 360f * step / steps
    val window = (40f / arcDeg).coerceIn(0.18f, 0.6f)
    Canvas(Modifier.matchParentSize()) {
        val t = fx.glintDeg.value / 360f
        val headEnd = 0.70f
        val end = (t / headEnd).coerceIn(0f, 1f)
        val tailStart = headEnd * window
        val tailEnd = minOf(0.98f, headEnd + headEnd * window)
        val start = ((t - tailStart) / (tailEnd - tailStart)).coerceIn(0f, 1f)
        if (end - start <= 0.001f) return@Canvas
        val s = size.minDimension
        val thickness = s / thicknessRatio
        val radius = s / innerRatio + thickness / 2f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val from = -90f + arcDeg * start
        val sweep = arcDeg * (end - start)
        drawArc(Color.White.copy(alpha = 0.33f), from, sweep, false, topLeft, arcSize, style = Stroke(thickness * 1.25f, cap = StrokeCap.Round))
        drawArc(Color.White.copy(alpha = 0.94f), from, sweep, false, topLeft, arcSize, style = Stroke(thickness * 0.5f, cap = StrokeCap.Round))
    }
}

/**
 * Mirrors widget_bar_progress + widget_fx_sheen. The fill is painted (not sized as a child
 * box), so an eased value change only redraws this bar: no relayout per frame.
 */
@Composable
private fun PreviewBar(fraction: Float, tint: Color, widthDp: Float, fx: FxClock) {
    val base = if (TINT_SUPPORTED) tint else DEFAULT_ARC
    val shown = com.health.lifeplus.ui.components.rememberAnimatedFraction(fraction)
    val fillBrushColors = remember(base) { listOf(base.copy(alpha = 0.72f), base, base.copy(alpha = 0.8f)) }
    Box(
        Modifier
            .width(widthDp.dp)
            .height(WidgetDashboardChrome.BAR_DP.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(TRACK)
            .drawBehind {
                val fillW = size.width * shown.value
                if (fillW <= 0.5f.dp.toPx()) return@drawBehind
                val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                val fillSize = size.copy(width = fillW)
                drawRoundRect(Brush.horizontalGradient(fillBrushColors, endX = fillW), size = fillSize, cornerRadius = r)
                // Glossy highlight on the top half (widget_bar_progress).
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent)),
                    size = fillSize.copy(height = (size.height - 2.dp.toPx()).coerceAtLeast(0f)),
                    cornerRadius = r,
                )
                if (fillW < 6.dp.toPx() || !fx.motion) return@drawBehind
                val w = fillW * fx.sheen.value
                if (w > 1f) {
                    drawRect(
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.84f to Color.White.copy(alpha = 0.08f),
                            1f to Color.White.copy(alpha = 0.95f),
                            startX = 0f,
                            endX = w,
                        ),
                        size = size.copy(width = w),
                    )
                }
            },
    )
}

/** Mirrors widget_fire_button: glow, fire sweep, hot spot, core pulse, glyph. Disabled stays calm. */
@Composable
private fun StepButtonImage(plus: Boolean, enabled: Boolean, sizeDp: Float, fx: FxClock) {
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        if (!enabled) {
            Image(
                painterResource(if (plus) R.drawable.widget_btn_plus_off else R.drawable.widget_btn_minus_off),
                contentDescription = if (plus) "+" else "−",
                modifier = Modifier.size((sizeDp * WidgetFx.FIRE_DISK).dp),
            )
            return@Box
        }
        if (fx.motion) {
            FireLayer(R.drawable.widget_fire_glow_shape, sizeDp) { val s = fx.fireGlow.value; scaleX = s; scaleY = s }
            FireLayer(R.drawable.widget_fire_sweep_shape, sizeDp) { rotationZ = fx.fireDeg.value }
            FireLayer(R.drawable.widget_fire_hot_shape, sizeDp) { rotationZ = fx.hotDeg.value }
            FireLayer(R.drawable.widget_fire_core_shape, sizeDp) { val s = fx.fireCore.value; scaleX = s; scaleY = s }
        } else {
            // Mirrors widget_fire_button_still: the fire disk, painted once.
            FireLayer(R.drawable.widget_fire_sweep_shape, sizeDp) {}
        }
        Image(
            firePainter(if (plus) R.drawable.widget_fire_glyph_plus else R.drawable.widget_fire_glyph_minus, sizeDp.dp),
            contentDescription = if (plus) "+" else "−",
            modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
private fun BoxScope.FireLayer(res: Int, sizeDp: Float, layer: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit) {
    Image(
        firePainter(res, sizeDp.dp),
        contentDescription = null,
        modifier = Modifier.matchParentSize().graphicsLayer(layer),
    )
}
