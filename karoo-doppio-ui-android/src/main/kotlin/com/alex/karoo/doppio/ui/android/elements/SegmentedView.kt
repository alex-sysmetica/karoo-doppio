package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import androidx.core.view.children
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [Segmented]: a round box with its options side by side, the picked one filled and
 * bold. It draws them all; one empty child per option, at the option's place, holds the option's
 * stop. The box itself says nothing, unless it holds a stop as a whole. On a page on grey
 * ([Segmented.onGrey]) the box is white with a card's line, as its own grey would not stand out.
 */
class SegmentedView(context: Context) : ElementView<Segmented>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val word = TextPen()
    private val pickedWord = TextPen()
    private var segmented: Segmented? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    /** Round ends, as its ground's: round the whole box or round one option. */
    override val focus: FocusLook
        get() = FocusLook.Ring(height / 2 + Dims.RING_GAP + Dims.RING)

    override fun partView(part: Int): View = if (part == WHOLE) {
        this
    } else {
        requireNotNull(getChildAt(part)) {
            "The segmented control ${segmented?.id?.id} has no option $part"
        }
    }

    override fun bind(e: Segmented, deps: UiDeps) {
        speakOrHide(null)
        segmented = e
        this.deps = deps
        while (childCount > e.options.size) removeViewAt(childCount - 1)
        while (childCount < e.options.size) addView(View(context))
        children.forEachIndexed { k, child ->
            // The host speaks for an option that is a stop, after the bind.
            child.speakOrHide(null)
            child.layoutParams = placeIn(e.rect, e.optionRect(k))
        }
        val palette = deps.palette
        word.set(deps.fonts, TextFamily.SANS, WEIGHT, SIZE, palette.segText)
        pickedWord.set(deps.fonts, TextFamily.SANS, PICKED_WEIGHT, SIZE, palette.segSelectedText)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val segmented = segmented ?: return
        val palette = deps?.palette ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = if (segmented.onGrey) palette.line else palette.fill
        canvas.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
        if (segmented.onGrey) {
            val line = CardChrome.BORDER
            val r = h / 2 - line
            paint.color = palette.page
            canvas.drawRoundRect(line, line, w - line, h - line, r, r, paint)
        }
        paint.color = palette.segSelectedFill
        for (k in segmented.options.indices) {
            val option = getChildAt(k)
            val left = option.left.toFloat()
            val optionW = option.width.toFloat()
            val picked = k == segmented.selected
            if (picked) {
                val optionTop = option.top.toFloat()
                val bottom = option.bottom.toFloat()
                val r = option.height / 2f
                canvas.drawRoundRect(left, optionTop, left + optionW, bottom, r, r, paint)
            }
            val pen = if (picked) pickedWord else word
            val top = (h - SIZE) / 2
            pen.draw(canvas, segmented.options[k], left, top, optionW, SIZE, TextAlign.CENTER)
        }
    }

    private companion object {
        const val SIZE = 21f
        const val WEIGHT = 500
        const val PICKED_WEIGHT = 700
    }
}
