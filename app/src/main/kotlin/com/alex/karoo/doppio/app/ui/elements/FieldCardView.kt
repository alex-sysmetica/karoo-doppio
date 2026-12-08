package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.MarkSlot
import com.alex.karoo.doppio.ui.android.elements.Marks
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/**
 * The view of [FieldCard], on the kit's card look: a field preview at the left, scaled to the
 * preview's width, at the top of a strip in the middle of the height; the title lines and the sub
 * lines beside it, one block in the middle; the chevron at the right when the card has one. The
 * lines come split: the card is as high as they need.
 *
 * The registry makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldCardView(context: Context, fieldDeps: FieldDeps) : ElementView<FieldCard>(context) {
    private val chrome = CardChrome()
    private val slot = PreviewSlot(fieldDeps, context) {}
    private val title = TextPen()
    private val sub = TextPen()
    private var card: FieldCard? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
        addView(slot.host)
    }

    override fun bind(e: FieldCard, deps: UiDeps) {
        speakOrHide(e.spoken)
        card = e
        this.deps = deps
        val palette = deps.palette
        title.set(deps.fonts, TextStyle.TITLE, palette.text)
        sub.set(deps.fonts, TextStyle.SUB, chrome.subColour(palette, e.selected))
        val scale = e.previewW.toFloat() / PreviewCell.W
        val strip = if (e.previewW == DEMO_W) DEMO_STRIP else STRIP
        slot.host.layoutParams = childParams(e.previewW.toFloat(), PreviewCell.H * scale)
        slot.host.translationX = LEFT
        slot.host.translationY = (e.rect.h.toFloat() - strip) / 2
        slot.show(e.field, CardLook.CARD, scale, bone = palette.fill)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        chrome.drawCard(canvas, w, h, deps.palette, card.selected)
        val left = LEFT + card.previewW + GAP
        val subBlock = if (card.sub.isEmpty()) 0f else LINES_GAP + card.sub.size * SUB_PITCH
        var top = (h - card.title.size * TITLE_PITCH - subBlock) / 2
        for (line in card.title) {
            title.draw(canvas, line, left, top, 0f, TITLE_PITCH)
            top += TITLE_PITCH
        }
        top += LINES_GAP
        for (line in card.sub) {
            sub.draw(canvas, line, left, top, 0f, SUB_PITCH)
            top += SUB_PITCH
        }
        if (!card.chevron) return
        val x = w - LEFT - CHEVRON_W / 2
        // On a whole px, so that the mark stays sharp on a card of an odd height.
        val y = ((height + 1) / 2).toFloat()
        val ink = deps.palette.chevron
        Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, MarkSlot.CHEVRON, x, y, ink)
    }

    private companion object {
        /** The border and the padding at the sides: where the preview starts. */
        const val LEFT = CardChrome.BORDER + 14f

        /** Between the preview, the texts and the chevron. */
        const val GAP = 16f

        /** The preview's strip: 92 high, or 100 for the preview of 190. */
        const val STRIP = 92f
        const val DEMO_STRIP = 100f
        const val DEMO_W = 190

        /** Between the title lines and the sub lines. */
        const val LINES_GAP = 2f
        val TITLE_PITCH = (TextStyle.TITLE.sizePx * TextStyle.TITLE.pitch).toFloat()
        val SUB_PITCH = (TextStyle.SUB.sizePx * TextStyle.SUB.pitch).toFloat()

        /** The chevron's column at the right: narrower than its mark's slot. */
        const val CHEVRON_W = 12f
    }
}
