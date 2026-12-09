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
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.health.lifeplus.MainActivity
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.domain.HabitIcons
import com.health.lifeplus.ui.components.brandIconRes
import dagger.hilt.android.EntryPointAccessors
import kotlin.math.PI
import kotlin.math.sin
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
        if (appWidgetId != WIDGET_DESIGNER_TEMPLATE_ID) {
            withContext(Dispatchers.IO) {
                repo.provisionInstanceForWidget(appWidgetId)
            }
        }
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
        val context = LocalContext.current
        val glanceSize = LocalSize.current
        val density = context.resources.displayMetrics.density
        val colors = widgetPaletteColors(state.environment, state.style)
        val alpha = state.opacityPercent.coerceIn(40, 100) / 100f
        val bg = colors.background.copy(alpha = colors.background.alpha * alpha)
        val ink = colors.ink
        val muted = colors.muted
        val accent = colors.accent
        val maxLines = when (state.layoutSize) {
            WidgetLayoutSize.SMALL -> 2
            WidgetLayoutSize.MEDIUM -> 5
            WidgetLayoutSize.LARGE -> 8
        }
        // Fresh bitmap every tick — drawable ImageProviders are often cached by launchers.
        val backgroundBitmap = WidgetBackgroundBitmap.render(
            context = context,
            environment = state.environment,
            tickEpochMs = state.tickEpochMs,
            targetWidthPx = (glanceSize.width.value * density).toInt().coerceAtLeast(1),
            targetHeightPx = (glanceSize.height.value * density).toInt().coerceAtLeast(1),
        )
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(22.dp),
        ) {
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            WidgetBody(state, bg, ink, muted, accent, maxLines)
        }
    }

    @Composable
    private fun WidgetBody(
        state: WidgetRenderState,
        bg: Color,
        ink: Color,
        muted: Color,
        accent: Color,
        maxLines: Int,
    ) {
        val ctx = LocalContext.current
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(bg))
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (state.locked) {
                Text(
                    text = ctx.getString(R.string.widget_locked),
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink)),
                    modifier = GlanceModifier.clickable(
                        actionStartActivity(Intent(ctx, MainActivity::class.java)),
                    ),
                )
                Text(
                    text = ctx.getString(R.string.widget_locked_hint),
                    style = TextStyle(fontSize = 12.sp, color = ColorProvider(muted)),
                    modifier = GlanceModifier.padding(top = 6.dp),
                )
                return@Column
            }
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_logo),
                    contentDescription = ctx.getString(R.string.app_name),
                    modifier = GlanceModifier.size(48.dp),
                    contentScale = ContentScale.Fit,
                )
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = ctx.getString(R.string.app_name),
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink)),
                    )
                    if (state.showDate) {
                        Text(
                            text = state.dateLabel,
                            style = TextStyle(fontSize = 11.sp, color = ColorProvider(muted)),
                        )
                    }
                }
                if (state.showDate) {
                    Text(
                        text = state.timeLabel,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ColorProvider(ink)),
                    )
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            if (state.lines.isEmpty()) {
                Text(
                    text = ctx.getString(R.string.quick_empty),
                    style = TextStyle(fontSize = 13.sp, color = ColorProvider(muted)),
                    modifier = GlanceModifier.clickable(
                        actionStartActivity(Intent(ctx, MainActivity::class.java)),
                    ),
                )
            } else {
                state.lines.take(maxLines).forEach { line ->
                    HabitRow(
                        line = line,
                        ink = ink,
                        muted = muted,
                        accent = accent,
                        showProgress = state.showProgress,
                        showActions = state.showActions,
                        progressPhase = state.progressPhase,
                    )
                }
            }
        }
    }

    @Composable
    private fun HabitRow(
        line: WidgetItemLine,
        ink: Color,
        muted: Color,
        accent: Color,
        showProgress: Boolean,
        showActions: Boolean,
        progressPhase: Float,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val context = LocalContext.current
            val customBitmap = HabitIcons.decodeBitmap(context, line.iconKey, maxSide = 96)
            val art = brandIconRes(line.iconKey)
            when {
                customBitmap != null -> {
                    Image(
                        provider = ImageProvider(customBitmap),
                        contentDescription = line.title,
                        modifier = GlanceModifier.size(40.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(GlanceModifier.width(8.dp))
                }
                art != null -> {
                    Image(
                        provider = ImageProvider(art),
                        contentDescription = line.title,
                        modifier = GlanceModifier.size(40.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(GlanceModifier.width(8.dp))
                }
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = line.title,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = ColorProvider(ink),
                    ),
                )
                Text(
                    text = line.totalText,
                    style = TextStyle(fontSize = 11.sp, color = ColorProvider(muted)),
                )
                if (showProgress && line.percent != null) {
                    Spacer(GlanceModifier.height(5.dp))
                    DashboardLikeProgress(
                        percent = line.percent,
                        accent = accent,
                        ink = ink,
                        phase = progressPhase,
                    )
                }
            }
            if (showActions && line.canAdjust) {
                Spacer(GlanceModifier.width(8.dp))
                StepButton(itemId = line.itemId, direction = -1, plus = false)
                Spacer(GlanceModifier.width(8.dp))
                StepButton(itemId = line.itemId, direction = 1, plus = true)
            }
        }
    }

    @Composable
    private fun DashboardLikeProgress(
        percent: Int,
        accent: Color,
        ink: Color,
        phase: Float,
    ) {
        val over = percent > 100
        val fill = (percent.coerceIn(0, 100) / 100f)
        val wave = ((sin(phase * 2.0 * PI).toFloat() + 1f) / 2f)
        val pulse = if (over) 0.72f + 0.28f * wave else 1f
        val flowBoost = if (over) 0.18f else 0.34f * wave
        val barColor = Color(
            red = (accent.red * pulse + (1f - pulse) * 1f).coerceIn(0f, 1f),
            green = (accent.green * pulse + (1f - pulse) * 1f).coerceIn(0f, 1f),
            blue = (accent.blue * pulse + (1f - pulse) * 1f).coerceIn(0f, 1f),
            alpha = (0.82f + flowBoost).coerceIn(0.55f, 1f),
        )
        val sheenProgress = (fill * (0.18f + 0.82f * phase)).coerceIn(0.02f, 1f)
        Box(modifier = GlanceModifier.fillMaxWidth().height(10.dp)) {
            LinearProgressIndicator(
                progress = fill,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .cornerRadius(99.dp),
                color = ColorProvider(barColor),
                backgroundColor = ColorProvider(ink.copy(alpha = 0.16f)),
            )
            // Moving light band like the dashboard habit bar sheen.
            LinearProgressIndicator(
                progress = sheenProgress,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .cornerRadius(99.dp),
                color = ColorProvider(Color.White.copy(alpha = 0.28f + 0.22f * wave)),
                backgroundColor = ColorProvider(Color.Transparent),
            )
        }
    }

    @Composable
    private fun StepButton(
        itemId: Long,
        direction: Int,
        plus: Boolean,
    ) {
        val label = if (plus) "+" else "−"
        Image(
            provider = ImageProvider(if (plus) R.drawable.widget_btn_plus else R.drawable.widget_btn_minus),
            contentDescription = label,
            modifier = GlanceModifier
                .size(44.dp)
                .clickable(
                    actionRunCallback<WidgetStepAction>(
                        actionParametersOf(
                            WidgetStepAction.ITEM_ID to itemId.toString(),
                            WidgetStepAction.DIRECTION to direction.toString(),
                        ),
                    ),
                ),
            contentScale = ContentScale.Fit,
        )
    }
}

