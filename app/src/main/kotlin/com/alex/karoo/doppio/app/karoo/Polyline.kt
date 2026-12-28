package com.alex.karoo.doppio.app.karoo

/** Google's polyline encoding, the text the Karoo sends a route's lines in. Pure Kotlin. */
internal object Polyline {
    /**
     * The pairs of [text], in its order, each number divided by [perUnit]. `null`, an empty text
     * and a text that is not a whole polyline of pairs give an empty list.
     */
    fun pairs(text: String?, perUnit: Double): List<Pair<Double, Double>> {
        if (text.isNullOrEmpty()) return emptyList()
        val numbers = numbers(text) ?: return emptyList()
        if (numbers.size % 2 != 0) return emptyList()
        var first = 0L
        var second = 0L
        val pairs = ArrayList<Pair<Double, Double>>(numbers.size / 2)
        for (k in numbers.indices step 2) {
            // Each pair holds the change since the pair before it.
            first += numbers[k]
            second += numbers[k + 1]
            pairs += first / perUnit to second / perUnit
        }
        return pairs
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
