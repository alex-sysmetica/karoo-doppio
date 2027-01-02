package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import java.time.ZoneOffset.UTC
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** One raw number in, one text out: each format, in the rider's units. */
class FormatterTest {
    private val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
    private val imperial =
        UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)

    @Test
    fun speedHasOneDecimalInKmhOrMph() {
        assertEquals("28.4", text(ValueIds.SPEED, 7.889, metric))
        assertEquals("17.6", text(ValueIds.SPEED, 7.889, imperial))
    }

    /** As the Karoo's own field. A speed so low that it would read `0.0` is the same 0. */
    @Test
    fun aSpeedOfZeroIsABareZero() {
        for (units in listOf(metric, imperial)) {
            assertEquals("0", text(ValueIds.SPEED, 0.0, units))
            assertEquals("0", text(ValueIds.SPEED, 0.01, units))
            assertEquals("0.1", text(ValueIds.SPEED, 0.03, units))
            assertEquals("0.0", text(ValueIds.AVERAGE_SPEED, 0.0, units))
        }
        assertEquals("1.0", text(ValueIds.SPEED, 1 / 3.6, metric))
        assertEquals("10.0", text(ValueIds.SPEED, 10 / 3.6, metric))
    }

    @Test
    fun aRiderWhoDoesNotPedalHasABareZero() {
        assertEquals("0", text(ValueIds.POWER, 0.0, metric))
        assertEquals("0", text(ValueIds.CADENCE, 0.0, metric))
        assertEquals("0", text(ValueIds.POWER_TO_WEIGHT, 0.0, metric))
        assertEquals("0.1", text(ValueIds.POWER_TO_WEIGHT, 0.1, metric))
    }

    /** The rider's profile has no unit for speed. */
    @Test
    fun speedFollowsTheUnitOfDistance() {
        val miles = UnitPrefs(distance = UnitSystem.IMPERIAL, elevation = UnitSystem.METRIC)
        val feet = UnitPrefs(distance = UnitSystem.METRIC, elevation = UnitSystem.IMPERIAL)
        assertEquals("22.4", text(ValueIds.SPEED, 10.0, miles))
        assertEquals("36.0", text(ValueIds.SPEED, 10.0, feet))
    }

    @Test
    fun distanceHasOneDecimalInKmOrMiles() {
        assertEquals("62.4", text(ValueIds.DISTANCE, 62_400.0, metric))
        assertEquals("38.8", text(ValueIds.DISTANCE, 62_400.0, imperial))
        assertEquals("0.1", text(ValueIds.DISTANCE_LAP, 90.0, metric))
        assertEquals("1024.0", text(ValueIds.DISTANCE, 1_024_000.0, metric))
    }

    @Test
    fun elevationIsAWholeNumberOfMetresOrFeet() {
        for (id in listOf(
            ValueIds.PRESSURE_ELEVATION_CORRECTION, ValueIds.ELEVATION_GAIN,
            ValueIds.DESCENT_REMAINING, ValueIds.MIN_ELEVATION_LAP, ValueIds.DOPPIO_ASCENT_TO_POI,
        )) {
            assertEquals(id.value, "845", text(id, 845.2, metric))
            assertEquals(id.value, "2773", text(id, 845.2, imperial))
        }
    }

    @Test
    fun elevationFollowsItsOwnUnit() {
        val feet = UnitPrefs(distance = UnitSystem.METRIC, elevation = UnitSystem.IMPERIAL)
        assertEquals("3281", text(ValueIds.ELEVATION_GAIN, 1_000.0, feet))
        val miles = UnitPrefs(distance = UnitSystem.IMPERIAL, elevation = UnitSystem.METRIC)
        assertEquals("1000", text(ValueIds.ELEVATION_GAIN, 1_000.0, miles))
    }

    @Test
    fun anElevationBelowTheSeaHasAMinus() {
        assertEquals("-12", text(ValueIds.PRESSURE_ELEVATION_CORRECTION, -12.0, metric))
        assertEquals("-39", text(ValueIds.PRESSURE_ELEVATION_CORRECTION, -12.0, imperial))
    }

    /** The Karoo sends °C (KE-240). The air in whole degrees, a body in tenths. */
    @Test
    fun aTemperatureEndsInItsDegreeSignInBothUnits() {
        val air = listOf(
            ValueIds.TEMPERATURE, ValueIds.DOPPIO_MIN_TEMPERATURE,
            ValueIds.DOPPIO_MAX_TEMPERATURE, ValueIds.DOPPIO_AVG_TEMPERATURE,
        )
        for (id in air) {
            assertEquals(id.value, "12°", text(id, 12.4, metric))
            assertEquals(id.value, "54°", text(id, 12.4, imperial))
            assertEquals(id.value, "-8°", text(id, -7.5, metric))
            assertEquals(id.value, "0°", text(id, -0.4, metric))
            assertEquals(id.value, "-4°", text(id, -20.0, imperial))
        }
        for (id in listOf(ValueIds.CORE_TEMP, ValueIds.MAX_SKIN_TEMP_LAP)) {
            assertEquals(id.value, "38.4°", text(id, 38.4, metric))
            assertEquals(id.value, "101.1°", text(id, 38.4, imperial))
        }
    }

    @Test
    fun aTemperatureFollowsItsOwnUnit() {
        val fahrenheit =
            UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC, temperature = UnitSystem.IMPERIAL)
        assertEquals("68°", text(ValueIds.TEMPERATURE, 20.0, fahrenheit))
        assertEquals("36.0", text(ValueIds.SPEED, 10.0, fahrenheit))
        val miles = UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)
        assertEquals("20°", text(ValueIds.TEMPERATURE, 20.0, miles))
    }

    /** The Karoo sends metres per second. */
    @Test
    fun vamIsAWholeNumberOfMetresOrFeetAnHour() {
        for (id in listOf(ValueIds.VERTICAL_SPEED, ValueIds.AVERAGE_VERTICAL_SPEED_LAP)) {
            assertEquals(id.value, "960", text(id, 960 / 3_600.0, metric))
            assertEquals(id.value, "3150", text(id, 960 / 3_600.0, imperial))
            assertEquals(id.value, "-1800", text(id, -0.5, metric))
        }
    }

    @Test
    fun aGradeHasOneDecimalAndNoPercentSign() {
        for (id in listOf(ValueIds.ELEVATION_GRADE, ValueIds.DOPPIO_GRADE_TO_TOP)) {
            for (units in listOf(metric, imperial)) {
                assertEquals(id.value, "7.4", text(id, 7.4, units))
                assertEquals(id.value, "6.0", text(id, 6.0, units))
                assertEquals(id.value, "-3.5", text(id, -3.5, units))
            }
        }
    }

    @Test
    fun powerHeartRateCadenceAndCountsAreWholeNumbers() {
        for (id in listOf(
            ValueIds.POWER, ValueIds.HEART_RATE, ValueIds.CADENCE, ValueIds.WORKOUT_POWER_TARGET,
            ValueIds.LAP_NUMBER, ValueIds.NORMALIZED_POWER, ValueIds.NORMALIZED_POWER_LAP,
        )) {
            for (units in listOf(metric, imperial)) {
                assertEquals(id.value, "245", text(id, 245.0, units))
                assertEquals(id.value, "246", text(id, 245.5, units))
            }
        }
    }

    @Test
    fun wattsPerKilogramHaveOneDecimalInBothUnitSystems() {
        for (id in listOf(
            ValueIds.POWER_TO_WEIGHT, ValueIds.POWER_TO_WEIGHT_LAP,
            ValueIds.POWER_TO_WEIGHT_LAST_LAP,
        )) {
            assertEquals(id.value, "3.4", text(id, 3.4, metric))
            assertEquals(id.value, "3.4", text(id, 3.4, imperial))
        }
    }

    @Test
    fun aDurationIsHoursAndMinutesFromOneHourOn() {
        assertEquals("3:04", text(ValueIds.RIDE_TIME, ms(h = 3, min = 4, s = 59), metric))
        assertEquals("1:00", text(ValueIds.RIDE_TIME, ms(h = 1), metric))
        assertEquals("27:30", text(ValueIds.RIDE_TIME, ms(h = 27, min = 30), metric))
    }

    @Test
    fun aDurationIsMinutesAndSecondsUnderOneHour() {
        for (id in listOf(
            ValueIds.ELAPSED_TIME, ValueIds.ELAPSED_TIME_LAP, ValueIds.TIME_TO_SUNRISE,
            ValueIds.DOPPIO_TIME_TO_POI, ValueIds.DOPPIO_BATTERY_LEFT,
        )) {
            assertEquals(id.value, "12:34", text(id, ms(min = 12, s = 34), metric))
        }
        assertEquals("3:04", text(ValueIds.ELAPSED_TIME_LAP, ms(min = 3, s = 4), metric))
        assertEquals("0:07", text(ValueIds.ELAPSED_TIME_LAP, ms(s = 7), metric))
        assertEquals("0:00", text(ValueIds.ELAPSED_TIME_LAP, 0.0, metric))
    }

    @Test
    fun aDurationIsCutNeverAhead() {
        assertEquals("59:59", text(ValueIds.ELAPSED_TIME, 3_599_900.0, metric))
        assertEquals("1:59", text(ValueIds.ELAPSED_TIME, ms(h = 1, min = 59, s = 59), metric))
        assertEquals("0:00", text(ValueIds.ELAPSED_TIME, 999.0, metric))
        assertEquals("0:59", text(ValueIds.ELAPSED_TIME, 59_999.6, metric))
    }

    /** A calculation answers in a double that can sit a hair below the whole second it means. */
    @Test
    fun aDurationThatIsAHairUnderAWholeSecondIsThatSecond() {
        val worked = Math.nextDown(ms(min = 21))
        assertTrue(worked < ms(min = 21))
        assertEquals("21:00", text(ValueIds.DOPPIO_TIME_TO_POI, worked, metric))
    }

    @Test
    fun aDurationInHoursIsHoursAndMinutesAlsoUnderOneHour() {
        fun inHours(seconds: Double) = Formatter.durationText(seconds, hours = true)
        assertEquals("0:48", inHours(48 * 60.0))
        assertEquals("0:48", inHours(48 * 60.0 + 59))
        assertEquals("0:00", inHours(59.0))
        assertEquals("6:20", inHours(6 * 3_600.0 + 20 * 60))
        assertEquals("-0:12", inHours(-(12 * 60.0 + 34)))
        assertEquals("0:00", inHours(-59.0))
    }

    @Test
    fun aDurationBelowZeroHasAMinusUnlessItIsCutToZero() {
        assertEquals("-12:34", text(ValueIds.TIME_TO_SUNSET, -ms(min = 12, s = 34), metric))
        assertEquals("0:00", text(ValueIds.TIME_TO_SUNSET, -400.0, metric))
    }

    @Test
    fun aClockTimeHasTwoDigitsOfEachIn24Hours() {
        for (id in listOf(
            ValueIds.CLOCK_TIME, ValueIds.SUNSET, ValueIds.TIME_OF_ARRIVAL,
            ValueIds.DOPPIO_ETA_AT_POI, ValueIds.DOPPIO_ETA_AT_TOP,
        )) {
            assertEquals(id.value, "18:42", text(id, ms(h = 18, min = 42), metric))
        }
        assertEquals("09:05", text(ValueIds.CLOCK_TIME, ms(h = 9, min = 5), metric))
        assertEquals("00:05", text(ValueIds.CLOCK_TIME, ms(min = 5), metric))
    }

    @Test
    fun aClockTimeHasNoLeadingZeroAndNoMarkIn12Hours() {
        assertEquals("6:42", clock12(ms(h = 18, min = 42)))
        assertEquals("9:05", clock12(ms(h = 9, min = 5)))
        assertEquals("12:05", clock12(ms(min = 5)))
        assertEquals("12:30", clock12(ms(h = 12, min = 30)))
        assertEquals("11:59", clock12(ms(h = 23, min = 59)))
    }

    @Test
    fun aClockTimeIsCutNeverAhead() {
        assertEquals("18:42", text(ValueIds.CLOCK_TIME, ms(h = 18, min = 42, s = 59), metric))
        assertEquals("23:59", text(ValueIds.CLOCK_TIME, 86_399_900.0, metric))
    }

    @Test
    fun aClockTimePastMidnightStartsAgain() {
        assertEquals("00:00", text(ValueIds.TIME_OF_ARRIVAL, ms(h = 24), metric))
        assertEquals("00:30", text(ValueIds.TIME_OF_ARRIVAL, ms(h = 24, min = 30), metric))
        assertEquals("23:59", text(ValueIds.TIME_OF_ARRIVAL, -ms(min = 1), metric))
    }

    @Test
    fun onlyAClockValueFollowsTheClockSetting() {
        for (row in ValueTableGen.rows.filter { it.format != FormatId.CLOCK }) {
            val live = Reading.Live(50_000_000.0, 8.0)
            assertEquals(
                row.id.value,
                Formatter.format(row, live, metric, clock24h = true, zone = UTC),
                Formatter.format(row, live, metric, clock24h = false, zone = UTC),
            )
        }
    }

    @Test
    fun theBatteryIsAWholePercent() {
        assertEquals("82%", text(ValueIds.BATTERY_PERCENT, 82.0, metric))
        assertEquals("100%", text(ValueIds.BATTERY_PERCENT, 100.0, metric))
        assertEquals("0%", text(ValueIds.BATTERY_PERCENT, 0.0, metric))
    }

    @Test
    fun aDrainIsALossWithAMinus() {
        assertEquals("-6%/h", text(ValueIds.DOPPIO_DRAIN, 6.0, metric))
        assertEquals("-9%/h", text(ValueIds.DOPPIO_DRAIN, 8.5, metric))
        assertEquals("-1%/h", text(ValueIds.DOPPIO_DRAIN, 0.5, metric))
    }

    @Test
    fun aDrainThatRoundsToZeroHasNoMinus() {
        assertEquals("0%/h", text(ValueIds.DOPPIO_DRAIN, 0.4, metric))
        assertEquals("0%/h", text(ValueIds.DOPPIO_DRAIN, 0.0, metric))
        assertEquals("a battery that gains", "0%/h", text(ValueIds.DOPPIO_DRAIN, -3.0, metric))
    }

    @Test
    fun anIntervalIsNOfTheTotalInTheSamePoint() {
        val row = row(ValueIds.WORKOUT_INTERVAL_COUNT)
        val both = Reading.Live(2.0, 5.0)
        assertEquals(Shown.Text("2/5"), Formatter.format(row, both, metric, true, UTC))
        assertEquals(Shown.Text("--"), Formatter.format(row, Reading.Live(2.0), metric, true, UTC))
    }

    /** The Karoo knows how many climbs there are on a route alone. */
    @Test
    fun aClimbIsNOfTheTotalOrItsNumberAlone() {
        fun text(live: Reading.Live) =
            Formatter.format(row(ValueIds.CLIMB_NUMBER), live, metric, true, UTC)
        assertEquals(Shown.Text("0/9"), text(Reading.Live(0.0, 9.0)))
        assertEquals(Shown.Text("11/12"), text(Reading.Live(11.0, 12.0)))
        assertEquals(Shown.Text("3"), text(Reading.Live(3.0)))
        assertEquals(Shown.Text("--"), text(Reading.Live(Double.NaN)))
    }

    @Test
    fun aZoneIsANumberFromOneAndAKindNeverAText() {
        val first = RawUnits.ZONE_BASE.toDouble()
        assertEquals(Shown.Zone(1, 0, ZoneKind.HR), shown(ValueIds.HR_ZONE, first, metric))
        val fourth = shown(ValueIds.POWER_ZONE, first + 3, metric)
        assertEquals(Shown.Zone(4, 0, ZoneKind.POWER), fourth)
        val far = listOf(9 to first + 8, 0 to first - 1)
        for ((zone, raw) in far) {
            val shown = shown(ValueIds.HR_ZONE, raw)
            assertEquals("not clamped", Shown.Zone(zone, 0, ZoneKind.HR), shown)
        }
    }

    /** The Karoo sends 2.9 for the end of zone 2 and 3.0 for the start of zone 3. */
    @Test
    fun aZoneIsCutNotRounded() {
        val cases = mapOf(1.0 to 1, 1.5 to 1, 1.9 to 1, 2.0 to 2, 2.9 to 2, 3.0 to 3, 4.88 to 4)
        for ((raw, zone) in cases) {
            for ((id, kind) in zones) assertEquals("$raw", zone, zone(id, raw, kind).n)
        }
        // The start of a zone, a hair below for the way a computer holds it.
        assertEquals(3, zone(ValueIds.HR_ZONE, 2.9999999999, ZoneKind.HR).n)
        assertEquals(0, zone(ValueIds.HR_ZONE, 0.9, ZoneKind.HR).n)
    }

    /**
     * The tenth is cut as the zone is (KE-202): 2.96 is 2.9 and never the 3.0 of the next zone,
     * and a tenth a computer holds a hair below itself is that tenth.
     */
    @Test
    fun theTenthOfAZoneIsCutToo() {
        val cases = mapOf(
            1.0 to (1 to 0), 2.04 to (2 to 0), 2.5 to (2 to 5), 2.9 to (2 to 9),
            2.96 to (2 to 9), 2.9999 to (2 to 9), 2.9999999999 to (3 to 0), 4.3 to (4 to 3),
        )
        for ((raw, shown) in cases) {
            for ((id, kind) in zones) {
                val zone = zone(id, raw, kind)
                assertEquals("$raw", shown, zone.n to zone.tenth)
            }
        }
        // Every tenth of the scale, as the nearest number a computer has.
        for (tenths in 10..79) {
            val zone = zone(ValueIds.POWER_ZONE, tenths / 10.0, ZoneKind.POWER)
            assertEquals(tenths, zone.n * 10 + zone.tenth)
        }
    }

    private val zones = listOf(
        ValueIds.HR_ZONE to ZoneKind.HR, ValueIds.POWER_ZONE to ZoneKind.POWER,
    )

    private fun zone(id: ValueId, raw: Double, kind: ZoneKind): Shown.Zone {
        val zone = shown(id, raw) as Shown.Zone
        assertEquals(kind, zone.kind)
        return zone
    }

    @Test
    fun aNumberThatIsNotFiniteIsNoNumber() {
        val wrong = listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)
        for (row in ValueTableGen.rows) {
            for (value in wrong) {
                val live = Reading.Live(value, 8.0)
                val shown = Formatter.format(row, live, metric, clock24h = true, zone = UTC)
                assertEquals("${row.id.value} $value", Shown.Text("--"), shown)
            }
        }
        val interval = row(ValueIds.WORKOUT_INTERVAL_COUNT)
        val live = Reading.Live(2.0, Double.NaN)
        assertEquals(Shown.Text("--"), Formatter.format(interval, live, metric, true, UTC))
    }

    @Test
    fun aHugeNumberStillGivesATextWithItsSign() {
        val millionMillions = "1000000000000"
        assertEquals(millionMillions, text(ValueIds.POWER, Double.MAX_VALUE, metric))
        assertEquals("-$millionMillions", text(ValueIds.POWER, -Double.MAX_VALUE, metric))
        for (row in ValueTableGen.rows) {
            for (value in listOf(Double.MAX_VALUE, -Double.MAX_VALUE)) {
                val live = Reading.Live(value, value)
                val shown = Formatter.format(row, live, imperial, clock24h = true, zone = UTC)
                if (shown is Shown.Text) assertMatchesItsFormat(row, shown.text)
            }
        }
    }

    @Test
    fun everyRowFormatsInBothUnitSystems() {
        val raws = listOf(0.0, 0.004, 1.0, 3.0, 12.5, 987.654, -7.5, 3_599_999.0, 70_000_000.0)
        for (row in ValueTableGen.rows) {
            for (units in listOf(metric, imperial)) {
                for (clock24h in listOf(true, false)) {
                    for (raw in raws) {
                        val live = Reading.Live(raw, 8.0)
                        val shown = Formatter.format(row, live, units, clock24h, UTC)
                        val zone = row.format == FormatId.ZONE
                        assertEquals(row.id.value, zone, shown is Shown.Zone)
                        if (shown is Shown.Text) assertMatchesItsFormat(row, shown.text)
                    }
                }
            }
        }
    }

    /** A comma, or the digits of another script, would show here. */
    @Test
    fun theTextIsTheSameInEveryLanguage() {
        val before = Locale.getDefault()
        try {
            for (tag in listOf("de-DE", "uk-UA", "ar-EG", "fa-IR", "sv-SE")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals(tag, "28.4", text(ValueIds.SPEED, 7.889, metric))
                assertEquals(tag, "-3.5", text(ValueIds.ELEVATION_GRADE, -3.5, metric))
                assertEquals(tag, "1024.0", text(ValueIds.DISTANCE, 1_024_000.0, metric))
                assertEquals(tag, "18:42", text(ValueIds.CLOCK_TIME, ms(h = 18, min = 42), metric))
                assertEquals(tag, "-6%/h", text(ValueIds.DOPPIO_DRAIN, 6.0, metric))
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun aZoneFormatWithoutAZoneStreamNamesTheRow() {
        val wrong = row(ValueIds.POWER).copy(format = FormatId.ZONE)
        val thrown = runCatching { Formatter.format(wrong, Reading.Live(1.0), metric, true, UTC) }
            .exceptionOrNull()
        assertTrue("$thrown", thrown is IllegalArgumentException)
        assertTrue("$thrown", "POWER" in thrown?.message.orEmpty())
    }

    private fun assertMatchesItsFormat(row: ValueDef, text: String) {
        val form = when (row.format) {
            FormatId.INT -> "-?[0-9]+"
            FormatId.DEC_1 -> "-?[0-9]+\\.[0-9]"
            FormatId.DEC_2 -> "-?[0-9]+\\.[0-9]{2}"
            FormatId.DURATION -> "-?[0-9]+:[0-5][0-9]"
            FormatId.CLOCK -> "([01]?[0-9]|2[0-3]):[0-5][0-9]"
            FormatId.PERCENT -> "-?[0-9]+%"
            FormatId.DRAIN -> "(0|-[1-9][0-9]*)%/h"
            FormatId.N_OF_TOTAL -> "-?[0-9]+/-?[0-9]+"
            FormatId.ZONE -> "never a text"
        }
        val zero = row.restsAtZero && text == "0"
        val sign = if (row.unit == UnitFamily.TEMPERATURE) "°" else ""
        val matches = zero || Regex(form + sign).matches(text)
        assertTrue("${row.id.value}: $text is not $form$sign", matches)
    }

    private fun clock12(raw: Double): String =
        text(Formatter.format(row(ValueIds.CLOCK_TIME), Reading.Live(raw), metric, false, UTC))

    private fun text(id: ValueId, raw: Double, units: UnitPrefs): String =
        text(shown(id, raw, units))

    private fun text(shown: Shown): String = (shown as Shown.Text).text

    private fun shown(id: ValueId, raw: Double, units: UnitPrefs = metric): Shown =
        Formatter.format(row(id), Reading.Live(raw), units, clock24h = true, zone = UTC)

    private fun row(id: ValueId): ValueDef = ValueTableGen.rows.first { it.id == id }

    private fun ms(h: Int = 0, min: Int = 0, s: Int = 0): Double =
        ((h * 60 + min) * 60 + s) * 1_000.0
}
