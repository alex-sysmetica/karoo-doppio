package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Heights

/** The view of [Step]: the number on a disc, the picture if it has one, and the text. */
class StepView(context: Context) : ElementView<Step>(context) {
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val number = TextPen()
    private val text = TextPen()
    private var step: Step? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Step, deps: UiDeps) {
        speakOrHide(e.spoken)
        step = e
        this.deps = deps
        val palette = deps.palette
        disc.color = palette.accent
        number.set(deps.fonts, TextFamily.SANS, NUMBER_WEIGHT, NUMBER_SIZE, palette.onAccent)
        // Split in the body style, so drawn in it.
        text.set(deps.fonts, TextStyle.BODY, palette.text)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val step = step ?: return
        val deps = deps ?: return
        val middle = height / 2f
        val discTop = middle - DISC / 2
        canvas.drawCircle(DISC / 2, middle, DISC / 2, disc)
        number.draw(canvas, step.n.toString(), 0f, discTop, DISC, DISC, TextAlign.CENTER)
        var x = DISC + GAP
        step.picture?.let { picture ->
            box.set(x, middle - PICTURE / 2, x + PICTURE, middle + PICTURE / 2)
            val standIn = deps.palette.fill2
            deps.pictures.draw(canvas, picture, box, PICTURE_RADIUS, standIn)
            x += PICTURE + GAP
        }
        val top = middle - step.lines.size * LINE_PITCH / 2
        for (i in step.lines.indices) {
            text.draw(canvas, step.lines[i], x, top + i * LINE_PITCH, 0f, LINE_PITCH)
        }
    }

    private companion object {
        const val GAP = 16f
        const val DISC = 40f
        const val NUMBER_SIZE = 21f
        const val NUMBER_WEIGHT = 700
        const val PICTURE = 64f
        const val PICTURE_RADIUS = 12f

        /** Closer than the body style's own pitch: the kit's, which sizes the step. */
        val LINE_PITCH = Heights.STEP_LINE.toFloat()
    }
}
