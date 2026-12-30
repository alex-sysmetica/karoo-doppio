package com.alex.karoo.doppio.app.field.paint

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette

/** A plan as a bitmap, for the ride host. One bitmap pixel is one Karoo pixel. */
object FieldBitmaps {
    /**
     * With [into] of the plan's size, clears that bitmap, paints into it and returns it. Else
     * returns a new transparent `ARGB_8888` bitmap of the plan's size, with no density, so
     * nothing scales it. The plan is painted with no background: what it does not cover stays
     * transparent. With [ground] the palette's own ground is behind it, where it has one: for the
     * picture of a whole field, not for a part that lies over another picture (KE-230).
     *
     * [into] is taken when it is `plan.w × plan.h`, `ARGB_8888`, mutable and not recycled. Any
     * other bitmap is left as it is, and a new one is returned.
     *
     * A plan of no width or no height has no bitmap: `IllegalArgumentException`.
     */
    fun render(
        plan: FieldPlan,
        palette: FieldPalette,
        painter: FieldPainter,
        into: Bitmap? = null,
        ground: Boolean,
    ): Bitmap {
        val bitmap = if (into != null && fits(into, plan)) {
            into.apply { eraseColor(Color.TRANSPARENT) }
        } else {
            createBitmap(plan.w, plan.h, Bitmap.Config.ARGB_8888).apply {
                density = Bitmap.DENSITY_NONE
            }
        }
        val canvas = Canvas(bitmap)
        if (ground) painter.ground(canvas, plan, palette)
        painter.draw(canvas, plan, palette)
        return bitmap
    }

    private fun fits(bitmap: Bitmap, plan: FieldPlan): Boolean =
        !bitmap.isRecycled && bitmap.isMutable && bitmap.config == Bitmap.Config.ARGB_8888 &&
            bitmap.width == plan.w && bitmap.height == plan.h
}
