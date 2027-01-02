package com.alex.karoo.doppio.app.ui.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/** The view of [CodeSteps]: circles as high as the element, the current one in the accent. */
class CodeStepsView(context: Context) : ElementView<CodeSteps>(context) {
    private val pen = TextPen()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var steps: CodeSteps? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: CodeSteps, deps: UiDeps) {
        speakOrHide(e.spoken)
        steps = e
        this.deps = deps
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val steps = steps ?: return
        val deps = deps ?: return
        val palette = deps.palette
        val disc = height.toFloat()
        val middle = disc / 2
        val all = steps.count * disc + (steps.count - 1) * LINE
        val left = (width - all) / 2
        paint.style = Paint.Style.FILL
        paint.color = palette.line
        canvas.drawRect(left + middle, middle - 1.5f, left + all - middle, middle + 1.5f, paint)
        for (n in 1..steps.count) {
            val x = left + (n - 1) * (disc + LINE)
            val on = n == steps.current
            paint.color = if (on) palette.accent else palette.fill2
            canvas.drawCircle(x + middle, middle, middle, paint)
            val ink = if (on) palette.onAccent else palette.muted
            pen.set(deps.fonts, TextFamily.SANS, WEIGHT, SIZE, ink)
            pen.draw(canvas, n.toString(), x, 0f, disc, disc, TextAlign.CENTER)
        }
    }

    private companion object {
        /** The line between two circles. */
        const val LINE = 56f
        const val SIZE = 32f
        const val WEIGHT = 700
    }
}
