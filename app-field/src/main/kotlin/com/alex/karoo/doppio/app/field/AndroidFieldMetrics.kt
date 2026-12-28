package com.alex.karoo.doppio.app.field

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowKey
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen

/**
 * The [FieldMetrics] of the device and the emulator: real fonts measured on Skia, with the paint
 * flags a field is painted with. Every answer is kept by its query.
 *
 * It owns paints, a path and an [InkRowProbe], so it belongs to one thread: one per engine, and one
 * of its own for the stand-in of a late field, which must not wait for the engine's thread.
 */
class AndroidFieldMetrics(fonts: FontBook, icons: IconPaths) : FieldMetrics {
    override val standIn: Boolean = fonts.standIn

    override val id: String = metricsId(standIn)

    private val paints: Map<Face, Paint> =
        Face.entries.associateWith { textPaint(fonts.typeface(it)) }
    private val path = Path()
    private val bounds = RectF()
    private val inkRows = InkRowProbe(fonts, icons)

    private val texts = LruCache<TextKey, TextBox>(TEXTS)
    private val spans = LruCache<RowKey, RowSpan>(SPANS)
    private val glyphs = LruCache<GlyphKey, List<RowInk>>(GLYPHS)

    override fun text(face: Face, sizePx: Double, text: String): TextBox =
        texts.orPut(TextKey(face, sizePx, text)) {
            val paint = paints.getValue(face)
            paint.textSize = sizePx.toFloat()
            // The ink of the outlines. Paint.getTextBounds answers in whole pixels, so never that.
            path.rewind()
            paint.getTextPath(text, 0, text.length, 0f, 0f, path)
            path.computeBounds(bounds, true)
            textBox(paint.advance(text), bounds.left, bounds.top, bounds.right, bounds.bottom)
        }

    override fun rows(probe: RowProbe): RowSpan =
        spans.orPut(skiaKey(probe.key)) { inkRows.rows(probe) }

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        glyphs.orPut(GlyphKey(face, sizePx, ch)) { inkRows.glyphRows(face, sizePx, ch) }

    private data class TextKey(val face: Face, val sizePx: Double, val text: String)

    private data class GlyphKey(val face: Face, val sizePx: Int, val ch: Char)

    private companion object {
        /** How many answers of each kind are kept. */
        const val TEXTS = 2048
        const val SPANS = 512
        const val GLYPHS = 8

        inline fun <K : Any, V : Any> LruCache<K, V>.orPut(key: K, answer: () -> V): V =
            get(key) ?: answer().also { put(key, it) }
    }
}

/** The metrics id of Skia with the Karoo's value family, or with the bundled stand-in. */
internal fun metricsId(standIn: Boolean): String =
    if (standIn) "plex-standin/skia" else "${FieldTokensGen.type.number.nativeFamily}/skia"

/**
 * [key] as Skia knows it: an alpha bitmap has no colour, so a grey value and a black one are one
 * probe.
 */
internal fun skiaKey(key: RowKey): RowKey =
    if (key is RowKey.Value) key.copy(grey = false) else key

/**
 * An advance and the bounds of a text path made at (0, 0), as a [TextBox] with the signs of the
 * canvas API: ink left of the origin and ink above the baseline are positive. No ink gives 0.0,
 * never -0.0.
 */
internal fun textBox(advance: Float, left: Float, top: Float, right: Float, bottom: Float) =
    TextBox(
        advance = advance.toDouble(),
        inkLeft = 0.0 - left,
        inkRight = 0.0 + right,
        ascent = 0.0 - top,
        descent = 0.0 + bottom,
    )

/**
 * A paint that measures and draws as a field does: fractions of a pixel count, in the text size
 * too. Without linear text, Android can give a text of 32.5 px the advance it has at 32 px. Text
 * is drawn with this paint wherever it was measured with it.
 */
internal fun textPaint(typeface: Typeface): Paint = Paint().apply {
    isAntiAlias = true
    isSubpixelText = true
    isLinearText = true
    hinting = Paint.HINTING_OFF
    this.typeface = typeface
}

/** The advance of [text]. `Paint.measureText` rounds it up to a whole pixel, so never that. */
internal fun Paint.advance(text: String): Float =
    getRunAdvance(text, 0, text.length, 0, text.length, false, text.length)
