package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec

/**
 * A single: a main value that has no second. It looks as the Karoo's own field does, in both
 * styles, with its icons in the rider's colour. In Baseline they stand as low as a pair's do
 * (`SecondaryRules.iconDrop`).
 */
internal object SingleLayout : FieldLayout {
    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val values = spec.content
        require(values is FieldContent.Values && values.second == null) {
            "SingleLayout plans a main value alone, not $values"
        }
        return BaselineLayout.planValues(this, spec, values, ColourRole.SingleIcon, le).plan
    }
}
