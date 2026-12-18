package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen

/**
 * The view of [Callout]: an arrow with a title and its sub lines beside it, aligned to the side
 * the arrow is on and in the middle of the height. The sub lines are small text.
 *
 * The arrow is drawn on the middle of its mark box at the edge, its ink (26 px of the box's 44)
 * inside the design's arrow advance. The texts have the design's room ([Callout.textRoom],
 * [Callout.textLeft]), the room the screen split the sub in (KE-37): with the arrow on the left
 * they start [Callout.ARROW_ROOM] from the left edge, with it on the right they end
 * [Callout.ARROW_ROOM] before the right edge. That room is the split's while a callout's x and
 * width are whole px, as the screens place them; the view is the rect rounded edge by edge. A
 * line wider than the room runs out of it on the side away from the arrow.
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
        val size = Callout.TITLE_PX.toFloat()
        title.set(deps.fonts, TextFamily.SANS, Callout.TITLE_WEIGHT, size, deps.palette.text)
        sub.set(deps.fonts, TextStyle.SMALL, deps.palette.muted)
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

        val room = Callout.textRoom(w.toDouble()).toFloat()
        val left = Callout.textLeft(callout.arrow).toFloat()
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
        const val TITLE_PITCH = Callout.TITLE_LINE.toFloat()
        val SUB_PITCH = TextStyle.SMALL.pitchPx.toFloat()
    }
}
