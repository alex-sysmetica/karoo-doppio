package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.FieldConfig
import org.junit.Assert.assertEquals
import org.junit.Test

/** Two durations in one Blend: the same unit for both, as the live field writes them. */
class PairUnitTest {
    private val arriveAndBattery =
        FieldConfig(ValueIds.TIME_TO_DESTINATION, ValueIds.DOPPIO_BATTERY_LEFT)

    @Test
    fun underAnHourBothShowMinutesAndSeconds() {
        assertEquals("48:00 | 21:07", shown(live(min = 48), live(min = 21, s = 7)))
        assertEquals("59:59 | 0:00", shown(live(min = 59, s = 59), live()))
    }

    @Test
    fun oneOfAnHourOrMoreTurnsBothToHoursAndMinutes() {
        assertEquals("0:48 | 6:20", shown(live(min = 48), live(h = 6, min = 20)))
        assertEquals("6:20 | 0:48", shown(live(h = 6, min = 20), live(min = 48)))
        assertEquals("0:00 | 1:00", shown(live(s = 59), live(h = 1)))
    }

    /** One rule for all of them: no lap, interval timer or battery is an exception. */
    @Test
    fun everyPairOfDurationsFollowsTheRule() {
        val durations = shipped.values.filter { it.format == FormatId.DURATION }.map { it.id }
        assertEquals(13, durations.size)
        val short = live(min = 14, s = 5)
        val long = live(h = 1, min = 52, s = 5)
        for (main in durations) for (second in durations - main) {
            val pair = FieldConfig(main, second)
            val where = "${main.value} with ${second.value}"
            assertEquals(where, "0:14 | 1:52", shown(short, long, config = pair))
            assertEquals(where, "1:52 | 0:14", shown(long, short, config = pair))
            val lastLap = live(min = 13, s = 50)
            assertEquals(where, "14:05 | 13:50", shown(short, lastLap, config = pair))
            assertEquals(where, "0:00 | 1:52", shown(live(s = 45), long, config = pair))
        }
    }

    @Test
    fun bothOfAnHourOrMoreShowHoursAndMinutes() {
        assertEquals("1:05 | 6:20", shown(live(h = 1, min = 5, s = 40), live(h = 6, min = 20)))
    }

    /** What the formatter shows as `1:00` is an hour here too. */
    @Test
    fun aHairUnderTheHourIsTheHour() {
        val hair = Reading.Live(RawUnits.DURATION.toRaw(3_600 - 1e-9))
        assertEquals("1:00 | 0:21", shown(hair, live(min = 21)))
    }

    @Test
    fun aTimeBelowZeroCountsByItsLength() {
        val gone = Reading.Live(-RawUnits.DURATION.toRaw(2.0 * 3_600))
        assertEquals("-2:00 | 0:21", shown(gone, live(min = 21)))
    }

    @Test
    fun aValueBesideOneThatNeverHadANumberKeepsItsOwnForm() {
        for (none in listOf(null, Reading.Searching, Reading.NoData(Why.NOT_YET))) {
            assertEquals("48:00 | --", shown(live(min = 48), none))
            assertEquals("1:05 | --", shown(live(h = 1, min = 5), none))
            assertEquals("-- | 21:07", shown(none ?: noNumber, live(min = 21, s = 7)))
        }
    }

    /** A stream that stops for a while: the other value does not change with it. */
    @Test
    fun aGapInOneLeavesTheOtherAsItIs() {
        val unit = PairUnit()
        val gap = Reading.Stopped(Reading.Searching)
        assertEquals("48:00 | --", shown(live(min = 48), noNumber, unit))
        assertEquals("0:47 | 6:20", shown(live(min = 47), live(h = 6, min = 20), unit))
        assertEquals("0:46 | --", shown(live(min = 46), gap, unit))
        assertEquals("0:45 | 6:10", shown(live(min = 45), live(h = 6, min = 10), unit))
        val held = Reading.Held(live(h = 6, min = 10), Reading.Searching, untilMs = null)
        assertEquals("0:44 | 6:10", shown(live(min = 44), held, unit))
    }

    /** The last number of the one that is gone was under an hour as well. */
    @Test
    fun aGapHoldsNoHoursThatNeitherHas() {
        val unit = PairUnit()
        val gap = Reading.Stopped(Reading.Searching)
        assertEquals("1:10 | 0:21", shown(live(h = 1, min = 10), live(min = 21), unit))
        assertEquals("1:02 | --", shown(live(h = 1, min = 2), gap, unit))
        assertEquals("48:00 | --", shown(live(min = 48), gap, unit))
    }