private data class WidgetPaletteColors(
    val background: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
)

private fun widgetPaletteColors(environment: AppEnvironment, style: WidgetSurfaceStyle): WidgetPaletteColors {
    val accent = when (environment.palette) {
        com.health.lifeplus.data.preferences.LifePalette.SUNSET -> Color(0xFFE8A87C)
        com.health.lifeplus.data.preferences.LifePalette.TWILIGHT -> Color(0xFF9B8CDB)
        com.health.lifeplus.data.preferences.LifePalette.FOREST -> Color(0xFF6FAF8A)
        com.health.lifeplus.data.preferences.LifePalette.OCEAN -> Color(0xFF6BA3C9)
        com.health.lifeplus.data.preferences.LifePalette.AURORA -> Color(0xFF88C0D0)
    }
    val dark = environment.usesDarkTheme
    val ink = if (dark) Color(0xFFF7F4FF) else Color(0xFF241A14)
    val veil = if (dark) Color.Black else Color.White
    val veilAlpha = when (style) {
        WidgetSurfaceStyle.GLASS -> 0.28f
        WidgetSurfaceStyle.SOFT -> 0.46f
        WidgetSurfaceStyle.SOLID -> 0.78f
    }
    return WidgetPaletteColors(
        background = veil.copy(alpha = veilAlpha),
        ink = ink,
        muted = ink.copy(alpha = 0.72f),
        accent = accent,
    )
}

class LifePlusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LifePlusWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext
        WidgetClock.schedule(app)
        WidgetTicker.start(app)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val app = context.applicationContext
        WidgetClock.cancel(app)
        WidgetTicker.stop()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val app = context.applicationContext
        WidgetClock.schedule(app)
        WidgetTicker.start(app)
    }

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
