package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.ColourDef
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightIdle
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.moved
import com.alex.karoo.doppio.app.core.model.tapOf
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.sun.Place
import com.alex.karoo.doppio.app.core.values.derived.AirMemory
import com.alex.karoo.doppio.app.core.values.derived.AirSpan
import com.alex.karoo.doppio.app.core.values.derived.ClimbStart
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the codec tolerates on read, what it keeps on write, and what it reports. */
class SettingsCodecTest {
    private val codec = SettingsCodec(Colours)

    /** An absent record. */
    private val fresh = codec.read(MapKeyValue()).snapshot

    /** The file of a rider with ten Blends (KE-200): each stays, and the new ones are empty. */
    @Test
    fun tenBlendsStayAsTheyAreAndTheNewOnesAreEmpty() {
        val stored = (1..10).map {
            "field.$it" to """{"main":"SPEED","bellVolume":${it % 8 + 1}}"""
        }
        val old = codec.read(MapKeyValue(*stored.toTypedArray())).snapshot
        assertEquals(
            (1..10).map { FieldConfig(main = ValueId("SPEED"), bellVolume = it % 8 + 1) } +
                List(5) { FieldConfig() },
            old.fields,
        )
        val fields = old.fields.toMutableList().also { it[14] = FieldConfig(main = ValueId("HR")) }
        assertEquals(setOf("field.15"), codec.merge(old, old.copy(fields = fields)).changed)
    }

    // A specialty field (KE-201).

    /** Its three cards are in one record: the left one's keys are named as a Blend's. */
    @Test
    fun aTrioIsReadAndWrittenUnderItsKeys() {
        val trio = SpecialConfig(
            kind = SpecialIds.TRIO,
            cards = listOf(
                FieldConfig(SPEED, AVERAGE, TapIds.RING_BELL, bellVolume = 3),
                FieldConfig(ValueId("SMOOTHED_3S_AVERAGE_POWER")),
                FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
            ),
            names = CardNames.SMALLER,
            secondIcon = false,
            averageTitle = AverageTitle.BAR_ABOVE,
            averageColour = AverageColour.NAME,
        )
        val kv = MapKeyValue()
        assertEquals(setOf("special.2"), edit(kv) { copy(specials = specials.with(2, trio)) })
        assertEquals(
            """{"kind":"trio","main":"SPEED","second":"AVERAGE_SPEED",""" +
                """"main2":"SMOOTHED_3S_AVERAGE_POWER","main3":"HEART_RATE",""" +
                """"second3":"HR_ZONE","names":"smaller","secondIcon":false,""" +
                """"averageTitle":"bar_above","averageColour":"name",""" +
                """"tap":"ring_bell","bellVolume":3}""",
            kv.map["special.2"],
        )
        val read = codec.read(kv).snapshot.specials
        assertEquals(trio, read[1])
        assertEquals(List(Specials.COUNT - 1) { SpecialConfig() }, read - trio)
    }

    /** A card that moved is stored with the tap still the field's (KE-242). */
    @Test
    fun aTrioWhoseCardsMovedKeepsItsTap() {
        val bell = FieldConfig(SPEED, AVERAGE, TapIds.RING_BELL, bellVolume = 3)
        val trio = SpecialConfig(
            SpecialIds.TRIO, listOf(bell, FieldConfig(ValueId("CADENCE")), FieldConfig()),
        )
        val kv = MapKeyValue()
        edit(kv) { copy(specials = specials.with(2, trio)) }
        edit(kv) { copy(specials = specials.with(2, trio.moved(0, 2))) }
        assertEquals(
            """{"kind":"trio","main":"CADENCE","tap":"ring_bell","bellVolume":3,""" +
                """"main3":"SPEED","second3":"AVERAGE_SPEED"}""",
            kv.map["special.2"],
        )
        assertEquals(trio.moved(0, 2), codec.read(kv).snapshot.specials[1])
    }

    /**
     * A field of one value (KE-206): its pair is in the first card, so what the switch of Power
     * says is the main value, and no key of its own. The icon of its tap is stored as a Blend's.
     */
    @Test
    fun aFieldOfOneValueIsReadAndWrittenUnderItsKeys() {
        val kv = MapKeyValue()
        val average = ValueId("AVERAGE_POWER")
        for (main in listOf("SMOOTHED_3S_AVERAGE_POWER", "POWER", "SMOOTHED_10S_AVERAGE_POWER")) {
            val power = SpecialConfig(
                SpecialIds.POWER,
                listOf(FieldConfig(ValueId(main), average), FieldConfig(), FieldConfig()),
            )
            edit(kv) { copy(specials = specials.with(3, power)) }
            val text = """{"kind":"power","main":"$main","second":"AVERAGE_POWER"}"""
            assertEquals(text, kv.map["special.3"])
            assertEquals(power, codec.read(kv).snapshot.specials[2])
        }
        val bell = FieldConfig(
            ValueId("HEART_RATE"), ValueId("AVERAGE_HR"), TapIds.RING_BELL,
            tapIcon = true, tapIconColour = TapIconColour.GREY, bellVolume = 3,
        )
        val rate =
            SpecialConfig(SpecialIds.HEART_RATE, listOf(bell, FieldConfig(), FieldConfig()))
        edit(kv) { copy(specials = specials.with(1, rate)) }
        assertEquals(
            """{"kind":"heart_rate","main":"HEART_RATE","second":"AVERAGE_HR",""" +
                """"tap":"ring_bell","tapIcon":true,"tapIconColour":"grey","bellVolume":3}""",
            kv.map["special.1"],
        )
        assertEquals(rate, codec.read(kv).snapshot.specials[0])
    }

    /** Its own style (KE-209) is one object for all cards, with the keys of a Blend's. */
    @Test
    fun aTriosOwnStyleIsWrittenAndReadBack() {
        val kv = MapKeyValue()
        for (own in listOf(OWN) + oneByOne) {
            val trio = SpecialConfig(SpecialIds.TRIO, style = own)
            edit(kv) { copy(specials = specials.with(1, trio)) }
            assertEquals(trio, codec.read(kv).snapshot.specials[0])
        }
        val own = StylePatch(colour = MINT, secondaryLine = Line.ABOVE)
        edit(kv) { copy(specials = specials.with(1, SpecialConfig(SpecialIds.TRIO, style = own))) }
        assertEquals(
            """{"kind":"trio","style":{"secondaryLine":"above","colour":"mint"}}""",
            kv.map["special.1"],
        )
        edit(kv) { copy(specials = specials.with(1, SpecialConfig(SpecialIds.TRIO))) }
        assertEquals("""{"kind":"trio"}""", kv.map["special.1"])
    }

    @Test
    fun anAbsentPlaceIsEmpty() {
        assertEquals(List(Specials.COUNT) { SpecialConfig() }, fresh.specials)
        assertNull(fresh.specials.first().kind)
        assertEquals(CardNames.SHORT, fresh.specials.first().names)
    }

    /** A kind of a later build: read as it is, so the place draws as empty, and kept. */
    @Test
    fun aKindThisBuildLacksIsKept() {
        val kv = MapKeyValue("special.1" to """{"kind":"dial","main":"SPEED","needle":7}""")
        val read = codec.read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(SpecialId("dial"), read.snapshot.specials[0].kind)
        edit(kv) {
            copy(specials = specials.with(1, specials[0].copy(names = CardNames.SMALLER)))
        }
        assertEquals(
            """{"kind":"dial","main":"SPEED","needle":7,"names":"smaller"}""",
            kv.map["special.1"],
        )
    }

