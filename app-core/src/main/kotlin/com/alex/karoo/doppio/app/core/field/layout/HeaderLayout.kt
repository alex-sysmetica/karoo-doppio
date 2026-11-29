// STUB: owned by E3
package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle

/** The Header pair: the second value on its own header line. */
internal object HeaderLayout : FieldLayout, SameSizer {
    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan = TODO()

    override fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv, le: LayoutEnv): Int =
        TODO()
}
