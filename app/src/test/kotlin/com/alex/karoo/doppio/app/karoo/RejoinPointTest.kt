package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where the way back meets the route, on routes along the equator: 0.01 degrees are 1,112 m. */
class RejoinPointTest {
    /** 20 km straight east, as the Karoo would count them. */
    private val east = encode(0.0 to 0.0, 0.0 to 0.05, 0.0 to 0.2)

    /** East for 10 km and back on the same road: every place but the turn is passed twice. */
    private val outAndBack = encode(0.0 to 0.0, 0.0 to 0.1, 0.0 to 0.0)

    /** The way back ends at [places] along the route, and nowhere else. */
    private fun assertEnds(back: WayBack?, vararg places: Double) =
        assertArrayEquals(places, back?.endsM?.toDoubleArray(), 5.0)

    @Test
    fun theEndOfTheWayBackIsLookedUpOnTheRoute() {
        val back = encode(0.02 to 0.13, 0.01 to 0.14, 0.0 to 0.15)
        val found = RejoinPoint.along(east, 20_000.0, back)
        assertEnds(found, 15_000.0)
        // Two steps of 0.01 degrees north and east each.
        assertEquals(2 * 1_572.5, found?.lengthM ?: 0.0, 1.0)
    }

    /** The Karoo's length of the route is a little other than the line's: its scale counts. */
    @Test
    fun theAnswerIsOnTheScaleOfTheKaroosOwnLength() {
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        assertEnds(RejoinPoint.along(east, 20_400.0, back), 15_300.0)
    }

    @Test
    fun aPlaceTheRoutePassesTwiceIsThereTwice() {
        val back = encode(0.02 to 0.05, 0.0 to 0.08)
        assertEnds(RejoinPoint.along(outAndBack, 20_000.0, back), 8_000.0, 12_000.0)
    }

    /** Many short steps pass one place once: the nearest of them counts. */
    @Test
    fun aLineOfShortStepsPassesAPlaceOnce() {
        val steps = (0..2_000).map { 0.0 to it / 10_000.0 }
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        val line = encode(*steps.toTypedArray())
        assertEnds(RejoinPoint.along(line, 20_000.0, back), 15_000.0)
    }

    /** 0.0001 degrees are 11 m: the end of the way back need not hit the line exactly. */
    @Test
    fun anEndBesideTheRouteCountsAndOneAwayFromItDoesNot() {
        val beside = encode(0.02 to 0.13, 0.0001 to 0.15)
        assertEnds(RejoinPoint.along(east, 20_000.0, beside), 15_000.0)
        val away = encode(0.02 to 0.13, 0.001 to 0.15)
        assertNull(RejoinPoint.along(east, 20_000.0, away))
    }

    @Test
    fun bothEndsOfTheRouteArePlacesToRejoin() {
        assertEnds(RejoinPoint.along(east, 20_000.0, encode(0.02 to 0.0, 0.0 to 0.0)), 0.0)
        val end = encode(0.02 to 0.2, 0.0 to 0.2)
        assertEnds(RejoinPoint.along(east, 20_000.0, end), 20_000.0)
    }

    @Test
    fun withoutTwoLinesThereIsNoPlace() {
        val back = encode(0.02 to 0.13, 0.0 to 0.15)
        assertNull(RejoinPoint.along(east, 20_000.0, wayBack = null))
        assertNull(RejoinPoint.along(east, 20_000.0, wayBack = ""))
        assertNull(RejoinPoint.along(east, 20_000.0, wayBack = "a text"))
        assertNull(RejoinPoint.along("a text", 20_000.0, back))
        assertNull(RejoinPoint.along("", 20_000.0, back))
        assertNull(RejoinPoint.along(encode(0.0 to 0.15), 20_000.0, back))
        val still = encode(0.0 to 0.15, 0.0 to 0.15)
        assertNull(RejoinPoint.along(still, 20_000.0, back))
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
