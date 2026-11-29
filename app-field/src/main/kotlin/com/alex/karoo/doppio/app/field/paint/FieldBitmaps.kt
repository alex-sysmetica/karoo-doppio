// STUB: owned by F2
package com.alex.karoo.doppio.app.field.paint

import android.graphics.Bitmap
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette

/** A plan as a bitmap, for the ride host. */
object FieldBitmaps {
    /**
     * With [into] of the plan's size, clears that bitmap, paints into it and returns it. Else
     * returns a new transparent bitmap of the plan's size.
     */
    fun render(
        plan: FieldPlan,
        palette: FieldPalette,
        painter: FieldPainter,
        into: Bitmap? = null,
    ): Bitmap = TODO()
}
