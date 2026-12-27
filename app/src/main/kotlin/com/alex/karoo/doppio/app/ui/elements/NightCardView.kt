package com.alex.karoo.doppio.app.ui.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.NightGeometry
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/**
 * The view of [NightCard], on the kit's card look: the picture at the left with corners that
 * follow the card's, the name with the small tick on its first line at the right, the line under
 * it in the grey of a card's second line, and on an open card the label over its strip. All where
 * [NightGeometry] has it. The strip is an element of its own, over this one.
 */
class NightCardView(context: Context) : ElementView<NightCard>(context) {
    private val chrome = CardChrome()
    private val name = TextPen()
    private val line = TextPen()
    private val box = RectF()
    private val tick = RectF()
    private var card: NightCard? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override val focus: FocusLook = FocusLook.Ring(RING)

    /** The strip of an open card lies on it, so the ring never brings the card over the strip. */
    override val lifted: Boolean = false

    override fun bind(e: NightCard, deps: UiDeps) {
        speakOrHide(e.spoken)
        card = e
        this.deps = deps
        name.set(deps.fonts, TextStyle.TITLE, deps.palette.text)
        line.set(deps.fonts, TextStyle.SUB, chrome.subColour(deps.palette, e.selected))
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        chrome.drawCard(canvas, w, height.toFloat(), deps.palette, card.selected)
        val inside = NightGeometry.PICTURE_IN.toFloat()
        val pictureW = NightGeometry.PICTURE_W.toFloat()
        val pictureH = NightGeometry.PICTURE_H.toFloat()
        box.set(inside, inside, inside + pictureW, inside + pictureH)
        deps.pictures.draw(canvas, card.picture, box, PICTURE_RADIUS, deps.palette.fill)

        val left = NightGeometry.TEXT_X.toFloat()
        val top = NightGeometry.nameTop(card.name.size, card.line.size).toFloat()
        val namePitch = NightGeometry.NAME_PITCH.toFloat()
        val end = name.drawLines(canvas, card.name, left, top, namePitch)
        val pitch = NightGeometry.LINE_PITCH.toFloat()
        line.drawLines(canvas, card.line, left, end, pitch)

        val size = NightGeometry.TICK.toFloat()
        val right = w - NightGeometry.TICK_IN.toFloat()
        val tickTop = top + (namePitch - size) / 2
        tick.set(right - size, tickTop, right, tickTop + size)
        chrome.drawTick(canvas, tick, deps.palette, deps.icons, card.selected)

        val labelX = NightGeometry.LABEL_X.toFloat()
        line.drawLines(canvas, card.label, labelX, NightGeometry.CLOSED_H.toFloat(), pitch)
    }

    /** Draws [lines] from ([left], [top]), each [pitch] high; returns where they end. */
    private fun TextPen.drawLines(
        canvas: Canvas,
        lines: List<String>,
        left: Float,
        top: Float,
        pitch: Float,
    ): Float {
        lines.forEachIndexed { i, text -> draw(canvas, text, left, top + i * pitch, 0f, pitch) }
        return top + lines.size * pitch
    }

    private companion object {
        /** The picture's corner: the card's own, less its room to the card's edge. */
        const val PICTURE_RADIUS = CardChrome.RADIUS - NightGeometry.PICTURE_IN.toFloat()

        /** The ring of a card with its tick by the name, as the presets'. */
        const val RING = 23
    }
}
