package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.assembleCtx
import com.alex.karoo.doppio.app.core.values.contentOf
import com.alex.karoo.doppio.app.core.values.row
import com.alex.karoo.doppio.app.core.values.sampleOf
import java.time.ZoneId
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A clock value is an instant in ms since 1970-01-01 00:00 UTC, as the Karoo sends `CLOCK_TIME`.
 * It shows as the time of day in the rider's zone, at the offset the zone has at that instant.
 */
class ClockZoneTest {
    private val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)

    /** A `CLOCK_TIME` in the Karoo's form, ms and all: 2026-01-15 03:58:39.576 UTC. */
    @Test
    fun theKarooClockShowsTheTimeOfDayInTheRidersZone() {
        val karoo = 1_768_449_519_576.0
        assertEquals("03:58", clock(karoo, UTC))
        assertEquals("04:58", clock(karoo, WARSAW))
    }

    /** 2026-12-07 04:29:30 UTC. */
    @Test
    fun aZoneEastOfUtcIsAhead() {
        assertEquals("05:29", clock(1_796_617_770_000.0, WARSAW))
    }

    /** 2026-12-07 10:29:30 UTC. */
    @Test
    fun aZoneWestOfUtcIsBehind() {
        assertEquals("05:29", clock(1_796_639_370_000.0, NEW_YORK))
    }

    /** 2026-12-07 00:00 UTC, at UTC+5:45. */
    @Test
    fun aZoneOffByPartOfAnHourKeepsItsMinutes() {
        assertEquals("05:45", clock(1_796_601_600_000.0, ZoneId.of("Asia/Kathmandu")))
    }

    @Test
    fun summerTimeStartsAtItsInstant() {
        // Warsaw, 2026-03-29: at 01:00 UTC the clocks go from 02:00 to 03:00.
        assertEquals("01:59", clock(1_774_745_999_000.0, WARSAW))
        assertEquals("03:00", clock(1_774_746_000_000.0, WARSAW))
        // New York, 2026-03-08: at 07:00 UTC the clocks go from 02:00 to 03:00.
        assertEquals("01:59", clock(1_772_953_199_000.0, NEW_YORK))
        assertEquals("03:00", clock(1_772_953_200_000.0, NEW_YORK))
    }

    /** Warsaw, 2026-10-25: at 01:00 UTC the clocks go back from 03:00 to 02:00. */
    @Test
    fun summerTimeEndsAtItsInstant() {
        assertEquals("02:59", clock(1_792_889_999_000.0, WARSAW))
        assertEquals("02:00", clock(1_792_890_000_000.0, WARSAW))
    }

    /** One zone, the offset of each value's own day: +2 on 1 July, +1 on 7 December. */
    @Test
    fun theOffsetIsTheOneAtTheValuesOwnInstant() {
        assertEquals("13:05", clock(1_782_903_900_000.0, WARSAW))
        assertEquals("05:29", clock(1_796_617_770_000.0, WARSAW))
    }

    @Test
    fun theZoneCanCarryTheTimeAcrossMidnight() {
        // 2026-12-06 23:30 UTC is half past midnight of the 7th in Warsaw.
        assertEquals("00:30", clock(1_796_599_800_000.0, WARSAW))
        // 2026-12-07 03:00 UTC is ten in the evening of the 6th in New York.
        assertEquals("22:00", clock(1_796_612_400_000.0, NEW_YORK))
    }

    @Test
    fun twelveHoursHaveNoLeadingZeroAndNoMarkInAnyZone() {
        assertEquals("1:05", clock(1_782_903_900_000.0, WARSAW, clock24h = false))
        assertEquals("12:30", clock(1_796_599_800_000.0, WARSAW, clock24h = false))
        assertEquals("10:00", clock(1_796_612_400_000.0, NEW_YORK, clock24h = false))
        assertEquals("5:29", clock(1_796_639_370_000.0, NEW_YORK, clock24h = false))
    }

    /** 05:29:59.999 in Warsaw. */
    @Test
    fun aClockTimeInAZoneIsCutNeverAhead() {
        assertEquals("05:29", clock(1_796_617_799_999.0, WARSAW))
    }

    @Test
    fun everyClockValueFollowsTheZone() {
        val clocks = ValueTableGen.rows.filter { it.format == FormatId.CLOCK }
        assertEquals(6, clocks.size)
        for (row in clocks) {
            assertEquals(row.id.value, "05:29", clock(1_796_617_770_000.0, WARSAW, def = row))
        }
    }

    @Test
    fun onlyAClockValueFollowsTheZone() {
        for (row in ValueTableGen.rows.filter { it.format != FormatId.CLOCK }) {
            val live = Reading.Live(1_796_617_770_000.0, 8.0)
            assertEquals(
                row.id.value,
                Formatter.format(row, live, metric, clock24h = true, zone = UTC),
                Formatter.format(row, live, metric, clock24h = true, zone = WARSAW),
            )
        }
    }

    /** A number far outside any ride still makes a time of day, and throws nothing. */
    @Test
    fun aClockFarFromNowStillShowsATimeOfDay() {
        val form = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
        for (raw in listOf(Double.MAX_VALUE, -Double.MAX_VALUE, 1e300, -1e18, 0.0)) {
            for (zone in listOf(UTC, WARSAW, NEW_YORK)) {
                val text = clock(raw, zone)
                assertTrue("$raw in $zone: $text", form.matches(text))
            }
        }
    }

    /** The field takes the zone from its context, for the main and for the second value. */
    @Test
    fun theFieldShowsBothSidesInTheContextsZone() {
        val config = FieldConfig(main = ValueIds.CLOCK_TIME, second = ValueIds.SUNSET)
        val now = Reading.Live(1_796_617_770_000.0)
        val sunset = Reading.Live(1_796_652_840_000.0)
        val content = contentOf(config, now, sunset, assembleCtx(zone = WARSAW))
        assertEquals(MainText.Text("05:29", live = true), content.main)
        val second = Second.Text("15:14", row(ValueIds.SUNSET).secondIcon, live = true)
        assertEquals(second, content.second)
    }

    /** A sample is a time of day already: no zone moves it. */
    @Test
    fun aSampleIsTheSameInEveryZone() {
        val config = FieldConfig(main = ValueIds.CLOCK_TIME)
        assertEquals(
            sampleOf(config, assembleCtx(zone = UTC)),
            sampleOf(config, assembleCtx(zone = NEW_YORK)),
        )
    }

    private fun clock(
        raw: Double,
        zone: ZoneId,
        clock24h: Boolean = true,
        def: ValueDef = row(ValueIds.CLOCK_TIME),
    ): String {
        val shown = Formatter.format(def, Reading.Live(raw), metric, clock24h, zone)
        return (shown as Shown.Text).text
    }

    private companion object {
        val WARSAW: ZoneId = ZoneId.of("Europe/Warsaw")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
