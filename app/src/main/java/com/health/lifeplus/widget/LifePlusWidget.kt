package com.health.lifeplus.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.health.lifeplus.MainActivity
import com.health.lifeplus.data.preferences.LifePalette
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class LifePlusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val repo = entry.widgetRepository()
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(WIDGET_DESIGNER_TEMPLATE_ID)
        val state = withContext(Dispatchers.IO) {
            repo.renderState(appWidgetId)
        }
        provideContent {
            GlanceTheme {
                WidgetContent(state)
            }
        }
    }

    @Composable
    private fun WidgetContent(state: WidgetRenderState) {
        val ctx = LocalContext.current
        val colors = widgetPaletteColors(state.palette, state.style)
        val alpha = state.opacityPercent.coerceIn(40, 100) / 100f
        val bg = colors.background.copy(alpha = alpha)
        val ink = colors.ink
        val muted = colors.muted
        val accent = colors.accent
        val maxLines = when (state.layoutSize) {
            WidgetLayoutSize.SMALL -> 2
            WidgetLayoutSize.MEDIUM -> 5
            WidgetLayoutSize.LARGE -> 8
        }
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(18.dp)
                .background(ColorProvider(bg))
                .padding(12.dp)
                .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
            verticalAlignment = Alignment.Top,
        ) {
            if (state.locked) {
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.widget_locked),
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink)),
                )
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.widget_locked_hint),
                    style = TextStyle(fontSize = 12.sp, color = ColorProvider(muted)),
                    modifier = GlanceModifier.padding(top = 6.dp),
                )
                return@Column
            }
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.app_name),
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink)),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
                if (state.showDate) {
                    Text(
                        text = state.dateLabel,
                        style = TextStyle(fontSize = 11.sp, color = ColorProvider(muted)),
                    )
                }
            }
            Spacer(GlanceModifier.height(6.dp))
            if (state.lines.isEmpty()) {
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.quick_empty),
                    style = TextStyle(fontSize = 13.sp, color = ColorProvider(muted)),
                )
            } else {
                state.lines.take(maxLines).forEach { line ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Text(
                                text = line.title,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ColorProvider(ink),
                                ),
                            )
                            val detail = buildString {
                                append(line.totalText)
                                line.goalText?.let {
                                    append(" · ")
                                    append(it)
                                }
                                if (state.showProgress) {
                                    line.percent?.let {
                                        append(" · ")
                                        append("$it%")
                                    }
                                }
                            }
                            Text(
                                text = detail,
                                style = TextStyle(fontSize = 11.sp, color = ColorProvider(muted)),
                            )
                            if (state.showProgress && line.percent != null) {
                                LinearProgressIndicator(
                                    progress = (line.percent.coerceIn(0, 100) / 100f),
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .padding(top = 3.dp),
                                    color = ColorProvider(accent),
                                    backgroundColor = ColorProvider(muted.copy(alpha = 0.25f)),
                                )
                            }
                        }
                        if (state.showActions && line.canAdjust) {
                            Spacer(GlanceModifier.width(4.dp))
                            val minusIntent = Intent(ctx, WidgetActionReceiver::class.java).apply {
                                action = WidgetActionReceiver.ACTION_STEP
                                putExtra(WidgetActionReceiver.EXTRA_ITEM_ID, line.itemId)
                                putExtra(WidgetActionReceiver.EXTRA_DIRECTION, -1)
                            }
                            val plusIntent = Intent(ctx, WidgetActionReceiver::class.java).apply {
                                action = WidgetActionReceiver.ACTION_STEP
                                putExtra(WidgetActionReceiver.EXTRA_ITEM_ID, line.itemId)
                                putExtra(WidgetActionReceiver.EXTRA_DIRECTION, 1)
                            }
                            Text(
                                text = "−",
                                modifier = GlanceModifier
                                    .clickable(actionSendBroadcast(minusIntent))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = TextStyle(fontSize = 18.sp, color = ColorProvider(ink)),
                            )
                            Text(
                                text = "+",
                                modifier = GlanceModifier
                                    .clickable(actionSendBroadcast(plusIntent))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = TextStyle(fontSize = 18.sp, color = ColorProvider(ink)),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class WidgetPaletteColors(
    val background: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
)

private fun widgetPaletteColors(palette: LifePalette, style: WidgetSurfaceStyle): WidgetPaletteColors {
    val base = when (palette) {
        LifePalette.SUNSET -> Triple(Color(0xFFFFF6EC), Color(0xFF3A261C), Color(0xFFE8A87C))
        LifePalette.TWILIGHT -> Triple(Color(0xFFF3EEFF), Color(0xFF2A2140), Color(0xFF9B8CDB))
        LifePalette.FOREST -> Triple(Color(0xFFEEF7F0), Color(0xFF1F3326), Color(0xFF6FAF8A))
        LifePalette.OCEAN -> Triple(Color(0xFFEEF5FB), Color(0xFF1C2E3A), Color(0xFF6BA3C9))
        LifePalette.AURORA -> Triple(Color(0xFFF4F0FF), Color(0xFF252038), Color(0xFF88C0D0))
    }
    val background = when (style) {
        WidgetSurfaceStyle.GLASS -> base.first
        WidgetSurfaceStyle.SOFT -> base.first.copy(alpha = 0.95f).compositeSoft()
        WidgetSurfaceStyle.SOLID -> base.first.copy(alpha = 1f)
    }
    return WidgetPaletteColors(
        background = background,
        ink = base.second,
        muted = base.second.copy(alpha = 0.72f),
        accent = base.third,
    )
}

private fun Color.compositeSoft(): Color = Color(
    red = (red * 0.92f + 0.08f).coerceIn(0f, 1f),
    green = (green * 0.92f + 0.1f).coerceIn(0f, 1f),
    blue = (blue * 0.95f + 0.12f).coerceIn(0f, 1f),
    alpha = 1f,
)

class LifePlusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LifePlusWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val repo = entry.widgetRepository()
        runBlocking {
            appWidgetIds.forEach { id ->
                repo.deleteInstance(id)
            }
        }
    }
}
