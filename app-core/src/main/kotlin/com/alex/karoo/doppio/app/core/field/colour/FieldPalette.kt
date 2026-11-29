// STUB: owned by E4a
package com.alex.karoo.doppio.app.core.field.colour

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.model.ColourTable

/** Turns a [PaletteSpec] into the colour of every [ColourRole]. Pure and immutable. */
class FieldPalette private constructor() {
    fun fill(role: ColourRole): Fill = TODO()

    companion object {
        fun of(spec: PaletteSpec, colours: ColourTable, tokens: FieldTokens): FieldPalette =
            TODO()
    }
}
