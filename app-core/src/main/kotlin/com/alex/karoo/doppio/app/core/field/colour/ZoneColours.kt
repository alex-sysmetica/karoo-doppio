package com.alex.karoo.doppio.app.core.field.colour

import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.math.JsMath
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The colours of a zone, on a chip and in a zone bar.
 *
 * - Shades: zone 1 is the nearest step to [page], the top zone is the colour itself or a darker
 *   one ([top]). Where zone 1 starts depends on the page and on the colour ([start], KE-206).
 * - One: the colour of the top zone for every zone.
 * - Karoo: the Karoo's own zone colours, in both themes; which of the seven a rider with fewer
 *   zones sees is in the tokens. With more than seven zones the last colour repeats.
 *
 * The word of a zone is black. With [lastZones] it is white in the last zones, those the Karoo has
 * in red and purple, so that they stand out whatever the colours: 6 and 7 of the seven of power, 5
 * of the five of heart rate ([isLast], KE-206). Where white does not read there, all zones of the
 * colour are darker, by as little as it takes ([top]).
 *
 * [page] is the colour behind the field: white in the light theme, black in the dark one. In a
 * drawer, whose dark blue or purple is [drawer], it is black too. But the ground is a little
 * brighter there, and so is what has to stand out from it: zone 1, a zone still to come and what is
 * still to come of the rider's own (KE-230). A zone number outside 1 to `of` takes the nearest
 * zone's colour. [grey] is the theme's grey, that of a zone still to come: zones that start from it
 * need a start of their own on white.
 *
 * A search for a shade asks for dozens of contrasts, and a field paints the same zones every
 * second. So nothing is searched for before it is asked, and the last answers are kept ([Kept]):
 * a palette may be used by several threads (KE-224).
 */
