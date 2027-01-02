package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Trust
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the raw number of each value means, and the way to the base unit and back. */
class RawUnitsTest {
    @Test
    fun theUnitsOfTheStreams() {
        val expected = mapOf(
            RawUnits.SPEED to listOf(ValueIds.SPEED, ValueIds.MAX_SPEED_LAP),
            RawUnits.DISTANCE to listOf(
                ValueIds.DISTANCE, ValueIds.DISTANCE_TO_TOP, ValueIds.DISTANCE_LAP_LAST_LAP,
                ValueIds.DOPPIO_TO_POI,
            ),
            RawUnits.ELEVATION to listOf(
                ValueIds.DESCENT_REMAINING, ValueIds.ELEVATION_TO_TOP, ValueIds.ELEVATION_GAIN_LAP,
                ValueIds.ELEVATION_LOSS_LAP, ValueIds.MIN_ELEVATION_LAP, ValueIds.MAX_ELEVATION_LAP,
                ValueIds.AVERAGE_ELEVATION_LAP, ValueIds.ELEVATION_GAIN_LAST_LAP,
                ValueIds.ELEVATION_LOSS_LAST_LAP, ValueIds.DOPPIO_DESCENT_TO_POI,
            ),
            RawUnits.VAM to listOf(ValueIds.VERTICAL_SPEED, ValueIds.AVERAGE_VERTICAL_SPEED_LAP),
            RawUnits.GRADE to listOf(ValueIds.ELEVATION_GRADE, ValueIds.DOPPIO_GRADE_TO_TOP),
            RawUnits.BATTERY to listOf(ValueIds.BATTERY_PERCENT),
            RawUnits.DRAIN to listOf(ValueIds.DOPPIO_DRAIN),
            RawUnits.POWER_TO_WEIGHT to listOf(
                ValueIds.POWER_TO_WEIGHT, ValueIds.POWER_TO_WEIGHT_LAP,
                ValueIds.POWER_TO_WEIGHT_LAST_LAP,
            ),
            RawUnits.DURATION to listOf(
                ValueIds.TIME_TO_SUNRISE, ValueIds.TIME_TO_SUNSET, ValueIds.RIDE_TIME,
                ValueIds.DOPPIO_TIME_TO_TOP,
            ),
            RawUnits.CLOCK to listOf(ValueIds.CLOCK_TIME, ValueIds.DOPPIO_ETA_AT_TOP),
            RawUnits.ZONE to listOf(ValueIds.HR_ZONE, ValueIds.POWER_ZONE),
            RawUnits.AS_IT_IS to listOf(
                ValueIds.LAP_NUMBER, ValueIds.WORKOUT_INTERVAL_COUNT, ValueIds.CLIMB_NUMBER,
                ValueIds.POWER, ValueIds.MAX_HR_LAP, ValueIds.CADENCE,
            ),
        )
        for ((unit, ids) in expected) {
            for (id in ids) {
                assertSame(id.value, unit, RawUnits.of(ValueTableGen.rows.first { it.id == id }))
            }
        }
    }

    /** A new row of a unit that its format does not tell needs a line in RawUnits. */
    @Test
    fun theTrustOfARowAgreesWithItsRawUnit() {
        for (row in ValueTableGen.rows) {
            val where = "${row.id.value} (${row.trust})"
            val unit = RawUnits.of(row)
            when (row.trust) {
                Trust.IDENTITY -> {
                    assertSame("$where: ${unit.name}", RawUnits.AS_IT_IS, unit)
                    assertEquals("$where: shown unconverted", UnitFamily.NONE, row.unit)
                }
                Trust.SDK -> assertTrue("$where: ${unit.name}", unit == RawUnits.POWER_TO_WEIGHT)
                Trust.UNTESTED -> assertSame(where, RawUnits.TEMPERATURE, unit)
                Trust.REPORTED -> assertNotEquals("$where has no unit", RawUnits.AS_IT_IS, unit)
                Trust.DEVICE -> Unit
            }
        }
    }

    @Test
    fun aRawTimeIsInMilliseconds() {
        for (unit in listOf(RawUnits.DURATION, RawUnits.CLOCK)) {
            assertEquals(unit.name, 90.0, unit.toBase(90_000.0), 0.0)
            assertEquals(unit.name, 90_000.0, unit.toRaw(90.0), 0.0)
        }
    }

    /** 0.25 m up in a second are 900 m in an hour. */
    @Test
    fun aRawClimbingSpeedIsInMetresPerSecond() {
        assertEquals(900.0, RawUnits.VAM.toBase(0.25), 1e-9)
        assertEquals(0.25, RawUnits.VAM.toRaw(900.0), 1e-12)
    }

    @Test
    fun everyOtherRawNumberIsInItsBaseUnit() {
        for (unit in listOf(
            RawUnits.SPEED, RawUnits.DISTANCE, RawUnits.ELEVATION, RawUnits.GRADE,
            RawUnits.BATTERY, RawUnits.DRAIN, RawUnits.POWER_TO_WEIGHT, RawUnits.ZONE,
            RawUnits.AS_IT_IS,
        )) {
            assertEquals(unit.name, 7.4, unit.toBase(7.4), 0.0)
            assertEquals(unit.name, 7.4, unit.toRaw(7.4), 0.0)
        }
        assertEquals(1, RawUnits.ZONE_BASE)
    }

    @Test
    fun theWayToTheBaseUnitAndBack() {
        val kilometres = RawUnit("km", perBase = 0.001)
        assertEquals(1_800.0, kilometres.toBase(1.8), 1e-9)
        assertEquals(1.8, kilometres.toRaw(1_800.0), 1e-9)
    }

    /** One line in RawUnits changes one value, not its quantity. */
    @Test
    fun aValueWithItsOwnUnitKeepsItWhateverItsFormatSays() {
        val vam = ValueTableGen.rows.first { it.id == ValueIds.VERTICAL_SPEED }
        assertEquals(UnitFamily.ELEVATION, vam.unit)
        assertSame(RawUnits.VAM, RawUnits.of(vam))
        assertSame(RawUnits.VAM, RawUnits.of(vam.copy(format = FormatId.DURATION)))
        assertSame(RawUnits.ELEVATION, RawUnits.of(vam.copy(id = ValueId("ANOTHER"))))
    }
}