    /** Cleared, the place reads as a new one. */
    @Test
    fun aClearedPlaceReadsAsEmpty() {
        val kv = MapKeyValue("special.4" to """{"kind":"trio","main":"SPEED","main2":"CADENCE"}""")
        edit(kv) { copy(specials = specials.with(4, SpecialConfig())) }
        assertEquals(SpecialConfig(), codec.read(kv).snapshot.specials[3])
    }

    @Test
    fun aDamagedPlaceIsReportedAndTheOthersStay() {
        val kv = MapKeyValue("special.1" to "{", "special.2" to """{"kind":"trio"}""")
        val read = codec.read(kv)
        assertEquals(listOf("special.1"), read.corrupt)
        assertEquals(SpecialIds.TRIO, read.snapshot.specials[1].kind)
    }

    // Absent records and absent keys.

    @Test
    fun anEmptyFileReadsAsAFreshInstall() {
        assertEquals(List(Blends.COUNT) { FieldConfig() }, fresh.fields)
        // Every default as a literal, so a default that changes is noticed.
        assertEquals(
            StyleSettings(
                layout = Layout.BASELINE,
                iconOrder = IconOrder.MAIN_FIRST,
                secondarySize = SecondarySize.DEFAULT,
                secondaryFont = SecondaryFont.VALUE,
                secondaryLine = Line.BELOW,
                longNames = LongNames.SHORTEN,
                mainSize = MainSize.PER_FIELD,
                colour = ColourId("karoo"),
                highlight = Highlight.MAIN,
                zoneColours = ZoneColours.SHADES,
                zoneTint = ZoneTint.ALWAYS_COLOUR,
                lapAvgBar = false,
                zoneLook = ZoneLook.BAR,
                zoneNumber = true,
                averageBar = false,
                over1000 = false,
                lastZones = true,
                barOneColour = null,
                zoneMain = false,
            ),
            fresh.style,
        )
        assertEquals(
            AppSettings(
                language = null,
                // Absent: on while the Karoo is in English (KE-112).
                fieldNamesEnglish = null,
                updateNotices = true,
                dataIcons = true,
                animateExamples = true,
                topButtonArrows = false,
                buttonText = false,
            ),
            fresh.app,
        )
        assertEquals(
            AppState(
                introDone = false,
                seenOnRide = false,
                whatsNewSeen = null,
                kitSeen = false,
            ),
            fresh.state,
        )
        assertEquals(emptyMap<String, Any>(), fresh.raw)
        assertEquals(emptyList<String>(), codec.read(MapKeyValue()).corrupt)
    }

    @Test
    fun aMissingKeyReadsAsItsDefault() {
        val kv = MapKeyValue(
            "field.2" to """{"second":"CADENCE"}""",
            "style" to """{"layout":"header"}""",
            "app" to """{"updateNotices":false}""",
            "state" to """{"introDone":true}""",
        )
        val read = codec.read(kv)
        assertEquals(FieldConfig(second = ValueId("CADENCE")), read.snapshot.fields[1])
        assertEquals(StyleSettings(layout = Layout.HEADER), read.snapshot.style)
        assertEquals(AppSettings(updateNotices = false), read.snapshot.app)
        assertEquals(AppState(introDone = true), read.snapshot.state)
        assertEquals(emptyList<String>(), read.corrupt)
    }

    @Test
    fun aStyleRecordOfABuildWithoutZoneTintReadsAlwaysColour() =
        assertEquals(ZoneTint.ALWAYS_COLOUR, codec.style("""{"headerLapAvgBar":false}""")?.zoneTint)

    /**
     * An added key with its default: a record from before Main name and icon reads Muted, the
     * default since 2026-12-09 (KE-105; no build had been released).
     */
    @Test
    fun aStyleRecordOfABuildWithoutMainToneReadsMuted() =
        assertEquals(MainTone.MUTED, codec.style("""{"headerLapAvgBar":false}""")?.mainTone)

    /**
     * An added key with its default: a record from before Bold main value and Bold second value
     * reads Off for both, as no build had been released (KE-111). No schema step.
     */
    @Test
    fun aStyleRecordOfABuildWithoutBoldReadsOff() {
        val style = codec.style("""{"headerLapAvgBar":false}""")!!
        assertEquals(Bold.OFF, style.mainBold)
        assertEquals(Bold.OFF, style.secondBold)
    }

    @Test
    fun aStyleRecordOfABuildWithoutLapAvgBarReadsOff() =
        assertEquals(false, codec.style("""{"headerLapAvgBar":false}""")?.lapAvgBar)

    /**
     * Header's own lap average bar (KE-141) is a new key with a default: a record of an earlier
     * build reads it On, whatever its Baseline bar holds, and no migration step moves either.
     */
    @Test
    fun aStyleRecordOfABuildWithoutHeadersBarReadsOn() {
        val style = codec.style("""{"layout":"header","lapAvgBar":false}""")!!
        assertEquals(true, style.headerLapAvgBar)
        assertEquals(false, style.lapAvgBar)
    }

    @Test
    fun anAppRecordOfABuildWithoutTheAccessibilitySwitchesReadsOff() {
        val app = codec.app("""{"animateExamples":false}""")!!
        assertEquals(false, app.topButtonArrows)
        assertEquals(false, app.buttonText)
    }

    @Test
    fun aStateRecordOfABuildWithoutKitSeenReadsFalse() =
        assertEquals(false, codec.state("""{"introDone":true}""")?.kitSeen)

    @Test
    fun anAbsentLanguageAndAJsonNullBothFollowTheKaroo() {
        for (text in listOf("{}", """{"language":null}""")) {
            assertNull(text, codec.app(text)!!.language)
        }
    }

    @Test
    fun aJsonNullUnderAKeyThatIsNeverNullReadsAsItsDefault() {
        val style = codec.style("""{"layout":null,"secondarySize":null,"headerLapAvgBar":null}""")
        assertEquals(StyleSettings(), style)
        assertEquals(TapId("none"), codec.field("""{"tap":null}""")!!.tap)
    }

    @Test
    fun whatsNewSeenAsJsonNullReadsAsAbsent() =
        assertNull(codec.state("""{"whatsNewSeen":null}""")!!.whatsNewSeen)

    // Every known key.

