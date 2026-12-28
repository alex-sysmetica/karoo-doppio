package com.alex.karoo.doppio.app.field.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.graphics.toColorInt
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.field.PlexFamily
import com.alex.karoo.doppio.app.field.advance
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import com.alex.karoo.doppio.app.field.textPaint

/**
 * The in-app view of a field. It draws the card when asked, then the plan, both scaled as a
 * whole from the top-left corner, with a painter of its own. A smaller preview is the same plan,
 * scaled: never laid out again. It keeps its last picture until it is given a new one.
 *
 * The rotation turns the drawing about the view's centre, inside the view: the view keeps its
 * unturned box, and the turned corners reach past it. The view never clips them, and the view
 * that hosts it must not either.
 *
 * Code makes it; no layout file inflates it. Like its painter, it belongs to the main thread.
 */
@SuppressLint("ViewConstructor")
class FieldView(context: Context, fonts: FontBook, icons: IconPaths) : View(context) {
    private val painter = FieldPainter(fonts, icons)
    private val shapes = Paint(Paint.ANTI_ALIAS_FLAG)
    private val words = textPaint(fonts.plex(PlexFamily.MONO, CUP_WEIGHT))
    private val metrics = Paint.FontMetrics()
    private val rect = RectF()

    private var shown: Shown? = null

    /** Shows [frame] on [card], scaled by [scale] and turned by [rotationDeg] about the centre. */
    fun show(frame: PreviewFrame, card: CardLook, scale: Float, rotationDeg: Float = 0f) {
        shown = Shown.Field(frame, card, scale, rotationDeg)
        invalidate()
    }

    /**
     * Shows the skeleton of a field still being planned: its [card], in the cell colour of [theme]
     * and edged as [show] draws it, with its shapes in grey [bone] where the icons, the name and
     * the values will stand ([FieldSkeleton]). Scaled by [scale] and turned by [rotationDeg] about
     * the centre, as the field will be, so the field comes into a frame already in place.
     */
    fun showSkeleton(
        card: FieldSkeleton.Card,
        bone: Int,
        theme: Theme,
        scale: Float,
        rotationDeg: Float = 0f,
    ) {
        shown = Shown.Skeleton(card, bone, theme, scale, rotationDeg)
        invalidate()
    }

    /**
     * Shows the app's empty cup: no plan, a dashed frame with [words] centred, at the preview
     * cell's size, scaled by [scale]. [CardLook.BARE] leaves out its fill, the cell colour of
     * [theme].
     */
    fun showEmptyCup(words: String, card: CardLook, theme: Theme, scale: Float) {
        shown = Shown.Cup(words, card, theme, scale)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val now = shown ?: return
        val save = canvas.save()
        if (now.rotationDeg != 0f) canvas.rotate(now.rotationDeg, width / 2f, height / 2f)
        canvas.scale(now.scale, now.scale)
        when (now) {
            is Shown.Field -> field(canvas, now)
            is Shown.Skeleton -> skeleton(canvas, now)
            is Shown.Cup -> cup(canvas, now)
        }
        canvas.restoreToCount(save)
    }

    private fun field(canvas: Canvas, field: Shown.Field) {
        val plan = field.frame.plan
        if (field.card == CardLook.CARD) {
            val cell = when (val fill = field.frame.palette.fill(ColourRole.Cell)) {
                is Fill.Solid -> fill.argb
            }
            card(canvas, plan.w, plan.h, cell)
        }
        painter.draw(canvas, plan, field.frame.palette)
    }

    /** A field's card of [w] × [h]: filled with [cell], and its border. */
    private fun card(canvas: Canvas, w: Int, h: Int, cell: Int) {
        cardRect(w, h)
        canvas.drawRoundRect(rect, radius, radius, filled(cell))
        canvas.drawRoundRect(rect, radius, radius, edged(BORDER))
    }

    /** The skeleton: the card, the lines in it, then its grey shapes. */
    private fun skeleton(canvas: Canvas, skeleton: Shown.Skeleton) {
        val card = skeleton.card
        card(canvas, card.w, card.h, cell(skeleton.theme))
        val line = filled(BORDER)
        for (x in card.lines) {
            val right = x + FieldTokensGen.page.borderWidth
            canvas.drawRect(x.toFloat(), 0f, right.toFloat(), card.h.toFloat(), line)
        }
        val paint = filled(skeleton.bone)
        for (bone in card.bones) {
            rect.set(bone.x, bone.y, bone.x + bone.w, bone.y + bone.h)
            canvas.drawRoundRect(rect, bone.r, bone.r, paint)
        }
    }

