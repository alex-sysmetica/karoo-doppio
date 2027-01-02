package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import kotlin.math.min

/**
 * The sizes a field can have on a ride page, for the example on its page: a tap steps through
 * [keys] (KE-146), and after the last comes the first. They are the cells with the Karoo's Key
 * Button Icons on, as the preview's is. A page opened by a tap on a ride field starts at that
 * field's cell, whichever it is.
 */
sealed class FieldSteps(val keys: List<String>) {
    /** The cell [key] when the engine has it, else the one a page opens with. */
    fun known(key: String?): String = cellOf(key)?.key ?: keys.first()

    /**
     * The size after [key]: the next of [keys], and after the last the first. After a cell that is
     * none of them, the first that is clearly larger.
     */
    fun after(key: String): String {
        val at = keys.indexOf(key)
        if (at >= 0) return keys[(at + 1) % keys.size]
        val area = cellOf(key)?.area ?: return keys.first()
        return keys.firstOrNull { checkNotNull(cellOf(it)).area > area * CLEARLY } ?: keys.first()
    }

    /**
     * The scale the cell [key] is shown at: a field's own size, but for a full-width one, which is
     * as wide as the screen. Those share one scale, so that their heights compare as on a page and
     * the paper shows on both sides; only the two highest cells, with the Key Button Icons off,
     * take less, to fit in.
     */
    fun scaleOf(key: String): Double {
        val cell = checkNotNull(cellOf(key)) { "No cell $key" }
        return if (isWide(key)) min(FULL_WIDTH_SCALE, HIGHEST / cell.h) else 1.0
    }

    /** Whether the cell [key] has the width of the page: a Trio shows its whole row there. */
    fun isWide(key: String): Boolean =
        checkNotNull(cellOf(key)) { "No cell $key" }.w > PreviewCell.W

    private fun cellOf(key: String?): CellMetrics? = CellTableGen.all.firstOrNull { it.key == key }

    private val CellMetrics.area: Int get() = w * h

    private companion object {
        const val CLEARLY = 1.05

        /** 478 × 200, the largest of the [keys], is 421 × 176. */
        const val FULL_WIDTH_SCALE = 0.88

        /** The most a field may be high: 10 px inside the 196 the panel has over its line. */
        const val HIGHEST = 176.0
    }
}

/**
 * The sizes of a Blend, and of Heart rate and Power (KE-206), small to large: first the cell of
 * every preview, then the taller half-width cell, then the full-width ones, the two of the map page
 * (474 wide) among them.
 *
 * Left out: the map page's half-width cell, 2 px narrower than the first; the one of the Karoo's
 * large labels, as large as the first; and the full-width cell of a page of five rows, 1 px higher
 * than the map page's.
 */
object FieldSizes : FieldSteps(
    listOf(PreviewCell.KEY, "238x148", "474x125", "478x148", "474x167", "478x190", "478x200"),
)

/**
 * A Trio's sizes (KE-201): the full-width cells it is made for, from the one most pages have, and
 * the half-width one, where its first card stands alone.
 */
object SpecialSizes : FieldSteps(listOf(SpecialCell.KEY, "478x200", "478x126", "238x148"))