    @Test
    fun everyKeyIsReadAndWrittenUnderItsName() {
        val style = """{"layout":"header","iconOrder":"secondary_first",""" +
            """"secondarySize":"plus_3","secondaryFont":"narrow",""" +
            """"secondaryLine":"above","longNames":"wrap",""" +
            """"mainSize":"same","colour":"mint","highlight":"secondary",""" +
            """"zoneColours":"one","zoneTint":"follow_highlight",""" +
            """"lapAvgBar":true,"mainBold":"plus_2",""" +
            """"secondBold":"plus_3","headerLapAvgBar":false,""" +
            """"zoneLook":"tenths","zoneNumber":false,"averageBar":true,""" +
            """"over1000":true,"lastZones":false,"barOneColour":true,""" +
            """"zoneMain":true}"""
        val expected = fresh.copy(
            fields = fresh.fields.replace(Slot(10), FieldConfig(SPEED, AVERAGE, TapId("swap"))),
            style = StyleSettings(
                layout = Layout.HEADER,
                iconOrder = IconOrder.SECONDARY_FIRST,
                secondarySize = SecondarySize.PLUS_3,
                secondaryFont = SecondaryFont.NARROW,
                secondaryLine = Line.ABOVE,
                longNames = LongNames.WRAP,
                mainSize = MainSize.SAME,
                colour = MINT,
                highlight = Highlight.SECONDARY,
                zoneColours = ZoneColours.ONE,
                zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
                lapAvgBar = true,
                mainBold = Bold.PLUS_2,
                secondBold = Bold.PLUS_3,
                headerLapAvgBar = false,
                zoneLook = ZoneLook.TENTHS,
                zoneNumber = false,
                averageBar = true,
                over1000 = true,
                lastZones = false,
                barOneColour = true,
                zoneMain = true,
            ),
            app = AppSettings(Lang("uk"), true, false, false, false, true, true),
            state = AppState(true, true, "1.2.0", true, updateSeen = "1.1.0"),
        )
        val kv = MapKeyValue()
        val merged = codec.merge(fresh, expected)
        kv.write(merged.changed.associateWith { merged.snapshot.text(it) })
        assertEquals(
            mapOf(
                "field.10" to """{"main":"SPEED","second":"AVERAGE_SPEED","tap":"swap"}""",
                "style" to style,
                "app" to """{"language":"uk","fieldNamesEnglish":true,"updateNotices":false,""" +
                    """"dataIcons":false,"animateExamples":false,"topButtonArrows":true,""" +
                    """"buttonText":true}""",
                "state" to """{"introDone":true,"seenOnRide":true,"whatsNewSeen":"1.2.0",""" +
                    """"kitSeen":true,"updateSeen":"1.1.0"}""",
            ),
            kv.map,
        )
        val read = codec.read(kv).snapshot
        assertEquals(expected.style, read.style)
        assertEquals(expected.app, read.app)
        assertEquals(expected.state, read.state)
        assertEquals(FieldConfig(SPEED, AVERAGE), read.fields[9])
    }

    @Test
    fun everyEnumConstantIsReadAndWrittenAsItsStoredText() {
        val ofOthers = setOf(
            "CardColour", "HomeRider", "TapIconColour", "CardNames", "NightMode", "NightIdle",
            "AverageTitle", "AverageColour",
        )
        assertEquals(codec.enumTexts.keys, enumKeys.values.toSet() + ofOthers)
        for ((key, name) in enumKeys) {
            val texts = codec.enumTexts.getValue(name)
            for (from in texts) for (to in texts - from) {
                val kv = MapKeyValue("style" to """{"$key":"$from"}""")
                edit(kv) { copy(style = codec.style("""{"$key":"$to"}""")!!) }
                assertEquals("""{"$key":"$to"}""", kv.map["style"])
            }
        }
    }

    /** Who rides on Home (KE-204): stored as its id, and a record without one reads road. */
    @Test
    fun theHomeRiderIsReadAndWrittenAsItsId() {
        val kv = MapKeyValue("app" to "{}")
        assertEquals(HomeRider.ROAD, codec.read(kv).snapshot.app.homeRider)
        for (rider in HomeRider.entries.drop(1)) {
            edit(kv) { copy(app = app.copy(homeRider = rider)) }
            assertEquals("""{"homeRider":"${rider.id}"}""", kv.map["app"])
            assertEquals(rider, codec.read(kv).snapshot.app.homeRider)
        }
    }

    /** The card colour (KE-113): blue, purple and back. */
    @Test
    fun theCardColourIsReadAndWrittenAsItsStoredText() {
        val kv = MapKeyValue("app" to """{"cardColour":"blue"}""")
        assertEquals(CardColour.BLUE, codec.read(kv).snapshot.app.cardColour)
        edit(kv) { copy(app = app.copy(cardColour = CardColour.PURPLE)) }
        assertEquals("""{"cardColour":"purple"}""", kv.map["app"])
        assertEquals(CardColour.PURPLE, codec.read(kv).snapshot.app.cardColour)
    }

    @Test
    fun anAppRecordWithoutACardColourReadsBlue() =
        assertEquals(CardColour.BLUE, codec.app("{}")?.cardColour)

    /** Light or dark app? (KE-176), there and back, the default too once the rider picked it. */
    @Test
    fun lightOrDarkIsReadAndWrittenAsItsStoredText() {
        val kv = MapKeyValue("app" to """{"nightMode":"light"}""")
        for (mode in listOf(NightMode.DARK, NightMode.AUTO, NightMode.LIGHT)) {
            edit(kv) { copy(app = app.copy(nightMode = mode)) }
            assertEquals("""{"nightMode":"${mode.name.lowercase()}"}""", kv.map["app"])
            assertEquals(mode, codec.read(kv).snapshot.app.nightMode)
        }
        val idle = MapKeyValue("app" to """{"nightIdle":"light"}""")
        for (way in listOf(NightIdle.DARK, NightIdle.SUNSET, NightIdle.LIGHT)) {
            edit(idle) { copy(app = app.copy(nightIdle = way)) }
            assertEquals("""{"nightIdle":"${way.name.lowercase()}"}""", idle.map["app"])
            assertEquals(way, codec.read(idle).snapshot.app.nightIdle)
        }
    }

    /**
     * A record of a build before Light or dark app? is Automatic, and its rider was not asked. A
     * way that only a later build has reads as the default too, and stays stored.
     */
    @Test
    fun aRecordWithoutLightOrDarkOrWithAnUnknownWayIsAutomatic() {
        val app = codec.app("""{"updateNotices":false}""")!!
        assertEquals(NightMode.AUTO, app.nightMode)
        assertEquals(NightIdle.SUNSET, app.nightIdle)
        val state = codec.state("""{"introDone":true}""")!!
        assertEquals(false, state.nightAsked)
        assertEquals("the pages of KE-214 are to come", null, state.updateSeen)
        val kv = MapKeyValue("app" to """{"nightMode":"dusk"}""")
        assertEquals(NightMode.AUTO, codec.read(kv).snapshot.app.nightMode)
        edit(kv) { copy(app = app.copy(updateNotices = false)) }
        assertEquals("""{"nightMode":"dusk","updateNotices":false}""", kv.map["app"])
    }

    /** Where the last ride was: whole degrees and the zone, or nothing at all. */
    @Test
    fun theLastPlaceIsThereAndBackAndABrokenOneIsNone() {
        val place = LastPlace(Place(lat = -34, lng = 151), "Australia/Sydney")
        val text = SettingsCodec.placeText(place)
        assertEquals("""{"lat":-34,"lng":151,"zone":"Australia/Sydney"}""", text)
        assertEquals(place, SettingsCodec.readPlace(MapKeyValue("place" to text)))
        val broken = listOf(
            "", "[]", "{}", """{"lat":52,"lng":21}""",
            """{"lat":91,"lng":21,"zone":"Europe/Oslo"}""",
            """{"lat":52,"lng":181,"zone":"Europe/Oslo"}""",
        )
        for (bad in broken) {
            assertEquals(bad, null, SettingsCodec.readPlace(MapKeyValue("place" to bad)))
        }
        assertEquals(null, SettingsCodec.readPlace(MapKeyValue()))
    }

    /** Where a climb began (KE-233): both numbers, or nothing at all. */
    @Test
    fun theStartOfAClimbIsThereAndBackAndABrokenOneIsNone() {
        val climb = ClimbStart(distanceM = 40_008.5, movingMs = 7_203_000)
        val text = SettingsCodec.climbText(climb)
        assertEquals("""{"distanceM":40008.5,"movingMs":7203000}""", text)
        assertEquals(climb, SettingsCodec.readClimb(MapKeyValue("climb" to text)))
        val broken = listOf("", "[]", "{}", """{"distanceM":40008.5}""", """{"movingMs":7203000}""")
        for (bad in broken) {
            assertEquals(bad, null, SettingsCodec.readClimb(MapKeyValue("climb" to bad)))
        }
        assertEquals(null, SettingsCodec.readClimb(MapKeyValue()))
    }

