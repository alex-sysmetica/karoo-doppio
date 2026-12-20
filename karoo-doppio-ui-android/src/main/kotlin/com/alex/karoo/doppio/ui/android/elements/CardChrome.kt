package com.alex.karoo.doppio.ui.android.elements

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.android.IconSlots
import com.alex.karoo.doppio.ui.android.UiPalette
import kotlin.math.floor

/**
 * The shared look of a card: its border and corners, its fill when selected, the tick, the fade
 * of an unavailable one. The card views and the option views draw it, the app's field cards too.
 * One per view, so a draw allocates nothing.
 */
class CardChrome {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    /** A card of [w] × [h] with its border, inside its bounds. [radius]: its outer corner's. */
    fun drawCard(
        canvas: Canvas,
        w: Float,
        h: Float,
        palette: UiPalette,
        selected: Boolean,
        radius: Float = RADIUS,
    ) {
        val half = BORDER / 2
        box.set(half, half, w - half, h - half)
        paint.style = Paint.Style.FILL
        paint.color = if (selected) palette.selectedFill else palette.page
        canvas.drawRoundRect(box, radius - half, radius - half, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = BORDER
        paint.color = if (selected) palette.selectedLine else palette.line
        canvas.drawRoundRect(box, radius - half, radius - half, paint)
    }

    /** A note option of [w] × [h]: filled, no border. */
    fun drawNote(canvas: Canvas, w: Float, h: Float, palette: UiPalette) {
        box.set(0f, 0f, w, h)
        paint.style = Paint.Style.FILL
        paint.color = palette.fill
        canvas.drawRoundRect(box, RADIUS, RADIUS, paint)
    }

    /**
     * A note option of [w] × [h] on a grey ground, which its own fill would not stand out from:
     * the outline of a list's card, and the ground itself in it.
     */
    fun drawNoteOnGrey(canvas: Canvas, w: Float, h: Float, palette: UiPalette) {
        val half = BORDER / 2
        box.set(half, half, w - half, h - half)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = BORDER
        paint.color = palette.line
        canvas.drawRoundRect(box, LIST_RADIUS - half, LIST_RADIUS - half, paint)
    }

    /** A warning of [w] × [h] on a grey ground, with the corner of a list's card: filled. */
    fun drawWarning(canvas: Canvas, w: Float, h: Float, palette: UiPalette) {
        box.set(0f, 0f, w, h)
        paint.style = Paint.Style.FILL
        paint.color = palette.warning
        canvas.drawRoundRect(box, LIST_RADIUS, LIST_RADIUS, paint)
    }

    /** The colour of a card's grey words: stronger on a selected card. */
    fun subColour(palette: UiPalette, selected: Boolean): Int =
        if (selected) palette.mutedOnGrey else palette.muted

    /** The tick in its circle [at]: empty, or filled with a ✓ when [selected]. */
    fun drawTick(
        canvas: Canvas,
        at: RectF,
        palette: UiPalette,
        icons: IconSlots,
        selected: Boolean,
    ) {
        val radius = at.width() / 2
        paint.style = Paint.Style.FILL
        paint.color = if (selected) palette.accent else palette.tickLine
        canvas.drawCircle(at.centerX(), at.centerY(), radius, paint)
        if (!selected) {
            paint.color = palette.tickFill
            canvas.drawCircle(at.centerX(), at.centerY(), radius - BORDER, paint)
            return
        }
        val slot = if (at.width() < TICK) MarkSlot.SMALL_TICK else MarkSlot.TICK
        val ink = palette.onAccent
        Marks.draw(canvas, icons, MarkIds.TICK, slot, at.centerX(), at.centerY(), ink)
    }

    /** Where the tick of a field option card of [w] × [h] sits, into [out]. */
    fun tickBox(at: TickAt, w: Float, h: Float, out: RectF) {
        when (at) {
            TickAt.CORNER -> {
                val right = w - BORDER + CORNER_OUT
                val top = BORDER - CORNER_OUT
                out.set(right - TICK, top, right, top + TICK)
            }
            TickAt.BY_NAME -> {
                val right = w - BORDER - BY_NAME_IN
                val bottom = h - BORDER - BY_NAME_IN
                out.set(right - SMALL_TICK, bottom - SMALL_TICK, right, bottom)
            }
        }
    }

    /**
     * Where the tick of an option of [w] × [h] sits, into [out]: [inset] from the right, half way
     * down, on a whole px.
     */
    fun optionTickBox(w: Float, h: Float, out: RectF, inset: Float = BORDER + OPTION_IN) {
        val right = w - inset
        val top = floor((h - TICK) / 2)
        out.set(right - TICK, top, right, top + TICK)
    }

    /** Fades the whole [view] of an unavailable card, row or box. */
    fun fade(view: View, available: Boolean) {
        view.alpha = if (available) 1f else UNAVAILABLE
    }

    companion object {
        /** The border of a card, and of a tick circle. */
        const val BORDER = 2f

        /** The outer corner radius of a card. */
        const val RADIUS = 18f

        /**
         * The outer corner radius of a card of a list on grey (KE-146): the one the Karoo gives
         * the cards of its own lists, as on its Rides page, 5 dp.
         */
        const val LIST_RADIUS = 9.375f

        /** The tick circle of a preset card and of an option. */
        const val TICK = 30f

        /** The tick circle by the name of an option card. */
        const val SMALL_TICK = 26f

        /** The opacity of what is unavailable. */
        const val UNAVAILABLE = 0.45f

        /** How far a corner tick stands out over the inside of the border. */
        private const val CORNER_OUT = 4f

        /** How far a tick by the name is in from the inside of the border. */
        private const val BY_NAME_IN = 8f

        /** How far an option's tick is in from the inside of the border. */
        private const val OPTION_IN = 16f
    }
}
