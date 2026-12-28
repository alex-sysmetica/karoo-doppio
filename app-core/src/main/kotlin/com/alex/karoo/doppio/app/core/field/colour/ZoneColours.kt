package com.alex.karoo.doppio.app.core.field.colour

import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The colours of a zone, on a chip and in a zone bar.
 *
 * - Shades: zone 1 is the nearest step to [page], the top zone is [base] itself. Where zone 1
 *   starts depends on the page and on [base] ([start], KE-206).
 * - One: [base] for every zone.
 * - Karoo: the Karoo's own zone colours, in both themes; which of the seven a rider with fewer
 *   zones sees is in the tokens. With more than seven zones the last colour repeats.
 *
 * [page] is the colour behind the field: white in the light theme, black in the dark one. A zone
 * number outside 1 to `of` takes the nearest zone's colour. [grey] is the theme's grey, that of a
 * zone still to come: zones that start from it need a start of their own on white.
 */
internal class ZoneChipColours(
    private val mode: ZoneColours,
    private val base: Int,
    private val page: Int,
    private val grey: Int,
    tokens: FieldTokens,
) {
    private val karoo: List<Int> = tokens.colors.zones.colours.map(::argb)
    private val used: Map<String, List<Int>> = tokens.colors.zones.used
    private val edgeDarken: Double = tokens.proposal.zoneChip.edgeDarken

    /** How much of [base] is in zone 1 under Shades. */
    private val start: Double = if (page == WHITE) startOnWhite() else startOnBlack()

    /** Under Shades and One every label is black, but on a colour that is nearly black itself. */
    private val blackReads: Boolean = contrast(base, BLACK) >= DARKEST_FOR_BLACK

    fun fill(n: Int, of: Int): Int {
        val zone = n.coerceIn(1, max(1, of))
        return when (mode) {
            ZoneColours.KAROO -> {
                val places = used[of.toString()] ?: used.getValue(ALL_ZONES)
                karoo[places[min(zone, places.size) - 1]]
            }
            ZoneColours.ONE -> base
            ZoneColours.SHADES -> {
                val below = if (of > 1) (of - zone).toDouble() / (of - 1) else 0.0
                mix(base, page, (1 - start) * below)
            }
        }
    }

    /** The chip's edge: its fill, a little darker. */
    fun rim(n: Int, of: Int): Int = mix(fill(n, of), BLACK, edgeDarken)

    /** The chip's word, and the number in a bar. */
    fun ink(n: Int, of: Int): Int =
        if (mode != ZoneColours.KAROO && blackReads) BLACK else inkOn(fill(n, of))

    /** A zone still to come: a grey between the page and every fill (KE-206). */
    val off: Int = if (page == WHITE) OFF_ON_WHITE else OFF_ON_BLACK

    /** The edge round the rider's zone in a bar. On black the zone stands out without one. */
    fun edge(n: Int, of: Int): Int = if (page == WHITE) rim(n, of) else TRANSPARENT

    /**
     * What is still to come of zone [n]: its fill, dimmed towards the page until the two can be
     * told apart, as far as the number still reads on both and the zone stays apart from the page.
     * Where no shade does all of it, the number gives way on black, and on white the pale rest.
     */
    fun rest(n: Int, of: Int): Int {
        val fill = fill(n, of)
        val fills = luminance(fill)
        val inks = luminance(ink(n, of))
        val pages = luminance(page)
        val fromPage = if (page == WHITE) REST_FROM_WHITE else REST_FROM_BLACK
        val shades = (MOST_IN_REST downTo LEAST_IN_REST).asSequence()
            .map { mix(page, fill, it / 100.0) }.map { it to luminance(it) }
        for ((apart, reads) in REST_STEPS) {
            shades.takeWhile { (_, y) -> ratio(inks, y) >= reads && ratio(y, pages) >= fromPage }
                .firstOrNull { (_, y) -> ratio(fills, y) >= apart }
                ?.let { return it.first }
        }
        val least = mix(page, fill, LEAST_IN_REST / 100.0)
        if (page == WHITE) return least
        val some = shades.firstOrNull { (_, y) -> ratio(fills, y) >= REST_LEAST_APART }
        return some?.first ?: least
    }

    private fun startOnWhite(): Double = if (base == grey) GREY_ON_WHITE else ON_WHITE

    /**
     * On black zone 1 is as bright as its black label needs. A dark colour would need so much of
     * itself that its zones looked alike: it starts lower, and its label reads less well.
     */
    private fun startOnBlack(): Double {
        val needed = (LEAST_ON_BLACK..100).firstOrNull { percent ->
            contrast(mix(page, base, percent / 100.0), BLACK) >= LABEL_READS
        } ?: 100
        return (if (needed > MOST_ON_BLACK) DARK_ON_BLACK else needed) / 100.0
    }

    private companion object {
        /** Zone 1 on white. */
        const val ON_WHITE = 0.28

        /** Zone 1 of the grey on white: paler, it would look like a zone still to come. */
        const val GREY_ON_WHITE = 0.8

        /** Zone 1 on black, in percent: the least, and the most a colour may ask for. */
        const val LEAST_ON_BLACK = 60
        const val MOST_ON_BLACK = 75

        /** Zone 1 on black of a colour that would ask for more: Cobalt, Lavender and others. */
        const val DARK_ON_BLACK = 67

        /** The contrast of a label that reads well. */
        const val LABEL_READS = 4.5

        /** The least contrast between black and a colour that still takes black labels. */
        const val DARKEST_FOR_BLACK = 2.9

        /** A zone still to come, and none (KE-206). */
        const val OFF_ON_WHITE = 0xFFD2D2D2.toInt()
        const val OFF_ON_BLACK = 0xFF3D3D3D.toInt()
        const val TRANSPARENT = 0

        /** How much of a zone's fill is in its rest, in percent: from the most down. */
        const val MOST_IN_REST = 95
        const val LEAST_IN_REST = 20

        /** The contrast of the fill with the rest, and that of the number on it: the first wins. */
        val REST_STEPS = listOf(1.6 to 3.0, 1.35 to 2.7)

        /** The contrast of the fill with the rest where the number cannot read on it. */
        const val REST_LEAST_APART = 1.3

        /** The least contrast of the rest with the page. */
        const val REST_FROM_BLACK = 2.3
        const val REST_FROM_WHITE = 1.12

        /** The entry of a rider with all seven of the Karoo's zones. */
        const val ALL_ZONES = "7"
    }
}