    /** The air temperatures of the ride (KE-240): every number, or nothing at all. */
    @Test
    fun theAirOfTheRideIsThereAndBackAndABrokenOneIsNone() {
        val air = AirMemory(
            rideTimeMs = 7_203_000, wallMs = 1_798_000_000_000, boot = 41, upMs = 9_000_000,
            distanceM = 40_008.5, distanceMs = 7_198_000,
            low = 11.0, high = 12.0, stillMs = 300_000, stoodMs = 45_000, rolledMs = 5_000,
            all = AirSpan(-3.0, 21.5, 7.75, 7_200_000),
            trimmed = AirSpan(-3.0, 12.5, 6.25, 5_400_000),
        )
        val text = SettingsCodec.airText(air)
        assertEquals(air, SettingsCodec.readAir(MapKeyValue("air" to text)))
        for (bad in listOf("", "[]", "{}", text.replace("\"allAverage\"", "\"mean\""))) {
            assertEquals(bad, null, SettingsCodec.readAir(MapKeyValue("air" to bad)))
        }
        assertEquals(null, SettingsCodec.readAir(MapKeyValue()))
        val less = air.copy(boot = null, upMs = null, distanceM = null, distanceMs = null)
        val stored = MapKeyValue("air" to SettingsCodec.airText(less))
        assertEquals("no boot time, no distance", less, SettingsCodec.readAir(stored))
    }

    // What this build does not know.

    /**
     * Header has no side since KE-114: a stored Secondary side, `left` or `right`, is read by no
     * key, changes no setting and stays in the file as it was through a write.
     */
    @Test
    fun aRetiredSecondarySideIsReadByNothingAndSurvivesAWrite() {
        for (side in listOf("left", "right")) {
            val kv = MapKeyValue("style" to """{"layout":"header","secondarySide":"$side"}""")
            val read = codec.read(kv)
            assertEquals(StyleSettings(layout = Layout.HEADER), read.snapshot.style)
            assertEquals(emptyList<String>(), read.corrupt)
            edit(kv) { copy(style = style.copy(headerLapAvgBar = false)) }
            assertEquals(
                """{"layout":"header","secondarySide":"$side","headerLapAvgBar":false}""",
                kv.map.getValue("style"),
            )
        }
    }

    @Test
    fun anUnknownKeySurvivesAWrite() {
        val kv = MapKeyValue(
            "field.1" to """{"main":"SPEED","swapWith":{"slot":2,"ids":["a",null,1.50]}}""",
            "style" to """{"secondaryFit":"smaller","colourMode":"custom","layout":"header"}""",
            "app" to """{"beta":true}""",
            "state" to """{"tours":3}""",
        )
        edit(kv) {
            copy(
                fields = fields.replace(Slot(1), FieldConfig(main = AVERAGE)),
                style = style.copy(headerLapAvgBar = false),
                app = app.copy(dataIcons = false),
                state = state.copy(kitSeen = true),
            )
        }
        assertEquals(
            mapOf(
                "field.1" to """{"main":"AVERAGE_SPEED",""" +
                    """"swapWith":{"slot":2,"ids":["a",null,1.50]}}""",
                "style" to """{"secondaryFit":"smaller","colourMode":"custom",""" +
                    """"layout":"header","headerLapAvgBar":false}""",
                "app" to """{"beta":true,"dataIcons":false}""",
                "state" to """{"tours":3,"kitSeen":true}""",
            ),
            kv.map,
        )
    }

    @Test
    fun anUnknownEnumIdReadsAsTheDefaultAndKeepsItsText() {
        val kv = MapKeyValue("style" to """{"layout":"crema","highlight":"secondary"}""")
        val read = codec.read(kv)
        assertEquals(StyleSettings(highlight = Highlight.SECONDARY), read.snapshot.style)
        assertEquals(emptyList<String>(), read.corrupt)
        edit(kv) { copy(style = style.copy(highlight = Highlight.MAIN)) }
        assertEquals("""{"layout":"crema","highlight":"main"}""", kv.map["style"])
    }

    /** A step this build lacks, such as a later +4, reads Off and keeps its text. */
    @Test
    fun anUnknownBoldStepReadsAsOffAndKeepsItsText() {
        val kv = MapKeyValue("style" to """{"mainBold":"plus_4","secondBold":2}""")
        val read = codec.read(kv)
        assertEquals(StyleSettings(), read.snapshot.style)
        assertEquals(emptyList<String>(), read.corrupt)
        edit(kv) { copy(style = style.copy(secondBold = Bold.PLUS_1)) }
        assertEquals("""{"mainBold":"plus_4","secondBold":"plus_1"}""", kv.map["style"])
    }

    @Test
    fun theKotlinNameOfAnEnumConstantIsNoStoredText() =
        assertEquals(Layout.BASELINE, codec.style("""{"layout":"HEADER"}""")!!.layout)

    @Test
    fun anUnknownColourIdReadsAsKarooAndKeepsItsText() {
        val kv = MapKeyValue("style" to """{"colour":"oat_milk"}""")
        assertEquals(ColourId("karoo"), codec.read(kv).snapshot.style.colour)
        edit(kv) { copy(style = style.copy(headerLapAvgBar = false)) }
        assertEquals("""{"colour":"oat_milk","headerLapAvgBar":false}""", kv.map["style"])
        edit(kv) { copy(style = style.copy(colour = MINT)) }
        assertEquals("""{"colour":"mint","headerLapAvgBar":false}""", kv.map["style"])
    }

    @Test
    fun theColourTableIsTheCallersOwn() {
        val text = """{"colour":"mint"}"""
        assertEquals(MINT, codec.style(text)!!.colour)
        assertEquals(ColourId("karoo"), SettingsCodec(KarooOnly).style(text)!!.colour)
    }

    /** Every On tap choice is stored by its id and read back (KE-38). */
    @Test
    fun everyOfferedTapIsReadAndWrittenAsItsId() {
        for (tap in TapIds.OFFERED) {
            val kv = MapKeyValue()
            edit(kv) { copy(fields = fields.replace(Slot(3), FieldConfig(tap = tap))) }
            assertEquals(tap, codec.read(kv).snapshot.fields[2].tap)
            if (tap != TapIds.DEFAULT) assertEquals("""{"tap":"${tap.value}"}""", kv.map["field.3"])
        }
    }

    /**
     * The tap for all fields (KE-238) is nothing until it is set, and only one of its own choices.
     * A record of 1.1.1 with its None follows it, as one that never had a tap does.
     */
    @Test
    fun theTapForAllFieldsIsReadAndWrittenAsItsId() {
        val kv = MapKeyValue("field.1" to """{"tap":"none"}""", "field.2" to "{}")
        val old = codec.read(kv).snapshot
        assertEquals(TapIds.NONE, old.app.tap)
        for (field in old.fields.take(2)) {
            assertEquals(TapIds.NONE, field.tapOf(old.app))
            assertEquals(TapIds.OPEN_BLEND, field.tapOf(old.app.copy(tap = TapIds.OPEN_BLEND)))
        }
        for (tap in TapIds.FOR_ALL.reversed()) {
            edit(kv) { copy(app = app.copy(tap = tap)) }
            assertEquals("""{"tap":"${tap.value}"}""", kv.map["app"])
            assertEquals(tap, codec.read(kv).snapshot.app.tap)
        }
        for (tap in listOf("none", "ring_bell", "swap")) {
            val odd = MapKeyValue("app" to """{"tap":"$tap"}""")
            assertEquals(tap, TapIds.NONE, codec.read(odd).snapshot.app.tap)
        }
    }

