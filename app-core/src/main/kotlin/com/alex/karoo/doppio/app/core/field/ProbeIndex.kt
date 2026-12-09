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
            val secondAt = HashMap<IconId?, Int>()
            val setMain = IntArray(sets.size)
            val setSecond = IntArray(sets.size)
            sets.forEachIndexed { i, set ->
                setMain[i] = mainAt.getOrPut(set.mainIcons) {
                    mains += set.mainIcons
                    mains.size - 1
                }
                setSecond[i] = secondAt.getOrPut(set.secondIcon) {
                    seconds += set.secondIcon
                    seconds.size - 1
                }
            }
            return ProbeIndex(mains, seconds, setMain, setSecond)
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
