package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state table: which reading of the main and of the second value gives which content. */
class StateTableTest {
    /** What a stream without a number can say. */
    private val states = listOf(
        Reading.Searching, Reading.NoSensor, Reading.NoData(Why.IDLE), Reading.NoData(Why.NO_KEY),
    )

    /** Every reading with neither a number nor a last one. */
    private val withoutANumber: List<Reading> =
        states + states.map { Reading.Stopped(it) } + Why.entries.map { Reading.NoData(it) }

    // The main value.

    @Test
    fun aLiveMainIsItsText() {
        assertMain(text("251"), ValueIds.POWER, Reading.Live(251.0))
        assertMain(text("198"), ValueIds.AVERAGE_POWER, Reading.Live(198.0))
        assertMain(text("214"), ValueIds.NORMALIZED_POWER, Reading.Live(214.0))
        assertMain(text("4/8"), ValueIds.WORKOUT_INTERVAL_COUNT, Reading.Live(4.0, extra = 8.0))
        assertMain(text("3/12"), ValueIds.CLIMB_NUMBER, Reading.Live(3.0, extra = 12.0))
        assertMain(text("3"), ValueIds.CLIMB_NUMBER, Reading.Live(3.0))
        assertMain(text("0"), ValueIds.SPEED, Reading.Live(0.0))
        assertMain(text("0"), ValueIds.POWER, Reading.Live(0.0))
    }

    @Test
    fun aKeptMainWhoseDataStoppedIsItsLastNumber() {
        for (now in states) {
            val held = Reading.Held(Reading.Live(198.0), now, untilMs = null)
            assertMain(text("198"), ValueIds.AVERAGE_POWER, held)
        }
    }

    @Test
    fun aMainWithAReasonOfItsOwnSaysIt() {
        val noRoute = Reading.NoData(Why.NO_ROUTE)
        assertMain(words(StringIds.FIELD_NO_ROUTE), ValueIds.DOPPIO_TO_POI, noRoute)
        val noLap = Reading.NoData(Why.NO_LAP_YET)
        assertMain(words(StringIds.FIELD_NO_LAPS_YET), ValueIds.AVERAGE_POWER_LAST_LAP, noLap)
        // The reason comes before what the value needs.
        assertMain(words(StringIds.FIELD_NO_ROUTE), ValueIds.POWER, noRoute)
        assertMain(words(StringIds.FIELD_NO_LAPS_YET), ValueIds.POWER, noLap)
    }

    /** No flash of a word before the first sample, though POWER needs a sensor. */
    @Test
    fun aMainThatWaitsOrHasNoWordIsDashes() {
        val whys =
            listOf(Why.NOT_YET, Why.NO_POI_AHEAD, Why.OFF_CLIMB, Why.NO_WORKOUT, Why.NO_PROFILE)
        for (why in whys) {
            assertMain(MainText.Dashes, ValueIds.POWER, Reading.NoData(why))
            assertMain(MainText.Dashes, ValueIds.DOPPIO_TO_POI, Reading.NoData(why))
        }
    }

    /** A meter that works has no NP for its first 30 s: "No Sensor" would be wrong there. */
    @Test
    fun aValueThatWarmsUpIsDashesAndNotWithoutASensor() {
        val warming = listOf(
            ValueIds.NORMALIZED_POWER, ValueIds.NORMALIZED_POWER_LAP,
            ValueIds.NORMALIZED_POWER_LAST_LAP,
        )
        assertEquals(warming, shipped.values.filter { it.warmsUp }.map { it.id })
        for (id in warming) {
            assertMain(MainText.Dashes, id, Reading.NoData(Why.NO_KEY))
            for (state in states - Reading.NoData(Why.NO_KEY)) {
                assertMain(words(StringIds.FIELD_NO_SENSOR), id, state)
            }
        }
    }

    @Test
    fun aLiveReadingThatStoppedIsSearching() {
        val searching = words(StringIds.FIELD_SEARCHING)
        for (now in states) {
            val held = Reading.Held(Reading.Live(251.0), now, untilMs = UNTIL)
            assertMain(searching, ValueIds.POWER, held)
            assertMain(searching, ValueIds.POWER, Reading.Stopped(now))
            assertMain(searching, ValueIds.SPEED, Reading.Stopped(now))
        }
    }

