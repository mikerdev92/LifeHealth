package com.health.lifeplus.widget

// Generated together with the slot container layouts (res/layout/widget_slot_*).

import android.content.Context
import android.widget.RemoteViews
import com.health.lifeplus.R

/** A part of a habit row (4×4) or of the 2×2 tile that a − / + tap can change. */
internal enum class SlotPiece { TEXT, BAR, RING, MINUS, PLUS, TILE_RING, TILE_PERCENT, TILE_TEXT, TILE_PLUS }

/**
 * Fixed containers, one per row slot and piece, each with its own view id. The widget draws
 * every changeable piece inside one; a − / + tap then sends a partial update that replaces
 * only the tapped habit's pieces. Other rows, their effects and the sliding tip are untouched.
 */
/**
 * Puts [child] in [containerId] so a redraw KEEPS the launcher's existing view when it has the
 * same layout (Android 12+): only its values are applied again, nothing is rebuilt, and running
 * effects (bar sheen, ring glint, fire) go on. A plain addView after removeAllViews makes the
 * launcher throw the old view away and build a new one, so every row's effects restarted on
 * each draw. A different layout (or [stableId]) still builds a new view, for that piece only.
 */
internal fun RemoteViews.addKept(containerId: Int, child: RemoteViews, stableId: Int = 0) {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        addStableView(containerId, child, stableId)
    } else {
        addView(containerId, child)
    }
}

internal object WidgetSlots {
    const val ROWS = 16

    private val textLayouts = intArrayOf(
        R.layout.widget_slot_text_0,
        R.layout.widget_slot_text_1,
        R.layout.widget_slot_text_2,
        R.layout.widget_slot_text_3,
        R.layout.widget_slot_text_4,
        R.layout.widget_slot_text_5,
        R.layout.widget_slot_text_6,
        R.layout.widget_slot_text_7,
        R.layout.widget_slot_text_8,
        R.layout.widget_slot_text_9,
        R.layout.widget_slot_text_10,
        R.layout.widget_slot_text_11,
        R.layout.widget_slot_text_12,
        R.layout.widget_slot_text_13,
        R.layout.widget_slot_text_14,
        R.layout.widget_slot_text_15,
    )
    private val textIds = intArrayOf(
        R.id.slot_text_0,
        R.id.slot_text_1,
        R.id.slot_text_2,
        R.id.slot_text_3,
        R.id.slot_text_4,
        R.id.slot_text_5,
        R.id.slot_text_6,
        R.id.slot_text_7,
        R.id.slot_text_8,
        R.id.slot_text_9,
        R.id.slot_text_10,
        R.id.slot_text_11,
        R.id.slot_text_12,
        R.id.slot_text_13,
        R.id.slot_text_14,
        R.id.slot_text_15,
    )
    private val barLayouts = intArrayOf(
        R.layout.widget_slot_bar_0,
        R.layout.widget_slot_bar_1,
        R.layout.widget_slot_bar_2,
        R.layout.widget_slot_bar_3,
        R.layout.widget_slot_bar_4,
        R.layout.widget_slot_bar_5,
        R.layout.widget_slot_bar_6,
        R.layout.widget_slot_bar_7,
        R.layout.widget_slot_bar_8,
        R.layout.widget_slot_bar_9,
        R.layout.widget_slot_bar_10,
        R.layout.widget_slot_bar_11,
        R.layout.widget_slot_bar_12,
        R.layout.widget_slot_bar_13,
        R.layout.widget_slot_bar_14,
        R.layout.widget_slot_bar_15,
    )
    private val barIds = intArrayOf(
        R.id.slot_bar_0,
        R.id.slot_bar_1,
        R.id.slot_bar_2,
        R.id.slot_bar_3,
        R.id.slot_bar_4,
        R.id.slot_bar_5,
        R.id.slot_bar_6,
        R.id.slot_bar_7,
        R.id.slot_bar_8,
        R.id.slot_bar_9,
        R.id.slot_bar_10,
        R.id.slot_bar_11,
        R.id.slot_bar_12,
        R.id.slot_bar_13,
        R.id.slot_bar_14,
        R.id.slot_bar_15,
    )
    private val ringLayouts = intArrayOf(
        R.layout.widget_slot_ring_0,
        R.layout.widget_slot_ring_1,
        R.layout.widget_slot_ring_2,
        R.layout.widget_slot_ring_3,
        R.layout.widget_slot_ring_4,
        R.layout.widget_slot_ring_5,
        R.layout.widget_slot_ring_6,
        R.layout.widget_slot_ring_7,
        R.layout.widget_slot_ring_8,
        R.layout.widget_slot_ring_9,
        R.layout.widget_slot_ring_10,
        R.layout.widget_slot_ring_11,
        R.layout.widget_slot_ring_12,
        R.layout.widget_slot_ring_13,
        R.layout.widget_slot_ring_14,
        R.layout.widget_slot_ring_15,
    )
    private val ringIds = intArrayOf(
        R.id.slot_ring_0,
        R.id.slot_ring_1,
        R.id.slot_ring_2,
        R.id.slot_ring_3,
        R.id.slot_ring_4,
        R.id.slot_ring_5,
        R.id.slot_ring_6,
        R.id.slot_ring_7,
        R.id.slot_ring_8,
        R.id.slot_ring_9,
        R.id.slot_ring_10,
        R.id.slot_ring_11,
        R.id.slot_ring_12,
        R.id.slot_ring_13,
        R.id.slot_ring_14,
        R.id.slot_ring_15,
    )
    private val minusLayouts = intArrayOf(
        R.layout.widget_slot_minus_0,
        R.layout.widget_slot_minus_1,
        R.layout.widget_slot_minus_2,
        R.layout.widget_slot_minus_3,
        R.layout.widget_slot_minus_4,
        R.layout.widget_slot_minus_5,
        R.layout.widget_slot_minus_6,
        R.layout.widget_slot_minus_7,
        R.layout.widget_slot_minus_8,
        R.layout.widget_slot_minus_9,
        R.layout.widget_slot_minus_10,
        R.layout.widget_slot_minus_11,
        R.layout.widget_slot_minus_12,
        R.layout.widget_slot_minus_13,
        R.layout.widget_slot_minus_14,
        R.layout.widget_slot_minus_15,
    )
    private val minusIds = intArrayOf(
        R.id.slot_minus_0,
        R.id.slot_minus_1,
        R.id.slot_minus_2,
        R.id.slot_minus_3,
        R.id.slot_minus_4,
        R.id.slot_minus_5,
        R.id.slot_minus_6,
        R.id.slot_minus_7,
        R.id.slot_minus_8,
        R.id.slot_minus_9,
        R.id.slot_minus_10,
        R.id.slot_minus_11,
        R.id.slot_minus_12,
        R.id.slot_minus_13,
        R.id.slot_minus_14,
        R.id.slot_minus_15,
    )
    private val plusLayouts = intArrayOf(
        R.layout.widget_slot_plus_0,
        R.layout.widget_slot_plus_1,
        R.layout.widget_slot_plus_2,
        R.layout.widget_slot_plus_3,
        R.layout.widget_slot_plus_4,
        R.layout.widget_slot_plus_5,
        R.layout.widget_slot_plus_6,
        R.layout.widget_slot_plus_7,
        R.layout.widget_slot_plus_8,
        R.layout.widget_slot_plus_9,
        R.layout.widget_slot_plus_10,
        R.layout.widget_slot_plus_11,
        R.layout.widget_slot_plus_12,
        R.layout.widget_slot_plus_13,
        R.layout.widget_slot_plus_14,
        R.layout.widget_slot_plus_15,
    )
    private val plusIds = intArrayOf(
        R.id.slot_plus_0,
        R.id.slot_plus_1,
        R.id.slot_plus_2,
        R.id.slot_plus_3,
        R.id.slot_plus_4,
        R.id.slot_plus_5,
        R.id.slot_plus_6,
        R.id.slot_plus_7,
        R.id.slot_plus_8,
        R.id.slot_plus_9,
        R.id.slot_plus_10,
        R.id.slot_plus_11,
        R.id.slot_plus_12,
        R.id.slot_plus_13,
        R.id.slot_plus_14,
        R.id.slot_plus_15,
    )

