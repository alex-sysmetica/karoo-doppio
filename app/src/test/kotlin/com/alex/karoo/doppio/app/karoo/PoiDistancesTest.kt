package com.alex.karoo.doppio.app.karoo

import org.junit.Assert.assertEquals
import org.junit.Test

/** The POIs of a route as one flat, sorted list of distances. */
class PoiDistancesTest {
    @Test
    fun everyDistanceOfEveryPoiInOneSortedList() {
        val pois = listOf(listOf(32_600.0), listOf(15_000.0), listOf(71_250.5))

        assertEquals(listOf(15_000.0, 32_600.0, 71_250.5), PoiDistances.along(pois))
    }

    /** A route that passes one POI twice, as an out-and-back does, lists it twice. */
    @Test
    fun aPoiTheRoutePassesTwiceIsThereTwice() {
        val pois = listOf(listOf(12_000.0, 58_000.0), listOf(30_000.0), listOf(12_000.0))

        assertEquals(
            listOf(12_000.0, 12_000.0, 30_000.0, 58_000.0),
            PoiDistances.along(pois),
        )
    }

    @Test
    fun noPoiAndPoisWithoutADistanceGiveNothing() {
        assertEquals(emptyList<Double>(), PoiDistances.along(emptyList()))
        assertEquals(emptyList<Double>(), PoiDistances.along(listOf(emptyList(), emptyList())))
    }

    @Test
    fun aDistanceThatIsNoNumberIsLeftOut() {
        val pois = listOf(listOf(Double.NaN, 5_000.0), listOf(Double.POSITIVE_INFINITY))

        assertEquals(listOf(5_000.0), PoiDistances.along(pois))
    }
}