    /** The empty cup, as the app's design draws it, with the card's radius. */
    private fun cup(canvas: Canvas, cup: Shown.Cup) {
        cardRect(PreviewCell.W, PreviewCell.H)
        if (cup.card == CardLook.CARD) {
            canvas.drawRoundRect(rect, radius, radius, filled(cell(cup.theme)))
        }
        val dark = cup.theme == Theme.DARK
        // The edge lies inside the card's outline, its dashes evenly round it (CupEdge).
        val inset = CupEdge.INSET
        rect.set(inset, inset, PreviewCell.W - inset, PreviewCell.H - inset)
        val edge = edged(if (dark) CUP_EDGE_DARK else CUP_EDGE).apply {
            strokeWidth = CupEdge.LINE
            pathEffect = CUP_DASH
        }
        canvas.drawRoundRect(rect, CupEdge.radius, CupEdge.radius, edge)
        words.color = if (dark) CUP_WORDS_DARK else CUP_WORDS
        words.textSize = CUP_SIZE
        words.getFontMetrics(metrics)
        val x = (PreviewCell.W - words.advance(cup.words)) / 2f
        val baseline = (PreviewCell.H - metrics.ascent - metrics.descent) / 2f
        canvas.drawText(cup.words, x, baseline, words)
    }

    /**
     * [rect] set to a card of [w] × [h] inset by half the border, so the border lands on whole
     * pixels, as the retired field mock's card did.
     */
    private fun cardRect(w: Int, h: Int) {
        val half = FieldTokensGen.page.borderWidth / 2f
        rect.set(half, half, w - half, h - half)
    }

    /** The card's corner radius on the inset frame. */
    private val radius: Float
        get() = FieldTokensGen.page.cornerRadius - FieldTokensGen.page.borderWidth / 2f

    private fun filled(argb: Int): Paint = shapes.apply {
        reset()
        isAntiAlias = true
        style = Paint.Style.FILL
        color = argb
    }

    private fun edged(argb: Int): Paint = shapes.apply {
        reset()
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = FieldTokensGen.page.borderWidth.toFloat()
        color = argb
    }

    /** What the view shows: a field, the skeleton of one still being planned, or the empty cup. */
    private sealed interface Shown {
        val scale: Float

        /** The turn about the centre. The empty cup is never turned. */
        val rotationDeg: Float get() = 0f

        data class Field(
            val frame: PreviewFrame,
            val card: CardLook,
            override val scale: Float,
            override val rotationDeg: Float,
        ) : Shown

        data class Skeleton(
            val card: FieldSkeleton.Card,
            val bone: Int,
            val theme: Theme,
            override val scale: Float,
            override val rotationDeg: Float,
        ) : Shown

        data class Cup(
            val words: String,
            val card: CardLook,
            val theme: Theme,
            override val scale: Float,
        ) : Shown
    }

    private companion object {
        /** The cell of a ride page in each theme: the ground of the skeleton and of the cup. */
        val CELL_LIGHT = FieldTokensGen.colors.light.cell.toColorInt()
        val CELL_DARK = FieldTokensGen.colors.dark.cell.toColorInt()

        fun cell(theme: Theme): Int = if (theme == Theme.DARK) CELL_DARK else CELL_LIGHT

        /** The card's border, the same grey in both themes. */
        val BORDER = FieldTokensGen.colors.light.border.toColorInt()

        /**
         * The empty cup of the app's design: the cell, a dashed grey edge ([CupEdge]), the words
         * in the grey mono face at 500 and 22 px: Plex Mono, Japanese in Plex Sans JP (KE-32).
         * On black the edge is as quiet as it is on white (KE-176).
         */
        val CUP_EDGE = "#A8A8A8".toColorInt()
        val CUP_WORDS = "#8A8A8A".toColorInt()
        val CUP_EDGE_DARK = "#585858".toColorInt()
        val CUP_WORDS_DARK = "#8A8A8A".toColorInt()
        const val CUP_WEIGHT = 500
        const val CUP_SIZE = 22f
        val CUP_DASH = DashPathEffect(CupEdge.intervals(), 0f)
    }
}
