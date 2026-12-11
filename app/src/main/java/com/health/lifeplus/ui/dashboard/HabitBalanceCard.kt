package com.health.lifeplus.ui.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.health.lifeplus.R
import com.health.lifeplus.domain.BalanceEntry
import com.health.lifeplus.domain.HabitBalance
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val StrongColor = Color(0xFF2FB67C)
private val MiddleColor = Color(0xFFF2A33A)
private val WeakColor = Color(0xFFE5484D)

private fun rateColor(rate: Float) = when {
    rate >= HabitBalance.STRONG_RATE -> StrongColor
    rate >= HabitBalance.WEAK_RATE -> MiddleColor
    else -> WeakColor
}

/** Polygon of goal-met rates per habit, plus "always done" / "not doing well" lists. */
@Composable
fun HabitBalanceCard(balance: HabitBalance?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp)
            .riseIn(1),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LifeText(stringResource(R.string.stats_balance), LifePlusType.section)
        if (balance == null) {
            LifeText(stringResource(R.string.loading_today), LifePlusType.caption, muted = true)
            return
        }
        LifeText(
            stringResource(R.string.stats_balance_body, balance.range.days),
            LifePlusType.caption,
            muted = true,
        )
        if (balance.entries.isEmpty()) {
            LifeText(stringResource(R.string.stats_balance_empty), LifePlusType.body, muted = true)
            return
        }
        // Only habits with records make corners: an unlogged habit at the centre would
        // pinch the outline into separate spikes, and missing data is not zero.
        val logged = balance.entries.filter { it.score != null }
        if (logged.isEmpty()) {
            LifeText(stringResource(R.string.stats_balance_no_data), LifePlusType.body, muted = true)
        } else {
            BalancePolygon(logged)
        }
        if (balance.unlogged.isNotEmpty()) {
            LifeText(
                stringResource(R.string.stats_balance_unlogged, balance.unlogged.joinToString { it.item.title }),
                LifePlusType.caption,
                muted = true,
            )
        }
        BalanceGroup(
            title = stringResource(R.string.stats_balance_strong),
            color = StrongColor,
            entries = balance.strong,
            empty = stringResource(R.string.stats_balance_none_strong),
        )
        BalanceGroup(
            title = stringResource(R.string.stats_balance_weak),
            color = WeakColor,
            entries = balance.weak,
            empty = stringResource(R.string.stats_balance_none_weak),
        )
    }
}

@Composable
private fun BalancePolygon(entries: List<BalanceEntry>) {
    val colors = LocalLifePlusColors.current
    val measurer = rememberTextMeasurer()
    val motion = rememberMotionEnabled()
    val grow = remember { Animatable(0f) }
    LaunchedEffect(entries) {
        grow.snapTo(0f)
        if (motion) grow.animateTo(1f, tween(750, easing = EaseOutCubic)) else grow.snapTo(1f)
    }
    val accent = colors.sun
    val labelStyle = TextStyle(color = colors.ink, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    val ringStyle = TextStyle(color = colors.muted, fontSize = 9.sp)
    val description = entries.joinToString { "${it.item.title} ${it.percent ?: 0}%" }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(280.dp)
            .semantics { contentDescription = description },
    ) {
        // Fewer than 3 habits still draw as a triangle frame.
        val n = entries.size.coerceAtLeast(3)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(size.width, size.height) * 0.34f
        fun point(i: Int, magnitude: Float): Offset {
            val angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / n
            return Offset((cx + cos(angle) * radius * magnitude).toFloat(), (cy + sin(angle) * radius * magnitude).toFloat())
        }

        // Rings at 25 / 50 / 75 / 100 %; the 50 % and 80 % lines are the weak / strong limits.
        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ring ->
            val path = Path()
            repeat(n) { i -> point(i, ring).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            path.close()
            drawPath(path, colors.ink.copy(alpha = if (ring == 1f) 0.18f else 0.09f), style = Stroke(1.dp.toPx()))
        }
        val strongRing = Path()
        repeat(n) { i -> point(i, HabitBalance.STRONG_RATE).let { if (i == 0) strongRing.moveTo(it.x, it.y) else strongRing.lineTo(it.x, it.y) } }
        strongRing.close()
        drawPath(
            strongRing,
            StrongColor.copy(alpha = 0.35f),
            style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))),
        )
        repeat(n) { i -> drawLine(colors.ink.copy(alpha = 0.08f), Offset(cx, cy), point(i, 1f), 1.dp.toPx()) }
        listOf(50, 100).forEach { pct ->
            val text = measurer.measure("$pct%", ringStyle)
            val p = point(0, pct / 100f)
            drawText(text, topLeft = Offset(p.x + 4.dp.toPx(), p.y - text.size.height / 2f))
        }

        // The data polygon.
        val shape = Path()
        entries.forEachIndexed { i, e ->
            val p = point(i, e.rate.coerceIn(0f, 1f) * grow.value)
            if (i == 0) shape.moveTo(p.x, p.y) else shape.lineTo(p.x, p.y)
        }
        if (entries.size < 3) repeat(3 - entries.size) { k -> point(entries.size + k, 0f).let { shape.lineTo(it.x, it.y) } }
        shape.close()
        drawPath(shape, accent.copy(alpha = 0.22f))
        drawPath(shape, accent, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round))

        // Corner dots coloured by how well the habit is kept, and the habit names.
        entries.forEachIndexed { i, e ->
            val p = point(i, e.rate.coerceIn(0f, 1f) * grow.value)
            drawCircle(Color.White, 5.dp.toPx(), p)
            drawCircle(rateColor(e.rate), 3.5.dp.toPx(), p)

            val label = measurer.measure(
                "${e.item.title}\n${e.percent ?: 0}%",
                labelStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = (radius * 0.9f).toInt()),
            )
            val tip = point(i, 1.2f)
            val left = when {
                tip.x < cx - 4f -> tip.x - label.size.width
                tip.x > cx + 4f -> tip.x
                else -> tip.x - label.size.width / 2f
            }
            val top = when {
                tip.y < cy - radius * 0.9f -> tip.y - label.size.height
                tip.y > cy + radius * 0.9f -> tip.y
                else -> tip.y - label.size.height / 2f
            }
            drawText(
                label,
                topLeft = Offset(
                    left.coerceIn(0f, size.width - label.size.width),
                    top.coerceIn(0f, size.height - label.size.height),
                ),
            )
        }
    }
}

@Composable
private fun BalanceGroup(title: String, color: Color, entries: List<BalanceEntry>, empty: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            LifeText(title, LifePlusType.label, modifier = Modifier.padding(start = 8.dp))
        }
        if (entries.isEmpty()) {
            LifeText(empty, LifePlusType.caption, muted = true)
        }
        entries.forEach { e -> BalanceRow(e, color) }
    }
}

@Composable
private fun BalanceRow(entry: BalanceEntry, color: Color) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HabitOrb(entry.item.iconKey, itemColor(entry.item.colorKey), diameter = 30.dp)
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            LifeText(entry.item.title, LifePlusType.label, maxLines = 1)
            LifeText(
                stringResource(R.string.stats_balance_row, entry.loggedDays, entry.days),
                LifePlusType.caption,
                muted = true,
            )
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.ink.copy(alpha = 0.08f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(entry.rate.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(color),
                )
            }
        }
        LifeText("${entry.percent ?: 0}%", LifePlusType.section, color = color, modifier = Modifier.padding(start = 10.dp))
    }
}
