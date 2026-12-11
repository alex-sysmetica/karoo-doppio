package com.alex.karoo.doppio.app.ui.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.shell.NoticeGeometry
import com.alex.karoo.doppio.app.shell.NoticeLines
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [NoticePreview]: the Karoo's dark card panel and Doppio's cards on it, in the
 * colours and at the sizes measured on the Karoo 3 (KE-113). The icons are Doppio's own drawings
 * of the Karoo's two: a light bulb for blue, the device for purple. A header line too wide for
 * its room ends in "…", as the Karoo's does.
 */
class NoticePreviewView(context: Context) : ElementView<NoticePreview>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ICON_STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = WHITE
    }
    private val header = TextPen()
    private val action = TextPen()
    private val body = TextPen()
    private val box = RectF()
    private val clip = Path()
    private val icon = Path()
    private var preview: NoticePreview? = null
    private var accent = 0

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: NoticePreview, deps: UiDeps) {
        speakOrHide(e.spoken)
        preview = e
        accent = deps.palette.accent
        // No tracking: the page splits the header with TextStyle.SMALL's measure, which has none.
        header.set(deps.fonts, TextFamily.SANS, WEIGHT, TEXT_PX, WHITE)
        action.set(deps.fonts, TextFamily.SANS, WEIGHT, TEXT_PX, ACTION)
        body.set(deps.fonts, TextFamily.SANS, WEIGHT, TEXT_PX, WHITE)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val e = preview ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        paint.style = Paint.Style.FILL
        paint.color = PANEL
        box.set(BORDER / 2, BORDER / 2, w - BORDER / 2, h - BORDER / 2)
        canvas.drawRoundRect(box, PANEL_R, PANEL_R, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = BORDER
        paint.color = PANEL_BORDER
        canvas.drawRoundRect(box, PANEL_R, PANEL_R, paint)
        paint.style = Paint.Style.FILL
        val x = NoticeGeometry.INSET.toFloat()
        var y = NoticeGeometry.INSET.toFloat()
        for (card in e.cards) {
            y += card(canvas, card, e.colour, x, y, w - 2 * x) + NoticeGeometry.GAP.toFloat()
        }
        if (e.selected) tick(canvas, w - TICK_IN, TICK_IN)
    }

    override val focus: FocusLook =
        FocusLook.Ring(outerRadius = PANEL_R.toInt() + Dims.RING_GAP + Dims.RING)

    /** The picked colour's mark: the app's colour in a disc with a white tick, at ([cx], [cy]). */
    private fun tick(canvas: Canvas, cx: Float, cy: Float) {
        paint.style = Paint.Style.FILL
        paint.color = WHITE
        canvas.drawCircle(cx, cy, TICK_R + TICK_RIM, paint)
        paint.color = accent
        canvas.drawCircle(cx, cy, TICK_R, paint)
        icon.reset()
        icon.moveTo(cx - 7f, cy + 0.5f)
        icon.lineTo(cx - 2f, cy + 5.5f)
        icon.lineTo(cx + 7.5f, cy - 5f)
        canvas.drawPath(icon, line)
    }

    /** Draws [card] at ([x], [y]), [w] wide; gives its height. */
    private fun card(
        canvas: Canvas,
        card: NoticeLines,
        colour: CardColour,
        x: Float,
        y: Float,
        w: Float,
    ): Float {
        val (head, low) = when (colour) {
            CardColour.BLUE -> BLUE_HEAD to BLUE_BODY
            CardColour.PURPLE -> PURPLE_HEAD to PURPLE_BODY
        }
        val bandH = NoticeGeometry.band(card.header.size).toFloat()
        val cardH = NoticeGeometry.height(card).toFloat()
        canvas.save()
        clip.reset()
        clip.addRoundRect(x, y, x + w, y + cardH, CARD_R, CARD_R, Path.Direction.CW)
        canvas.clipPath(clip)
        paint.color = head
        canvas.drawRect(x, y, x + w, y + bandH, paint)
        if (card.body.isNotEmpty()) {
            paint.color = low
            canvas.drawRect(x, y + bandH, x + w, y + cardH, paint)
        }
        canvas.restore()
        drawIcon(canvas, colour, x, y + bandH / 2)
        val textX = x + NoticeGeometry.TEXT_X.toFloat()
        val actionRight = x + w - NoticeGeometry.ACTION_END.toFloat()
        val actionW = action.width(card.action)
        val room = actionRight - actionW - NoticeGeometry.ACTION_GAP.toFloat() - textX
        card.header.forEachIndexed { i, text ->
            val top = y + TEXT_TOP + NoticeGeometry.LINE.toFloat() * i
            header.draw(canvas, fit(text, room), textX, top, room, LINE_BOX)
        }
        action.draw(canvas, card.action, actionRight - actionW, y + TEXT_TOP, actionW, LINE_BOX)
        val bodyX = x + NoticeGeometry.BODY_X.toFloat()
        card.body.forEachIndexed { i, text ->
            val top = y + bandH + TEXT_TOP + NoticeGeometry.LINE.toFloat() * i
            body.draw(canvas, text, bodyX, top, w - 2 * NoticeGeometry.BODY_X.toFloat(), LINE_BOX)
        }
        return cardH
    }

    /** [text] as it fits [room], cut with "…" when it does not. */
    private fun fit(text: String, room: Float): String {
        if (header.width(text) <= room) return text
        var end = text.length
        while (end > 1 && header.width(text.substring(0, end) + ELLIPSIS) > room) end--
        return text.substring(0, end) + ELLIPSIS
    }

    /**
     * The icon of [colour], traced at 1:1 px from the Karoo 3's own cards (KE-113): [left] is the
     * card's left edge, [cy] the middle of its header band. Strokes are 3 px with round ends.
     *
     * - Light bulb: a glass of radius 10.5 round (31.5, -4.5) that opens 5.2 px either side of
     *   its axis into a neck down to 8.8, closed by a line; a base bar 3.5 px thick at 15.4,
     *   from 28 to 35.
     * - Device: a body from (21.8, -13.5) to (39.2, 14.5), corners of 3.5; on each side two
     *   buttons 2.7 px out, from -1.7 to 5.5 and from 7.6 to 12.3.
     */
    private fun drawIcon(canvas: Canvas, colour: CardColour, left: Float, cy: Float) {
        icon.reset()
        when (colour) {
            CardColour.BLUE -> {
                val cx = left + 31.5f
                val gy = cy - 4.5f
                val r = 10.5f
                val neck = 5.2f
                // Where the glass meets the neck: 119.7° and 60.3°, y down.
                val open = Math.toDegrees(Math.acos((neck / r).toDouble())).toFloat()
                val bottom = cy + 8.8f
                icon.moveTo(cx - neck, bottom)
                icon.lineTo(cx - neck, gy + r * sin(180f - open))
                icon.arcTo(cx - r, gy - r, cx + r, gy + r, 180f - open, 180f + 2 * open, false)
                icon.lineTo(cx + neck, bottom)
                icon.close()
                canvas.drawPath(icon, line)
                line.strokeWidth = BASE_STROKE
                canvas.drawLine(left + 28.25f, cy + 15.4f, left + 34.75f, cy + 15.4f, line)
                line.strokeWidth = ICON_STROKE
            }
            CardColour.PURPLE -> {
                icon.addRoundRect(
                    left + 21.8f, cy - 13.5f, left + 39.2f, cy + 14.5f, 3.5f, 3.5f,
                    Path.Direction.CW,
                )
                canvas.drawPath(icon, line)
                paint.style = Paint.Style.FILL
                paint.color = WHITE
                for ((from, to) in listOf(-1.7f to 5.5f, 7.6f to 12.3f)) {
                    canvas.drawRoundRect(
                        left + 18.3f, cy + from, left + 21.8f, cy + to, BUTTON_R, BUTTON_R, paint,
                    )
                    canvas.drawRoundRect(
                        left + 39.2f, cy + from, left + 42.7f, cy + to, BUTTON_R, BUTTON_R, paint,
                    )
                }
            }
        }
    }

    /** The sine of [degrees]. */
    private fun sin(degrees: Float): Float =
        kotlin.math.sin(Math.toRadians(degrees.toDouble())).toFloat()

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()

        /** The action word: white at 70 % on the header, as the Karoo draws it. */
        const val ACTION = 0xB3FFFFFF.toInt()
        const val PANEL = 0xFF1A1A1A.toInt()
        const val PANEL_BORDER = 0xFF484848.toInt()
        const val BLUE_HEAD = 0xFF2386D9.toInt()
        const val BLUE_BODY = 0xFF00294B.toInt()
        const val PURPLE_HEAD = 0xFFA252CC.toInt()
        const val PURPLE_BODY = 0xFF36084D.toInt()

        const val BORDER = 3f
        const val PANEL_R = 28f
        const val CARD_R = 15f

        /** The icons' line, and the bulb's base bar. */
        const val ICON_STROKE = 3f
        const val BASE_STROKE = 3.5f
        const val BUTTON_R = 0.8f

        /** The line box of every text: 32 px, starting 11 px into its band. */
        const val TEXT_TOP = 11f
        const val LINE_BOX = 32f
        const val TEXT_PX = 23f
        const val WEIGHT = 500
        const val ELLIPSIS = "…"

        /** The tick: a disc of 15 px with a 3 px white rim, 6 px into the panel's corner. */
        const val TICK_R = 15f
        const val TICK_RIM = 3f
        const val TICK_IN = 24f
    }
}