    @Test
    fun anUnknownTapIdReadsAsNoneAndKeepsItsText() {
        for (tap in listOf("double_shot", "swap")) {
            val kv = MapKeyValue("field.4" to """{"tap":"$tap"}""")
            assertEquals(TapId("none"), codec.read(kv).snapshot.fields[3].tap)
            edit(kv) { copy(fields = fields.replace(Slot(4), fields[3].copy(main = SPEED))) }
            assertEquals("""{"tap":"$tap","main":"SPEED"}""", kv.map["field.4"])
        }
    }

    // A Blend's own style (KE-199): the object `style` of a field record.

    /** Every setting, each on its own and all at once, is written under its name and read back. */
    @Test
    fun aBlendsOwnStyleIsWrittenAndReadBack() {
        for (own in listOf(StylePatch(), OWN) + oneByOne) {
            val kv = MapKeyValue()
            edit(kv) { copy(fields = fields.replace(Slot(3), PAIR.copy(style = own))) }
            assertEquals(PAIR.copy(style = own), codec.read(kv).snapshot.fields[2])
        }
        val kv = MapKeyValue()
        val own = StylePatch(layout = Layout.HEADER, colour = MINT, headerLapAvgBar = false)
        edit(kv) { copy(fields = fields.replace(Slot(3), FieldConfig(SPEED, style = own))) }
        assertEquals(
            """{"main":"SPEED","style":{"layout":"header","colour":"mint",""" +
                """"headerLapAvgBar":false}}""",
            kv.map["field.3"],
        )
    }

    /** A setting that follows the style again leaves the object, the last one takes it along. */
    @Test
    fun aSettingThatIsNoLongerTheBlendsOwnLeavesTheRecord() {
        val kv = MapKeyValue(
            "field.1" to """{"main":"SPEED","style":{"layout":"header","colour":"mint"}}""",
        )
        fun own(own: StylePatch?) =
            edit(kv) { copy(fields = fields.replace(Slot(1), fields[0].copy(style = own))) }
        assertEquals(setOf("field.1"), own(StylePatch(colour = MINT)))
        assertEquals("""{"main":"SPEED","style":{"colour":"mint"}}""", kv.map["field.1"])
        assertEquals(emptySet<String>(), own(StylePatch(colour = MINT)))
        own(null)
        assertEquals("""{"main":"SPEED"}""", kv.map["field.1"])
    }

    /**
     * The retired Zone detail (KE-202) is read by no key, and a write leaves it: only the step to
     * schema 7 takes it out. A place's cards had one each.
     */
    @Test
    fun aRetiredZoneDetailIsReadByNothingAndSurvivesAWrite() {
        val zone = """"second":"HR_ZONE","zoneDetail":"tenths""""
        val kv = MapKeyValue(
            "field.1" to "{$zone}",
            "special.1" to """{"kind":"trio",$zone,"zoneDetail2":"meter","zoneDetail3":"both"}""",
        )
        val read = codec.read(kv)
        assertEquals(FieldConfig(second = ValueId("HR_ZONE")), read.snapshot.fields[0])
        assertEquals(StyleSettings(), read.snapshot.style)
        assertEquals(emptyList<String>(), read.corrupt)
        edit(kv) { copy(fields = fields.replace(Slot(1), fields[0].copy(main = SPEED))) }
        assertEquals("""{$zone,"main":"SPEED"}""", kv.map["field.1"])
    }

    /** A Zone look of a later build reads as the bar and keeps its text, as every setting does. */
    @Test
    fun anUnknownZoneLookReadsAsTheBarAndKeepsItsText() {
        val kv = MapKeyValue("style" to """{"zoneLook":"dial","zoneNumber":1}""")
        val read = codec.read(kv)
        assertEquals(StyleSettings(), read.snapshot.style)
        assertEquals(emptyList<String>(), read.corrupt)
        edit(kv) { copy(style = style.copy(averageBar = true)) }
        assertEquals(
            """{"zoneLook":"dial","zoneNumber":1,"averageBar":true}""", kv.map["style"],
        )
    }

    /** What a later build stored in the object stays, as it does in every record. */
    @Test
    fun whatThisBuildDoesNotKnowInABlendsOwnStyleStays() {
        val kv = MapKeyValue(
            "field.1" to """{"main":"SPEED","style":{"glow":"soft","layout":"sideways",""" +
                """"colour":"plaid","headerLapAvgBar":"no","highlight":"secondary"}}""",
        )
        val read = codec.read(kv)
        assertEquals(StylePatch(highlight = Highlight.SECONDARY), read.snapshot.fields[0].style)
        assertEquals(emptyList<String>(), read.corrupt)
        edit(kv) { copy(fields = fields.replace(Slot(1), fields[0].copy(second = AVERAGE))) }
        val style = """"style":{"glow":"soft","layout":"sideways","colour":"plaid",""" +
            """"headerLapAvgBar":"no","highlight":"secondary"}"""
        assertEquals("""{"main":"SPEED",$style,"second":"AVERAGE_SPEED"}""", kv.map["field.1"])
        val next = StylePatch(colour = MINT, highlight = Highlight.SECONDARY)
        edit(kv) { copy(fields = fields.replace(Slot(1), fields[0].copy(style = next))) }
        val after = style.replace("plaid", "mint")
        assertEquals("""{"main":"SPEED",$after,"second":"AVERAGE_SPEED"}""", kv.map["field.1"])
    }

    /** Anything but an object is no style: it reads as none, and the next one replaces it. */
    @Test
    fun aStyleOfABlendThatIsNoObjectReadsAsNone() {
        for (bad in listOf("\"header\"", "7", "null", "[]", "true")) {
            val kv = MapKeyValue("field.1" to """{"main":"SPEED","style":$bad}""")
            assertEquals(bad, FieldConfig(SPEED), codec.read(kv).snapshot.fields[0])
            edit(kv) { copy(fields = fields.replace(Slot(1), fields[0].copy(second = AVERAGE))) }
            val kept = """{"main":"SPEED","style":$bad,"second":"AVERAGE_SPEED"}"""
            assertEquals(kept, kv.map["field.1"])
            val own = StylePatch(colour = MINT)
            edit(kv) { copy(fields = fields.replace(Slot(1), fields[0].copy(style = own))) }
            val now = """{"main":"SPEED","style":{"colour":"mint"},"second":"AVERAGE_SPEED"}"""
            assertEquals(now, kv.map["field.1"])
        }
        val empty = codec.read(MapKeyValue("field.1" to """{"main":"SPEED","style":{}}"""))
        assertEquals(StylePatch(), empty.snapshot.fields[0].style)
        assertEquals(false, empty.snapshot.fields[0].hasOwnStyle)
    }

    /** A cleared Blend keeps nothing: its own style goes with its values. */
    @Test
    fun aClearedBlendHasNoStyleOfItsOwn() {
        val kv = MapKeyValue(
            "field.1" to """{"main":"SPEED","tap":"open_blend","style":{"colour":"mint"}}""",
        )
        edit(kv) { copy(fields = fields.replace(Slot(1), FieldConfig())) }
        assertEquals("""{}""", kv.map["field.1"]?.let { (it as String).replace(TAP_NONE, "") })
        assertEquals(FieldConfig(), codec.read(kv).snapshot.fields[0])
    }

