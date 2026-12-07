package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Test

/** Half up by the magnitude, on the number as it is written, not on the double under it. */
class RoundingTest {
    private val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
    private val grade = ValueTableGen.rows.first { it.id == ValueIds.ELEVATION_GRADE }

    @Test
    fun aHalfRoundsUp() {
        assertEquals("28.5", text(grade, 28.45))
        assertEquals("28.4", text(grade, 28.449))
        assertEquals("a hair is far less than this", "28.4", text(grade, 28.4499))
        assertEquals("1.0", text(grade, 0.95))
        assertEquals("0.1", text(grade, 0.05))
        assertEquals("10.0", text(grade, 9.95))
    }

    @Test
    fun aNegativeNumberRoundsByItsMagnitude() {
        assertEquals("-2.4", text(grade, -2.35))
        assertEquals("-2.3", text(grade, -2.349))
        assertEquals("-3", text(grade.copy(format = FormatId.INT), -2.5))
    }

    @Test
    fun aNumberThatRoundsToZeroHasNoMinus() {
        assertEquals("0.0", text(grade, -0.04))
        assertEquals("0.0", text(grade, -0.0))
        assertEquals("-0.1", text(grade, -0.05))
        assertEquals("0", text(grade.copy(format = FormatId.INT), -0.4))
    }

    /** No value of this release has two decimals; the rule is the same. */
    @Test
    fun twoDecimalsFollowTheSameRule() {
        val two = grade.copy(format = FormatId.DEC_2)
        assertEquals("1.01", text(two, 1.005))
        assertEquals("28.45", text(two, 28.45))
        assertEquals("-2.36", text(two, -2.355))
        assertEquals("0.07", text(two, 0.07))
        assertEquals("3.00", text(two, 3.0))
        assertEquals("0.00", text(two, -0.004))
    }

    /** 5.35 km/h is a double in m/s, and a product again in km/h: 5.349999999999999. */
    @Test
    fun aHalfStaysAHalfThroughTheUnits() {
        val speed = ValueTableGen.rows.first { it.id == ValueIds.SPEED }
        val distance = ValueTableGen.rows.first { it.id == ValueIds.DISTANCE }
        val imperial = UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)
        for (hundredths in 5..9_995 step 10) {
            val shown = hundredths / 100.0
            val tenths = (hundredths + 5) / 10
            val expected = "${tenths / 10}.${tenths % 10}"
            assertEquals("$shown km/h", expected, text(speed, shown / 3.6))
            assertEquals("$shown km", expected, text(distance, shown * 1_000))
            assertEquals("$shown mi", expected, text(distance, shown * 1_609.344, imperial))
        }
    }

    private fun text(def: ValueDef, raw: Double, units: UnitPrefs = metric): String {
        val shown = Formatter.format(def, Reading.Live(raw), units, clock24h = true, zone = UTC)
        return (shown as Shown.Text).text
    }
}
