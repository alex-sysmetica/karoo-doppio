package com.alex.karoo.doppio.app.karoo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where the way back meets the route, on routes along the equator: 0.01 degrees are 1,112 m. */
class RejoinPointTest {
    /** 20 km straight east, as the Karoo would count them. */
    private val east = encode(0.0 to 0.0, 0.0 to 0.05, 0.0 to 0.2)

    /** East for 10 km and back on the same road: every place but the turn is passed twice. */
    private val outAndBack = encode(0.0 to 0.0, 0.0 to 0.1, 0.0 to 0.0)

    private fun assertM(expected: Double, actual: Double?) =
        assertEquals(expected, actual ?: throw AssertionError("no place"), 5.0)

    @Test
    fun theEndOfTheWayBackIsLookedUpOnTheRoute() {
        val back = encode(0.02 to 0.13, 0.01 to 0.14, 0.0 to 0.15)
        assertM(15_000.0, RejoinPoint.along(east, 20_000.0, back, toldM = 15_000.0))
    }

    /** The Karoo's own number may count from the start of its new way: the place decides. */
    @Test
    fun aNumberOfTheKarooThatCountsFromElsewhereChangesNothing() {
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        for (told in listOf(null, 0.0, 3_200.0, 99_000.0)) {
            assertM(15_000.0, RejoinPoint.along(east, 20_000.0, back, told))
        }
    }

    /** The Karoo's length of the route is a little other than the line's: its scale counts. */
    @Test
    fun theAnswerIsOnTheScaleOfTheKaroosOwnLength() {
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        assertM(15_300.0, RejoinPoint.along(east, 20_400.0, back, toldM = null))
    }

    @Test
    fun betweenTwoPassesOfOnePlaceTheKaroosNumberDecides() {
        val back = encode(0.02 to 0.05, 0.0 to 0.08)
        assertM(8_000.0, RejoinPoint.along(outAndBack, 20_000.0, back, toldM = 7_900.0))
        assertM(12_000.0, RejoinPoint.along(outAndBack, 20_000.0, back, toldM = 12_100.0))
        assertM(8_000.0, RejoinPoint.along(outAndBack, 20_000.0, back, toldM = null))
    }

    /** Many short steps pass one place once: the nearest of them counts. */
    @Test
    fun aLineOfShortStepsPassesAPlaceOnce() {
        val steps = (0..2_000).map { 0.0 to it / 10_000.0 }
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        val place = RejoinPoint.along(encode(*steps.toTypedArray()), 20_000.0, back, toldM = null)
        assertM(15_000.0, place)
    }

    /** 0.0001 degrees are 11 m: the end of the way back need not hit the line exactly. */
    @Test
    fun anEndBesideTheRouteCountsAndOneAwayFromItDoesNot() {
        val beside = encode(0.02 to 0.13, 0.0001 to 0.15)
        assertM(15_000.0, RejoinPoint.along(east, 20_000.0, beside, toldM = null))
        val away = encode(0.02 to 0.13, 0.001 to 0.15)
        assertNull(RejoinPoint.along(east, 20_000.0, away, toldM = 15_000.0))
    }

    @Test
    fun bothEndsOfTheRouteArePlacesToRejoin() {
        assertM(0.0, RejoinPoint.along(east, 20_000.0, encode(0.02 to 0.0, 0.0 to 0.0), null))
        assertM(20_000.0, RejoinPoint.along(east, 20_000.0, encode(0.02 to 0.2, 0.0 to 0.2), null))
    }

    @Test
    fun withoutTwoLinesThereIsNoPlace() {
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        assertNull(RejoinPoint.along(east, 20_000.0, wayBack = null, toldM = 15_000.0))
        assertNull(RejoinPoint.along(east, 20_000.0, wayBack = "", toldM = 15_000.0))
        assertNull(RejoinPoint.along(east, 20_000.0, wayBack = "a text", toldM = 15_000.0))
        assertNull(RejoinPoint.along("a text", 20_000.0, back, toldM = 15_000.0))
        assertNull(RejoinPoint.along("", 20_000.0, back, toldM = 15_000.0))
        assertNull(RejoinPoint.along(encode(0.0 to 0.15), 20_000.0, back, toldM = 15_000.0))
        val still = encode(0.0 to 0.15, 0.0 to 0.15)
        assertNull(RejoinPoint.along(still, 20_000.0, back, toldM = 15_000.0))
    }

    /** Google's encoding at precision 5, written apart from the decoder it tests. */
    private fun encode(vararg points: Pair<Double, Double>): String = buildString {
        var lat = 0L
        var lng = 0L
        for ((a, b) in points) {
            val la = Math.round(a * 100_000)
            val ln = Math.round(b * 100_000)
            for (change in listOf(la - lat, ln - lng)) {
                var left = if (change < 0) (change shl 1).inv() else change shl 1
                while (left >= 0x20) {
                    append(((left and 0x1f or 0x20) + 63).toInt().toChar())
                    left = left shr 5
                }
                append((left + 63).toInt().toChar())
            }
            lat = la
            lng = ln
        }
    }
}
