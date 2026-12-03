package com.alex.karoo.doppio.app.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

/** The sample text of a clock value, written in 24 hours, in the rider's clock. */
class ClockTextTest {
    @Test
    fun aSampleStaysAsItIsIn24Hours() {
        for (text in listOf("18:42", "07:12", "7:12", "00:05", "--")) {
            assertEquals(text, Formatter.clockText(text, clock24h = true))
        }
    }

    @Test
    fun aSampleTurnsInto12HoursWithoutAMark() {
        val samples = mapOf(
            "18:42" to "6:42",
            "07:12" to "7:12",
            "7:12" to "7:12",
            "10:21" to "10:21",
            "00:05" to "12:05",
            "0:05" to "12:05",
            "12:30" to "12:30",
            "13:00" to "1:00",
            "23:59" to "11:59",
        )
        for ((text, shown) in samples) {
            assertEquals(text, shown, Formatter.clockText(text, clock24h = false))
        }
    }

    @Test
    fun aTextThatIsNoTimeOfDayStaysAsItIs() {
        for (text in listOf("--", "", "24:00", "48:00", "12:60", "1:5", "123:00", "ZONE 3")) {
            assertEquals(text, Formatter.clockText(text, clock24h = false))
        }
    }
}
