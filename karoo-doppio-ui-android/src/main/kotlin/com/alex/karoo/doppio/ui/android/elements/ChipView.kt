package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.kit.Dims

/** The view of [Chip]: a circle with the category's icon, or with the ✕ that shows all. */
class ChipView(context: Context) : ElementView<Chip>(context) {
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var chip: Chip? = null
    private var deps: UiDeps? = null
    private var ink = 0

    init {
        setWillNotDraw(false)
    }

    /** A circle round the chip. */
    override val focus: FocusLook
        get() = FocusLook.Ring(height / 2 + Dims.RING_GAP + Dims.RING)

    override fun bind(e: Chip, deps: UiDeps) {
        speakOrHide(e.spoken)
        chip = e
        this.deps = deps
        val dark = e.picked || e.isClear
        ground.color = if (dark) deps.palette.chipPicked else deps.palette.chip
        ink = if (dark) deps.palette.onChipPicked else deps.palette.chipIcon
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val chip = chip ?: return
        val deps = deps ?: return
        val x = width / 2f
        val y = height / 2f
        canvas.drawCircle(x, y, y, ground)
        if (chip.isClear) {
            Marks.draw(canvas, deps.icons, MarkIds.CLOSE, MarkSlot.CHIP, x, y, ink)
            return
        }
        val icon = chip.slot ?: return
        box.set(x - ICON / 2, y - ICON / 2, x + ICON / 2, y + ICON / 2)
        deps.icons.draw(canvas, icon, box, ICON_RADIUS, ink, standIn = deps.palette.fill2)
    }

    private companion object {
        const val ICON = 36f
        const val ICON_RADIUS = 6f
    }
}