    @Test
    fun aMainThatNeverHadANumberSaysWhatItNeeds() {
        val expected = mapOf(
            ValueIds.ELEVATION_REMAINING to words(StringIds.FIELD_NO_ROUTE),
            ValueIds.SUNSET to words(StringIds.FIELD_NO_GPS_SIGNAL),
            ValueIds.POWER to words(StringIds.FIELD_NO_SENSOR),
            ValueIds.WORKOUT_POWER_TARGET to MainText.Dashes,
            ValueIds.SPEED to MainText.Dashes,
            ValueIds.DOPPIO_DRAIN to MainText.Dashes,
        )
        for ((id, main) in expected) for (state in states) assertMain(main, id, state)
    }

    /**
     * Once a lap is done the gate gives no reason any more, so a last-lap value without a number
     * says what its lap value beside it says: LAST LAP POWER is `No Sensor`, as LAP POWER.
     */
    @Test
    fun aLastLapValueAfterALapSaysWhatTheLapValueSays() {
        val pairs = mapOf(
            ValueIds.AVERAGE_POWER_LAST_LAP to ValueIds.POWER_LAP,
            ValueIds.NORMALIZED_POWER_LAST_LAP to ValueIds.NORMALIZED_POWER_LAP,
            ValueIds.POWER_TO_WEIGHT_LAST_LAP to ValueIds.POWER_TO_WEIGHT_LAP,
            ValueIds.AVERAGE_HR_LAST_LAP to ValueIds.AVERAGE_LAP_HR,
            ValueIds.AVERAGE_CADENCE_LAST_LAP to ValueIds.CADENCE_LAP,
            ValueIds.AVERAGE_SPEED_LAST_LAP to ValueIds.AVERAGE_SPEED_LAP,
            ValueIds.ELEVATION_GAIN_LAST_LAP to ValueIds.ELEVATION_GAIN_LAP,
            ValueIds.ELEVATION_LOSS_LAST_LAP to ValueIds.ELEVATION_LOSS_LAP,
            ValueIds.DISTANCE_LAP_LAST_LAP to ValueIds.DISTANCE_LAP,
            ValueIds.ELAPSED_TIME_LAST_LAP to ValueIds.ELAPSED_TIME_LAP,
        )
        val gated = shipped.values.filter { it.gate == Gate.LAP_DONE }.map { it.id }
        assertEquals(gated.toSet(), pairs.keys)
        for ((lastLap, lap) in pairs) for (state in states) {
            assertMain(mainOf(lap, state), lastLap, state)
        }
        for (state in states) {
            assertMain(words(StringIds.FIELD_NO_SENSOR), ValueIds.AVERAGE_POWER_LAST_LAP, state)
            assertMain(MainText.Dashes, ValueIds.ELAPSED_TIME_LAST_LAP, state)
        }
    }

    /** A zone is a second value only. A record can still hold one as the main. */
    @Test
    fun aZoneAsTheMainIsDashes() {
        assertMain(MainText.Dashes, ValueIds.HR_ZONE, Reading.Live(2.0))
    }

    // The second value.

    @Test
    fun aLiveSecondIsItsTextOrItsZone() {
        assertSecond(secondText(ValueIds.POWER, "251"), ValueIds.POWER, Reading.Live(251.0))
        assertSecond(powerZone(3), ValueIds.POWER_ZONE, Reading.Live(3.0))
        assertSecond(secondText(ValueIds.SPEED, "0"), ValueIds.SPEED, Reading.Live(0.0))
        val climb = ValueIds.CLIMB_NUMBER
        assertSecond(secondText(climb, "3/12"), climb, Reading.Live(3.0, extra = 12.0))
        assertSecond(secondText(climb, "3"), climb, Reading.Live(3.0))
    }

    @Test
    fun aKeptSecondWhoseDataStoppedIsItsLastNumber() {
        for (now in states) {
            val held = Reading.Held(Reading.Live(198.0), now, untilMs = null)
            val last = secondText(ValueIds.AVERAGE_POWER, "198")
            assertSecond(last, ValueIds.AVERAGE_POWER, held)
        }
        val interval = Reading.Held(Reading.Live(4.0, extra = 8.0), Reading.Searching, null)
        val ofTotal = secondText(ValueIds.WORKOUT_INTERVAL_COUNT, "4/8")
        assertSecond(ofTotal, ValueIds.WORKOUT_INTERVAL_COUNT, interval)
    }

