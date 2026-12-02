// STUB: owned by E1
package com.alex.karoo.doppio.app.core.field

/**
 * The only layout code of a field. A `FieldEngine` and its caches are never used by two calls
 * at once. With [callCheck] set, every public call runs it first; release builds and JVM tests
 * pass `null`.
 */
@Suppress("UNUSED_PARAMETER")
class FieldEngine(
    tokens: FieldTokens,
    cells: CellTable,
    iconInk: IconInk,
    iconChoices: IconChoices,
    probes: SameProbeSets,
    metrics: FieldMetrics,
    callCheck: (() -> Unit)? = null,
) {
    /** "238x126", "238x126L", …; an unknown key throws [IllegalArgumentException]. */
    fun cell(key: String): Cell = TODO()

    /** A cell from `CellResolver`. */
    fun cell(resolved: ResolvedCell): Cell = TODO()

    /** May throw. Memoised by text shape. */
    fun plan(spec: FieldSpec): FieldPlan = TODO()

    /** Never throws: the name on one line by Best fit, the main alone at its alone size. */
    fun safePlan(spec: FieldSpec): FieldPlan = TODO()

    fun sameMainSize(cell: Cell, style: FieldStyle, env: FieldEnv): Int = TODO()

    /** Fills the Same-for-all cache. */
    fun warm(cells: List<Cell>, style: FieldStyle, env: FieldEnv): Unit = TODO()

    /** A plan the size of the chip box. */
    fun zoneChip(zone: Second.Zone, sizePx: Int, meter: Boolean): FieldPlan = TODO()

    /** The name as Baseline shows it beside [icons] icons. */
    fun nameLines(cell: Cell, name: FieldName, icons: Int, longNames: LongNames): List<String> =
        TODO()

    /** The field label's advance of [text] at [sizePx], in px, as the field measures a name. */
    fun labelWidth(text: String, sizePx: Double): Double = TODO()
}
