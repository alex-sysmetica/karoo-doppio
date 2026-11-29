// STUB: owned by E4a
package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec

/** The fallback plan: the name on one line by Best fit, the main alone at its alone size. */
internal object SafePlan : FieldLayout {
    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan = TODO()
}
