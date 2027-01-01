package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.withClip
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.PictureSlots
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [Pill], whichever of its three uses: flat on the screen's edge, round on the other
 * side. The mark alone in the middle, or with the word under it, the two in the middle together.
 */
class PillView(context: Context) : ElementView<Pill>(context) {
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape = Path()
    private val box = RectF()

    /** The radii of the corners from the top left, x and y each. */
    private val corners = FloatArray(8)
    private val pen = TextPen()
    private var pill: Pill? = null
    private var deps: UiDeps? = null
    private var word = ""
    private var ink = 0

    init {
        setWillNotDraw(false)
    }

    /** The pill's own shape: an action pill is flat at the right. Only that one is a stop. */
    /** Round on its left end, as the pill's, square on the right. */
    override val focus: FocusLook
        get() = FocusLook.Ring(
            height / 2 + Dims.PILL_RING_GAP + Dims.RING,
            flatRight = true,
            gap = Dims.PILL_RING_GAP,
        )

    override fun bind(e: Pill, deps: UiDeps) {
        speakOrHide(e.spoken)
        pill = e
        this.deps = deps
        val palette = deps.palette
        val tone = e.tone.takeIf { e.side == PillSide.ACTION || it == PillTone.ACCENT }
        ground.color = when (tone) {
            null -> palette.pill
            PillTone.ACTION -> palette.action
            PillTone.ACCENT -> palette.accent
            PillTone.PICTURE -> palette.pillPicture
        }
        ink = when (tone) {
            null -> palette.onPill
            PillTone.ACTION -> palette.onAction
            PillTone.ACCENT -> palette.onAccent
            PillTone.PICTURE -> palette.onPillPicture
        }
        pen.set(deps.fonts, TextFamily.SANS, WORD_WEIGHT, WORD_SIZE, ink)
        word = if (e.showWord) pen.cut(e.word, WORD_ROOM) else ""
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pill = pill ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        box.set(0f, 0f, w, h)
        corners.fill(0f)
        if (pill.side == PillSide.ACTION) {
            corners.fill(h / 2, 0, 2)
            corners.fill(h / 2, 6, 8)
        } else {
            corners.fill(h / 2, 2, 6)
        }
        shape.rewind()
        shape.addRoundRect(box, corners, Path.Direction.CW)
        canvas.drawPath(shape, ground)
        if (pill.side == PillSide.ACTION && pill.tone == PillTone.PICTURE) {
            canvas.withClip(shape) {
                val picture = PictureSlots.PILL_PICTURE
                deps.pictures.draw(this, picture, box, radius = 0f, standIn = ground.color)
            }
        }
        val mark = MarkSlot.PILL
        val content = mark.box + if (pill.showWord) GAP + WORD_SIZE else 0f
        val top = (h - content) / 2
        Marks.draw(canvas, deps.icons, pill.icon, mark, w / 2, top + mark.box / 2, ink)
        pen.draw(canvas, word, 0f, top + mark.box + GAP, w, WORD_SIZE, TextAlign.CENTER)
    }

    private companion object {
        /** Between the mark and the word. */
        const val GAP = 2f
        const val WORD_SIZE = 14f
        const val WORD_WEIGHT = 600

        /** A longer word is cut. */
        const val WORD_ROOM = 92f
    }
}
