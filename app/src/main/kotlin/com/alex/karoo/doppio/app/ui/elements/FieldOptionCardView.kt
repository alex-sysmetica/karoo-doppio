package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [FieldOptionCard], on the kit's card look.
 *
 * - A corner card ([TickAt.CORNER], the labs' since the presets moved their tick, KE-105): its
 *   field in a strip at the top, the caption under it, the tick on the top right corner. While
 *   it has the focus the tick carries a ring of its own, so the host's ring, which is under this
 *   view, curves round it.
 * - An option card ([TickAt.BY_NAME]): one or two fields side by side, centred at the top, the
 *   caption under them, the small tick by the name at the bottom right. On a page on grey
 *   ([FieldOptionCard.onGrey]) it has the corner of a list's card, and its ring follows it.
 *
 * The fields come at the element's scale; the caption comes split. The registry makes the view
 * with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldOptionCardView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<FieldOptionCard>(context) {
    private val chrome = CardChrome()
    private val caption = TextPen()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = RectF()
    private val slots = ArrayList<PreviewSlot>()
    private var card: FieldOptionCard? = null
    private var deps: UiDeps? = null
    private var captionTop = 0f

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override val focus: FocusLook
        get() = when {
            card?.onGrey == true -> FocusLook.Ring(LIST_RING)
            card?.tickAt == TickAt.BY_NAME -> FocusLook.Ring(BY_NAME_RING)
            else -> super.focus
        }

    override fun bind(e: FieldOptionCard, deps: UiDeps) {
        speakOrHide(e.spoken)
        card = e
        this.deps = deps
        caption.set(deps.fonts, TextStyle.CAPTION, deps.palette.text)
        val fields = if (e.tickAt == TickAt.CORNER) e.fields.take(1) else e.fields
        while (slots.size > fields.size) {
            val gone = slots.removeAt(slots.lastIndex)
            gone.cancel()
            removeView(gone.host)
        }
        while (slots.size < fields.size) {
            slots += PreviewSlot(fieldDeps, context) {}.also { addView(it.host) }
        }
        val scale = e.scale.toFloat()
        val w = PreviewCell.W * scale
        val h = PreviewCell.H * scale
        // A corner card's fields start at its padding; a card with the tick by the name says where.
        val top = if (e.tickAt == TickAt.CORNER) INSIDE else e.fieldsTop.toFloat()
        val left = when (e.tickAt) {
            TickAt.CORNER -> INSIDE + CORNER_FIELD_LEFT
            TickAt.BY_NAME -> {
                val strip = e.rect.w.toFloat() - 2 * INSIDE
                INSIDE + (strip - fields.size * w - (fields.size - 1) * FIELD_GAP) / 2
            }
        }
        fields.forEachIndexed { i, shot ->
            val host = slots[i].host
            host.layoutParams = childParams(w, h)
            host.translationX = left + i * (w + FIELD_GAP)
            host.translationY = top
            slots[i].show(shot, CardLook.CARD, scale, bone = deps.palette.fill)
        }
        captionTop = when (e.tickAt) {
            TickAt.CORNER -> FieldOptionCard.CORNER_CAPTION_TOP.toFloat()
            TickAt.BY_NAME -> top + h + CAPTION_GAP
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = if (card.onGrey) CardChrome.LIST_RADIUS else CardChrome.RADIUS
        chrome.drawCard(canvas, w, h, deps.palette, card.selected, radius)
        val pitch = (TextStyle.CAPTION.sizePx * TextStyle.CAPTION.pitch).toFloat()
        card.caption.forEachIndexed { i, line ->
            caption.draw(canvas, line, CAPTION_LEFT, captionTop + i * pitch, 0f, pitch)
        }
    }

    /** The tick goes over the fields: a corner tick lies on the field's corner. */
    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val card = card ?: return
        val deps = deps ?: return
        chrome.tickBox(card.tickAt, width.toFloat(), height.toFloat(), tick)
        if (card.tickAt == TickAt.CORNER && isActivated) {
            // The host's ring is under this view: the tick's own gap and ring go over it.
            val r = tick.width() / 2
            paint.color = deps.palette.ring
            canvas.drawCircle(tick.centerX(), tick.centerY(), r + Dims.RING_GAP + Dims.RING, paint)
            paint.color = deps.palette.page
            canvas.drawCircle(tick.centerX(), tick.centerY(), r + Dims.RING_GAP, paint)
        }
        chrome.drawTick(canvas, tick, deps.palette, deps.icons, card.selected)
    }

    private companion object {
        /** The border and the padding: where the strip of fields starts, at the top and sides. */
        const val INSIDE = CardChrome.BORDER + 10f

        /** A preset card's field, from the strip's left edge. */
        const val CORNER_FIELD_LEFT = 12f

        /** The caption's left edge: border, then 12. */
        const val CAPTION_LEFT = CardChrome.BORDER + 12f

        /** Between two fields of an option card, and between its fields and its caption. */
        const val FIELD_GAP = 6f
        const val CAPTION_GAP = 6f

        /** The ring of an option card: its own radius, not the card's plus 7. */
        const val BY_NAME_RING = 23

        /** The ring of a card on grey, round its own corner. */
        const val LIST_RING = CardChrome.LIST_RADIUS.toInt() + Dims.RING_GAP + Dims.RING
    }
}
