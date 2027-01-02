package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The room a zone bar keeps free for each main value (KE-206), and that a ride fits in it. */
class WidestTextTest {
    private val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
    private val imperial =
        UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)

    private fun row(id: ValueId) = ValueTableGen.rows.first { it.id == id }

    /** Every value by its shape: a new row of the catalogue has to be put somewhere here. */
    @Test
    fun everyMainValueHasItsShape() {
        val mains = ValueTableGen.rows.filter { it.role != Role.SECOND_ONLY }
        val shapes = mains.groupBy({ WidestText.of(it, metric) }, { it.id })
            .mapValues { it.value.toSet() }
        assertEquals(SHAPES.keys, shapes.keys)
        for ((shape, ids) in SHAPES) assertEquals(shape, ids, shapes[shape])
        assertEquals(mains.size, SHAPES.values.sumOf { it.size })
    }

    /**
     * A height has one digit more in feet, and a speed one fewer in miles an hour. A temperature in
     * °F has three digits, and the air needs no minus.
     */
    @Test
    fun onlyAHeightASpeedAndATemperatureAreAsWideAsTheirUnits() {
        for (def in ValueTableGen.rows) {
            val expected = when (val shape = WidestText.of(def, metric)) {
                "0000" -> if (def.id in WATTS) shape else "00000"
                "-0000" -> "-00000"
                "-00°" -> "000°"
                "00.0°" -> "000.0°"
                "000.0" -> if (def.id in SPEEDS) "00.0" else shape
                else -> shape
            }
            assertEquals(def.id.value, expected, WidestText.of(def, imperial))
        }
    }

    /** What a second value stands clear of: as wide as the value typically is, and no more. */
    @Test
    fun onlyAValueWithATypicalLengthHasARoomOfItsOwn() {
        val rates = setOf(ValueIds.VERTICAL_SPEED, ValueIds.AVERAGE_VERTICAL_SPEED_LAP)
        val perKg = setOf(
            ValueIds.POWER_TO_WEIGHT, ValueIds.POWER_TO_WEIGHT_LAP,
            ValueIds.POWER_TO_WEIGHT_LAST_LAP,
        )
        fun typical(units: UnitPrefs) = ValueTableGen.rows
            .groupBy({ WidestText.typical(it, units) }, { it.id })
            .mapValues { it.value.toSet() } - null
        assertEquals(
            mapOf(
                "000" to BEATS + WATTS + rates, "00" to TURNS, "00.0" to SPEEDS, "0.0" to perKg,
            ),
            typical(metric),
        )
        assertEquals(
            mapOf(
                "000" to BEATS + WATTS, "0000" to rates, "00" to TURNS, "00.0" to SPEEDS,
                "0.0" to perKg,
            ),
            typical(imperial),
        )
    }

    /** The room of a value is its preview's: a sample has as many digits. */
    @Test
    fun aSampleIsAsLongAsItsTypicalText() {
        for (def in ValueTableGen.rows) {
            val typical = WidestText.typical(def, metric) ?: continue
            // The one that is longer: a lap's most turns are over 100.
            if (def.id == ValueIds.MAX_CADENCE_LAP) continue
            val sample = (def.sample as Sample.Text).text
            assertEquals(def.id.value, typical, sample.replace(Regex("[0-9]"), "0"))
        }
    }

    @Test
    fun aZoneIsNoMainValueAndHasNone() {
        val zones = ValueTableGen.rows.filter { it.format == FormatId.ZONE }
        assertEquals(2, zones.size)
        for (def in zones) assertNull(WidestText.of(def, metric))
    }

    /** What a preview shows has room, and so has a large number of a real ride. */
    @Test
    fun theSamplesAndTheNumbersOfARideFit() {
        for (def in ValueTableGen.rows) {
            val shape = WidestText.of(def, metric) ?: continue
            val sample = when (val s = def.sample) {
                is Sample.Text -> s.text
                is Sample.Duration -> Formatter.durationText(s.seconds)
                is Sample.Zone -> continue
            }
            assertFits(def, sample, shape)
        }
        val ride = mapOf(
            ValueIds.HEART_RATE to 199.0, ValueIds.CADENCE to 142.0, ValueIds.POWER to 1_384.0,
            ValueIds.SMOOTHED_10S_AVERAGE_POWER to 1_021.0, ValueIds.SPEED to 30.2,
            ValueIds.DISTANCE to 312_400.0, ValueIds.ELEVATION_GRADE to -14.2,
            ValueIds.ELEVATION_GAIN to 4_210.0, ValueIds.VERTICAL_SPEED to -1.4,
            ValueIds.POWER_TO_WEIGHT to 14.6, ValueIds.BATTERY_PERCENT to 100.0,
            ValueIds.DOPPIO_DRAIN to 12.0, ValueIds.RIDE_TIME to 43_260_000.0,
            ValueIds.PAUSED_TIME to 3_599_000.0, ValueIds.CLOCK_TIME to 83_940_000.0,
            ValueIds.TEMPERATURE to 43.0, ValueIds.DOPPIO_MIN_TEMPERATURE to -16.0,
            ValueIds.MAX_CORE_TEMP to 39.9,
        )
        for ((id, raw) in ride) for (units in listOf(metric, imperial)) {
            val def = row(id)
            val text = Formatter.format(def, Reading.Live(raw), units, true, UTC) as Shown.Text
            assertFits(def, text.text, checkNotNull(WidestText.of(def, units)))
        }
    }

    /** An auto-switch value turns to its other side in the middle of a ride: the bar stays. */
    @Test
    fun bothSidesOfAnAutoSwitchValueNeedTheSameRoom() {
        val autos = ValueTableGen.rows.filter { it.auto }
        assertTrue(autos.isNotEmpty())
        for (def in autos) for (units in listOf(metric, imperial)) {
            val source = def.source as SourceDef.Auto
            val sides = listOf(row(source.first), row(source.second), def)
            assertEquals(def.id.value, 1, sides.map { WidestText.of(it, units) }.distinct().size)
        }
    }

    /** [text] is [shape] with as many digits in each number or fewer, and a minus or none. */
    private fun assertFits(def: ValueDef, text: String, shape: String) {
        val digits = Regex("0+").replace(shape.replace(".", "\\.").replace("-", "-?")) {
            "[0-9]{1,${it.value.length}}"
        }
        assertTrue("${def.id.value}: $text in $shape", Regex(digits).matches(text))
    }

    private companion object {
        val WATTS = setOf(
            ValueIds.POWER, ValueIds.SMOOTHED_3S_AVERAGE_POWER,
            ValueIds.SMOOTHED_10S_AVERAGE_POWER, ValueIds.AVERAGE_POWER, ValueIds.MAX_POWER,
            ValueIds.NORMALIZED_POWER, ValueIds.WORKOUT_POWER_TARGET, ValueIds.POWER_LAP,
            ValueIds.MAX_POWER_LAP, ValueIds.NORMALIZED_POWER_LAP, ValueIds.AVERAGE_POWER_LAST_LAP,
            ValueIds.NORMALIZED_POWER_LAST_LAP,
        )

        val SPEEDS = setOf(
            ValueIds.SPEED, ValueIds.AVERAGE_SPEED, ValueIds.MAX_SPEED, ValueIds.AVERAGE_SPEED_LAP,
            ValueIds.MAX_SPEED_LAP, ValueIds.AVERAGE_SPEED_LAST_LAP, ValueIds.DOPPIO_CLIMB_AVG_SPEED,
        )

        val BEATS = setOf(
            ValueIds.HEART_RATE, ValueIds.AVERAGE_HR, ValueIds.WORKOUT_HEART_RATE_TARGET,
            ValueIds.AVERAGE_LAP_HR, ValueIds.MAX_HR_LAP, ValueIds.AVERAGE_HR_LAST_LAP,
        )

        val TURNS = setOf(
            ValueIds.CADENCE, ValueIds.AVERAGE_CADENCE, ValueIds.CADENCE_LAP,
            ValueIds.MAX_CADENCE_LAP, ValueIds.AVERAGE_CADENCE_LAST_LAP,
        )

        val SHAPES: Map<String, Set<ValueId>> = mapOf(
            "-00°" to setOf(
                ValueIds.TEMPERATURE, ValueIds.DOPPIO_MIN_TEMPERATURE,
                ValueIds.DOPPIO_MAX_TEMPERATURE, ValueIds.DOPPIO_AVG_TEMPERATURE,
            ),
            "00.0°" to setOf(
                ValueIds.CORE_TEMP, ValueIds.AVERAGE_CORE_TEMP, ValueIds.MAX_CORE_TEMP,
                ValueIds.AVERAGE_CORE_TEMP_LAP, ValueIds.MAX_CORE_TEMP_LAP, ValueIds.SKIN_TEMP,
                ValueIds.AVERAGE_SKIN_TEMP, ValueIds.MAX_SKIN_TEMP, ValueIds.AVERAGE_SKIN_TEMP_LAP,
                ValueIds.MAX_SKIN_TEMP_LAP,
            ),
            "000" to BEATS + TURNS + ValueIds.LAP_NUMBER,
            "0000" to WATTS + setOf(
                ValueIds.DOPPIO_CLIMB_HEIGHT, ValueIds.PRESSURE_ELEVATION_CORRECTION,
                ValueIds.ELEVATION_GAIN, ValueIds.DOPPIO_AUTO_CLIMB_LEFT,
                ValueIds.ELEVATION_REMAINING, ValueIds.DESCENT_REMAINING,
                ValueIds.ELEVATION_TO_TOP, ValueIds.DOPPIO_AUTO_CLIMB_TO_POI,
                ValueIds.DOPPIO_ASCENT_TO_POI, ValueIds.DOPPIO_DESCENT_TO_POI,
                ValueIds.ELEVATION_GAIN_LAP, ValueIds.ELEVATION_LOSS_LAP,
                ValueIds.MIN_ELEVATION_LAP, ValueIds.MAX_ELEVATION_LAP,
                ValueIds.AVERAGE_ELEVATION_LAP, ValueIds.ELEVATION_GAIN_LAST_LAP,
                ValueIds.ELEVATION_LOSS_LAST_LAP, ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST,
            ),
            "-0000" to setOf(ValueIds.VERTICAL_SPEED, ValueIds.AVERAGE_VERTICAL_SPEED_LAP),
            "00.0" to setOf(
                ValueIds.POWER_TO_WEIGHT, ValueIds.POWER_TO_WEIGHT_LAP,
                ValueIds.POWER_TO_WEIGHT_LAST_LAP,
            ),
            "-00.0" to setOf(ValueIds.ELEVATION_GRADE, ValueIds.DOPPIO_GRADE_TO_TOP),
            "000.0" to SPEEDS + setOf(
                ValueIds.DISTANCE, ValueIds.DISTANCE_TO_TOP, ValueIds.DISTANCE_TO_DESTINATION,
                ValueIds.DOPPIO_TO_POI, ValueIds.DISTANCE_LAP, ValueIds.DISTANCE_LAP_LAST_LAP,
                ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST,
            ),
            "00:00" to setOf(
                ValueIds.DOPPIO_TIME_TO_TOP, ValueIds.DOPPIO_ETA_AT_TOP, ValueIds.ELAPSED_TIME,
                ValueIds.RIDE_TIME, ValueIds.PAUSED_TIME, ValueIds.CLOCK_TIME,
                ValueIds.DOPPIO_AUTO_SUN, ValueIds.DOPPIO_AUTO_TIME_TO_SUN, ValueIds.SUNRISE,
                ValueIds.SUNSET, ValueIds.TIME_TO_SUNRISE, ValueIds.TIME_TO_SUNSET,
                ValueIds.TIME_TO_DESTINATION, ValueIds.TIME_OF_ARRIVAL,
                ValueIds.DOPPIO_TIME_TO_POI, ValueIds.DOPPIO_ETA_AT_POI,
                ValueIds.DOPPIO_BATTERY_LEFT, ValueIds.WORKOUT_REMAINING_INTERVAL_DURATION,
                ValueIds.ELAPSED_TIME_LAP, ValueIds.ELAPSED_TIME_LAST_LAP,
            ),
            "000%" to setOf(ValueIds.BATTERY_PERCENT),
            "-00%/h" to setOf(ValueIds.DOPPIO_DRAIN),
            "00/00" to setOf(ValueIds.WORKOUT_INTERVAL_COUNT, ValueIds.CLIMB_NUMBER),
        )
    }
}