internal const val BLACK: Int = 0xFF000000.toInt()
internal const val WHITE: Int = 0xFFFFFFFF.toInt()

/** "#RRGGBB" as an opaque ARGB colour. */
internal fun argb(hex: String): Int = BLACK or hex.removePrefix("#").toInt(16)

/** [from] moved towards [to] by [share] (0 to 1), channel by channel. Both are opaque. */
internal fun mix(from: Int, to: Int, share: Double): Int =
    CHANNELS.fold(BLACK) { colour, shift ->
        val a = channel(from, shift)
        val b = channel(to, shift)
        colour or (JsMath.round(a + (b - a) * share).coerceIn(0, 255) shl shift)
    }

/** The contrast ratio of two colours, 1 to 21, as WCAG has it. */
internal fun contrast(a: Int, b: Int): Double = ratio(luminance(a), luminance(b))

/** The same of two luminances. */
private fun ratio(x: Double, y: Double): Double = (max(x, y) + 0.05) / (min(x, y) + 0.05)

/** Black or white, whichever reads better on [fill]. */
internal fun inkOn(fill: Int): Int =
    if (contrast(fill, BLACK) >= contrast(fill, WHITE)) BLACK else WHITE

private val CHANNELS = listOf(16, 8, 0)

private fun channel(colour: Int, shift: Int): Int = (colour shr shift) and 0xFF

private fun luminance(colour: Int): Double {
    val (r, g, b) = CHANNELS.map { shift ->
        val v = channel(colour, shift) / 255.0
        if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}