    /** The Blend's object and the record of all Blends hold a setting under the same name. */
    @Test
    fun aBlendsOwnStyleHasTheKeysOfTheStyleOfAllBlends() {
        assertEquals(properties<StyleSettings>(), properties<StylePatch>())
        assertEquals(properties<StyleSettings>(), ownStyleShape(Colours).keys.map { it.name })
        assertEquals(properties<StyleSettings>(), styleShape(Colours).keys.map { it.name })
    }

    @Test
    fun aLanguageThisBuildLacksIsKept() {
        val kv = MapKeyValue("app" to """{"language":"it"}""")
        assertEquals(Lang("it"), codec.read(kv).snapshot.app.language)
    }

    // Wrong types and ranges.

    @Test
    fun aWrongJsonTypeReadsAsTheDefaultAndIsNotCorrupt() {
        val kv = MapKeyValue(
            "field.1" to """{"main":7,"second":["CADENCE"],"tap":{}}""",
            "style" to """{"layout":2,"secondarySize":"6","secondaryFont":1,""" +
                """"colour":true,"headerLapAvgBar":"false"}""",
            "app" to """{"language":1,"updateNotices":0,"dataIcons":"false"}""",
            "state" to """{"introDone":1,"whatsNewSeen":1.0}""",
        )
        val read = codec.read(kv)
        assertEquals(fresh.copy(raw = read.snapshot.raw), read.snapshot)
        assertEquals(emptyList<String>(), read.corrupt)
    }

    /**
     * Secondary size is stored by its step's name. A number, the earlier 1 … 6 included, is a
     * wrong type: the migration has turned those into names before any read.
     */
    @Test
    fun aSecondarySizeThatIsNoStepReadsAsTheDefaultAndIsNotCorrupt() {
        for (size in listOf("0", "4", "7", "-1", "4.5", "\"zero\"", "\"PLUS_1\"", "\"+1\"")) {
            val read = codec.read(MapKeyValue("style" to """{"secondarySize":$size}"""))
            assertEquals(size, SecondarySize.DEFAULT, read.snapshot.style.secondarySize)
            assertEquals(size, emptyList<String>(), read.corrupt)
        }
        val texts = listOf(
            "minus_3", "minus_2", "minus_1", "default", "plus_1", "plus_2", "plus_3",
        )
        assertEquals(
            SecondarySize.entries.toList(),
            texts.map { codec.style("""{"secondarySize":"$it"}""")!!.secondarySize },
        )
        assertEquals(
            listOf(SecondaryFont.VALUE, SecondaryFont.NARROW),
            listOf("value", "narrow").map {
                codec.style("""{"secondaryFont":"$it"}""")!!.secondaryFont
            },
        )
    }

    // Writes.

    @Test
    fun aKeyReadAsAFallbackKeepsItsTextWhenAnotherKeyIsEdited() {
        val record = """{"secondarySize":9,"headerLapAvgBar":"on","layout":[]}"""
        val kv = MapKeyValue("style" to record)
        edit(kv) { copy(style = style.copy(mainSize = MainSize.SAME)) }
        assertEquals(
            """{"secondarySize":9,"headerLapAvgBar":"on","layout":[],"mainSize":"same"}""",
            kv.map["style"],
        )
    }

    @Test
    fun pickingTheDefaultOnTopOfAFallbackChangesNothing() {
        val kv = MapKeyValue("style" to """{"layout":"crema"}""")
        edit(kv) { copy(style = style.copy(layout = Layout.BASELINE)) }
        assertEquals("""{"layout":"crema"}""", kv.map["style"])
    }

    @Test
    fun aWriteHoldsOnlyTheKeysThatChanged() {
        val kv = MapKeyValue()
        edit(kv) { copy(style = style.copy(zoneTint = ZoneTint.FOLLOW_HIGHLIGHT)) }
        assertEquals(mapOf("style" to """{"zoneTint":"follow_highlight"}"""), kv.map)
    }

    @Test
    fun anEditThatChangesNothingWritesNothing() {
        val kv = MapKeyValue("style" to """{ "layout" : "header" }""")
        assertEquals(emptySet<String>(), edit(kv) { this })
        assertEquals("""{ "layout" : "header" }""", kv.map["style"])
    }

    @Test
    fun anEditOfOneRecordLeavesTheTextOfTheOthers() {
        val kv = MapKeyValue(
            "field.1" to """{ "main" : "SPEED" }""",
            "app" to """{ "language" : "de" }""",
        )
        assertEquals(setOf("field.2"), edit(kv) { copy(fields = fields.replace(Slot(2), PAIR)) })
        assertEquals("""{ "main" : "SPEED" }""", kv.map["field.1"])
        assertEquals("""{ "language" : "de" }""", kv.map["app"])
    }

    @Test
    fun aValueTakenAwayRemovesItsKey() {
        val kv = MapKeyValue(
            "field.1" to """{"main":"SPEED","second":"AVERAGE_SPEED","tap":"none"}""",
            "app" to """{"language":"de","dataIcons":true}""",
        )
        edit(kv) {
            copy(
                fields = fields.replace(Slot(1), FieldConfig(second = AVERAGE)),
                app = app.copy(language = null),
            )
        }
        assertEquals("""{"second":"AVERAGE_SPEED","tap":"none"}""", kv.map["field.1"])
        assertEquals("""{"dataIcons":true}""", kv.map["app"])
    }

    @Test
    fun aStoredJsonNullIsNotWrittenAway() {
        val kv = MapKeyValue("app" to """{"language":null}""")
        edit(kv) { copy(app = app.copy(dataIcons = false)) }
        assertEquals("""{"language":null,"dataIcons":false}""", kv.map["app"])
    }

    // Corrupt records.

    @Test
    fun theKeyOfARecordThatCannotBeDecodedIsReported() {
        val texts = listOf("", " ", "{", """{"main":"SPEED"""", "null", "[]", "7", "\"SPEED\"", "x")
        for (text in texts) {
            val kv = MapKeyValue("field.3" to text, "field.4" to """{"main":"SPEED"}""")
            val read = codec.read(kv)
            assertEquals(text, listOf("field.3"), read.corrupt)
            assertEquals(text, FieldConfig(), read.snapshot.fields[2])
            assertEquals(text, FieldConfig(main = SPEED), read.snapshot.fields[3])
            assertEquals(text, setOf("field.4"), read.snapshot.raw.keys)
        }
    }

    @Test
    fun everyCorruptRecordIsReportedInTheOrderOfTheFile() {
        val bad = listOf("field.1", "field.10", "style", "app", "state")
        val read = codec.read(MapKeyValue(*bad.map { it to "{" }.toTypedArray()))
        assertEquals(bad, read.corrupt)
        assertEquals(fresh, read.snapshot)
    }

    @Test
    fun theFirstWriteOverACorruptRecordStartsFromNothing() {
        val kv = MapKeyValue("style" to "{\"layout\":")
        edit(kv) { copy(style = style.copy(colour = MINT)) }
        assertEquals("""{"colour":"mint"}""", kv.map["style"])
    }

    @Test
    fun aRecordStoredAsANumberReadsAsAbsent() {
        val read = codec.read(MapKeyValue("style" to 3))
        assertEquals(fresh, read.snapshot)
        assertEquals(emptyList<String>(), read.corrupt)
    }

    // One record from its text.

