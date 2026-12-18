package com.alex.karoo.doppio.app.core.home

/**
 * The Home world's random numbers: whole numbers only, so this port and the design's engine draw
 * the very same numbers from the same seed. One mulberry32 generator per stream, each seeded by
 * MurmurHash3's finaliser of `seed xor (id * 0x9E3779B9)`.
 */
internal object WorldRandom {
    /** MurmurHash3's finaliser: neighbouring seeds give unrelated streams. */
    fun fmix32(h0: Int): Int {
        var h = h0
        h = h xor (h ushr 16)
        h *= 0x85ebca6b.toInt()
        h = h xor (h ushr 13)
        h *= 0xc2b2ae35.toInt()
        h = h xor (h ushr 16)
        return h
    }

    /** The stream [id] (1-based, in [HomeSpec.streams] order) of the world [seed]. */
    fun stream(seed: Int, id: Int): Stream {
        require(id > 0) { "a stream id from 1" }
        return Stream(fmix32(seed xor (id * 0x9e3779b9.toInt())))
    }

    /** A whole number in [0, n): `floor(u32 * n / 2^32)`. One draw, also when n is 0 or 1. */
    fun int(r: Stream, n: Int): Int {
        if (n <= 1) {
            r.next()
            return 0
        }
        return (((r.next().toLong() and 0xFFFFFFFFL) * n) ushr 32).toInt()
    }

    /** A whole number in [lo, hi], both included. */
    fun range(r: Stream, lo: Int, hi: Int): Int = lo + int(r, hi - lo + 1)

    /** True with odds [p1000] in a thousand. */
    fun chance(r: Stream, p1000: Int): Boolean = int(r, 1000) < p1000

    /** An index drawn by whole-number [weights]; -1 when every weight is 0. */
    fun weighted(r: Stream, weights: IntArray): Int {
        var sum = 0
        for (w in weights) sum += w
        if (sum <= 0) return -1
        var x = int(r, sum)
        for (i in weights.indices) {
            if (x < weights[i]) return i
            x -= weights[i]
        }
        return weights.size - 1
    }

    /** Fisher-Yates in place, from the last item down. */
    fun <T> shuffle(r: Stream, a: MutableList<T>) {
        for (i in a.size - 1 downTo 1) {
            val j = int(r, i + 1)
            val t = a[i]
            a[i] = a[j]
            a[j] = t
        }
    }

    /** mulberry32, kept in 32 bits. */
    class Stream(seed: Int) {
        private var s = seed

        /** The next 32 bits (read as unsigned by [int]). */
        fun next(): Int {
            s += 0x6d2b79f5
            var t = s
            t = (t xor (t ushr 15)) * (t or 1)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61))
            return t xor (t ushr 14)
        }
    }

    /**
     * A shuffled bag: every item once in a random order, then a fresh shuffle. A refill never
     * starts with the item the last bag ended on. Items are told apart by [same]: by value for
     * keys, by identity for entries that may repeat with the same content (a yard plant listed
     * twice), as the design's engine tells them apart.
     */
    class Bag<T : Any>(
        private val r: Stream,
        items: List<T>,
        private val same: (T, T) -> Boolean = { a, b -> a == b },
    ) {
        private val src = items.toList()
        private val cur = ArrayList<T>(src.size)
        private var i = 0
        private var last: T? = null

        val size: Int get() = src.size

        fun next(): T? {
            if (src.isEmpty()) return null
            if (i >= cur.size) refill()
            val v = cur[i++]
            last = v
            return v
        }

        private fun refill() {
            cur.clear()
            cur.addAll(src)
            shuffle(r, cur)
            i = 0
            val l = last
            if (cur.size > 1 && l != null && same(cur[0], l)) {
                val j = 1 + int(r, cur.size - 1)
                val t = cur[0]
                cur[0] = cur[j]
                cur[j] = t
            }
        }
    }
}