    @Test
    fun aSecondInTheBlipOfALiveReadingIsHeld() {
        for (now in states) {
            val text = Second.Held(secondText(ValueIds.POWER, "251"))
            val number = Reading.Held(Reading.Live(251.0), now, untilMs = UNTIL)
            assertSecond(text, ValueIds.POWER, number)
            val zone = Reading.Held(Reading.Live(3.0), now, untilMs = UNTIL)
            assertSecond(Second.Held(powerZone(3)), ValueIds.POWER_ZONE, zone)
        }
    }

    /** The row says which values keep their last number, not the deadline of the reading. */
    @Test
    fun aHeldReadingIsReadByTheKindOfItsValue() {
        val last = Reading.Live(198.0)
        val blip = Reading.Held(last, Reading.Searching, UNTIL)
        assertMain(text("198"), ValueIds.AVERAGE_POWER, blip)
        assertSecond(secondText(ValueIds.AVERAGE_POWER, "198"), ValueIds.AVERAGE_POWER, blip)
        val kept = Reading.Held(last, Reading.Searching, untilMs = null)
        assertMain(words(StringIds.FIELD_SEARCHING), ValueIds.POWER, kept)
        assertSecond(Second.Held(secondText(ValueIds.POWER, "198")), ValueIds.POWER, kept)
    }

    @Test
    fun aSecondWithoutANumberIsMissingWithItsIcon() {
        for (id in listOf(ValueIds.POWER, ValueIds.AVERAGE_POWER, ValueIds.POWER_ZONE)) {
            val isZone = id == ValueIds.POWER_ZONE
            val chip = if (isZone) powerZone(1) else null
            val missing = Second.Missing(row(id).secondIcon, isZone, chip)
            for (reading in withoutANumber) assertSecond(missing, id, reading)
        }
    }

    // The field.

    /** `null` is a Single shot; a second value without a number is [Second.Missing]. */
    @Test
    fun theRecordSaysWhetherTheFieldIsASingleShot() {
        val single = FieldConfig(main = ValueIds.SPEED)
        assertNull(contentOf(single, Reading.Live(7.0)).second)
        assertNull(contentOf(single, Reading.Live(7.0), second = Reading.Live(7.0)).second)
    }

    @Test
    fun aConfiguredValueWithoutAReadingHasNotArrivedYet() {
        val values = contentOf(FieldConfig(ValueIds.POWER, ValueIds.HEART_RATE), null, null)
        assertEquals(MainText.Dashes, values.main)
        assertEquals(Second.Missing(IconIds.HR_HEART), values.second)
    }

