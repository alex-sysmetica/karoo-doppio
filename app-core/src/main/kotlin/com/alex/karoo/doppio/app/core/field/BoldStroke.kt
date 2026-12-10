package com.alex.karoo.doppio.app.core.field

/**
 * How much heavier Bold main value and Bold second value draw a value: an outline round each of
 * its glyphs, drawn with the glyph (see [DrawOp.Glyph.stroke]). The outline is a share of the
 * font size wide, by step: 0 (Off) to [MAX], at every size.
 *
 * An outline [stroke] px wide grows a glyph's ink by half of it on every side; a squeezed
 * glyph's ink grows by half of it times its `scaleY` above and below. Advances do not change.
 *
 * Where the layouts put a bold value:
 *
 * - The rectangles of '.' and ':' and the compact slash grow with the digits' outline.
 * - Baseline keeps the room between the main's advance box and its second value's: the
 *   outlines take from the clear ink between them. Its main, alone or with its second value,
 *   ends its advance box half its outline in from the cell's, so its outlined ink ends where its
 *   ink ends without bold.
 * - Header ends its main's advance box at the cell's, and works out its gaps and clears on the
 *   outlined ink of both values.
 * - A main alone in its room, in either layout, gives way a px at a time until its outlined ink
 *   reaches no further left than its ink may without bold. The wind dial and the gear ladder
 *   keep their clears from the outlined ink.
 */
object BoldStroke {
    /** The highest step. */
    const val MAX = 3

    /**
     * The outline's width as a share of the font size, by step. SemiBold's stems are about 4 %
     * wider than Regular's.
     */
    val SHARE: List<Double> = listOf(0.0, 0.01, 0.02, 0.03)

    /**
     * The width in px of the outline at [step], 0 to [MAX], for a value of [sizePx] px. It is
     * exactly 0.0 at step 0, so a term added at Off changes nothing.
     */
    fun stroke(step: Int, sizePx: Int): Double {
        require(step in 0..MAX) { "BoldStroke: step $step is not 0 to $MAX" }
        return SHARE[step] * sizePx
    }
}