    private fun ref(piece: SlotPiece, slot: Int): Pair<Int, Int> = when (piece) {
        SlotPiece.TEXT -> textLayouts[slot] to textIds[slot]
        SlotPiece.BAR -> barLayouts[slot] to barIds[slot]
        SlotPiece.RING -> ringLayouts[slot] to ringIds[slot]
        SlotPiece.MINUS -> minusLayouts[slot] to minusIds[slot]
        SlotPiece.PLUS -> plusLayouts[slot] to plusIds[slot]
        SlotPiece.TILE_RING -> R.layout.widget_slot_tile_ring to R.id.slot_tile_ring
        SlotPiece.TILE_PERCENT -> R.layout.widget_slot_tile_percent to R.id.slot_tile_percent
        SlotPiece.TILE_TEXT -> R.layout.widget_slot_tile_text to R.id.slot_tile_text
        SlotPiece.TILE_PLUS -> R.layout.widget_slot_tile_plus to R.id.slot_tile_plus
    }

    /** The container for [piece] of row [slot] holding [content] (full widget draw). */
    fun wrap(context: Context, piece: SlotPiece, slot: Int, content: RemoteViews): RemoteViews {
        val (layout, id) = ref(piece, slot)
        return RemoteViews(context.packageName, layout).apply {
            // Cleared first so a reused slot never keeps the previous piece under the new one.
            removeAllViews(id)
            addKept(id, content)
        }
    }

    /** Adds "show [content] in [piece] of row [slot]" to a partial update. */
    fun replace(update: RemoteViews, piece: SlotPiece, slot: Int, content: RemoteViews) {
        val (_, id) = ref(piece, slot)
        update.removeAllViews(id)
        update.addView(id, content)
    }
}
