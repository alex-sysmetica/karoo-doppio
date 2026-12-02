package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellTable
import com.alex.karoo.doppio.app.core.field.EngineCache
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.IconChoices
import com.alex.karoo.doppio.app.core.field.IconInk
import com.alex.karoo.doppio.app.core.field.SameProbeSets

// The interface of the layout objects is FieldLayout, never Layout: the style enum Layout is
// read in this package, and a Layout declared here would shadow it.

/** One layout object: one `internal object` per layout file. `FieldEngine.plan` routes to it. */
internal interface FieldLayout {
    fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan
}

/** The layouts that decide the one main size of a cell under Main size Same for all. */
internal interface SameSizer {
    fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv, le: LayoutEnv): Int
}

/** What every layout object reads beside the spec. `FieldEngine` builds one. */
internal class LayoutEnv(
    val tokens: FieldTokens,
    val cells: CellTable,
    val iconInk: IconInk,
    val iconChoices: IconChoices,
    val probes: SameProbeSets,
    val metrics: FieldMetrics,
    val cache: EngineCache,
)
