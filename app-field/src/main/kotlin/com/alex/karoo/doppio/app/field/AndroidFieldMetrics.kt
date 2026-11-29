// STUB: owned by F1
package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox

/**
 * The [FieldMetrics] of the device and the emulator: real fonts measured on Skia. One per
 * engine, so it belongs to that engine's thread.
 */
@Suppress("UNUSED_PARAMETER")
class AndroidFieldMetrics(fonts: FontBook, icons: IconPaths) : FieldMetrics {
    override val id: String get() = TODO()

    override val standIn: Boolean get() = TODO()

    override fun text(face: Face, sizePx: Double, text: String): TextBox = TODO()

    override fun rows(probe: RowProbe): RowSpan = TODO()

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> = TODO()
}