    @Test
    fun oneRecordDecodesFromItsTextByTheSameRules() {
        assertEquals(PAIR, codec.field("""{"main":"SPEED","second":"AVERAGE_SPEED","x":1}"""))
        assertEquals(StyleSettings(), codec.style("""{"colour":"oat_milk"}"""))
        assertEquals(AppSettings(language = Lang("ja")), codec.app("""{"language":"ja"}"""))
        assertEquals(AppState(whatsNewSeen = "1.0.0"), codec.state("""{"whatsNewSeen":"1.0.0"}"""))
        assertNull(codec.field("["))
        assertNull(codec.style("[]"))
        assertNull(codec.app("null"))
        assertNull(codec.state(""))
    }

    // The ride memory.

    @Test
    fun theRideMemoryIsReadAndWrittenUnderItsKeys() {
        val memory = RideMemory(
            87.5, 5_400_000, 1_795_000_000_000, boot = 12, upMs = 90_000, firstPct = 86.0,
            firstRideMs = 5_500_000, stepPct = 81.0, stepRideMs = 7_200_000,
        )
        val text = SettingsCodec.mergeRide(null, null, memory).toString()
        assertEquals(
            """{"batteryPct":87.5,"rideTimeMs":5400000,"wallMs":1795000000000,""" +
                """"boot":12,"upMs":90000,"firstPct":86.0,"firstRideMs":5500000,""" +
                """"stepPct":81.0,"stepRideMs":7200000}""",
            text,
        )
        val read = SettingsCodec.readRide(MapKeyValue("ride" to text))
        assertEquals(memory, read.ride)
        assertEquals(false, read.corrupt)
    }

    /** As an earlier build stored it, and as a device that does not count its starts gives it. */
    @Test
    fun aRideWithoutTheDevicesStartIsAMemoryToo() {
        val text = """{"batteryPct":87.5,"rideTimeMs":1,"wallMs":2}"""
        val read = SettingsCodec.readRide(MapKeyValue("ride" to text))
        assertEquals(RideMemory(87.5, rideTimeMs = 1, wallMs = 2), read.ride)
        assertEquals(false, read.corrupt)
        assertEquals(text, SettingsCodec.mergeRide(null, null, read.ride!!).toString())
    }

    /** Counting starts again: no step of the count before it stays behind. */
    @Test
    fun aMemoryWithoutAStepTakesTheOldStepAway() {
        val old = RideMemory(
            87.0, 0, 0, firstPct = 86.0, firstRideMs = 2, stepPct = 81.0, stepRideMs = 5,
        )
        val raw = SettingsCodec.mergeRide(null, null, old)
        val new = RideMemory(95.0, 6, 0)
        assertEquals(
            """{"batteryPct":95.0,"rideTimeMs":6,"wallMs":0}""",
            SettingsCodec.mergeRide(raw, old, new).toString(),
        )
    }

    @Test
    fun aWholeNumberIsABatteryReadingToo() {
        val kv = MapKeyValue("ride" to """{"batteryPct":87,"rideTimeMs":0,"wallMs":0}""")
        assertEquals(RideMemory(87.0, 0, 0), SettingsCodec.readRide(kv).ride)
    }

    @Test
    fun anAbsentRideIsNoMemoryAndNotCorrupt() {
        for (kv in listOf(MapKeyValue(), MapKeyValue("ride" to 5))) {
            val read = SettingsCodec.readRide(kv)
            assertNull(read.ride)
            assertEquals(false, read.corrupt)
        }
    }

    @Test
    fun aRideWithAKeyMissingOrOfTheWrongTypeIsUnreadable() {
        val texts = listOf(
            "{",
            "[]",
            "{}",
            """{"rideTimeMs":1,"wallMs":2}""",
            """{"batteryPct":80,"wallMs":2}""",
            """{"batteryPct":80,"rideTimeMs":1}""",
            """{"batteryPct":"80","rideTimeMs":1,"wallMs":2}""",
            """{"batteryPct":NaN,"rideTimeMs":1,"wallMs":2}""",
            """{"batteryPct":Infinity,"rideTimeMs":1,"wallMs":2}""",
            """{"batteryPct":1e999,"rideTimeMs":1,"wallMs":2}""",
            """{"batteryPct":80,"rideTimeMs":1.5,"wallMs":2}""",
            """{"batteryPct":80,"rideTimeMs":1,"wallMs":null}""",
        )
        for (text in texts) {
            val read = SettingsCodec.readRide(MapKeyValue("ride" to text))
            assertNull(text, read.ride)
            assertNull(text, read.raw)
            assertEquals(text, true, read.corrupt)
        }
    }

    @Test
    fun anUnknownKeyOfTheRideSurvivesAWrite() {
        val kv = MapKeyValue(
            "ride" to """{"batteryPct":80.0,"rideTimeMs":1,"wallMs":2,"since":"start"}""",
        )
        val read = SettingsCodec.readRide(kv)
        val next = read.ride!!.copy(batteryPct = 79.0)
        assertEquals(
            """{"batteryPct":79.0,"rideTimeMs":1,"wallMs":2,"since":"start"}""",
            SettingsCodec.mergeRide(read.raw, read.ride, next).toString(),
        )
    }

    // What the codec tells about itself.

    @Test
    fun theKeyListHoldsEveryKeyOfBothFiles() {
        val fields = (1..Blends.COUNT).flatMap { n ->
            listOf("field.$n") +
                fieldKeys.map { "field.$n.$it" }
        }
        val specials = (1..Specials.COUNT).flatMap { n ->
            listOf("special.$n") + specialKeys.map { "special.$n.$it" }
        }
        val rest = listOf("style", "app", "state").flatMap { key ->
            listOf(key) + recordProperties.getValue(key).map { "$key.$it" }
        }
        val ride = listOf("ride") + properties<RideMemory>().map { "ride.$it" }
        val climb = listOf("climb") + properties<ClimbStart>().map { "climb.$it" }
        val air = listOf("air") + properties<AirMemory>().flatMap { name ->
            if (name != "all" && name != "trimmed") return@flatMap listOf("air.$name")
            properties<AirSpan>().map { "air.$name" + it.replaceFirstChar(Char::uppercase) }
        }
        val place = listOf("place", "place.lat", "place.lng", "place.zone")
        assertEquals(
            (listOf("schema") + fields + specials + rest).map { "doppio/$it" } +
                (ride + climb + air + place + "captureDeclined").map { "doppio_runtime/$it" },
            codec.keys,
        )
    }

    /** Bell volume (KE-196): one of its steps is kept, everything else reads as the default. */
    @Test
    fun aBellVolumeIsOneOfItsSteps() {
        fun read(volume: String) = codec
            .read(MapKeyValue("field.1" to """{"tap":"ring_bell","bellVolume":$volume}"""))
            .snapshot.fields[0].bellVolume
        for (step in BellVolume.STEPS) assertEquals(step, read("$step"))
        for (bad in listOf("0", "9", "-3", "2.5", "\"3\"", "true", "null")) {
            assertEquals(bad, BellVolume.DEFAULT, read(bad))
        }
    }

    /** A video is as long as the page offers, and Beep starts on (KE-216). */
    @Test
    fun aVideoLengthIsOneOfThePages() {
        fun read(json: String) = codec.read(MapKeyValue("field.1" to json)).snapshot.fields[0]
        for (seconds in VideoLength.SECONDS) {
            assertEquals(seconds, read("{\"videoLength\":$seconds}").videoLength)
        }
        for (bad in listOf("0", "10", "61", "-5", "\"30\"", "null")) {
            assertEquals(bad, VideoLength.DEFAULT, read("{\"videoLength\":$bad}").videoLength)
        }
        assertTrue(read("{}").captureBeep)
        assertFalse(read("{\"captureBeep\":false}").captureBeep)
    }

