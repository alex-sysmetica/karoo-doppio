package com.alex.karoo.doppio.app.core.field

import kotlin.math.abs

/**
 * What the Karoo says about one view, without an SDK type. `boundaries = false` gives
 * `FieldEnv.cardsOff = true`; [align] goes to `FieldEnv.align`. [preview] is true in the
 * Karoo's page editor and in its list of fields ([RowSign.Look.of] tells them apart).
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

/**
 * Finds the cell of a view. Pure. It never throws and never returns "no cell": a view that no row
 * of the table matches gets a derived one.
 *
 * A size does not name a cell: two cells may have the same pixels and other text sizes. So three
 * facts are read, in this order:
 *
 * 1. The width says which of the Karoo's four cell widths it is.
 * 2. The text size says how large the Karoo draws a value there, and with it which Label Size is
 *    set. A text size no cell of that width has says nothing: then Label Size Small counts.
 * 3. The height picks the row that is nearest.
 *
 * The cell is exact when the width and the height are each within 3 px of the row's. The
 * boundaries, the alignment, the grid and the preview change no cell.
 */
object CellResolver {
    /** How far a reported side may be off the cell's own, in px. */
    private const val NEAR = 3

    /**
     * The widths of the Karoo's cells. Those of a data page come first, then those of the map
     * page: a width in the middle of two goes to the data page.
     */
    private val WIDTHS = listOf(FULL, HALF, 474, 236)
    private const val FULL = 478
    private const val HALF = 238

    /** A width of no cell counts as full from here on. */
    private const val FULL_FROM = 400

    fun resolve(view: ViewInfo, cells: CellTable): ResolvedCell {
        val nearest = WIDTHS.minBy { abs(view.w - it) }
        val knownWidth = abs(view.w - nearest) <= NEAR
        val width = if (knownWidth) nearest else if (view.w >= FULL_FROM) FULL else HALF
        // A tie goes to the table's first row, where the Karoo shows its Key Button Icons.
        val row = candidates(width, view.textSizeSp, cells).minBy { abs(view.h - it.h) }
        val knownHeight = abs(view.h - row.h) <= NEAR
        val exact = knownWidth && knownHeight
        return ResolvedCell(
            metrics = row.sized(view.w, view.h, knownHeight).copy(derived = !exact),
            exact = exact,
            note = if (exact) null else note(view, row),
        )
    }

    /**
     * The cell of a part of [cell], as wide and [h] px high (KE-201): what [resolve] finds for a
     * field of that size at the Karoo's own text size. [like]: the height it is found by. It is
     * one for all parts, which rounding makes a pixel higher or lower: so their numbers are as
     * large as each other's.
     */
    internal fun part(cell: CellMetrics, h: Int, like: Int, cells: CellTable): CellMetrics {
        val width = WIDTHS.minBy { abs(cell.w - it) }
        val row = cells.all.filter { it.w == width && !it.key.endsWith(LARGE_LABELS) }
            .ifEmpty { cells.all }
            .minBy { abs(like - it.h) }
        val knownHeight = abs(like - row.h) <= NEAR
        val exact = abs(cell.w - width) <= NEAR && knownHeight
        return row.sized(cell.w, h, knownHeight).copy(derived = !exact)
    }

    /** This row at [w] × [h] px. At no [knownHeight] its digits stay as far from the bottom. */
    private fun CellMetrics.sized(w: Int, h: Int, knownHeight: Boolean) = copy(
        w = w,
        h = h,
        // The empty text's place, emptyBottom, is counted from that edge already.
        digitsBottom = if (knownHeight) digitsBottom else digitsBottom + h - this.h,
    )

    /** The rows of [width] with the value size that [textSizeSp] stands for. */
    private fun candidates(width: Int, textSizeSp: Int, cells: CellTable): List<CellMetrics> {
        val ofWidth = cells.all.filter { it.w == width }
        val size = valueSize(textSizeSp)
        return ofWidth.filter { it.valueSize == size }
            .ifEmpty { ofWidth.filterNot { it.key.endsWith(LARGE_LABELS) } }
            .ifEmpty { cells.all }
    }

    /** The end of a cell's key under Label Size Large. */
    private const val LARGE_LABELS = "L"

    /**
     * The value size in px of a reported text size. The Karoo reports the size in sp, cut to a
     * whole number: px ÷ 1.875. Two sizes are reported either way. `null`: no cell has it.
     */
    private fun valueSize(textSizeSp: Int): Int? = when (textSizeSp) {
        96 -> 180
        90 -> 170
        76 -> 144
        68, 69 -> 129
        56 -> 105
        55 -> 104
        50 -> 94
        46, 47 -> 88
        41 -> 78
        else -> null
    }

    private fun note(view: ViewInfo, row: CellMetrics): String =
        "view=${view.w}x${view.h} grid=${view.gridW}x${view.gridH} " +
            "text=${view.textSizeSp} key=${row.key}"
}
