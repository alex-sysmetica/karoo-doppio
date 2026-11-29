// STUB: owned by E2
package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle

/** The Baseline pair: the second value left of the main, on its baseline. */
internal object BaselineLayout : FieldLayout, SameSizer {
    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan = TODO()

    override fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv, le: LayoutEnv): Int =
        TODO()
}