    /** A value with no number this ride, as every one after the ride's end, counts for nothing. */
    @Test
    fun aNewRideForgetsTheLastRidesNumbers() {
        val unit = PairUnit()
        val laps = FieldConfig(ValueIds.ELAPSED_TIME_LAP, ValueIds.ELAPSED_TIME_LAST_LAP)
        val lastLap = live(h = 1, min = 5)
        assertEquals("0:14 | 1:05", shown(live(min = 14, s = 5), lastLap, unit, laps))
        val noLap = Reading.NoData(Why.NO_LAP_YET)
        assertEquals("14:05 | --", shown(live(min = 14, s = 5), noLap, unit, laps))
        assertEquals("--", shown(noNumber, noNumber, unit, laps).substringBefore(" |"))
        assertEquals("14:05 | --", shown(live(min = 14, s = 5), noNumber, unit, laps))
    }

    @Test
    fun aRideThatPassesTheHourTurnsBothAtOnce() {
        val unit = PairUnit()
        assertEquals("59:59 | 12:00", shown(live(min = 59, s = 59), live(min = 12), unit))
        assertEquals("1:00 | 0:12", shown(live(h = 1), live(min = 12), unit))
    }

    /** 1:00:10, 59:50, 1:00:05 …: one change at the first hour, and none back until 58 minutes. */
    @Test
    fun aTimeThatSwingsAroundTheHourDoesNotFlicker() {
        val unit = PairUnit()
        val poi = live(min = 21)
        assertEquals("59:50 | 21:00", shown(live(min = 59, s = 50), poi, unit))
        assertEquals("1:00 | 0:21", shown(live(h = 1, s = 10), poi, unit))
        assertEquals("0:59 | 0:21", shown(live(min = 59, s = 50), poi, unit))
        assertEquals("1:00 | 0:21", shown(live(h = 1, s = 5), poi, unit))
        assertEquals("0:58 | 0:21", shown(live(min = 58), poi, unit))
        assertEquals("57:59 | 21:00", shown(live(min = 57, s = 59), poi, unit))
        assertEquals("59:50 | 21:00", shown(live(min = 59, s = 50), poi, unit))
    }

    @Test
    fun anotherPairStartsAnew() {
        val unit = PairUnit()
        assertEquals("1:00 | 0:21", shown(live(h = 1), live(min = 21), unit))
        val other = FieldConfig(ValueIds.DOPPIO_TIME_TO_POI, ValueIds.TIME_TO_DESTINATION)
        assertEquals("59:00 | --", shown(live(min = 59), noNumber, unit, other))
    }

    /** One value alone, and a duration beside something else, as they always were. */
    @Test
    fun onlyAPairOfDurationsSharesAUnit() {
        val single = FieldConfig(ValueIds.TIME_TO_DESTINATION)
        assertEquals("48:00 | null", shown(live(min = 48), null, config = single))
        val arrival = FieldConfig(ValueIds.TIME_TO_DESTINATION, ValueIds.TIME_OF_ARRIVAL)
        val eleven = live(h = 11, min = 4)
        assertEquals("48:00 | 11:04", shown(live(min = 48), eleven, config = arrival))
        val percent = FieldConfig(ValueIds.BATTERY_PERCENT, ValueIds.TIME_TO_DESTINATION)
        assertEquals("64% | 48:00", shown(Reading.Live(64.0), live(min = 48), config = percent))
    }

    private val noNumber: Reading = Reading.NoData(Why.NOT_YET)

    private fun live(h: Int = 0, min: Int = 0, s: Int = 0) =
        Reading.Live(RawUnits.DURATION.toRaw(((h * 60 + min) * 60 + s).toDouble()))

    /** Both texts of the live field, `--` for a value without a number. */
    private fun shown(
        main: Reading,
        second: Reading?,
        unit: PairUnit = PairUnit(),
        config: FieldConfig = arriveAndBattery,
    ): String {
        val values = contentOf(config, main, second, unit = unit)
        val mainText = when (val text = values.main) {
            is MainText.Text -> text.text
            MainText.Dashes, is MainText.Words -> "--"
        }
        val secondText = when (val text = values.second) {
            is Second.Text -> text.text
            is Second.Missing -> "--"
            else -> text.toString()
        }
        return "$mainText | $secondText"
    }
}
