package com.alex.karoo.doppio.app.core.field.colour

import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The colours of a zone chip.
 *
 * - Shades: zone 1 is the lightest step towards [page], the top zone is [base] itself.
 * - One: [base] for every zone.
 * - Karoo: the Karoo's own zone colours, in both themes; which of the seven a rider with fewer
 *   zones sees is in the tokens. With more than seven zones the last colour repeats.
 *
 * [page] is the colour behind the field: white in the light theme, black in the dark one. A zone
 * number outside 1 to `of` takes the nearest zone's colour.
 */
internal class ZoneChipColours(
    private val mode: ZoneColours,
    private val base: Int,
    private val page: Int,
    tokens: FieldTokens,
) {
    private val karoo: List<Int> = tokens.colors.zones.colours.map(::argb)
    private val used: Map<String, List<Int>> = tokens.colors.zones.used
    private val edgeDarken: Double = tokens.proposal.zoneChip.edgeDarken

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
                mix(base, page, LIGHTEST * below)
            }
        }
    }

    /** The chip's edge: its fill, a little darker. */
    fun rim(n: Int, of: Int): Int = mix(fill(n, of), BLACK, edgeDarken)

    /** The chip's word and its meter bars. */
    fun ink(n: Int, of: Int): Int = inkOn(fill(n, of))

    private companion object {
        /** How far zone 1 goes from the base towards the page under Shades. */
        const val LIGHTEST = 0.72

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
internal fun contrast(a: Int, b: Int): Double {
    val x = luminance(a)
    val y = luminance(b)
    return (max(x, y) + 0.05) / (min(x, y) + 0.05)
}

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
