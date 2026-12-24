package com.alex.karoo.doppio.kit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which views count as on the page: sizes are columns to rows of the 60 by 60 grid. */
class RidePageGridTest {
    /** A full page: one field across, then two pairs side by side. */
    private val full = RidePageGrid(
        listOf(60 to 20, 30 to 20, 30 to 20, 30 to 20, 30 to 20),
    )

    @Test
    fun aViewOfTheSizeOfAnOwnElementIsOnThePage() {
        assertTrue(full.shows(60 to 20, own = listOf(60 to 20)))
        assertTrue(full.shows(30 to 20, own = listOf(60 to 20, 30 to 20)))
    }

    @Test
    fun aFieldThePageDoesNotShowIsNotOnIt() {
        assertFalse(full.shows(60 to 20, own = emptyList()))
        assertFalse(RidePageGrid(emptyList()).shows(60 to 60, own = emptyList()))
    }

    @Test
    fun theSizeOfAnotherFieldsElementDoesNotCount() {
        assertFalse(full.shows(30 to 20, own = listOf(60 to 20)))
    }

    @Test
    fun onAFullPageOnlyTheSetSizeCounts() {
        assertFalse(full.shows(60 to 21, own = listOf(60 to 20)))
        assertFalse(full.shows(60 to 19, own = listOf(60 to 20)))
        assertFalse(full.shows(30 to 60, own = listOf(30 to 20)))
    }

    @Test
    fun theLastElementMayFillTheFreeRows() {
        // 45 rows are taken: the last field gets the other 15 as well.
        val short = RidePageGrid(listOf(60 to 15, 60 to 15, 60 to 15))
        assertTrue(short.shows(60 to 30, own = listOf(60 to 15)))
        assertTrue(short.shows(60 to 15, own = listOf(60 to 15)))
        assertFalse(short.shows(60 to 31, own = listOf(60 to 15)))
        assertFalse(short.shows(60 to 45, own = listOf(60 to 15)))
    }

    @Test
    fun oneFieldAloneMayFillThePage() {
        val alone = RidePageGrid(listOf(60 to 12))
        assertTrue(alone.shows(60 to 60, own = listOf(60 to 12)))
    }

    @Test
    fun twoSideBySideMayBothFillTheFreeRows() {
        val pair = RidePageGrid(listOf(60 to 30, 30 to 15, 30 to 15))
        assertTrue(pair.shows(30 to 30, own = listOf(30 to 15)))
    }

    @Test
    fun aHalfRowLeftAloneStillFindsItsView() {
        // 15 rows are free under the half row and all of them beside it.
        val half = RidePageGrid(listOf(60 to 30, 30 to 15))
        assertTrue(half.shows(30 to 30, own = listOf(30 to 15)))
    }

    @Test
    fun aPartOfARowCountsAsOne() {
        // 22 rows and a half are free, and on the second page 7 and a half are missing.
        val free = RidePageGrid(listOf(60 to 30, 30 to 15))
        assertTrue(free.shows(30 to 38, own = listOf(30 to 15)))
        assertFalse(free.shows(30 to 39, own = listOf(30 to 15)))
        val missing = RidePageGrid(listOf(60 to 60, 30 to 15))
        assertTrue(missing.shows(60 to 52, own = listOf(60 to 60)))
        assertFalse(missing.shows(60 to 51, own = listOf(60 to 60)))
    }

    @Test
    fun freeRowsNeverChangeTheColumns() {
        val short = RidePageGrid(listOf(60 to 15, 30 to 15, 30 to 15))
        assertFalse(short.shows(60 to 45, own = listOf(30 to 15)))
        assertFalse(short.shows(30 to 45, own = listOf(60 to 15)))
    }

    @Test
    fun onAPageThatAsksForTooMuchAnElementCanOnlyLose() {
        val over = RidePageGrid(listOf(60 to 40, 60 to 40))
        assertTrue(over.shows(60 to 40, own = listOf(60 to 40)))
        assertTrue(over.shows(60 to 20, own = listOf(60 to 40)))
        assertFalse(over.shows(60 to 19, own = listOf(60 to 40)))
        assertFalse(over.shows(60 to 41, own = listOf(60 to 40)))
    }

    @Test
    fun aViewOfAnotherPageThatFillsAPartOfTheFreeRowsIsNotOnThisOne() {
        // 15 rows are free here; the same field is 60 by 20 on a second page.
        val short = RidePageGrid(listOf(60 to 15, 60 to 15, 60 to 15))
        assertFalse(short.shows(60 to 20, own = listOf(60 to 15)))
    }

    @Test
    fun aMapTakesItsRowsAsAnyElementDoes() {
        // A page of a map and four fields, as the Karoo tells it: no row is free.
        val map = RidePageGrid(listOf(60 to 36, 30 to 12, 30 to 12, 30 to 12, 30 to 12))
        assertTrue(map.shows(30 to 12, own = listOf(30 to 12)))
        assertFalse(map.shows(30 to 15, own = listOf(30 to 12)))
        assertFalse(map.shows(30 to 48, own = listOf(30 to 12)))
    }

    @Test
    fun eachOfTwoUnevenColumnsGivesItsOwnFreeRows() {
        // 40 rows are free under the first field and 30 under the second.
        val uneven = RidePageGrid(listOf(30 to 20, 30 to 30))
        assertTrue(uneven.shows(30 to 60, own = listOf(30 to 20)))
        assertTrue(uneven.shows(30 to 60, own = listOf(30 to 30)))
        assertFalse(uneven.shows(30 to 45, own = listOf(30 to 20)))
    }

    @Test
    fun onAPageThatAsksForTooMuchAPartOfWhatIsMissingDoesNotCount() {
        val over = RidePageGrid(listOf(60 to 40, 60 to 40))
        assertFalse(over.shows(60 to 30, own = listOf(60 to 40)))
    }
}
