package com.alex.karoo.doppio.app.ui.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.PictureCardGeometry
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/**
 * The view of [PictureCard], on the kit's card look: the picture at the top with corners that
 * follow the card's, the name with the small tick on its first line at the right, and the
 * examples under it in the grey of a card's second line. All where [PictureCardGeometry] has it.
 */
class PictureCardView(context: Context) : ElementView<PictureCard>(context) {
    private val chrome = CardChrome()
    private val name = TextPen()
    private val example = TextPen()
    private val box = RectF()
    private val tick = RectF()
    private var card: PictureCard? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override val focus: FocusLook = FocusLook.Ring(RING)

    override fun bind(e: PictureCard, deps: UiDeps) {
        speakOrHide(e.spoken)
        card = e
        this.deps = deps
        name.set(deps.fonts, TextStyle.CAPTION, deps.palette.text)
        example.set(deps.fonts, TextStyle.SMALL, chrome.subColour(deps.palette, e.selected))
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        chrome.drawCard(canvas, w, height.toFloat(), deps.palette, card.selected)
        val inside = PictureCardGeometry.PICTURE_IN.toFloat()
        box.set(inside, inside, w - inside, inside + card.pictureH.toFloat())
        deps.pictures.draw(canvas, card.picture, box, PICTURE_RADIUS, deps.palette.fill)

        val left = PictureCardGeometry.TEXT_X.toFloat()
        val top = PictureCardGeometry.nameTop(card.pictureH).toFloat()
        val namePitch = PictureCardGeometry.NAME_PITCH.toFloat()
        card.name.forEachIndexed { i, line ->
            name.draw(canvas, line, left, top + i * namePitch, 0f, namePitch)
        }
        val size = PictureCardGeometry.TICK.toFloat()
        val right = w - inside - PictureCardGeometry.TICK_IN.toFloat()
        tick.set(right - size, top, right, top + size)
        chrome.drawTick(canvas, tick, deps.palette, deps.icons, card.selected)

        val pitch = PictureCardGeometry.EXAMPLE_PITCH.toFloat()
        var y = PictureCardGeometry.examplesTop(card).toFloat()
        card.examples.forEach { lines ->
            lines.forEach { line ->
                example.draw(canvas, line, left, y, 0f, pitch)
                y += pitch
            }
            y += PictureCardGeometry.EXAMPLE_GAP.toFloat()
        }
    }

    private companion object {
        /** The picture's corner: the card's own, less its room to the card's edge. */
        const val PICTURE_RADIUS = CardChrome.RADIUS - PictureCardGeometry.PICTURE_IN.toFloat()

        /** The ring of a card with its tick by the name, as the presets'. */
        const val RING = 23
    }
}
