package com.alex.karoo.doppio.ui.android.elements

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import kotlin.math.max

/**
 * The toggle with its On / Off word: the track, the knob and the word right of them, or none. Drawn by a
 * switch row and a switch box. One per view.
 */
class ToggleMark {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = EDGE
    }
    private val track = RectF()
    private val pen = TextPen()
    private var on = false
    private var word = ""
    private var edged = false
    private var column = WORD_MIN

    /** Takes the state and its [word]. [onGrey]: the toggle is on a focused row's fill. */
    fun bind(on: Boolean, word: String, deps: UiDeps, onGrey: Boolean = false) {
        val palette = deps.palette
        this.on = on
        this.word = word
        edged = onGrey && !on
        paint.color = if (on) palette.toggleOn else palette.toggleOff
        knob.color = palette.toggleKnob
        knob.setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DOWN, palette.toggleKnobShadow)
        edge.color = palette.mutedOnGrey
        val ink = if (onGrey) palette.mutedOnGrey else palette.toggleLabel
        pen.set(deps.fonts, TextFamily.MONO, WORD_WEIGHT, WORD_SIZE, ink)
        column = if (word.isEmpty()) 0f else max(WORD_MIN, pen.width(word))
    }

    /** The width of the track, the gap and the word's column, after [bind]; no word, the track. */
    val width: Float get() = TRACK_W + if (column == 0f) 0f else GAP + column

    /**
     * Draws it with its right end at [right], centred on [centreY]. The word is centred on
     * [wordCentreY]: a row of an odd height stands the track and the knob on the next whole px,
     * and passes its exact middle here, where the word's line is.
     */
    fun draw(canvas: Canvas, right: Float, centreY: Float, wordCentreY: Float = centreY) {
        val left = right - width
        track.set(left, centreY - TRACK_H / 2, left + TRACK_W, centreY + TRACK_H / 2)
        canvas.drawRoundRect(track, TRACK_H / 2, TRACK_H / 2, paint)
        if (edged) {
            track.inset(EDGE / 2, EDGE / 2)
            canvas.drawRoundRect(track, TRACK_H / 2, TRACK_H / 2, edge)
        }
        val knobLeft = left + if (on) KNOB_ON else KNOB_IN
        canvas.drawCircle(knobLeft + KNOB / 2, centreY, KNOB / 2, knob)
        if (column == 0f) return
        val wordTop = wordCentreY - WORD_SIZE / 2
        pen.draw(canvas, word, right - column, wordTop, column, WORD_SIZE)
    }

    private companion object {
        const val TRACK_W = 66f
        const val TRACK_H = 38f

        /** Between the track and the word. */
        const val GAP = 16f
        const val KNOB = 30f

        /** The knob's left edge in the track, off and on. */
        const val KNOB_IN = 4f
        const val KNOB_ON = 32f

        /** A blur of 2 px, 1 px down. */
        const val SHADOW_RADIUS = 0.87f
        const val SHADOW_DOWN = 1f

        /** The edge of an Off track on a focused row. */
        const val EDGE = 2f
        const val WORD_SIZE = 15f
        const val WORD_WEIGHT = 600

        /** The narrowest column of the word, so On and Off take the same room. */
        const val WORD_MIN = 36f
    }
}
