package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.WideFieldCard
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.MarkSlot
import com.alex.karoo.doppio.ui.android.elements.Marks
import com.alex.karoo.doppio.ui.android.elements.TagMark
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import kotlin.math.floor

/**
 * The view of [WideFieldCard] (KE-201), on the look of a list's card: the full-width field at the
 * top, the title lines, the second lines and the tags under it, and the chevron at the right in
 * the middle of these. The lines come split: the card is as high as they need.
 *
 * The registry makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class WideFieldCardView(context: Context, fieldDeps: FieldDeps) :
    ElementView<WideFieldCard>(context) {
    private val chrome = CardChrome()
    private val slot = PreviewSlot(fieldDeps, context) {}
    private val title = TextPen()
    private val sub = TextPen()
    private var tags = emptyList<TagMark>()
    private var card: WideFieldCard? = null
    private var deps: UiDeps? = null

    override val focus: FocusLook = FocusLook.Ring(RING)

    init {
        setWillNotDraw(false)
        clipChildren = false
        addView(slot.host)
        slot.host.translationX = PAD
        slot.host.translationY = PAD
    }

    override fun bind(e: WideFieldCard, deps: UiDeps) {
        speakOrHide(e.spoken)
        card = e
        this.deps = deps
        val palette = deps.palette
        title.set(deps.fonts, TextStyle.TITLE, palette.text)
        sub.set(deps.fonts, TextStyle.SUB, chrome.subColour(palette, selected = false))
        if (tags.size != e.tags.size) tags = e.tags.map { TagMark() }
        tags.forEachIndexed { i, mark -> mark.bind(e.tags[i], deps) }
        val scale = WideFieldCard.SCALE.toFloat()
        slot.host.layoutParams = childParams(WideFieldCard.FIELD_W.toFloat(), SpecialCell.H * scale)
        slot.show(e.field, CardLook.CARD, scale, bone = palette.fill)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        chrome.drawCard(canvas, w, h, deps.palette, selected = false, CardChrome.LIST_RADIUS)
        val texts = floor(PAD + SpecialCell.H * WideFieldCard.SCALE + WideFieldCard.TEXTS_DOWN)
        var top = texts.toFloat()
        for (line in card.title) {
            title.draw(canvas, line, PAD, top, 0f, TITLE_PITCH)
            top += TITLE_PITCH
        }
        top += WideFieldCard.LINES_GAP.toFloat()
        for (line in card.sub) {
            sub.draw(canvas, line, PAD, top, 0f, SUB_PITCH)
            top += SUB_PITCH
        }
        tags.forEachIndexed { i, tag -> tag.draw(canvas, PAD, top + i * TAG_PITCH + TAG_LINE / 2) }
        top += Heights.tags(tags.size).toFloat()
        val x = w - PAD - CHEVRON_W / 2
        // On a whole px, so that the mark stays sharp.
        val y = floor((texts.toFloat() + top) / 2)
        val ink = deps.palette.chevron
        Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, MarkSlot.CHEVRON, x, y, ink)
    }

    private companion object {
        const val PAD = Dims.LIST_PAD.toFloat()
        const val RING = CardChrome.LIST_RADIUS.toInt() + Dims.RING_GAP + Dims.RING
        val TITLE_PITCH = TextStyle.TITLE.pitchPx.toFloat()
        val SUB_PITCH = TextStyle.SUB.pitchPx.toFloat()

        /** A tag under the lines, with the room round it, and from one to the next. */
        const val TAG_LINE = Heights.TAG_LINE.toFloat()
        const val TAG_PITCH = Heights.TAG_PITCH.toFloat()

        /** The chevron's column at the right: narrower than its mark's slot. */
        const val CHEVRON_W = 12f
    }
}
