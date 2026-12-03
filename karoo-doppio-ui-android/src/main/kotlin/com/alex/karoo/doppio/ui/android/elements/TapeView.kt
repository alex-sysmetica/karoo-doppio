package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.withRotation
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import kotlin.math.sqrt

/**
 * The view of [Tape]: a band with the words in a frame of slanted stripes. The tape is as long as
 * its words and keeps its right end at the element's, so a longer text grows to the left.
 *
 * Only the drawing is turned, about the middle of the element's place: the view keeps the
 * unturned rect, and the corners reach a few px out of it.
 */
class TapeView(context: Context) : ElementView<Tape>(context) {
    private val stripes = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private var tape: Tape? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Tape, deps: UiDeps) {
        speakOrHide(e.spoken)
        tape = e
        val palette = deps.palette
        val w = e.rect.w.toFloat()
        val h = e.rect.h.toFloat()
        // From the bottom right corner up and to the left: one stripe, then as much between two.
        val step = 2 * STRIPE / sqrt(2f)
        val dark = palette.tapeDark
        val light = palette.tapeLight
        val colours = intArrayOf(dark, dark, light, light)
        val stops = floatArrayOf(0f, HALF, HALF, 1f)
        stripes.shader =
            LinearGradient(w, h, w - step, h - step, colours, stops, Shader.TileMode.REPEAT)
        label.color = palette.tapeLabel
        val mono = TextFamily.MONO
        pen.set(deps.fonts, mono, WORD_WEIGHT, WORD_SIZE, palette.tapeText, WORD_TRACKING)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val tape = tape ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val textW = pen.width(tape.text)
        val left = w - textW - 2 * (FRAME + PAD)
        canvas.withRotation(tape.angleDeg.toFloat(), w / 2, h / 2) {
            drawRoundRect(left, 0f, w, h, RADIUS, RADIUS, stripes)
            drawRect(left + FRAME, FRAME, w - FRAME, h - FRAME, label)
            val top = (h - WORD_SIZE) / 2
            pen.draw(this, tape.text, left + FRAME + PAD, top, textW, WORD_SIZE)
        }
    }

    private companion object {
        const val RADIUS = 3f

        /** The frame of stripes round the band. */
        const val FRAME = 4f

        /** Before and after the words. */
        const val PAD = 8f

        /** The width of one stripe. */
        const val STRIPE = 9f
        const val HALF = 0.5f

        const val WORD_SIZE = 14f
        const val WORD_WEIGHT = 700

        /** In em. */
        const val WORD_TRACKING = 0.06f
    }
}
