package com.alex.karoo.doppio.app.karoo

import org.junit.Assert.assertEquals
import org.junit.Test

/** The route's elevation profile from the Karoo's polyline at precision 1, on the JVM. */
class ElevationProfileTest {
    /** Four points of a route, written with an encoder of their own. */
    @Test
    fun aKnownPolylineGivesItsPairsAtATenthOfAMetre() {
        assertEquals(
            listOf(0.0 to 120.3, 100.5 to 125.0, 250.0 to 118.7, 1_250.2 to 131.4),
            ElevationProfile.decode("?ejAy}@}Am|A|BcpR}F"),
        )
    }

    /**
     * Google's own example polyline, at precision 5 the points (38.5, -120.2), (40.7, -120.95)
     * and (43.252, -126.453). At precision 1 each number is ten thousand times that.
     */
    @Test
    fun googlesExampleDecodesAtPrecisionOne() {
        assertEquals(
            listOf(385_000.0 to -1_202_000.0, 407_000.0 to -1_209_500.0, 432_520.0 to -1_264_530.0),
            ElevationProfile.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@"),
        )
    }

    @Test
    fun nullAndAnEmptyTextGiveNoProfile() {
        assertEquals(emptyList<Pair<Double, Double>>(), ElevationProfile.decode(null))
        assertEquals(emptyList<Pair<Double, Double>>(), ElevationProfile.decode(""))
    }

    /** The pairs (200, 5), (100, 6) and (150, -2.5), in the order the text holds them. */
    @Test
    fun thePairsComeOutSortedByDistance() {
        assertEquals(
            listOf(100.0 to 6.0, 150.0 to -2.5, 200.0 to 5.0),
            ElevationProfile.decode("_|BcBn}@Sg^hD"),
        )
    }

    /** No part of a text that is not a whole polyline of pairs is used. */
    @Test
    fun aTextThatIsNotAWholePolylineOfPairsGivesNoProfile() {
        val none = emptyList<Pair<Double, Double>>()
        // Four whole pairs, then a number cut short.
        assertEquals(none, ElevationProfile.decode("?ejAy}@}Am|A|BcpR}F~"))
        // One number without its pair.
        assertEquals(none, ElevationProfile.decode("?"))
        // A character no polyline holds.
        assertEquals(none, ElevationProfile.decode("?ejA y}@}A"))
        // A pair whose second number is longer than any route needs.
        assertEquals(none, ElevationProfile.decode("?~~~~~~~~~~~~?"))
    }
}
