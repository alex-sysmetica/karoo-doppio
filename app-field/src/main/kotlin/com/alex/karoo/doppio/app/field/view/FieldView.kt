package com.alex.karoo.doppio.app.field.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import androidx.core.graphics.toColorInt
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.field.PlexFamily
import com.alex.karoo.doppio.app.field.advance
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import com.alex.karoo.doppio.app.field.textPaint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
    private val path = Path()

    private var shown: Shown? = null

    /**
     * Shows [frame] on [card], scaled by [scale] and turned by [rotationDeg] about the centre.
     * [cups]: what stands in each empty card of a row, whose sides are then dashed (KE-221);
     * `null`: such a place stays blank, as on a ride.
     */
    fun show(
        frame: PreviewFrame,
        card: CardLook,
        scale: Float,
        rotationDeg: Float = 0f,
        cups: String? = null,
    ) {
        shown = Shown.Field(frame, card, scale, rotationDeg, cups)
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
        val cups = field.cups?.takeIf { plan.cards.any { card -> card.plan.ops.isEmpty() } }
        if (cups != null) {
            withEmptyCards(canvas, field, cups)
            return
        }
        if (field.card == CardLook.CARD) card(canvas, plan.w, plan.h, field.cell, field.round)
        painter.draw(canvas, plan, field.frame.palette)
    }

    /**
     * A row of cards of which some are empty (KE-221): the card's border goes round those with
     * values alone. Round the empty ones it is dashed ([EmptyCards]), and in the middle of each
     * stands the word [says], as faint as that card is.
     */
    private fun withEmptyCards(canvas: Canvas, field: Shown.Field, says: String) {
        val plan = field.frame.plan
        val high = plan.h.toFloat()
        val runs = EmptyCards.runs(plan.cards)
        val corner = radius(field.round)
        cardRect(plan.w, plan.h)
        canvas.drawRoundRect(rect, corner, corner, filled(field.cell))
        for (run in runs) {
            if (run.empty) continue
            val save = canvas.save()
            canvas.clipRect(run.from.toFloat(), 0f, run.until.toFloat(), high)
            cardRect(plan.w, plan.h)
            canvas.drawRoundRect(rect, corner, corner, edged(BORDER))
            canvas.restoreToCount(save)
        }
        // The plan has a solid line between any two cards.
        val save = canvas.save()
        val line = FieldTokensGen.page.borderWidth
        for (x in runs.filter { it.empty }.flatMap { it.between }) {
            canvas.clipOutRect(x.toFloat(), 0f, (x + line).toFloat(), high)
        }
        painter.draw(canvas, plan, field.frame.palette)
        canvas.restoreToCount(save)
        val dark = field.cell == CELL_DARK
        for (run in runs) if (run.empty) dashed(canvas, run, field, dark)
        for (card in plan.cards) if (card.plan.ops.isEmpty()) word(canvas, card, says, dark)
    }

    /** The dashed lines round the empty cards of [run] in [field]. */
    private fun dashed(canvas: Canvas, run: EmptyCards.Run, field: Shown.Field, dark: Boolean) {
        val (w, h) = field.frame.plan.w to field.frame.plan.h
        val inset = CupEdge.INSET
        val r = FieldTokensGen.page.cornerRadius * field.round - inset
        val edge = edged(if (dark) CUP_EDGE_DARK else CUP_EDGE)
        edge.strokeWidth = CupEdge.LINE
        val (top, bottom) = inset to h - inset
        fun dash(intervals: FloatArray) {
            edge.pathEffect = DashPathEffect(intervals, 0f)
            canvas.drawPath(path, edge)
        }
        path.rewind()
        if (run.starts && run.ends) {
            rect.set(inset, top, w - inset, bottom)
            path.addRoundRect(rect, r, r, Path.Direction.CW)
            dash(CupEdge.intervals(CupEdge.perimeterOf(w, h, r)))
        } else if (run.starts || run.ends) {
            // From the solid line round the field's end and back to it.
            val near = (if (run.starts) run.until else run.from).toFloat()
            val end = if (run.starts) inset else w - inset
            val into = if (run.starts) 1 else -1
            path.moveTo(near, top)
            path.lineTo(end + into * r, top)
            corner(end, top, end + into * 2 * r, top + 2 * r, 270f, -90f * into)
            path.lineTo(end, bottom - r)
            corner(
                end, bottom - 2 * r, end + into * 2 * r, bottom,
                if (run.starts) 180f else 0f, -90f * into,
            )
            path.lineTo(near, bottom)
            dash(EmptyCards.intervals(EmptyCards.lengthOf(run, h, r)))
        } else {
            for (y in listOf(top, bottom)) {
                path.moveTo(run.from.toFloat(), y)
                path.lineTo(run.until.toFloat(), y)
            }
            dash(EmptyCards.intervals(EmptyCards.lengthOf(run, h, r)))
        }
        path.rewind()
        for (x in run.between) {
            val middle = x + FieldTokensGen.page.borderWidth / 2f
            path.moveTo(middle, 0f)
            path.lineTo(middle, h.toFloat())
        }
        if (run.between.isNotEmpty()) dash(EmptyCards.intervals(h.toFloat()))
    }

    /** A quarter of the oval between the corners ([x0], [y0]) and ([x1], [y1]), added to [path]. */
    private fun corner(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        startDeg: Float,
        sweepDeg: Float,
    ) {
        rect.set(min(x0, x1), y0, max(x0, x1), y1)
        path.arcTo(rect, startDeg, sweepDeg)
    }

    /**
     * [says] in the middle of the empty [card]: on one line, or on two where that lets it be larger
     * ([EmptyCards.lines]). Too small to read it is left out, as in some languages in a row in
     * small.
     */
    private fun word(canvas: Canvas, card: PlacedCard, says: String, dark: Boolean) {
        words.color = if (dark) CUP_WORDS_DARK else CUP_WORDS
        words.alpha = (card.alpha * OPAQUE).roundToInt()
        words.textSize = CUP_SIZE
        val w = (card.plan.w * card.scale).toFloat()
        val h = (card.plan.h * card.scale).toFloat()
        val room = w - 2 * WORD_PAD * card.scale.toFloat()
        val lines = EmptyCards.lines(says, room, words::advance)
        val share = min(1f, room / lines.maxOf(words::advance))
        if (share < WORD_LEAST) return
        words.textSize = CUP_SIZE * share
        words.getFontMetrics(metrics)
        val pitch = words.textSize * WORD_PITCH
        val middle = card.y + (h - metrics.ascent - metrics.descent) / 2f
        lines.forEachIndexed { i, line ->
            val x = card.x + (w - words.advance(line)) / 2f
            canvas.drawText(line, x, middle + (i - (lines.size - 1) / 2f) * pitch, words)
        }
    }

    /**
     * A field's card of [w] × [h]: filled with [cell], and its border. [round]: the radius of its
     * corners in shares of a field's.
     */
    private fun card(canvas: Canvas, w: Int, h: Int, cell: Int, round: Float) {
        val corner = radius(round)
        cardRect(w, h)
        canvas.drawRoundRect(rect, corner, corner, filled(cell))
        canvas.drawRoundRect(rect, corner, corner, edged(BORDER))
    }

    /** The skeleton: the card, the lines in it, then its grey shapes. */
    private fun skeleton(canvas: Canvas, skeleton: Shown.Skeleton) {
        val card = skeleton.card
        card(canvas, card.w, card.h, cell(skeleton.theme), card.round)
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
            canvas.drawRoundRect(rect, radius(), radius(), filled(cell(cup.theme)))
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

    /** The card's corner radius on the inset frame, for corners of [round] times a field's. */
    private fun radius(round: Float = 1f): Float =
        FieldTokensGen.page.cornerRadius * round - FieldTokensGen.page.borderWidth / 2f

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
            val cups: String?,
        ) : Shown {
            /** The colour of its card. */
            val cell: Int
                get() = when (val fill = frame.palette.fill(ColourRole.Cell)) {
                    is Fill.Solid -> fill.argb
                }

            /** Its corners in shares of a field's: a row in small has them in small. */
            val round: Float get() = frame.plan.cards.firstOrNull()?.scale?.toFloat() ?: 1f
        }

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
        const val OPAQUE = 255

        /** The least room beside the word of an empty card, and the smallest share of its size. */
        const val WORD_PAD = 10
        const val WORD_LEAST = 0.6f

        /** From one line of it to the next, in its size. */
        const val WORD_PITCH = 1.15f
        val CUP_DASH = DashPathEffect(CupEdge.intervals(), 0f)
    }
}
