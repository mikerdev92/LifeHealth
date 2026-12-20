package com.health.lifeplus.widget

import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.update
import androidx.compose.runtime.collectAsState
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext


/** Stable view ids of bar slides start here (one per tap), away from the bar's own 0. */
private const val SLIDE_ID_BASE = 1000

/** What decides a render: the clock fields are not drawn (TextClock shows the time). */
private fun WidgetRenderState.stable(): WidgetRenderState =
    copy(timeLabel = "", dateLabel = dateLabel, progressPhase = 0f, tickEpochMs = 0L)

/** What was last sent to one tip line's view (text, colour and size). */
private class TipSent {
    var text: String? = null
}



/** Height of the tip line for a text size: one line plus a little room. */
private fun tipLineDp(sizeSp: Float): Float = (sizeSp * 1.45f).coerceAtLeast(13f)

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
        // State shared by every size the launcher asked for (portrait and landscape). Glance
        // composes the content once per size; keeping the listeners and state OUT here means
        // one change is one recomposition of all sizes together = ONE update to the launcher.
        val latest = java.util.concurrent.atomic.AtomicReference(initial)
        val drawTick = kotlinx.coroutines.flow.MutableStateFlow(0)
        // Each tapped habit's latest bar slide. Kept across draws: the slid bar stays the same
        // view (no replay, no rebuild) until that habit is tapped again.
        val slides = java.util.concurrent.atomic.AtomicReference<Map<Long, BarSlide>>(emptyMap())
        val slideSeq = java.util.concurrent.atomic.AtomicInteger()
        val patchSeq = java.util.concurrent.atomic.AtomicInteger()
        fun draw(state: WidgetRenderState, slide: Map<Long, BarSlide> = emptyMap()) {
            if (slide.isNotEmpty()) slides.updateAndGet { it + slide }
            latest.set(state)
            drawTick.update { it + 1 }
        }
        // The session counts as live only once it really listens (see below), and stops
        // counting the moment it ends: other code skips Glance's update() for live widgets.
        val listening = kotlinx.coroutines.CompletableDeferred<Unit>()
        var live = false
        try { kotlinx.coroutines.coroutineScope {
            // − / + on this widget: only the tapped habit's new row arrives (from the
            // repository's day copy, no query). It is drawn at once in every size: one update.
            // (A partial RemoteViews update is not used: with portrait + landscape sizes the
            // launcher keeps one layout per size and a partial update reaches none of them.)
            launch(Dispatchers.Default) {
                WidgetAnimStore.stepPatches.onSubscription { listening.complete(Unit) }.collect { patch ->
                    val current = latest.get()
                    if (current.locked || current.lines.none { it.itemId == patch.line.itemId }) return@collect
                    patchSeq.incrementAndGet()
                    val old = current.lines.first { it.itemId == patch.line.itemId }
                    val patched = current.copy(
                        lines = current.lines.map { if (it.itemId == patch.line.itemId) patch.line else it },
                        tip = patch.tip,
                    )
                    draw(patched, slide = mapOf(old.itemId to BarSlide(old.barFraction, patch.line.barFraction, slideSeq.incrementAndGet())))
                }
            }
            // Marked live only after the patch listener is subscribed. Before, the id was
            // marked first, so a − / + saved in that gap was neither patched (nobody listened)
            // nor redrawn (the widget looked live): the tap seemed to do nothing.
            listening.await()
            WidgetAnimStore.sessionStarted(appWidgetId)
            live = true
            // Full reloads come only from changes made elsewhere (settings, other pages,
            // profile, a new day), on a worker thread, and are dropped when nothing changed.
            // The first value arrives at once: it reconciles anything saved between the
            // initial load and the moment this session started listening.
            launch(Dispatchers.Default) {
                WidgetAnimStore.version.collect {
                    // A − / + landing during the load would be overwritten by older data:
                    // load again in that case (rare; the load is cheap).
                    var next: WidgetRenderState
                    do {
                        val seq = patchSeq.get()
                        next = withContext(Dispatchers.IO) { repo.renderState(appWidgetId) }
                    } while (seq != patchSeq.get())
                    if (next.stable() != latest.get().stable()) draw(next)
                }
            }
            provideContent {
                // The tick's VALUE must be read here: that read is what makes each draw()
                // recompose. (A `by` delegate that is never read subscribed to nothing, so a
                // − / + on a running session was saved but never drawn.)
                val shown = drawTick.collectAsState().value.let { latest.get() }
                GlanceTheme {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalWidgetEffects provides shown.effects,
                        LocalBarSlides provides slides.get(),
                    ) {
                        WidgetContent(shown)
                    }
                }
            }
        } } finally {
            if (live) WidgetAnimStore.sessionEnded(appWidgetId)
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
            Column(
                modifier = GlanceModifier.fillMaxSize().background(ColorProvider(frost)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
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
                // Today's tip stays visible while locked (habit names only, no amounts).
                TipLine(state.tip, ink, if (roomy) 12f else 10f)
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
            TipLine(state.tip, ink, 12f, GlanceModifier.padding(bottom = 6.dp))
            if (state.lines.isEmpty()) {
                EmptyText(muted)
                return@Column
            }
            val theme = resolveLifePlusColors(state.environment.palette, state.environment.usesDarkTheme)
            val rowStyle = RowStyle(
                rowInnerDp = WidgetGeometry.rowInnerDp(size.width.value),
                showProgress = state.showProgress,
                showActions = state.showActions,
                ink = theme.ink.toArgb(),
                muted = theme.muted.toArgb(),
                motion = widgetMotion(),
            )
            val row: @Composable (WidgetItemLine, Int?) -> Unit = { line, slot ->
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(bottom = WidgetGeometry.ROW_GAP_DP.dp),
                ) {
                    HabitRow(line = line, style = rowStyle, slot = slot)
                }
            }
            // Rows are always plain views, so each − / + goes straight to a broadcast. More
            // habits than fit are split into pages (see WidgetPages for why not a scrolling list).
            val pages = WidgetPages.layout(size.height.value, hasTip = state.tip.isNotBlank(), count = state.lines.size)
            val page = pages.clamp(state.pageIndex)
            val shown = state.lines.drop(page * pages.perPage).take(pages.perPage)
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                // Each row gets a fixed slot (its place on the page).
                shown.forEachIndexed { index, line -> row(line, index.takeIf { it < WidgetSlots.ROWS }) }
            }
            if (pages.paged) Pager(page, pages.pageCount, ink, muted)
        }
    }

    /** ‹ 2 / 3 › under the rows. Both arrows wrap around, so neither is ever a dead button. */
    @Composable
    private fun Pager(page: Int, pageCount: Int, ink: Color, muted: Color) {
        val ctx = LocalContext.current
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(PAGER_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PagerArrow(
                icon = R.drawable.ic_widget_page_prev,
                description = com.health.lifeplus.data.text.AppText.string(ctx, R.string.widget_page_prev),
                target = (page - 1 + pageCount) % pageCount,
                ink = ink,
            )
            Text(
                text = "${page + 1} / $pageCount",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ColorProvider(muted), textAlign = TextAlign.Center),
                maxLines = 1,
                modifier = GlanceModifier.width(64.dp),
            )
            PagerArrow(
                icon = R.drawable.ic_widget_page_next,
                description = com.health.lifeplus.data.text.AppText.string(ctx, R.string.widget_page_next),
                target = (page + 1) % pageCount,
                ink = ink,
            )
        }
    }

    @Composable
    private fun PagerArrow(icon: Int, description: String, target: Int, ink: Color) {
        // A 34dp tap target around an 18dp chevron, tinted to the widget's ink.
        Box(
            modifier = GlanceModifier
                .size(PAGER_DP.dp)
                .cornerRadius(17.dp)
                .background(ColorProvider(ink.copy(alpha = 0.10f)))
                .clickable(
                    actionRunCallback<WidgetPageAction>(actionParametersOf(WidgetPageAction.PAGE to target.toString())),
                    R.drawable.widget_no_ripple,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = description,
                colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(ink)),
                modifier = GlanceModifier.size(18.dp),
            )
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
                        provider = ImageProvider(R.drawable.ic_app_logo),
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

    /**
     * One habit row built from native views only (no bitmaps), so the list can scroll. With a
     * [slot], each piece a tap can change sits in that slot's fixed container.
     */
    @Composable
    private fun HabitRow(line: WidgetItemLine, style: RowStyle, slot: Int?) {
        val context = LocalContext.current
        // The tapped habit's slide; ignored once its bar moved on without a tap (data reload).
        val slide = LocalBarSlides.current[line.itemId]?.takeIf { it.to == line.barFraction }
        val pieces = rowPieces(context, line, style, slide = slide)
        val metrics = pieces.metrics
        if (slot != null) LocalSlotRecords.current?.put(line.itemId, SlotRecord.Row(slot, style))
        fun inSlot(piece: SlotPiece, views: RemoteViews): RemoteViews =
            if (slot == null) views else WidgetSlots.wrap(context, piece, slot, views)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HabitIcon(line, metrics.iconDp, habitTint(line), halo = true)
            Spacer(GlanceModifier.width(metrics.textPadDp.dp))
            Column(modifier = GlanceModifier.width(metrics.textDp.dp)) {
                AndroidRemoteViews(
                    remoteViews = inSlot(SlotPiece.TEXT, pieces.text),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
                pieces.bar?.let { bar ->
                    Spacer(GlanceModifier.height(WidgetDashboardChrome.BAR_GAP_DP.dp))
                    AndroidRemoteViews(
                        remoteViews = inSlot(SlotPiece.BAR, bar),
                        modifier = GlanceModifier.width(metrics.textDp.dp).height(WidgetDashboardChrome.BAR_DP.dp),
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            if (pieces.minus != null && pieces.plus != null) {
                StepButton(line.itemId, direction = -1, face = inSlot(SlotPiece.MINUS, pieces.minus), diameterDp = metrics.stepDp)
                Spacer(GlanceModifier.width(metrics.stepGapDp.dp))
                StepButton(line.itemId, direction = 1, face = inSlot(SlotPiece.PLUS, pieces.plus), diameterDp = metrics.stepDp)
            }
            pieces.ring?.let { ring ->
                Spacer(GlanceModifier.width(metrics.ringGapDp.dp))
                AndroidRemoteViews(
                    remoteViews = inSlot(SlotPiece.RING, ring),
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
            ?: ImageProvider(R.drawable.ic_app_logo)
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

    // ---------------------------------------------------------------- 4×2

    /** Today's goal completion for the chosen habits, plus up to four of their values. */
    @Composable
    private fun MediumBody(state: WidgetRenderState, ink: Color, muted: Color, widthDp: Float, heightDp: Float) {
        val ctx = LocalContext.current
        val summary = goalSummary(state.lines)
        // The tip line along the bottom takes its height from the ring and rows.
        val bodyDp = heightDp - (if (state.tip.isBlank()) 0f else TIP_DP)
        val ringDp = WidgetGeometry.summaryRingDp(widthDp, bodyDp)
        val rowDp = WidgetGeometry.mediumRowDp(bodyDp)
        val rows = state.lines.take(WidgetGeometry.mediumRows(bodyDp))
        Column(modifier = GlanceModifier.fillMaxSize().padding(WidgetGeometry.PAD_DP.dp)) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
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
        TipLine(state.tip, ink, 11f, GlanceModifier.padding(top = 4.dp))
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
        val style = TileStyle(
            widthDp = widthDp,
            heightDp = heightDp,
            ink = ink.toArgb(),
            muted = muted.toArgb(),
            motion = widgetMotion(),
            showActions = state.showActions,
        )
        val pieces = tilePieces(ctx, line, style)
        LocalSlotRecords.current?.put(line.itemId, SlotRecord.Tile(style))
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(m.padDp.dp)
                .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                AndroidRemoteViews(
                    remoteViews = WidgetSlots.wrap(ctx, SlotPiece.TILE_RING, 0, pieces.ring),
                    modifier = GlanceModifier.size(m.ringDp.dp),
                )
                Spacer(GlanceModifier.defaultWeight())
                pieces.percent?.let {
                    AndroidRemoteViews(remoteViews = WidgetSlots.wrap(ctx, SlotPiece.TILE_PERCENT, 0, it))
                }
            }
            // The gap between the ring and the name carries today's tip.
            Box(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.CenterStart) {
                TipLine(state.tip, muted, (m.valueSp * 0.9f).coerceIn(9f, 11f))
            }
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AndroidRemoteViews(
                    remoteViews = WidgetSlots.wrap(ctx, SlotPiece.TILE_TEXT, 0, pieces.text),
                    modifier = GlanceModifier.defaultWeight(),
                )
                pieces.plus?.let { plus ->
                    Spacer(GlanceModifier.width(6.dp))
                    StepButton(line.itemId, direction = 1, face = WidgetSlots.wrap(ctx, SlotPiece.TILE_PLUS, 0, plus), diameterDp = m.buttonDp)
                }
            }
        }
    }

    // ---------------------------------------------------------------- shared

    /**
     * Today's tip as one sideways-sliding line (native marquee; see widget_tip.xml).
     * The height is fixed: an embedded view with no height fills the rest of a full-height
     * column, which pushed the habit list off the 4×4 widget.
     */
    @Composable
    private fun TipLine(tip: String, color: Color, sizeSp: Float, modifier: GlanceModifier = GlanceModifier) {
        if (tip.isBlank()) return
        val ctx = LocalContext.current
        // The launcher reuses this TextView on every redraw, and setting its text (even the
        // same text) restarts the slide from the beginning. So the text is sent only when it
        // changed. The memory belongs to this spot in this size: a new place or size means a
        // newly built, empty view, which always gets its text.
        // Nothing at all is sent to the view unless its text, colour or size changed, so a
        // redraw for any other reason (− / +, a habit row) leaves the slide running untouched.
        val memory = remember(LocalSize.current) { TipSent() }
        val look = "${color.toArgb()}|$sizeSp|$tip"
        val fresh = memory.text != look
        memory.text = look
        Box(modifier = modifier.fillMaxWidth()) {
            AndroidRemoteViews(
                remoteViews = RemoteViews(ctx.packageName, R.layout.widget_tip).apply {
                    if (fresh) {
                        setTextViewText(R.id.widget_tip, tip)
                        setTextColor(R.id.widget_tip, color.toArgb())
                        setTextViewTextSize(R.id.widget_tip, android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp)
                    }
                },
                modifier = GlanceModifier.fillMaxWidth().height(tipLineDp(sizeSp).dp),
            )
        }
    }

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
        face: RemoteViews,
        diameterDp: Float,
    ) {
        // The tap target stays fixed; only [face] (burning or dimmed) changes on a tap. A step
        // that can't apply is refused by the repository, so a dimmed button does nothing.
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
            AndroidRemoteViews(remoteViews = face, modifier = GlanceModifier.fillMaxSize())
        }
    }
}

/** Slot of each habit in the widget being composed (see WidgetSlots). */
/** Bars that slide from an old fill in this draw (only the draw right after a − / + tap). */
internal val LocalBarSlides = androidx.compose.runtime.staticCompositionLocalOf<Map<Long, BarSlide>> { emptyMap() }

/** One − / + bar slide: old and new fill, and the tap's number (a new tap = a new view). */
internal data class BarSlide(val from: Float, val to: Float, val seq: Int)

internal val LocalSlotRecords = androidx.compose.runtime.staticCompositionLocalOf<MutableMap<Long, SlotRecord>?> { null }

/** How one drawn widget lays out its rows, kept so a tap rebuilds a row exactly the same. */
internal data class RowStyle(
    val rowInnerDp: Float,
    val showProgress: Boolean,
    val showActions: Boolean,
    val ink: Int,
    val muted: Int,
    val motion: Boolean,
)

internal data class TileStyle(
    val widthDp: Float,
    val heightDp: Float,
    val ink: Int,
    val muted: Int,
    val motion: Boolean,
    val showActions: Boolean,
)

internal sealed interface SlotRecord {
    data class Row(val slot: Int, val style: RowStyle) : SlotRecord
    data class Tile(val style: TileStyle) : SlotRecord
}

private class RowPieces(
    val metrics: WidgetDashboardChrome.RowMetrics,
    val text: RemoteViews,
    val bar: RemoteViews?,
    val ring: RemoteViews?,
    val minus: RemoteViews?,
    val plus: RemoteViews?,
)

/** The pieces of one 4×4 habit row; the same for a full draw and for a tap's partial update. */
private fun rowPieces(context: Context, line: WidgetItemLine, style: RowStyle, slide: BarSlide? = null): RowPieces {
    val metrics = WidgetDashboardChrome.rowMetrics(
        rowInnerDp = style.rowInnerDp,
        showActions = style.showActions && line.canAdjust,
        showRing = style.showProgress && line.hasGoal,
    )
    val tint = habitTint(line)
    val valueColor = if (line.hasData) style.ink else style.muted
    val showBar = style.showProgress && line.hasGoal
    return RowPieces(
        metrics = metrics,
        text = WidgetFx.rowText(context, line.title, line.totalText, style.ink, valueColor, metrics.titleSp, metrics.valueSp),
        bar = if (!showBar) null
        else if (slide != null && slide.from != slide.to && android.os.Build.VERSION.SDK_INT >= 31) {
            barSlidePiece(context, slide, tint, metrics.textDp, style.motion)
        } else {
            barPiece(context, line.barFraction, tint, metrics.textDp, style.motion)
        },
        ring = if (metrics.showRing) {
            WidgetFx.ring(
                context,
                fraction = line.barFraction,
                tint = tint,
                label = "${line.percent ?: 0}%",
                labelColor = style.ink,
                labelSp = (metrics.ringDp * 0.24f).coerceIn(8f, 12f),
                shineFraction = line.shineFraction,
                motion = style.motion,
            )
        } else {
            null
        },
        minus = if (metrics.showActions) stepFace(context, plus = false, line.canDecrease, metrics.stepDp, style.motion) else null,
        plus = if (metrics.showActions) stepFace(context, plus = true, line.canIncrease, metrics.stepDp, style.motion) else null,
    )
}

/** Goal bar with its sheen over the filled part (sheen sized natively on Android 12+). */
private fun barPiece(context: Context, fraction: Float, tint: Int, widthDp: Float, motion: Boolean): RemoteViews =
    RemoteViews(context.packageName, R.layout.widget_bar_fx).apply {
        // Clear first: the launcher reuses this view on every redraw, and addView alone would
        // stack one more fill and one more sheen each time (the "many lights" on a bar).
        removeAllViews(R.id.bar_fx_bar)
        removeAllViews(R.id.bar_fx_sheen)
        addKept(R.id.bar_fx_bar, WidgetFx.bar(context, fraction, tint))
        val fillDp = widthDp * fraction.coerceIn(0f, 1f)
        if (fillDp >= 6f && motion && android.os.Build.VERSION.SDK_INT >= 31) {
            addKept(R.id.bar_fx_sheen, WidgetFx.sheen(context))
            setViewLayoutWidth(R.id.bar_fx_sheen, fillDp, android.util.TypedValue.COMPLEX_UNIT_DIP)
        }
    }

/**
 * The bar after a − / + tap: the fill slides once from [from] to [to], animated by the
 * launcher (a view animation that starts when the new piece is first laid out). The app sends
 * this one piece once; it draws no frames. Android 12+ (needs a runtime view width).
 */
@androidx.annotation.RequiresApi(31)
private fun barSlidePiece(context: Context, slide: BarSlide, tint: Int, widthDp: Float, motion: Boolean): RemoteViews {
    val a = slide.from.coerceIn(0f, 1f)
    val b = slide.to.coerceIn(0f, 1f)
    val longer = kotlin.math.max(a, b)
    val ratio = if (longer <= 0f) 1f else kotlin.math.min(a, b) / longer
    val step = (ratio * WidgetBarSlides.STEPS).roundToInt().coerceIn(0, WidgetBarSlides.STEPS)
    val layout = if (b > a) WidgetBarSlides.grow[step] else WidgetBarSlides.shrink[step]
    // A full fill (plus its sheen) in a box as long as the longer of the two fills; the
    // launcher scales that box from the old length to the new one and keeps the end length.
    val slideViews = RemoteViews(context.packageName, layout).apply {
        removeAllViews(R.id.bar_slide_fill)
        addKept(R.id.bar_slide_fill, WidgetFx.bar(context, 1f, tint), stableId = 0)
        if (motion && widthDp * b >= 6f) addKept(R.id.bar_slide_fill, WidgetFx.sheen(context), stableId = 1)
    }
    return RemoteViews(context.packageName, R.layout.widget_bar_fx).apply {
        removeAllViews(R.id.bar_fx_bar)
        removeAllViews(R.id.bar_fx_sheen)
        addKept(R.id.bar_fx_bar, WidgetFx.bar(context, 0f, tint))
        // Its own id per tap: this tap builds the slide once (and it plays); later draws keep it.
        addKept(R.id.bar_fx_sheen, slideViews, stableId = SLIDE_ID_BASE + slide.seq)
        setViewLayoutWidth(R.id.bar_fx_sheen, widthDp * longer, android.util.TypedValue.COMPLEX_UNIT_DIP)
    }
}

/** A − / + face: burning when the step can apply, a calm dimmed disk when it can't. */
private fun stepFace(context: Context, plus: Boolean, enabled: Boolean, diameterDp: Float, motion: Boolean): RemoteViews {
    if (enabled) return WidgetFx.fireButton(context, plus, motion = motion)
    val pad = (diameterDp * (1f - WidgetFx.FIRE_DISK) / 2f * context.resources.displayMetrics.density).toInt()
    return RemoteViews(context.packageName, R.layout.widget_btn_off).apply {
        setImageViewResource(R.id.widget_btn_off_img, if (plus) R.drawable.widget_btn_plus_off else R.drawable.widget_btn_minus_off)
        setViewPadding(R.id.widget_btn_off_img, pad, pad, pad, pad)
        setContentDescription(R.id.widget_btn_off_img, if (plus) "+" else "−")
    }
}

private class TilePieces(val ring: RemoteViews, val percent: RemoteViews?, val text: RemoteViews, val plus: RemoteViews?)

/** The changeable pieces of the 2×2 tile. */
private fun tilePieces(context: Context, line: WidgetItemLine, style: TileStyle): TilePieces {
    val m = WidgetGeometry.tile(style.widthDp, style.heightDp)
    val sp = android.util.TypedValue.COMPLEX_UNIT_SP
    return TilePieces(
        ring = WidgetFx.tileRing(
            context,
            fraction = line.barFraction,
            tint = habitTint(line),
            iconRes = WidgetGeometry.iconRes(line.iconKey),
            iconBitmap = WidgetGeometry.customIcon(context, line.iconKey, m.iconDp),
            sizeDp = m.ringDp,
            shineFraction = line.shineFraction,
            motion = style.motion,
        ),
        percent = if (line.hasGoal) {
            RemoteViews(context.packageName, R.layout.widget_tile_percent).apply {
                setTextViewText(R.id.widget_tile_percent, "${line.percent ?: 0}%")
                setTextColor(R.id.widget_tile_percent, style.ink)
                setTextViewTextSize(R.id.widget_tile_percent, sp, m.percentSp)
            }
        } else {
            null
        },
        text = RemoteViews(context.packageName, R.layout.widget_tile_text).apply {
            setTextViewText(R.id.widget_tile_title, line.title)
            setTextColor(R.id.widget_tile_title, style.ink)
            setTextViewTextSize(R.id.widget_tile_title, sp, m.titleSp)
            setTextViewText(R.id.widget_tile_value, line.totalText)
            setTextColor(R.id.widget_tile_value, style.muted)
            setTextViewTextSize(R.id.widget_tile_value, sp, m.valueSp)
        },
        plus = if (style.showActions && line.canAdjust) stepFace(context, plus = true, line.canIncrease, m.buttonDp, style.motion) else null,
    )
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
        // Database work off the main thread. No goAsync here: Glance's receiver already took
        // this broadcast's async slot (a second goAsync returns null and finishing it crashed
        // the app each time a widget was removed). The delete is a few ms on IO.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            appWidgetIds.forEach { id ->
                runCatching { repo.deleteInstance(id) }
                WidgetPages.clear(context, id)
            }
        }
    }
}