    @Test
    fun aFieldHasTheNameTheIconsAndTheSampleTextsOfItsValues() {
        assertEquals(
            FieldContent.Values(
                name = FieldName("Name Of power", listOf("Short power")),
                icons = listOf(IconIds.BOLT),
                main = text("99"),
                second = Second.Missing(IconIds.HR_HEART),
                nameProbe = NameProbe(main = "251", second = "142"),
                mainRoom = "000",
            ),
            contentOf(
                FieldConfig(ValueIds.POWER, ValueIds.HEART_RATE),
                Reading.Live(99.0),
                Reading.NoSensor,
            ),
        )
        val zone = contentOf(FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE), Reading.NoSensor)
        assertEquals(NameProbe(main = "142", second = "zOnE 2"), zone.nameProbe)
        val single = contentOf(FieldConfig(ValueIds.SUNSET), Reading.NoSensor)
        assertEquals(NameProbe(main = "19:42", second = null), single.nameProbe)
    }

    /** The main's typical length, in the rider's units, with a second value and without. */
    @Test
    fun aFieldHasTheRoomOfItsMainAPairAndASingleAlike() {
        fun room(main: ValueId, second: ValueId?, units: UnitSystem = UnitSystem.METRIC) =
            contentOf(
                FieldConfig(main, second), Reading.Live(0.0), Reading.Live(1.0),
                assembleCtx(units = UnitPrefs(units, units)),
            ).mainRoom
        assertEquals("000", room(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR))
        assertEquals("000", room(ValueIds.HEART_RATE, ValueIds.HR_ZONE))
        assertEquals("00", room(ValueIds.CADENCE, ValueIds.POWER))
        assertEquals("00.0", room(ValueIds.SPEED, ValueIds.AVERAGE_SPEED))
        assertEquals("000", room(ValueIds.VERTICAL_SPEED, ValueIds.ELEVATION_GAIN))
        val feet = UnitSystem.IMPERIAL
        assertEquals("0000", room(ValueIds.VERTICAL_SPEED, ValueIds.ELEVATION_GAIN, feet))
        assertEquals(null, room(ValueIds.ELEVATION_GAIN, ValueIds.VERTICAL_SPEED))
        assertEquals("000", room(ValueIds.POWER, second = null))
        assertEquals("00.0", room(ValueIds.SPEED, second = null))
    }

    @Test
    fun aLiveFieldFollowsTheRidersUnitsAndClock() {
        val pair = FieldConfig(ValueIds.SUNSET, ValueIds.DISTANCE)
        val sunset = Reading.Live((19 * 60 + 42) * 60_000.0)
        val metric = contentOf(pair, sunset, Reading.Live(16_093.44))
        assertEquals(text("19:42"), metric.main)
        assertEquals(secondText(ValueIds.DISTANCE, "16.1"), metric.second)
        val miles = UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)
        val ctx = assembleCtx(units = miles, clock24h = false)
        val imperial = contentOf(pair, sunset, Reading.Live(16_093.44), ctx)
        assertEquals(text("7:42"), imperial.main)
        assertEquals(secondText(ValueIds.DISTANCE, "10.0"), imperial.second)
        val reversed = FieldConfig(ValueIds.DISTANCE, ValueIds.SUNSET)
        val other = contentOf(reversed, Reading.Live(16_093.44), sunset, ctx)
        assertEquals(text("10.0"), other.main)
        assertEquals(secondText(ValueIds.SUNSET, "7:42"), other.second)
    }

    /** On a ride page it says to tap it; in a preview, which takes no tap, to open Doppio. */
    @Test
    fun aBlendWithoutAMainOrWithAnUnknownValueIsUnset() {
        val unset = FieldContent.Unset(
            name = FieldName("Blend No. 3", emptyList()),
            glyph = IconIds.DP_GLYPH,
            hint = "Word Of field_hint",
            hintShort = "Word Of field_hint_short",
        )
        val tapped = unset.copy(
            hint = "Word Of field_hint_tap",
            hintShort = "Word Of field_hint_tap_short",
        )
        val unknown = ValueId("doppio:NOT_IN_THIS_BUILD")
        val configs = listOf(
            FieldConfig(),
            FieldConfig(second = ValueIds.SPEED),
            FieldConfig(main = unknown),
            FieldConfig(main = unknown, second = ValueIds.SPEED),
            FieldConfig(main = ValueIds.SPEED, second = unknown),
        )
        val live = Reading.Live(7.0)
        for (config in configs) {
            val content = FieldAssembler.content(slot, config, live, live, assembleCtx())
            assertEquals("$config", tapped, content)
            val preview =
                FieldAssembler.content(slot, config, live, live, assembleCtx(), preview = true)
            assertEquals("$config", unset, preview)
            assertEquals("$config", unset, FieldAssembler.sample(slot, config, assembleCtx()))
        }
    }

    /** The words as a rider reads them, in the Karoo's own casing. */
    @Test
    fun theWordsOfTheShippedTable() {
        val english = Lang("en")
        val ctx = assembleCtx(
            strings = StringTables.strings(english),
            names = StringTables.fieldNames(english),
        )
        fun main(id: ValueId, reading: Reading): MainText =
            contentOf(FieldConfig(id), reading, ctx = ctx).main

        val stopped = Reading.Stopped(Reading.Searching)
        assertEquals(MainText.Words("Searching..."), main(ValueIds.POWER, stopped))
        assertEquals(MainText.Words("No Sensor"), main(ValueIds.POWER, Reading.NoSensor))
        val route = main(ValueIds.TIME_OF_ARRIVAL, Reading.Searching)
        assertEquals(MainText.Words("No Route"), route)
        assertEquals(MainText.Words("No GPS Signal"), main(ValueIds.SUNSET, Reading.Searching))
        val lap = main(ValueIds.ELAPSED_TIME_LAST_LAP, Reading.NoData(Why.NO_LAP_YET))
        assertEquals(MainText.Words("No Laps Yet", yields = true), lap)
        assertEquals(
            FieldContent.Unset(
                FieldName("BLEND 3", emptyList()),
                IconIds.DP_GLYPH,
                "Tap to set it up",
                "Tap to set up",
            ),
            FieldAssembler.content(slot, FieldConfig(), null, null, ctx),
        )
    }

    // Every value of the catalogue.

    /** [Need] and `keepsLast` of a row decide, so a new value needs no code. */
    @Test
    fun everyValueWithoutANumberFollowsItsRow() {
        val values = shipped.values.filter { it.role != Role.SECOND_ONLY }
        assertEquals("values that may be the main", 101, values.size)
        for (def in values) {
            val last = Reading.Live(3.0, extra = 8.0)
            val shown = mainOf(def.id, last)
            assertTrue("${def.id.value}: $shown", shown is MainText.Text)
            val searching = words(StringIds.FIELD_SEARCHING)
            val need = when (def.needs) {
                Need.ROUTE -> words(StringIds.FIELD_NO_ROUTE)
                Need.GPS -> words(StringIds.FIELD_NO_GPS_SIGNAL)
                Need.SENSOR -> words(StringIds.FIELD_NO_SENSOR)
                Need.WORKOUT, Need.NONE -> MainText.Dashes
            }
            for (now in states) {
                val held = Reading.Held(last, now, if (def.keepsLast) null else UNTIL)
                assertMain(if (def.keepsLast) shown else searching, def.id, held)
                val warming = def.warmsUp && now == Reading.NoData(Why.NO_KEY)
                assertMain(if (warming) MainText.Dashes else need, def.id, now)
            }
        }
    }

    /** Whatever the streams say, the icons stay and every text and every zone is live. */
    @Test
    fun noReadingChangesAnIconOrGivesAnIdleText() {
        val last = Reading.Live(3.0, extra = 8.0)
        val readings = withoutANumber + last +
            states.flatMap { listOf(Reading.Held(last, it, UNTIL), Reading.Held(last, it, null)) }
        for (def in shipped.values) {
            for (reading in readings) {
                val where = "${def.id.value} $reading"
                val values = contentOf(FieldConfig(def.id, def.id), reading, reading)
                assertEquals(where, def.icons, values.icons)
                assertTrue(where, (values.main as? MainText.Text)?.live ?: true)
                assertLive(where, checkNotNull(values.second) { where }, def.secondIcon)
            }
        }
    }

    private fun assertLive(where: String, second: Second, icon: Any?) {
        when (second) {
            is Second.Text -> assertEquals(where, true to icon, second.live to second.icon)
            is Second.Zone -> assertEquals(where, true to icon, second.live to second.icon)
            is Second.Missing -> assertEquals(where, icon, second.icon)
            is Second.Held -> {
                assertTrue(where, second.last is Second.Text || second.last is Second.Zone)
                assertLive(where, second.last, icon)
            }
        }
    }

    private fun assertMain(expected: MainText, id: ValueId, reading: Reading) =
        assertEquals("${id.value} as the main, $reading", expected, mainOf(id, reading))

    private fun mainOf(id: ValueId, reading: Reading): MainText =
        contentOf(FieldConfig(id), reading).main

    private fun assertSecond(expected: Second, id: ValueId, reading: Reading) = assertEquals(
        "${id.value} as the second, $reading",
        expected,
        contentOf(FieldConfig(ValueIds.SPEED, id), Reading.Live(7.0), reading).second,
    )

    private fun text(text: String): MainText = MainText.Text(text, live = true)

    /** Of all words only "No Laps Yet" makes room for a second value. */
    private fun words(id: StringId): MainText =
        MainText.Words("Word Of ${id.value}", yields = id == StringIds.FIELD_NO_LAPS_YET)

    private fun secondText(id: ValueId, text: String): Second =
        Second.Text(text, row(id).secondIcon, live = true)

    private fun powerZone(n: Int): Second.Zone =
        Second.Zone(n, 7, ZoneKind.POWER, "zOnE", row(ValueIds.POWER_ZONE).secondIcon, live = true)

    private companion object {
        /** Some deadline: the assembler reads the kind of a value, never the clock. */
        const val UNTIL = 1L
    }
}
