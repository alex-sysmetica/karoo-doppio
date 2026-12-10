package com.alex.karoo.doppio.app.core.field

/**
 * How much heavier Bold main value and Bold second value draw a value: an outline round each of
 * its glyphs, drawn with the glyph (see [DrawOp.Glyph.stroke]). The outline is a share of the
 * font size wide, by step: 0 (Off) to [MAX].
 *
 * An outline [stroke] px wide grows a glyph's ink by half of it on every side; a squeezed
 * glyph's ink grows by half of it times its `scaleY` above and below. Advances do not change.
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
     * The width in px of the outline at [step], 0 to [MAX], for a value of [sizePx] px, at most
     * [capPx] where there is one. It is exactly 0.0 at step 0, so a term added at Off changes
     * nothing.
     */
    fun stroke(step: Int, sizePx: Int, capPx: Double? = null): Double {
        require(step in 0..MAX) { "BoldStroke: step $step is not 0 to $MAX" }
        val share = SHARE[step] * sizePx
        return if (capPx == null || share <= capPx) share else capPx
    }
}

/**
 * How a bold value is laid out where more than one way is still on trial. Every way lays out a
 * value without bold exactly as before: each only says what an outline changes. The rider's
 * rules give [DEFAULT]; the field app's lab tries the others ([SecondaryRules.boldLook]).
 *
 * - [heavyMarks]: the rectangles of '.' and ':' and the compact slash grow with the digits'
 *   outline. Off, they stay as they are drawn without bold.
 * - [gapKeepsInk]: Baseline's room between the main and its second value grows by half of
 *   each value's outline, so the clear ink between them stays as without bold. Off, the room
 *   between their advance boxes stays, and the outlines take from the clear ink.
 * - [capPx]: the widest outline in px, so the largest values do not grow heavier than a
 *   smaller one; `null` for none. Every outline the layouts draw or count is [stroke]'s.
 * - [headerPlace]: where Header places its values under bold ([HeaderPlace]).
 * - [baselineMainAtInk]: Baseline's main, alone or with its second value, and the safe plan's
 *   main end their advance box half the main's outline left of the cell's, so the outlined
 *   ink ends where the ink ends without bold. Off, the box stays and the outline reaches half
 *   of itself past it.
 */
data class BoldLook(
    val heavyMarks: Boolean,
    val gapKeepsInk: Boolean,
    val capPx: Double?,
    val headerPlace: HeaderPlace,
    val baselineMainAtInk: Boolean,
) {
    init {
        require(capPx == null || capPx >= 0.0) { "BoldLook: the cap $capPx is below 0" }
    }

    /** The outline at [step] for a value of [sizePx] px, at most [capPx] ([BoldStroke]). */
    fun stroke(step: Int, sizePx: Int): Double = BoldStroke.stroke(step, sizePx, capPx)

    companion object {
        /** The look the rider's rules use until one is chosen. */
        val DEFAULT = BoldLook(
            heavyMarks = true,
            gapKeepsInk = false,
            capPx = null,
            headerPlace = HeaderPlace.BALANCE,
            baselineMainAtInk = false,
        )
    }
}

/**
 * Where Header places its values under bold. The values are drawn with their outlines in each.
 *
 * - [PREVIEW]: as without bold, the outlines left out of every row probe and every clear, and
 *   the second value set by its ink without the outline: as the setup's previews drew bold
 *   before it was laid out.
 * - [BALANCE]: the rows are probed and the clears worked out on the outlined ink, so the gaps
 *   between the name, the second value and the main stay even, and the second value's outlined
 *   ink ends at the cell's edge.
 * - [INK_EDGE]: as [BALANCE], and the main moves left by half its outline, so its outlined ink
 *   ends where its ink ends without bold.
 */
enum class HeaderPlace { PREVIEW, BALANCE, INK_EDGE }
