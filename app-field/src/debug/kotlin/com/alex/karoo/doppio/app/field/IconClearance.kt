package com.alex.karoo.doppio.app.field

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.paint.IconMark
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max

/**
 * How close the ink of a field's two icon rows comes: the main icons and the second value's
 * icon, each drawn as the painter draws it, and the fewest clear pixels between them in any
 * direction. A gap of 0 is touching. DEBUG BUILDS ONLY (src/debug), for the field app's guides:
 * it reads a plan's ops, which only this module does (module rule 7). One per holder, one thread.
 */
class IconClearance {
    private val marks = IconMark(IconPathsGen)

    /** The clear px between the rows, [LIMIT] or more read as [LIMIT]; `null` with one row. */
    fun of(plan: FieldPlan): Int? {
        val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
        val second = Guides.secondIcon(icons)
        if (second < 0) return null
        val mains = icons.filterIndexed { i, _ -> i != second }
        if (mains.isEmpty()) return null
        val a = ink(plan.w, plan.h, mains)
        val b = ink(plan.w, plan.h, listOf(icons[second]))
        var best = LIMIT
        for (y in 0 until plan.h) {
            for (x in 0 until plan.w) {
                if (!b[y * plan.w + x]) continue
                for (dy in -LIMIT..LIMIT) {
                    val yy = y + dy
                    if (yy !in 0 until plan.h) continue
                    for (dx in -LIMIT..LIMIT) {
                        val xx = x + dx
                        if (xx !in 0 until plan.w || !a[yy * plan.w + xx]) continue
                        best = minOf(best, max(abs(dx), abs(dy)) - 1)
                    }
                }
            }
        }
        return max(best, 0)
    }

    /** Where [icons] put ink: a pixel at least half covered. */
    private fun ink(w: Int, h: Int, icons: List<DrawOp.Icon>): BooleanArray {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(bitmap)
        icons.forEach { op ->
            val box = RectF(
                op.x.toFloat(),
                op.y.toFloat(),
                (op.x + op.box).toFloat(),
                (op.y + op.box).toFloat(),
            )
            marks.draw(canvas, op.id, box, Color.BLACK)
        }
        val bytes = ByteBuffer.allocate(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(bytes)
        val stride = bitmap.rowBytes
        bitmap.recycle()
        return BooleanArray(w * h) { i ->
            val alpha = bytes.get((i / w) * stride + i % w).toInt() and 0xFF
            alpha >= HALF
        }
    }

    companion object {
        /** The clear px the icon rows keep, as the layouts keep it between their shapes. */
        const val LIMIT = 3

        /** The alpha of a pixel counted as ink. */
        private const val HALF = 128
    }
}
