package com.health.lifeplus.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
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
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import kotlin.math.min
import androidx.glance.text.TextAlign
import androidx.glance.layout.fillMaxHeight
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.lazy.LazyColumn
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
import com.health.lifeplus.ui.theme.itemColor
import com.health.lifeplus.ui.theme.resolveLifePlusColors
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * − / + ease length. Frames are paced by time, not counted: Glance redraws a live widget at
 * most 20 times a second (see WidgetStepAction), and each frame shows where the curve is at
 * that moment, so the motion keeps its shape even when the launcher is slow.
 */
private const val BAR_EASE_MS = 360L
private const val BAR_EASE_TICK_MS = 16L

/** 4×4 layout: header height (logo + divider) and one habit row plus its gap, in dp. */
private const val HEADER_DP = 66f
private const val ROW_PITCH_DP = 70f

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
        val initial = withContext(Dispatchers.IO) {
            repo.renderState(appWidgetId)
        }
        provideContent {
            // Reload from Room on every change signal, inside the live session. Loading only
            // once in provideGlance left a long-lived session showing stale values forever.
            DisposableEffect(appWidgetId) {
                WidgetAnimStore.sessionStarted(appWidgetId)
                onDispose { WidgetAnimStore.sessionEnded(appWidgetId) }
            }
            val version by WidgetAnimStore.version.collectAsState()
            var shown by remember { mutableStateOf(initial) }
            LaunchedEffect(version) {
                val next = withContext(Dispatchers.IO) { repo.renderState(appWidgetId) }
                // No render when nothing changed: every render resends the whole widget.
                if (next == shown) return@LaunchedEffect
                // Ease the tapped habit's bar and ring from what is on screen to the new value.
                // Only that habit's numbers change between frames; the other rows are re-sent
                // unchanged and the launcher reuses their views, so their effects keep running.
                // The light stays at the final fill for every frame, so it restarts only once.
                val from = shown.lines.associate { it.itemId to it.barFraction }
                val moved = next.lines.any { line ->
                    val old = from[line.itemId] ?: return@any false
                    kotlin.math.abs(old - line.barFraction) > 0.002f
                }
                // Low: jump straight to the new value (one render instead of an eased series).
                if (moved && !next.locked && !shown.locked && next.effects != com.health.lifeplus.domain.EffectsLevel.LOW) {
                    val start = android.os.SystemClock.uptimeMillis()
                    while (true) {
                        val t = ((android.os.SystemClock.uptimeMillis() - start) / BAR_EASE_MS.toFloat())
                            .coerceIn(0f, 1f)
                        if (t >= 1f) break
                        // Ease out: moves at once, then lands softly (no slow start).
                        val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                        shown = next.copy(
                            lines = next.lines.map { line ->
                                val old = from[line.itemId] ?: return@map line
                                if (old == line.barFraction) return@map line
                                line.copy(barFraction = old + (line.barFraction - old) * eased)
                            },
                        )
                        kotlinx.coroutines.delay(BAR_EASE_TICK_MS)
                    }
                }
                shown = next
            }
            GlanceTheme {
                androidx.compose.runtime.CompositionLocalProvider(LocalWidgetEffects provides shown.effects) {
                    WidgetContent(shown)
                }
            }
        }
    }

    @Composable
    private fun WidgetContent(state: WidgetRenderState) {
        val context = LocalContext.current
        val glanceSize = LocalSize.current
        val density = context.resources.displayMetrics.density
        val colors = widgetPaletteColors(state.environment, effectiveWidgetStyle(state.style, state.effects))
        val alpha = state.opacityPercent.coerceIn(40, 100) / 100f
        val bg = colors.background.copy(alpha = colors.background.alpha * alpha)
        val widthDp = glanceSize.width.value
        val heightDp = glanceSize.height.value
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(22.dp),
        ) {
            if (state.locked) {
                LockedBody(state, colors.ink, colors.muted)
                return@Box
            }
            // Static, cached scenic picture: never changes on taps or data updates.
            val bucket = WidgetGeometry.bucket(widthDp, heightDp)
            // The 2×2 tile sits on frosted glass so its few large texts stay readable.
            val backgroundBitmap = WidgetBackgroundBitmap.render(
                context = context,
                environment = state.environment,
                targetWidthPx = (widthDp * density).toInt().coerceAtLeast(1),
                targetHeightPx = (heightDp * density).toInt().coerceAtLeast(1),
                frosted = bucket == WidgetLayoutSize.SMALL,
                effects = state.effects,
            )
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(modifier = GlanceModifier.fillMaxSize().background(ColorProvider(bg))) {
                // Living layer behind the content (launcher-animated; see WidgetFx.atmosphere).
                WidgetFx.atmosphere(
                    context = context,
                    effect = state.ambientEffect,
                    wide = bucket == WidgetLayoutSize.MEDIUM,
                )?.let { atmosphere ->
                    AndroidRemoteViews(remoteViews = atmosphere, modifier = GlanceModifier.fillMaxSize())
                }
                when (bucket) {
                    WidgetLayoutSize.LARGE -> LargeBody(state, colors.ink, colors.muted)
                    WidgetLayoutSize.MEDIUM -> MediumBody(state, colors.ink, colors.muted, widthDp, heightDp)
                    WidgetLayoutSize.SMALL -> SmallBody(state, colors.ink, colors.muted, widthDp, heightDp)
                }
            }
        }
    }

    /**
     * Locked state (§14 Widget Privacy): a frosted copy of the background and a padlock.
     * No habit values are rendered at all. Tapping anywhere opens WidgetUnlockActivity,
     * which unlocks the widget and returns to the Home screen without opening the app.
     * Sizes scale with the widget and texts stay on one line, so any size stays tidy.
     */
    @Composable
    private fun LockedBody(state: WidgetRenderState, ink: Color, muted: Color) {
        val ctx = LocalContext.current
        val size = LocalSize.current
        val density = ctx.resources.displayMetrics.density
        val w = size.width.value
        val h = size.height.value
        val shortSide = min(w, h)
        val frosted = WidgetBackgroundBitmap.render(
            context = ctx,
            environment = state.environment,
            targetWidthPx = (w * density).toInt().coerceAtLeast(1),
            targetHeightPx = (h * density).toInt().coerceAtLeast(1),
            frosted = true,
            effects = state.effects,
        )
        // Low has no blur, so a denser veil keeps the padlock readable over the sharp picture.
        val low = state.effects == com.health.lifeplus.domain.EffectsLevel.LOW
        val frost = when {
            state.environment.usesDarkTheme -> if (low) Color(0xB3000000) else Color(0x66000000)
            else -> if (low) Color(0xC7FFFFFF) else Color(0x73FFFFFF)
        }
        val lockDp = (shortSide * 0.34f).coerceIn(22f, 56f)
        val roomy = w >= 160f && h >= 140f
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity(WidgetUnlockActivity.intent(ctx)), R.drawable.widget_no_ripple),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(frosted),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            // The living layer carries no habit data, so it stays on while locked.
            WidgetFx.atmosphere(
                context = ctx,
                effect = state.ambientEffect,
                wide = WidgetGeometry.bucket(w, h) == WidgetLayoutSize.MEDIUM,
            )?.let { atmosphere ->
                AndroidRemoteViews(remoteViews = atmosphere, modifier = GlanceModifier.fillMaxSize())
            }
            Box(
                modifier = GlanceModifier.fillMaxSize().background(ColorProvider(frost)).padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_lock),
                        contentDescription = com.health.lifeplus.data.text.AppText.string(ctx, R.string.widget_locked),
                        modifier = GlanceModifier.size(lockDp.dp),
                    )
                    Spacer(GlanceModifier.height((lockDp * 0.2f).dp))
                    Text(
                        text = com.health.lifeplus.data.text.AppText.string(ctx, if (roomy) R.string.widget_locked else R.string.widget_locked_short),
                        style = TextStyle(
                            fontSize = (if (roomy) 16f else (shortSide * 0.13f).coerceIn(9f, 13f)).sp,
                            fontWeight = FontWeight.Bold,
                            color = ColorProvider(ink),
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                    if (roomy) {
                        Text(
                            text = com.health.lifeplus.data.text.AppText.string(ctx, R.string.widget_locked_hint),
                            style = TextStyle(fontSize = 12.sp, color = ColorProvider(muted), textAlign = TextAlign.Center),
                            maxLines = 1,
                            modifier = GlanceModifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- 4×4

    /** Header plus a scrolling list of every habit chosen in the designer. */
    @Composable
    private fun LargeBody(state: WidgetRenderState, ink: Color, muted: Color) {
        val ctx = LocalContext.current
        val size = LocalSize.current
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(WidgetGeometry.PAD_DP.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Header(state, ink, muted)
            if (state.lines.isEmpty()) {
                EmptyText(muted)
                return@Column
            }
            val theme = resolveLifePlusColors(state.environment.palette, state.environment.usesDarkTheme)
            val rowInnerDp = WidgetGeometry.rowInnerDp(size.width.value)
            val row: @Composable (WidgetItemLine) -> Unit = { line ->
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(bottom = WidgetGeometry.ROW_GAP_DP.dp),
                ) {
                    HabitRow(
                        line = line,
                        theme = theme,
                        rowInnerDp = rowInnerDp,
                        showProgress = state.showProgress,
                        showActions = state.showActions,
                    )
                }
            }
            // A scrolling list routes every − / + tap through a hidden activity (Glance list
            // items can only start activities), which is slow and blocks the next tap until
            // it is done. When the rows fit, a plain column is used: taps go straight to a
            // broadcast and are handled at once. The list is only for more rows than fit.
            val listDp = size.height.value - WidgetGeometry.PAD_DP * 2f - HEADER_DP
            if (state.lines.size * ROW_PITCH_DP <= listDp) {
                Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    state.lines.forEach { row(it) }
                }
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    items(state.lines, itemId = { it.itemId }) { row(it) }
                }
            }
        }
    }

    @Composable
    private fun Header(state: WidgetRenderState, ink: Color, muted: Color) {
        val ctx = LocalContext.current
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_logo),
                        contentDescription = com.health.lifeplus.data.text.AppText.string(ctx, R.string.app_name),
                        modifier = GlanceModifier.size(WidgetGeometry.LOGO_DP.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        val title = WidgetTitleBitmap.render(ctx, com.health.lifeplus.data.text.AppText.string(ctx, R.string.app_name), state.environment)
                        Image(
                            provider = ImageProvider(title.bitmap),
                            contentDescription = com.health.lifeplus.data.text.AppText.string(ctx, R.string.app_name),
                            modifier = GlanceModifier.width(title.widthDp.dp).height(title.heightDp.dp),
                            contentScale = ContentScale.Fit,
                        )
                        if (state.showDate) {
                            AndroidRemoteViews(
                                remoteViews = clockViews(ctx, ink, muted),
                                modifier = GlanceModifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (state.showDate) {
                    Spacer(GlanceModifier.width(8.dp))
                    AndroidRemoteViews(
                        remoteViews = bigClockViews(
                            ctx,
                            ink,
                            widgetClockAccent(state.environment, ink),
                        ),
                        // Fixed width so the clock never squeezes out the logo and title.
                        modifier = GlanceModifier.width(112.dp),
                    )
                }
                if (state.emergencyEnabled) {
                    Spacer(GlanceModifier.width(8.dp))
                    Image(
                        provider = ImageProvider(R.drawable.ic_emergency_call),
                        contentDescription = com.health.lifeplus.data.text.AppText.string(ctx, R.string.widget_emergency),
                        modifier = GlanceModifier
                            .size(36.dp)
                            .clickable(
                                actionStartActivity(emergencyCallIntent(ctx, state.emergencyNumbers)),
                                R.drawable.widget_no_ripple,
                            ),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
            Spacer(GlanceModifier.height(WidgetGeometry.DIVIDER_GAP_TOP_DP.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(WidgetGeometry.DIVIDER_DP.dp)
                    .cornerRadius(1.dp)
                    .background(ColorProvider(Color(0xE6E0B060))),
            ) {
                Spacer(GlanceModifier.fillMaxWidth().height(WidgetGeometry.DIVIDER_DP.dp))
            }
            Spacer(GlanceModifier.height(WidgetGeometry.DIVIDER_GAP_BOTTOM_DP.dp))
        }
    }

    /** One habit row built from native views only (no bitmaps), so the list can scroll. */
    @Composable
    private fun HabitRow(
        line: WidgetItemLine,
        theme: com.health.lifeplus.ui.theme.LifePlusColors,
        rowInnerDp: Float,
        showProgress: Boolean,
        showActions: Boolean,
    ) {
        val context = LocalContext.current
        val metrics = WidgetDashboardChrome.rowMetrics(
            rowInnerDp = rowInnerDp,
            showActions = showActions && line.canAdjust,
            showRing = showProgress && line.hasGoal,
        )
        val showBar = showProgress && line.hasGoal
        val tint = habitTint(line)
        val ink = theme.ink.toArgb()
        val valueColor = if (line.hasData) ink else theme.muted.toArgb()
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HabitIcon(line, metrics.iconDp, tint, halo = true)
            Spacer(GlanceModifier.width(metrics.textPadDp.dp))
            Column(modifier = GlanceModifier.width(metrics.textDp.dp)) {
                AndroidRemoteViews(
                    remoteViews = WidgetFx.rowText(
                        context, line.title, line.totalText, ink, valueColor, metrics.titleSp, metrics.valueSp,
                    ),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
                if (showBar) {
                    Spacer(GlanceModifier.height(WidgetDashboardChrome.BAR_GAP_DP.dp))
                    GoalBar(line, tint, metrics.textDp)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            if (metrics.showActions) {
                StepButton(line.itemId, direction = -1, plus = false, enabled = line.canDecrease, diameterDp = metrics.stepDp)
                Spacer(GlanceModifier.width(metrics.stepGapDp.dp))
                StepButton(line.itemId, direction = 1, plus = true, enabled = line.canIncrease, diameterDp = metrics.stepDp)
            }
            if (metrics.showRing) {
                Spacer(GlanceModifier.width(metrics.ringGapDp.dp))
                AndroidRemoteViews(
                    remoteViews = WidgetFx.ring(
                        context,
                        fraction = line.barFraction,
                        tint = tint,
                        label = "${line.percent ?: 0}%",
                        labelColor = ink,
                        labelSp = (metrics.ringDp * 0.24f).coerceIn(8f, 12f),
                        shineFraction = line.shineFraction,
                        motion = widgetMotion(),
                    ),
                    modifier = GlanceModifier.size(metrics.ringDp.dp),
                )
            }
        }
    }

    @Composable
    private fun HabitIcon(line: WidgetItemLine, sizeDp: Float, tint: Int, halo: Boolean) {
        val context = LocalContext.current
        val provider = WidgetGeometry.iconRes(line.iconKey)?.let { ImageProvider(it) }
            ?: WidgetGeometry.customIcon(context, line.iconKey, sizeDp)?.let { ImageProvider(it) }
            ?: ImageProvider(R.drawable.ic_widget_logo)
        Box(modifier = GlanceModifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
            if (halo && widgetMotion()) {
                // Breathing glow (launcher-animated) behind the icon art.
                AndroidRemoteViews(
                    remoteViews = WidgetFx.halo(context, tint),
                    modifier = GlanceModifier.size(sizeDp.dp),
                )
            }
            Image(
                provider = provider,
                contentDescription = line.title,
                modifier = GlanceModifier.size((sizeDp * 0.86f).dp),
                contentScale = ContentScale.Fit,
            )
        }
    }

    @Composable
    private fun GoalBar(line: WidgetItemLine, tint: Int, widthDp: Float) {
        val context = LocalContext.current
        val fillDp = widthDp * line.barFraction.coerceIn(0f, 1f)
        Box(
            modifier = GlanceModifier
                .width(widthDp.dp)
                .height(WidgetDashboardChrome.BAR_DP.dp),
        ) {
            AndroidRemoteViews(
                remoteViews = WidgetFx.bar(context, line.barFraction, tint),
                modifier = GlanceModifier.fillMaxSize(),
            )
            if (fillDp >= 6f && widgetMotion()) {
                // Light sweeping along the filled part (launcher-animated).
                AndroidRemoteViews(
                    remoteViews = WidgetFx.sheen(context),
                    modifier = GlanceModifier
                        .width(fillDp.dp)
                        .height(WidgetDashboardChrome.BAR_DP.dp),
                )
            }
        }
    }

    // ---------------------------------------------------------------- 4×2

    /** Today's goal completion for the chosen habits, plus up to four of their values. */
    @Composable
    private fun MediumBody(state: WidgetRenderState, ink: Color, muted: Color, widthDp: Float, heightDp: Float) {
        val ctx = LocalContext.current
        val summary = goalSummary(state.lines)
        val ringDp = WidgetGeometry.summaryRingDp(widthDp, heightDp)
        val rowDp = WidgetGeometry.mediumRowDp(heightDp)
        val rows = state.lines.take(WidgetGeometry.mediumRows(heightDp))
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(WidgetGeometry.PAD_DP.dp)
                .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AndroidRemoteViews(
                remoteViews = WidgetFx.summaryRing(ctx, summary, ringDp, ink.toArgb(), muted.toArgb(), motion = widgetMotion()),
                modifier = GlanceModifier.size(ringDp.dp),
            )
            Spacer(GlanceModifier.width(14.dp))
            Column(
                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (rows.isEmpty()) EmptyText(muted)
                rows.forEachIndexed { index, line ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                        HabitIcon(line, rowDp, habitTint(line), halo = false)
                        Spacer(GlanceModifier.width(8.dp))
                        Text(
                            text = line.totalText,
                            style = TextStyle(
                                fontSize = (rowDp * 0.5f).coerceIn(10f, 15f).sp,
                                fontWeight = FontWeight.Medium,
                                color = ColorProvider(if (line.hasData) ink else muted),
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                    }
                    if (index < rows.lastIndex) Spacer(GlanceModifier.height(WidgetGeometry.MEDIUM_ROW_GAP_DP.dp))
                }
            }
        }
    }

    // ---------------------------------------------------------------- 2×2

    /**
     * One habit tile on frosted glass: ring with the icon centered, percent top-right,
     * name and value bottom-left, + button bottom-right. Sizes follow the shorter side.
     */
    @Composable
    private fun SmallBody(state: WidgetRenderState, ink: Color, muted: Color, widthDp: Float, heightDp: Float) {
        val ctx = LocalContext.current
        val line = state.lines.firstOrNull()
        val m = WidgetGeometry.tile(widthDp, heightDp)
        if (line == null) {
            Box(modifier = GlanceModifier.fillMaxSize().padding(m.padDp.dp), contentAlignment = Alignment.Center) {
                EmptyText(muted)
            }
            return
        }
        val tint = habitTint(line)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(m.padDp.dp)
                .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                AndroidRemoteViews(
                    remoteViews = WidgetFx.tileRing(
                        ctx,
                        fraction = line.barFraction,
                        tint = tint,
                        iconRes = WidgetGeometry.iconRes(line.iconKey),
                        iconBitmap = WidgetGeometry.customIcon(ctx, line.iconKey, m.iconDp),
                        sizeDp = m.ringDp,
                        shineFraction = line.shineFraction,
                        motion = widgetMotion(),
                    ),
                    modifier = GlanceModifier.size(m.ringDp.dp),
                )
                Spacer(GlanceModifier.defaultWeight())
                if (line.hasGoal) {
                    Text(
                        text = "${line.percent ?: 0}%",
                        style = TextStyle(fontSize = m.percentSp.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink)),
                        maxLines = 1,
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = line.title,
                        style = TextStyle(fontSize = m.titleSp.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink)),
                        maxLines = 1,
                    )
                    Text(
                        text = line.totalText,
                        style = TextStyle(fontSize = m.valueSp.sp, fontWeight = FontWeight.Medium, color = ColorProvider(muted)),
                        maxLines = 1,
                    )
                }
                if (state.showActions && line.canAdjust) {
                    Spacer(GlanceModifier.width(6.dp))
                    StepButton(line.itemId, direction = 1, plus = true, enabled = line.canIncrease, diameterDp = m.buttonDp)
                }
            }
        }
    }

    // ---------------------------------------------------------------- shared

    @Composable
    private fun EmptyText(muted: Color) {
        val ctx = LocalContext.current
        Text(
            text = com.health.lifeplus.data.text.AppText.string(ctx, R.string.quick_empty),
            style = TextStyle(fontSize = 13.sp, color = ColorProvider(muted)),
            maxLines = 2,
            modifier = GlanceModifier.clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
        )
    }


    @Composable
    private fun StepButton(
        itemId: Long,
        direction: Int,
        plus: Boolean,
        enabled: Boolean,
        diameterDp: Float,
    ) {
        val context = LocalContext.current
        if (!enabled) {
            // A step that can't apply (e.g. already at zero) stays as a calm, dimmed button.
            Box(modifier = GlanceModifier.size(diameterDp.dp), contentAlignment = Alignment.Center) {
                Image(
                    provider = ImageProvider(if (plus) R.drawable.widget_btn_plus_off else R.drawable.widget_btn_minus_off),
                    contentDescription = if (plus) "+" else "−",
                    modifier = GlanceModifier.size((diameterDp * WidgetFx.FIRE_DISK).dp),
                    contentScale = ContentScale.Fit,
                )
            }
            return
        }
        // Burning gradient button, animated by the launcher. Same step action as before.
        Box(
            modifier = GlanceModifier
                .size(diameterDp.dp)
                .clickable(
                    actionRunCallback<WidgetStepAction>(
                        actionParametersOf(
                            WidgetStepAction.ITEM_ID to itemId.toString(),
                            WidgetStepAction.DIRECTION to direction.toString(),
                        ),
                    ),
                    R.drawable.widget_no_ripple,
                ),
        ) {
            AndroidRemoteViews(
                remoteViews = WidgetFx.fireButton(context, plus, motion = widgetMotion()),
                modifier = GlanceModifier.fillMaxSize(),
            )
        }
    }
}

/** Effects level of the widget being composed (provided from its render state). */
internal val LocalWidgetEffects = androidx.compose.runtime.staticCompositionLocalOf { com.health.lifeplus.domain.EffectsLevel.HIGH }

/** Launcher-run loops (shine, sheen, halo, fire): High only, as in the app. */
@Composable
private fun widgetMotion(): Boolean = LocalWidgetEffects.current == com.health.lifeplus.domain.EffectsLevel.HIGH

/** Low has no glass: the panel is always solid, whatever style was chosen. */
internal fun effectiveWidgetStyle(style: WidgetSurfaceStyle, effects: com.health.lifeplus.domain.EffectsLevel): WidgetSurfaceStyle =
    if (effects == com.health.lifeplus.domain.EffectsLevel.LOW) WidgetSurfaceStyle.SOLID else style

private fun habitTint(line: WidgetItemLine): Int =
    (if (line.aboveGoal) itemColor("coral") else itemColor(line.colorKey)).toArgb()

/** System-driven TextClock: always shows the device time with no app wake-ups. */
private fun clockViews(context: Context, ink: Color, muted: Color): RemoteViews =
    RemoteViews(context.packageName, R.layout.widget_clock).apply {
        setTextColor(R.id.widget_clock_date, muted.toArgb())
    }

/** Colon color for the big clock: a deep accent on dark ink, a bright one on light ink. */
internal fun widgetClockAccent(environment: AppEnvironment, ink: Color): Color {
    val inkIsDark = ink.red + ink.green + ink.blue < 1.5f
    return when (environment.palette) {
        com.health.lifeplus.data.preferences.LifePalette.SUNSET -> if (inkIsDark) Color(0xFFE0682A) else Color(0xFFFFC56A)
        com.health.lifeplus.data.preferences.LifePalette.TWILIGHT -> if (inkIsDark) Color(0xFF8A4FE0) else Color(0xFFD0B8FF)
        com.health.lifeplus.data.preferences.LifePalette.FOREST -> if (inkIsDark) Color(0xFF2E9A4E) else Color(0xFFB0E878)
        com.health.lifeplus.data.preferences.LifePalette.OCEAN -> if (inkIsDark) Color(0xFF1A73D4) else Color(0xFF88D8FF)
        com.health.lifeplus.data.preferences.LifePalette.AURORA -> if (inkIsDark) Color(0xFF12A08A) else Color(0xFF88FFE8)
    }
}

/** Big HH:mm clock on the right of the header: bold hours, accent colon, lighter minutes. */
private fun bigClockViews(context: Context, ink: Color, accent: Color): RemoteViews =
    RemoteViews(context.packageName, R.layout.widget_clock_big).apply {
        setTextColor(R.id.widget_clock_hour, ink.toArgb())
        setTextColor(R.id.widget_clock_colon, accent.toArgb())
        setTextColor(R.id.widget_clock_minute, ink.copy(alpha = 0.82f).toArgb())
    }

private fun emergencyCallIntent(context: Context, numbers: List<String>): Intent {
    return Intent(context, EmergencyCallActivity::class.java).apply {
        putStringArrayListExtra(EmergencyCallActivity.EXTRA_NUMBERS, ArrayList(numbers))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

internal data class WidgetPaletteColors(
    val background: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
)

internal fun widgetPaletteColors(environment: AppEnvironment, style: WidgetSurfaceStyle): WidgetPaletteColors {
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
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val app = context.applicationContext
        WidgetClock.cancel(app)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val app = context.applicationContext
        WidgetClock.schedule(app)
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
