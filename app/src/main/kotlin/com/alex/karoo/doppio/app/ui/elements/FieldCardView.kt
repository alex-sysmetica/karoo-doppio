package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.FieldCard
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
 * The view of [FieldCard], on the kit's card look: a field preview at the left, scaled to the
 * preview's width, in the middle of the height, also the lower one of a Trio (KE-221); the title lines and the sub
 * lines beside it and the tags under them, one block in the middle; the chevron at the right when
 * the card has one. On a [FieldCard.choice] the sub lines are under the preview, and a tick is at
 * the right. The lines come split: the card is as high as they need.
 *
 * The registry makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldCardView(context: Context, fieldDeps: FieldDeps) : ElementView<FieldCard>(context) {
    private val chrome = CardChrome()
    private val slot = PreviewSlot(fieldDeps, context, ::placeField)
    private val title = TextPen()
    private val sub = TextPen()
    private val accent = TextPen()
    private val tick = RectF()
    private var tags = emptyList<TagMark>()
    private var card: FieldCard? = null
    private var deps: UiDeps? = null
    private var previewX = PREVIEW_X
    private var strip = STRIP
    private var radius = CardChrome.LIST_RADIUS

    /** The ring follows the card's own corner. */
    override val focus: FocusLook
        get() = FocusLook.Ring(radius.toInt() + Dims.RING_GAP + Dims.RING)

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
        val colour = if (e.selected) palette.accentOnGrey else palette.accent
        accent.set(deps.fonts, TextStyle.SUB, colour)
        if (tags.size != e.tags.size) tags = e.tags.map { TagMark() }
        tags.forEachIndexed { i, mark -> mark.bind(e.tags[i], deps) }
        val scale = e.previewW.toFloat() / PreviewCell.W
        val demo = e.previewW == DEMO_W
        val strip = if (demo) DEMO_STRIP else STRIP
        previewX = if (demo) DEMO_PREVIEW_X else PREVIEW_X
        radius = if (demo) CardChrome.RADIUS else CardChrome.LIST_RADIUS
        slot.host.layoutParams = childParams(e.previewW.toFloat(), PreviewCell.H * scale)
        slot.host.translationX = previewX
        this.strip = strip
        placeField()
        slot.show(e.field, CardLook.CARD, scale, bone = palette.fill)
        invalidate()
    }

    /** Puts the picture that is shown in the middle of the card. */
    private fun placeField() {
        val card = card ?: return
        if (card.choice) {
            slot.host.translationY = Dims.LIST_PAD.toFloat()
            return
        }
        // On a whole px, so that the field stays sharp in a card of an odd height.
        val lower = if (slot.shownH == 0) 0f else (PreviewCell.H - slot.shownH) * slot.shownScale
        slot.host.translationY = floor((card.rect.h.toFloat() - strip + lower) / 2)
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        chrome.drawCard(canvas, w, h, deps.palette, card.selected, radius)
        val left = previewX + card.previewW + GAP
        if (card.choice) return drawChoice(canvas, card, deps, left, w)
        val subBlock = if (card.sub.isEmpty()) 0f else LINES_GAP + card.sub.size * SUB_PITCH
        val tagBlock = Heights.tags(card.tags.size).toFloat()
        var top = floor((h - card.title.size * TITLE_PITCH - subBlock - tagBlock) / 2)
        for (line in card.title) {
            title.draw(canvas, line, left, top, 0f, TITLE_PITCH)
            top += TITLE_PITCH
        }
        top += LINES_GAP
        card.sub.forEachIndexed { i, line ->
            drawSub(canvas, line, card.accent.getOrNull(i) ?: IntRange.EMPTY, left, top)
            top += SUB_PITCH
        }
        tags.forEachIndexed { i, tag ->
            tag.draw(canvas, left, top + i * TAG_PITCH + TAG_LINE / 2)
        }
        if (!card.chevron) return
        val x = w - CHEVRON_RIGHT - CHEVRON_W / 2
        // On a whole px, so that the mark stays sharp on a card of an odd height.
        val y = ((height + 1) / 2).toFloat()
        val ink = deps.palette.chevron
        Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, MarkSlot.CHEVRON, x, y, ink)
    }

    /** The place and the tick in the middle of the picture's height, the order under the three. */
    private fun drawChoice(
        canvas: Canvas,
        card: FieldCard,
        deps: UiDeps,
        left: Float,
        w: Float,
    ) {
        val middle = Dims.LIST_PAD + FieldCard.CHOICE_PICTURE_H / 2f
        var top = floor(middle - card.title.size * TITLE_PITCH / 2)
        for (line in card.title) {
            title.draw(canvas, line, left, top, 0f, TITLE_PITCH)
            top += TITLE_PITCH
        }
        val end = w - Dims.LIST_PAD
        val half = CardChrome.TICK / 2
        tick.set(end - CardChrome.TICK, middle - half, end, middle + half)
        chrome.drawTick(canvas, tick, deps.palette, deps.icons, card.selected)
        card.sub.forEachIndexed { i, line ->
            val y = FieldCard.CHOICE_SUB_TOP + i * SUB_PITCH
            drawSub(canvas, line, card.accent.getOrNull(i) ?: IntRange.EMPTY, previewX, y)
        }
    }

    /** A second line from [left], the characters [part] of it in the accent colour. */
    private fun drawSub(canvas: Canvas, line: String, part: IntRange, left: Float, top: Float) {
        if (part.isEmpty()) return sub.draw(canvas, line, left, top, 0f, SUB_PITCH)
        var x = left
        fun piece(pen: TextPen, text: String) {
            pen.draw(canvas, text, x, top, 0f, SUB_PITCH)
            x += pen.width(text)
        }
        piece(sub, line.substring(0, part.first))
        piece(accent, line.substring(part))
        piece(sub, line.substring(part.last + 1))
    }

    private companion object {
        /**
         * Where the preview starts, the border and the padding: in a list card (KE-146), and in
         * the first run's example card.
         */
        const val PREVIEW_X = Dims.LIST_PAD.toFloat()
        const val DEMO_PREVIEW_X = CardChrome.BORDER + 14f

        /** Between the chevron and the card's right edge. */
        const val CHEVRON_RIGHT = Dims.LIST_PAD.toFloat()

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

        /** The first tag's line, under the sub lines, and from one tag to the next. */
        const val TAG_LINE = Heights.TAG_LINE.toFloat()
        const val TAG_PITCH = Heights.TAG_PITCH.toFloat()

        /** The chevron's column at the right: narrower than its mark's slot. */
        const val CHEVRON_W = 12f
    }
}
