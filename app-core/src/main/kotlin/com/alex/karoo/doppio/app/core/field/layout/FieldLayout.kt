package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.CellTable
import com.alex.karoo.doppio.app.core.field.EngineCache
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.IconInk

// The interface of the layout objects is FieldLayout, never Layout: the style enum Layout is
// read in this package, and a Layout declared here would shadow it.

/** One layout object: one `internal object` per layout file. `FieldEngine.plan` routes to it. */
internal interface FieldLayout {
    fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan
}

/**
 * What every layout object reads beside the spec. `FieldEngine` builds one. [headerReach]: how far
 * Header's drawings reach above and below their shape's centre, in units (`HeaderIcons.reach`):
 * Header's second icon keeps its one place per cell clear of every pair by it.
 */
internal class LayoutEnv(
    val tokens: FieldTokens,
    val cells: CellTable,
    val iconInk: IconInk,
    val metrics: FieldMetrics,
    val cache: EngineCache,
    val headerReach: Double,
)
