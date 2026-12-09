package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId

/**
 * [SameProbeSets] as its distinct main icon lists and distinct second icons (`null`, none, among
 * them), and each set as the index of one of each: the table names the same few dozen lists and
 * ids thousands of times.
 */
internal class ProbeIndex(
    val mains: List<List<IconId>>,
    val seconds: List<IconId?>,
    val setMain: IntArray,
    val setSecond: IntArray,
) {
    companion object {
        fun of(sets: List<ProbeSet>): ProbeIndex {
            val mains = ArrayList<List<IconId>>()
            val seconds = ArrayList<IconId?>()
            val mainAt = HashMap<List<IconId>, Int>()
            val secondAt = HashMap<String?, Int>()
            val setMain = IntArray(sets.size)
            val setSecond = IntArray(sets.size)
            // The table lists each main list beside every second icon in a row: the last one
            // found is the next one's, mostly.
            var last: List<IconId>? = null
            var lastAt = -1
            for (i in sets.indices) {
                val set = sets[i]
                val main = set.mainIcons
                if (last == null || !sameIds(main, last)) {
                    lastAt = mainAt.getOrPut(main) {
                        mains += main
                        mains.size - 1
                    }
                    last = main
                }
                setMain[i] = lastAt
                val second = set.secondIcon
                setSecond[i] = secondAt.getOrPut(second?.value) {
                    seconds += second
                    seconds.size - 1
                }
            }
            return ProbeIndex(mains, seconds, setMain, setSecond)
        }

        /** Whether [a] and [b] name the same ids in order, without an iterator. */
        private fun sameIds(a: List<IconId>, b: List<IconId>): Boolean {
            if (a.size != b.size) return false
            for (i in a.indices) if (a[i] != b[i]) return false
            return true
        }
    }
}

/**
 * Probe sets as a style places them, read by their [index] and [place]: what each id draws under
 * the style. [SameProbeSets.sets] is every set placed, for the tests and the full search.
 */
internal interface IndexedProbeSets : SameProbeSets {
    val index: ProbeIndex

    fun place(id: IconId): IconId
}
