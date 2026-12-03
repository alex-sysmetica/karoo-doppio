package com.alex.karoo.doppio.ui.android.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.toPx
import kotlin.math.max

/**
 * The view of [Option]: a card with its flag or its inner element in front, the title and the sub
 * lines, the sample at the right, and the tick. An unavailable one is faded, its inner element
 * once more. The factory makes it; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class OptionView(context: Context, factory: ElementViewFactory) : ElementView<Option>(context) {
    private val lead = InnerElement(this, factory)
    private val chrome = CardChrome()
    private val texts = TitleBlock()
    private val samplePen = TextPen()
    private val flagBox = RectF()
    private val tick = RectF()
    private var option: Option? = null
    private var deps: UiDeps? = null
    private var textLeft = 0f

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun bind(e: Option, deps: UiDeps) {
        speakOrHide(e.spoken)
        option = e
        this.deps = deps
        val palette = deps.palette
        chrome.fade(this, e.enabled)
        lead.show(e.lead, e.rect, deps)?.alpha = if (e.enabled) 1f else LEAD_UNAVAILABLE

        val inner = e.lead
        textLeft = when {
            inner != null -> (inner.rect.toPx().right - e.rect.toPx().left) + GAP
            e.flag != null -> LEFT + FLAG_W + GAP
            else -> LEFT
        }
        samplePen.set(
            deps.fonts,
            TextFamily.CONDENSED,
            SAMPLE_WEIGHT,
            SAMPLE_SIZE,
            palette.sample,
            SAMPLE_TRACKING,
        )
        val sample = e.sample.maxOfOrNull(samplePen::width)?.let { max(it, SAMPLE_MIN) + GAP } ?: 0f
        val room = e.rect.w.toFloat() - RIGHT - sample - textLeft
        val grey = if (e.enabled) chrome.subColour(palette, e.selected) else palette.unavailableSub
        texts.bind(e.title, e.sub, room, deps.fonts, palette.text, grey)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val option = option ?: return
        val deps = deps ?: return
        val palette = deps.palette
        val w = width.toFloat()
        val h = height.toFloat()
        chrome.drawCard(canvas, w, h, palette, option.selected)
        option.flag?.let { flag ->
            flagBox.set(LEFT, (h - FLAG_H) / 2, LEFT + FLAG_W, (h + FLAG_H) / 2)
            // A flag is a bitmap in its own colours: the ink is never used.
            val ink = palette.text
            deps.icons.draw(canvas, flag, flagBox, FLAG_RADIUS, ink, standIn = palette.fill2)
        }
        texts.draw(canvas, textLeft, h)
        val lines = option.sample
        val top = (h - lines.size * SAMPLE_PITCH) / 2
        for (i in lines.indices) {
            val y = top + i * SAMPLE_PITCH
            samplePen.draw(canvas, lines[i], 0f, y, w - RIGHT, SAMPLE_PITCH, TextAlign.END)
        }
        chrome.optionTickBox(w, h, tick)
        chrome.drawTick(canvas, tick, palette, deps.icons, option.selected)
    }

    private companion object {
        /** The border and the padding in front of the content. */
        const val LEFT = CardChrome.BORDER + 18f

        /** The border and the padding behind it: the tick's place. */
        const val RIGHT = CardChrome.BORDER + 54f
        const val GAP = 16f

        const val FLAG_W = 52f
        const val FLAG_H = 36f
        const val FLAG_RADIUS = 4f

        const val SAMPLE_SIZE = 18f
        const val SAMPLE_WEIGHT = 600
        const val SAMPLE_PITCH = SAMPLE_SIZE * 1.1f

        /** In em. */
        const val SAMPLE_TRACKING = 0.03f

        /** The narrowest column of a sample. */
        const val SAMPLE_MIN = 120f

        /** The opacity of an unavailable option's inner element, on top of the option's own. */
        const val LEAD_UNAVAILABLE = 0.4f
    }
}
