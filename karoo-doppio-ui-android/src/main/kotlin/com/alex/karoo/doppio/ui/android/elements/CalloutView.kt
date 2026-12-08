package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen

/**
 * The view of [Callout]: an arrow with a title and its sub lines beside it, aligned to the side
 * the arrow is on and in the middle of the height.
 */
class CalloutView(context: Context) : ElementView<Callout>(context) {
    private val title = TextPen()
    private val sub = TextPen()
    private var callout: Callout? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Callout, deps: UiDeps) {
        speakOrHide(e.spoken)
        callout = e
        this.deps = deps
        val sans = TextFamily.SANS
        title.set(deps.fonts, sans, TITLE_WEIGHT, TITLE_SIZE, deps.palette.text)
        sub.set(deps.fonts, sans, SUB_WEIGHT, SUB_SIZE, deps.palette.muted)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val callout = callout ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val toLeft = callout.arrow == ArrowDir.LEFT
        val arrow = MarkSlot.CALLOUT
        val mark = if (toLeft) MarkIds.BACK else MarkIds.NEXT
        val x = if (toLeft) arrow.box / 2 else w - arrow.box / 2
        Marks.draw(canvas, deps.icons, mark, arrow, x, h / 2, deps.palette.calloutArrow)

        val room = w - arrow.box - GAP
        val left = if (toLeft) arrow.box + GAP else 0f
        val align = if (toLeft) TextAlign.START else TextAlign.END
        var top = (h - TITLE_PITCH - callout.sub.size * SUB_PITCH) / 2
        title.draw(canvas, callout.title, left, top, room, TITLE_PITCH, align)
        top += TITLE_PITCH
        for (line in callout.sub) {
            sub.draw(canvas, line, left, top, room, SUB_PITCH, align)
            top += SUB_PITCH
        }
    }

    private companion object {
        /** Between the arrow's place and the texts. */
        const val GAP = 10f
        const val TITLE_SIZE = 23f
        const val TITLE_WEIGHT = 600
        const val TITLE_PITCH = TITLE_SIZE * 1.2f
        const val SUB_SIZE = 18f
        const val SUB_WEIGHT = 500
        const val SUB_PITCH = SUB_SIZE * 1.25f
    }
}
