package com.alex.karoo.doppio.ui.android

import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import android.util.LruCache
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The text widths of an app: one line in the typeface its [UiFonts] draws it with. The width is
 * the plain advance, without the style's tracking, as the layout is designed with.
 *
 * Cached by text and style, because a screen is built again on every key press. Main thread only.
 */
class AndroidTextMeasure(private val fonts: UiFonts) : TextMeasure {
    private val paint = textPaint()
    private val widths = LruCache<Key, Double>(CACHED_WIDTHS)

    override fun width(text: String, style: TextStyle): Double {
        val key = Key(text, style)
        widths.get(key)?.let { return it }
        paint.typeface = fonts.typeface(style.family, style.weight)
        paint.textSize = style.sizePx.toFloat()
        return paint.advance(text).toDouble().also { widths.put(key, it) }
    }

    private data class Key(val text: String, val style: TextStyle)

    private companion object {
        /** Enough for the longest list screens: breaking a text measures each of its beginnings. */
        const val CACHED_WIDTHS = 4096
    }
}

/**
 * Draws single lines of text for a view: typeface, size, colour and tracking are set once per
 * bind, then each line is drawn in its line box. The one place that turns a line box into a
 * baseline, so every text of the kit sits alike. One per view; main thread only.
 */
class TextPen {
    private val paint = textPaint()
    private val metrics = Paint.FontMetrics()

    /** Takes a [style] in [colour], its tracking included. */
    fun set(fonts: UiFonts, style: TextStyle, colour: Int) = set(
        fonts,
        style.family,
        style.weight,
        style.sizePx.toFloat(),
        colour,
        style.trackingEm.toFloat(),
    )

    /** Takes a view-only size: an inner text that the line breaker does not split. */
    fun set(
        fonts: UiFonts,
        family: TextFamily,
        weight: Int,
        sizePx: Float,
        colour: Int,
        trackingEm: Float = 0f,
    ) {
        paint.typeface = fonts.typeface(family, weight)
        paint.textSize = sizePx
        paint.letterSpacing = trackingEm
        paint.color = colour
        paint.getFontMetrics(metrics)
    }

    /** Another colour for the same text, for example on a focused row. */
    fun colour(colour: Int) {
        paint.color = colour
    }

    /** The opacity of the colour, 0 … 255: a word that fades. [set] and [colour] reset it. */
    var alpha: Int
        get() = paint.alpha
        set(value) {
            paint.alpha = value
        }

    /** The width of [text] as drawn: the tracking after every character included. */
    fun width(text: String): Float = paint.advance(text)

    /**
     * Draws [text] in the line box at ([left], [top]), [width] wide and [lineHeight] high, aligned
     * by [align]. A line wider than the box runs out of it; nothing is cut or wrapped.
     */
    fun draw(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        width: Float,
        lineHeight: Float,
        align: TextAlign = TextAlign.START,
    ) {
        val x = when (align) {
            TextAlign.START -> left
            TextAlign.CENTER -> left + (width - width(text)) / 2
            TextAlign.END -> left + width - width(text)
        }
        // Android puts half of the tracking before each character, the design all of it after.
        val start = x - paint.letterSpacing * paint.textSize / 2
        canvas.drawText(text, start, top + baseline(lineHeight), paint)
    }

    /** The baseline in a line box: the font's ascent and descent in whole px, centred in it. */
    private fun baseline(lineHeight: Float): Float {
        val ascent = (-metrics.ascent).roundToInt()
        val descent = metrics.descent.roundToInt()
        return floor((lineHeight - ascent - descent) / 2) + ascent
    }
}

/** Text at fractional positions, hinted like the Karoo's own text; measured as it is drawn. */
private fun textPaint(): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

/** The advance of a whole line. `Paint.measureText` would round it up to a whole px. */
private fun Paint.advance(text: String): Float =
    getRunAdvance(text, 0, text.length, 0, text.length, false, text.length)
