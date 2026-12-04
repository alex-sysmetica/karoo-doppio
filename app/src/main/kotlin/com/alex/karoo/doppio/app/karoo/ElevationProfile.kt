package com.alex.karoo.doppio.app.karoo

/**
 * The elevation profile of a route, from the text the Karoo sends it in: pairs of the distance
 * along the route and the elevation there, encoded as a Google polyline at precision 1, so each
 * number is held in tenths of a metre. Pure Kotlin.
 */
object ElevationProfile {
    /**
     * The pairs of [polyline] as (distance, elevation), both in m, sorted by distance. `null`, an
     * empty text and a text that is not a whole polyline of pairs give an empty list: a route
     * without a profile.
     */
    fun decode(polyline: String?): List<Pair<Double, Double>> {
        if (polyline.isNullOrEmpty()) return emptyList()
        val numbers = numbers(polyline) ?: return emptyList()
        if (numbers.size % 2 != 0) return emptyList()
        var distance = 0L
        var elevation = 0L
        val pairs = ArrayList<Pair<Double, Double>>(numbers.size / 2)
        for (k in numbers.indices step 2) {
            // Each pair holds the change since the pair before it.
            distance += numbers[k]
            elevation += numbers[k + 1]
            pairs += distance / PER_METRE to elevation / PER_METRE
        }
        return pairs.sortedBy { it.first }
    }

    /** The signed whole numbers of [text], in order. `null` when the text is not well formed. */
    private fun numbers(text: String): List<Long>? {
        val numbers = ArrayList<Long>()
        var value = 0L
        var shift = 0
        for (char in text) {
            val chunk = char.code - CHUNK_OFFSET
            if (chunk !in 0..MAX_CHUNK || shift > MAX_SHIFT) return null
            value = value or ((chunk and CHUNK_BITS).toLong() shl shift)
            shift += BITS_PER_CHUNK
            if (chunk and MORE_FOLLOWS == 0) {
                // The lowest bit carries the sign, the rest the size.
                numbers += if (value and 1L == 0L) value shr 1 else (value shr 1).inv()
                value = 0L
                shift = 0
            }
        }
        // A text that stops inside a number is cut short.
        return numbers.takeIf { shift == 0 }
    }

    /** Precision 1: one tenth of a metre. */
    private const val PER_METRE = 10.0

    // The polyline's own encoding: five bits per character, 63 added to each, and a sixth bit
    // that says another character of the same number follows.
    private const val CHUNK_OFFSET = 63
    private const val BITS_PER_CHUNK = 5
    private const val CHUNK_BITS = 0x1f
    private const val MORE_FOLLOWS = 0x20
    private const val MAX_CHUNK = 0x3f

    /**
     * The shift of a number's seventh character, its last: 35 bits are far more than a route
     * needs, and a longer number is no number the Karoo sends.
     */
    private const val MAX_SHIFT = 30
}
