// STUB: owned by F2
package com.alex.karoo.doppio.app.field.paint

import android.graphics.Canvas
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths

/**
 * Paints a plan: one loop over its ops, with no background and no card. Not thread-safe: one
 * painter per owner. [FontBook] and [IconPaths] are shared.
 *
 * The stub paints nothing and never throws.
 */
@Suppress("UNUSED_PARAMETER")
class FieldPainter(fonts: FontBook, icons: IconPaths) {
    /** Paints [plan], each colour role resolved through [palette]. */
    fun draw(canvas: Canvas, plan: FieldPlan, palette: FieldPalette) = Unit

    /** Paints [ops], each colour role resolved through [argb]: for a caller with no palette. */
    fun drawOps(canvas: Canvas, ops: List<DrawOp>, argb: (ColourRole) -> Int) = Unit
}