internal class ZoneChipColours(
    private val mode: ZoneColours,
    base: Int,
    private val page: Int,
    private val grey: Int,
    private val lastZones: Boolean,
    tokens: FieldTokens,
    private val drawer: Int? = null,
) {
    private val karoo: List<Int> = tokens.colors.zones.colours.map(::argb)
    private val used: Map<String, List<Int>> = tokens.colors.zones.used
    private val edgeDarken: Double = tokens.proposal.zoneChip.edgeDarken

    /** The rider's colour; for black on white a dark grey, on which a black word reads. */
    private val base: Int = if (page == WHITE && base == BLACK) NOIR_ON_WHITE else base

    /** [base] on black, as dark as the white word of the last zones needs it. */
    private val topOnBlack: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (page == BLACK && lastZones) darkened(WHITE_ON_BLACK) { it } else this.base
    }

    /** How much of the top zone is in zone 1 under Shades. */
    private val start: Double by lazy(LazyThreadSafetyMode.PUBLICATION) {
        when {
            page == WHITE -> startOnWhite()
            drawer != null -> max(startOnBlack(), START_IN_DRAWER)
            else -> startOnBlack()
        }
    }

    /** The answer [colour] of a search for zone [n] of [of]. */
    private class Kept(val n: Int, val of: Int, val colour: Int)

    /** The last two of each: a Trio can have the zones of heart rate and those of power. */
    private val lastTops = AtomicReference(emptyList<Kept>())
    private val lastRests = AtomicReference(emptyList<Kept>())

    /** The answer here that is of zone [n] of [of], else what [search] finds, kept from now. */
    private inline fun AtomicReference<List<Kept>>.of(n: Int, of: Int, search: () -> Int): Int {
        val kept = get()
        kept.firstOrNull { it.n == n && it.of == of }?.let { return it.colour }
        return search().also { set(listOf(Kept(n, of, it)) + kept.take(1)) }
    }

    fun fill(n: Int, of: Int): Int {
        val zone = n.coerceIn(1, max(1, of))
        return when (mode) {
            ZoneColours.KAROO -> karoo[place(zone, of)]
            ZoneColours.ONE -> top(of)
            ZoneColours.SHADES -> shade(top(of), zone, of)
        }
    }

    /** Where zone [n] is among the Karoo's seven colours. */
    private fun place(n: Int, of: Int): Int {
        val places = used[of.toString()] ?: used.getValue(ALL_ZONES)
        return places[n.coerceIn(1, places.size) - 1]
    }

    /** Whether [n] is one of the last zones, whose word is white. */
    private fun isLast(n: Int, of: Int): Boolean =
        lastZones && place(n, of) >= FIRST_OF_THE_LAST

    /**
     * The colour of the top zone of [of]. On black it is the brightest one, on white the first of
     * the last zones is paler: that one decides. A single zone is none of the last.
     */
    private fun top(of: Int): Int = lastTops.of(n = of, of) { findTop(of) }

    private fun findTop(of: Int): Int {
        val first = (1..max(1, of)).firstOrNull { isLast(it, of) }
        return when {
            first == null -> base
            page == BLACK -> topOnBlack
            mode == ZoneColours.ONE -> darkened(WHITE_ON_WHITE) { it }
            else -> darkened(WHITE_ON_WHITE) { shade(it, first, of) }
        }
    }

    /** The shade of [zone] where the top zone is [top], and zone 1 has [from] of it. */
    private fun shade(top: Int, zone: Int, of: Int, from: Double = start): Int {
        val below = if (of > 1) (of - zone).toDouble() / (of - 1) else 0.0
        return mix(top, page, (1 - from) * below)
    }

    /** [base] with the least black, in percent, that lets white read on its [zone]. */
    private fun darkened(reads: Double, zone: (Int) -> Int): Int {
        fun dark(percent: Int) = mix(base, BLACK, percent / 100.0)
        var least = 0
        var most = if (contrast(zone(base), WHITE) >= reads) 0 else 100
        while (least < most) {
            val middle = (least + most) / 2
            if (contrast(zone(dark(middle)), WHITE) >= reads) most = middle else least = middle + 1
        }
        return dark(least)
    }

    /** The chip's edge: its fill, a little darker. */
    fun rim(n: Int, of: Int): Int = mix(fill(n, of), BLACK, edgeDarken)

    /** The chip's word, and the number in a bar. */
    fun ink(n: Int, of: Int): Int = if (isLast(n, of)) WHITE else BLACK

    /**
     * The main value in the colour of zone [n] (KE-228). A big number needs more contrast with the
     * page than a part of a bar: under Shades zone 1 starts nearer to the colour itself, and of the
     * Karoo's colours the pale ones are deeper on white, the dark ones brighter on black. None has
     * black in it, which would turn the yellow into an olive.
     */
    fun main(n: Int, of: Int): Int {
        val zone = n.coerceIn(1, max(1, of))
        val white = page == WHITE
        return when (mode) {
            ZoneColours.KAROO -> (if (white) MAIN_ON_WHITE else MAIN_ON_BLACK)[place(zone, of)]
            ZoneColours.ONE -> top(of)
            ZoneColours.SHADES -> {
                val least = when {
                    white -> MAIN_START_ON_WHITE
                    drawer != null -> MAIN_START_IN_DRAWER
                    else -> MAIN_START_ON_BLACK
                }
                shade(top(of), zone, of, max(start, least))
            }
        }
    }

    /** A zone still to come: a grey between the page and every fill (KE-206). */
    val off: Int = when {
        page == WHITE -> OFF_ON_WHITE
        // Of the drawer's own hue: a plain grey looks brown on the blue.
        drawer != null -> mix(drawer, GREY_IN_DRAWER, GREY_OVER_DRAWER)
        else -> OFF_ON_BLACK
    }

    /**
     * What is still to come of zone [n]: its fill, dimmed towards the page until the two can be
     * told apart, as far as the number still reads on both and the zone stays apart from the page.
     * Where no shade does all of it, the number gives way on black, and on white the pale rest. A
     * white number on white stands on the pale rest too: it has steps of its own.
     */
    fun rest(n: Int, of: Int): Int = lastRests.of(n, of) { findRest(n, of) }

    private fun findRest(n: Int, of: Int): Int {
        val behind = drawer ?: page
        val fill = fill(n, of)
        val fills = luminance(fill)
        val ink = ink(n, of)
        val inks = luminance(ink)
        val pages = luminance(behind)
        val fromPage = when {
            page == WHITE -> REST_FROM_WHITE
            drawer != null -> REST_FROM_DRAWER
            else -> REST_FROM_BLACK
        }
        val shades = (MOST_IN_REST downTo LEAST_IN_REST).asSequence()
            .map { mix(behind, fill, it / 100.0) }.map { it to luminance(it) }
        val steps = if (page == WHITE && ink == WHITE) REST_STEPS + REST_PALE_STEPS else REST_STEPS
        for ((apart, reads) in steps) {
            shades.takeWhile { (_, y) -> ratio(inks, y) >= reads && ratio(y, pages) >= fromPage }
                .firstOrNull { (_, y) -> ratio(fills, y) >= apart }
                ?.let { return it.first }
        }
        val least = mix(behind, fill, LEAST_IN_REST / 100.0)
        if (page == WHITE) return least
        val some = shades.firstOrNull { (_, y) -> ratio(fills, y) >= REST_LEAST_APART }
        return some?.first ?: least
    }

    private fun startOnWhite(): Double = when (base) {
        grey -> GREY_ON_WHITE
        NOIR_ON_WHITE -> NOIR_START_ON_WHITE
        else -> ON_WHITE
    }

    /**
     * On black zone 1 is as bright as its black label needs. A dark colour would need so much of
     * itself that its zones looked alike: it starts lower, and its label reads less well.
     */
    private fun startOnBlack(): Double {
        val needed = (LEAST_ON_BLACK..100).firstOrNull { percent ->
            contrast(mix(page, topOnBlack, percent / 100.0), BLACK) >= LABEL_READS
        } ?: 100
        return (if (needed > MOST_ON_BLACK) DARK_ON_BLACK else needed) / 100.0
    }

    private companion object {
        /** Zone 1 on white. */
        const val ON_WHITE = 0.28

        /** Zone 1 of the grey on white: paler, it would look like a zone still to come. */
        const val GREY_ON_WHITE = 0.8

        /** The top zone of Noir on white, and how much of it is in zone 1. */
        const val NOIR_ON_WHITE = 0xFF5C5C5C.toInt()
        const val NOIR_START_ON_WHITE = 0.44

        /** The Karoo's red, the sixth of its seven colours, and what comes after it. */
        const val FIRST_OF_THE_LAST = 5

        /**
         * The least contrast of a white word with its zone. More on white, where the rest of the
         * rider's zone is paler than the zone and the number stands on both.
         */
        const val WHITE_ON_BLACK = 2.6
        const val WHITE_ON_WHITE = 3.1

        /** The main value in the Karoo's seven colours, and how much of a colour is in zone 1. */
        val MAIN_ON_WHITE = listOf(
            "#45D79C", "#00B284", "#EBC400", "#F98158", "#FE581F", "#D60404", "#B700A2",
        ).map(::argb)
        val MAIN_ON_BLACK = listOf(
            "#60EEB2", "#00B988", "#FFF500", "#FB8C65", "#FE581F", "#E21A1A", "#C41FB0",
        ).map(::argb)
        const val MAIN_START_ON_WHITE = 0.5
        const val MAIN_START_ON_BLACK = 0.75
        const val MAIN_START_IN_DRAWER = 0.9

        /** Zone 1 on black, in percent: the least, and the most a colour may ask for. */
        const val LEAST_ON_BLACK = 60
        const val MOST_ON_BLACK = 75

        /** Zone 1 on black of a colour that would ask for more: Cobalt, Lavender and others. */
        const val DARK_ON_BLACK = 67

        /** Zone 1 in a drawer has at least this much of the colour. */
        const val START_IN_DRAWER = 0.8

        /** The contrast of a label that reads well. */
        const val LABEL_READS = 4.5

        /** A zone still to come (KE-206). */
        const val OFF_ON_WHITE = 0xFFD2D2D2.toInt()
        const val OFF_ON_BLACK = 0xFF3D3D3D.toInt()

        /** The same in a drawer: this grey, and how much of it is over the drawer's ground. */
        const val GREY_IN_DRAWER = 0xFF858585.toInt()
        const val GREY_OVER_DRAWER = 0.4

        /** How much of a zone's fill is in its rest, in percent: from the most down. */
        const val MOST_IN_REST = 95
        const val LEAST_IN_REST = 20

        /** The contrast of the fill with the rest, and that of the number on it: the first wins. */
        val REST_STEPS = listOf(1.6 to 3.0, 1.35 to 2.7)

        /** The next steps of a white number on white. */
        val REST_PALE_STEPS = listOf(1.5 to 2.0, 1.4 to 2.0)

        /** The contrast of the fill with the rest where the number cannot read on it. */
        const val REST_LEAST_APART = 1.3

        /** The least contrast of the rest with the page. */
        const val REST_FROM_BLACK = 2.3
        const val REST_FROM_DRAWER = 1.9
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
