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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.health.lifeplus.MainActivity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LifePlusWidget : GlanceAppWidget() {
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
        val bg = when (state.style) {
            WidgetSurfaceStyle.GLASS -> Color(0xC8FFF6EC)
            WidgetSurfaceStyle.SOFT -> Color(0xE8FFF6EC)
            WidgetSurfaceStyle.SOLID -> Color(0xFFFFF6EC)
        }
        val maxLines = when (state.layoutSize) {
            WidgetLayoutSize.SMALL -> 2
            WidgetLayoutSize.MEDIUM -> 5
            WidgetLayoutSize.LARGE -> 8
        }
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(bg))
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (state.locked) {
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.widget_locked),
                    style = TextStyle(fontSize = 15.sp),
                )
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.widget_locked_hint),
                    style = TextStyle(fontSize = 12.sp),
                    modifier = GlanceModifier
                        .padding(top = 6.dp)
                        .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
                )
                return@Column
            }
            Text(text = ctx.getString(com.health.lifeplus.R.string.app_name), style = TextStyle(fontSize = 16.sp))
            Spacer(GlanceModifier.height(6.dp))
            if (state.lines.isEmpty()) {
                Text(
                    text = ctx.getString(com.health.lifeplus.R.string.quick_empty),
                    style = TextStyle(fontSize = 13.sp),
                )
            } else {
                state.lines.take(maxLines).forEach { line ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(text = line.title, style = TextStyle(fontSize = 14.sp))
                            Text(text = line.totalText, style = TextStyle(fontSize = 12.sp))
                        }
                        Spacer(GlanceModifier.width(6.dp))
                        val minusIntent = Intent(ctx, WidgetActionReceiver::class.java).apply {
                            putExtra(WidgetActionReceiver.EXTRA_ITEM_ID, line.itemId)
                            putExtra(WidgetActionReceiver.EXTRA_DIRECTION, -1)
                        }
                        val plusIntent = Intent(ctx, WidgetActionReceiver::class.java).apply {
                            putExtra(WidgetActionReceiver.EXTRA_ITEM_ID, line.itemId)
                            putExtra(WidgetActionReceiver.EXTRA_DIRECTION, 1)
                        }
                        Text(
                            text = "−",
                            modifier = GlanceModifier
                                .clickable(actionSendBroadcast(minusIntent))
                                .padding(horizontal = 6.dp),
                            style = TextStyle(fontSize = 18.sp),
                        )
                        Text(
                            text = "+",
                            modifier = GlanceModifier
                                .clickable(actionSendBroadcast(plusIntent))
                                .padding(horizontal = 6.dp),
                            style = TextStyle(fontSize = 18.sp),
                        )
                    }
                }
            }
        }
    }
}

class LifePlusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LifePlusWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val repo = entry.widgetRepository()
        kotlinx.coroutines.runBlocking {
            appWidgetIds.forEach { id ->
                repo.deleteInstance(id)
            }
        }
    }
}