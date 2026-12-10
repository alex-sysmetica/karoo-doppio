package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.math.JsMath

/** Makes a cell ready for layout, and names the cells of a page. */
internal object Cells {
    /**
     * The main value's baseline and the right edge of its advance box, from the cell's own value
     * size. Both stay where they are when a value gets smaller.
     *
     * - A '0' at the native size ends on the row [CellMetrics.digitsBottom].
     * - A value is right-aligned by its advance box, as the Karoo does: the box ends where a '0'
     *   at the native size ends its ink [CellMetrics.zeroInset] before the cell's edge.
     * - Under Bold main value, Baseline's main ends its box half its outline left of that edge
     *   ([baselineMainRight]), so its outlined ink ends where its ink ends without bold.
     */
    fun of(m: CellMetrics, exact: Boolean, le: LayoutEnv): Cell =
        le.cache.of(Key(le.metrics.id, m, exact)) {
            val zero = le.metrics.text(Face.VALUE, m.valueSize.toDouble(), "0")
            Cell(
                m = m,
                baseline = JsMath.round(m.digitsBottom + 1 - zero.descent),
                valueRight = m.w - m.zeroInset + ValueRun.bearing("0", m.valueSize, le),
                exact = exact,
            )
        }

    /**
     * The key of the cell in a row of page layout [name] ("2x4", "map3"). [fullWidth]: the row's
     * one wide cell, else a half-width one. [keyIconsOn]: the Karoo's Key Button Icons setting,
     * which changes the rows' heights. [large]: Label Size Large, where the table has a cell for
     * it.
     */
    fun layoutKey(
        name: String,
        fullWidth: Boolean,
        keyIconsOn: Boolean,
        large: Boolean,
        le: LayoutEnv,
    ): String {
        val page = le.tokens.page
        val layouts = if (keyIconsOn) page.layouts.on else page.layouts.off
        val layout = requireNotNull(layouts[name]) { "no page layout $name" }
        val column =
            if (fullWidth) layout.full ?: page.fullWidth else (layout.columns ?: page.columns)[0]
        val key = "${column[1]}x${layout.h}"
        return if (large && le.cells.byKey(key + "L") != null) key + "L" else key
    }

    private data class Key(
        override val metricsId: String,
        val m: CellMetrics,
        val exact: Boolean,
    ) : CacheKey<Cell>
}

/** The width a value may take: the cell without its right inset on both sides. */
internal val Cell.valueRoom: Int get() = m.w - 2 * m.rightInset

/** Where the ink of a name ends, and of a second value that is set against the cell's edge. */
internal val Cell.inkRight: Int get() = m.w - m.rightInset

/**
 * How far left of [Cell.valueRight] Baseline's main of [m] px ends its advance box, and the safe
 * plan's: half the outline of Bold main value ([BoldStroke]), so its outlined ink ends where its
 * ink ends without bold; 0.0 at Off. Baseline's fit counts it as room the main takes.
 */
internal fun baselineMainInset(style: FieldStyle, m: Int): Double =
    BoldStroke.stroke(style.mainBold, m) / 2

/**
 * How many px Baseline's main of [m] px alone takes in the cell's value room beyond its
 * advances ([ValueRun.aloneSize]): its inset ([baselineMainInset]) and half its outline past
 * its advance box's left edge. Its outlined ink then reaches no further left than its ink may
 * without bold. 0.0 at Off.
 */
internal fun baselineMainReach(style: FieldStyle, m: Int): Double =
    baselineMainInset(style, m) + BoldStroke.stroke(style.mainBold, m) / 2

/** Where the advance box of Baseline's main of [m] px ends ([baselineMainInset]). */
internal fun Cell.baselineMainRight(style: FieldStyle, m: Int): Double {
    val inset = baselineMainInset(style, m)
    return if (inset == 0.0) valueRight else valueRight - inset
}
