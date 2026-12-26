package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import kotlin.math.min

/**
 * The sizes a field can have on a ride page, small to large, for the Blend page's example: a tap
 * steps through them (KE-146). First the cell of every preview, then the taller half-width cell,
 * then the full-width ones, the two of the map page (474 wide) among them.
 *
 * They are the cells with the Karoo's Key Button Icons on, as the preview's is. Left out: the map
 * page's half-width cell, 2 px narrower than the first; the one of the Karoo's large labels, as
 * large as the first; and the full-width cell of a page of five rows, 1 px higher than the map
 * page's. A page opened by a tap on a ride field starts at that field's cell, whichever it is.
 */
object FieldSizes {
    val KEYS: List<String> = listOf(
        PreviewCell.KEY, "238x148", "474x125", "478x148", "474x167", "478x190", "478x200",
    )

    /** The cell [key] when the engine has it, else the one a page opens with. */
    fun known(key: String?): String = cellOf(key)?.key ?: PreviewCell.KEY

    /**
     * The size after [key]: the next of [KEYS], and after the last the first. After a cell that is
     * none of them, the first that is clearly larger.
     */
    fun after(key: String): String {
        val at = KEYS.indexOf(key)
        if (at >= 0) return KEYS[(at + 1) % KEYS.size]
        val area = cellOf(key)?.area ?: return PreviewCell.KEY
        return KEYS.firstOrNull { checkNotNull(cellOf(it)).area > area * CLEARLY } ?: KEYS.first()
    }

    /**
     * The scale the cell [key] is shown at: its own size, but for a full-width field, which is as
     * wide as the screen. They share one scale, so that their heights compare as on a page; only
     * the two highest cells, with the Key Button Icons off, take less, to fit in.
     */
    fun scaleOf(key: String): Double {
        val cell = checkNotNull(cellOf(key)) { "No cell $key" }
        return if (cell.w > PreviewCell.W) min(FULL_WIDTH_SCALE, HIGHEST / cell.h) else 1.0
    }

    private fun cellOf(key: String?): CellMetrics? = CellTableGen.all.firstOrNull { it.key == key }

    private val CellMetrics.area: Int get() = w * h

    /** 478 × 200, the largest of [KEYS], is 421 × 176. */
    private const val FULL_WIDTH_SCALE = 0.88

    /** The most a field may be high: 10 px inside the 196 the panel has over its line. */
    private const val HIGHEST = 176.0

    private const val CLEARLY = 1.05
}