    /** The JSON keys are the property names, so a property without a key is never stored. */
    @Test
    fun everyPropertyOfARecordHasItsKey() {
        for ((key, names) in recordProperties) {
            val stored = codec.keys.filter { it.startsWith("doppio/$key.") }
            assertEquals(names.map { "doppio/$key.$it" }, stored)
        }
        assertEquals(fieldKeys, properties<FieldConfig>())
    }

    @Test
    fun theEnumTextsAreTheLowerCaseNamesOfEveryConstant() = assertEquals(
        mapOf(
            "TapIconColour" to listOf("text", "grey", "colour"),
            "CardNames" to listOf("short", "smaller"),
            "AverageTitle" to listOf("off", "bar_below", "bar_above"),
            "AverageColour" to listOf("auto", "name", "second"),
            "Layout" to listOf("baseline", "header"),
            "IconOrder" to listOf("main_first", "secondary_first"),
            "SecondarySize" to
                listOf("minus_3", "minus_2", "minus_1", "default", "plus_1", "plus_2", "plus_3"),
            "SecondaryFont" to listOf("value", "narrow"),
            "Line" to listOf("below", "above"),
            "LongNames" to listOf("shorten", "wrap"),
            "MainSize" to listOf("same", "per_field"),
            "Highlight" to listOf("main", "secondary"),
            "ZoneColours" to listOf("shades", "one", "karoo"),
            "ZoneTint" to listOf("follow_highlight", "always_colour"),
            "ZoneLook" to listOf("text", "tenths", "bar"),
            "MainTone" to listOf("default", "muted"),
            "Bold" to listOf("off", "plus_1", "plus_2", "plus_3"),
            "CardColour" to listOf("blue", "purple"),
            "NightMode" to listOf("auto", "light", "dark"),
            "NightIdle" to listOf("sunset", "light", "dark"),
            "HomeRider" to listOf("road", "gravel", "ponytail_road", "ponytail_gravel"),
        ),
        codec.enumTexts,
    )

    // Helpers.

    /** Reads [kv], merges the edit, writes what changed and gives the changed keys. */
    private fun edit(kv: KeyValue, f: Snapshot.() -> Snapshot): Set<String> {
        val before = codec.read(kv).snapshot
        val merged = codec.merge(before, before.f())
        kv.write(merged.changed.associateWith { merged.snapshot.text(it) })
        return merged.changed
    }

    private fun List<FieldConfig>.replace(slot: Slot, config: FieldConfig): List<FieldConfig> =
        mapIndexed { i, old -> if (i == slot.n - 1) config else old }

    private fun List<SpecialConfig>.with(n: Int, config: SpecialConfig): List<SpecialConfig> =
        mapIndexed { i, old -> if (i == n - 1) config else old }

    /** The style keys that hold an enum, each with the enum's name. */
    private val enumKeys: Map<String, String> = StyleSettings::class.java.declaredFields
        .filter { it.type.isEnum }.associate { it.name to it.type.simpleName }

    /** The stored keys of a Blend, in order. */
    private val fieldKeys = listOf(
        "main", "second", "tap", "tapIcon", "tapIconColour", "bellVolume", "videoLength",
        "captureBeep", "trimPeaks", "style",
    )

    /** The stored keys of a specialty field, in order (KE-201). */
    private val specialKeys = listOf(
        "kind", "main", "second", "trimPeaks", "main2", "second2", "trimPeaks2", "main3", "second3",
        "trimPeaks3", "names", "secondIcon", "averageTitle", "averageColour", "tap",
        "tapIcon", "tapIconColour", "bellVolume", "videoLength", "captureBeep", "style",
    )

    private val recordProperties: Map<String, List<String>> = mapOf(
        "style" to properties<StyleSettings>(),
        "app" to properties<AppSettings>(),
        "state" to properties<AppState>(),
    )

    private inline fun <reified R> properties(): List<String> =
        R::class.java.declaredFields.filterNot { it.isSynthetic }.map { it.name }

    private class MapKeyValue(vararg entries: Pair<String, Any>) : KeyValue {
        val map = entries.toMap(LinkedHashMap<String, Any>())
        override fun string(key: String): String? = map[key] as? String
        override fun int(key: String): Int? = map[key] as? Int
        override fun keys(): Set<String> = map.keys
        override fun write(changes: Map<String, Any?>) = changes.forEach { (key, value) ->
            if (value == null) map.remove(key) else map[key] = value
        }
    }

    /** Two colours are enough: the codec asks the table it is given. */
    private object Colours : ColourTable {
        override val rows = listOf(ColourId("karoo"), MINT).map { colour(it) }
        override fun byId(id: ColourId): ColourDef? = rows.firstOrNull { it.id == id }
    }

    private object KarooOnly : ColourTable {
        override val rows = listOf(colour(ColourId("karoo")))
        override fun byId(id: ColourId): ColourDef? = rows.firstOrNull { it.id == id }
    }

    private companion object {
        val SPEED = ValueId("SPEED")
        val AVERAGE = ValueId("AVERAGE_SPEED")
        val PAIR = FieldConfig(SPEED, AVERAGE)
        val MINT = ColourId("mint")
        const val TAP_NONE = """"tap":"none""""

        /** Every style setting, each at another value than a fresh one's. */
        val OWN = StylePatch(
            layout = Layout.HEADER,
            iconOrder = IconOrder.SECONDARY_FIRST,
            secondarySize = SecondarySize.PLUS_2,
            secondaryFont = SecondaryFont.NARROW,
            secondaryLine = Line.ABOVE,
            longNames = LongNames.WRAP,
            mainSize = MainSize.SAME,
            colour = MINT,
            highlight = Highlight.SECONDARY,
            zoneColours = ZoneColours.ONE,
            zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
            lapAvgBar = true,
            mainTone = MainTone.DEFAULT,
            mainBold = Bold.PLUS_1,
            secondBold = Bold.PLUS_3,
            headerLapAvgBar = false,
            zoneLook = ZoneLook.TEXT,
            zoneNumber = false,
            averageBar = true,
            over1000 = true,
            lastZones = false,
            barOneColour = true,
            zoneMain = true,
        )

        /** [OWN] key by key: each with one setting of it and nothing else. */
        val oneByOne: List<StylePatch> = with(OWN) {
            listOf(
                StylePatch(layout = layout),
                StylePatch(iconOrder = iconOrder),
                StylePatch(secondarySize = secondarySize),
                StylePatch(secondaryFont = secondaryFont),
                StylePatch(secondaryLine = secondaryLine),
                StylePatch(longNames = longNames),
                StylePatch(mainSize = mainSize),
                StylePatch(colour = colour),
                StylePatch(highlight = highlight),
                StylePatch(zoneColours = zoneColours),
                StylePatch(zoneTint = zoneTint),
                StylePatch(lapAvgBar = lapAvgBar),
                StylePatch(mainTone = mainTone),
                StylePatch(mainBold = mainBold),
                StylePatch(secondBold = secondBold),
                StylePatch(headerLapAvgBar = headerLapAvgBar),
                StylePatch(zoneLook = zoneLook),
                StylePatch(zoneNumber = zoneNumber),
                StylePatch(averageBar = averageBar),
                StylePatch(over1000 = over1000),
                StylePatch(lastZones = lastZones),
                StylePatch(barOneColour = barOneColour),
                StylePatch(zoneMain = zoneMain),
            )
        }

        fun colour(id: ColourId) = ColourDef(id, null, "#000000", "#FFFFFF", offered = true)
    }
}
