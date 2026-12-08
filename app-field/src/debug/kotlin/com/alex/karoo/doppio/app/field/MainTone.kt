package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan

/**
 * A probe of the field app (owner, 2026-12-08): a pair's name and main icons in grey under
 * Highlight Secondary, as its second value and icon are grey under Highlight Main. The grey is
 * [ColourRole.UnsetInk], the theme's grey under both Highlights; the main value's digits keep the
 * text colour. DEBUG BUILDS ONLY (src/debug): it reads a plan's ops, which only this module does
 * (module rule 7). The engine gets its own role once the owner settles the setting.
 */
object MainTone {
    /** [plan] with its main icons and its name's lines in grey. */
    fun muted(plan: FieldPlan): FieldPlan = plan.copy(
        ops = plan.ops.map { op ->
            when (op) {
                is DrawOp.Icon ->
                    if (op.role == ColourRole.MainIcon) op.copy(role = ColourRole.UnsetInk) else op
                is DrawOp.Line ->
                    if (op.face == Face.LABEL && op.role == ColourRole.Text) {
                        op.copy(role = ColourRole.UnsetInk)
                    } else {
                        op
                    }
                else -> op
            }
        },
    )
}
