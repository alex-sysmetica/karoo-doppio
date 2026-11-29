// STUB: owned by E4a
package com.alex.karoo.doppio.app.core.field

/**
 * What the Karoo says about one view, without an SDK type. `boundaries = false` gives
 * `FieldEnv.cardsOff = true`; [align] goes to `FieldEnv.align`. [preview] is true in the
 * Karoo's page editor.
 */
data class ViewInfo(
    val w: Int,
    val h: Int,
    val textSizeSp: Int,
    val gridW: Int,
    val gridH: Int,
    val boundaries: Boolean,
    val align: Align,
    val preview: Boolean,
)

/**
 * The answer of [CellResolver]. [metrics] carry the reported `w` and `h`, so the bitmap always
 * has the view's size. [exact] is false for an approximation.
 *
 * [note] is `null` when [exact]. Else it is the text after `cell.approx ` of the ride-log line:
 * `view=WxH grid=AxB text=N key=K`.
 */
data class ResolvedCell(val metrics: CellMetrics, val exact: Boolean, val note: String?)

/** Finds the cell of a view. Pure. It never throws and never returns "no cell". */
object CellResolver {
    fun resolve(view: ViewInfo, cells: CellTable): ResolvedCell = TODO()
}
