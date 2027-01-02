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
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.ColourDef
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Every released schema still decodes to the records it was written from, after the migration
 * steps from its schema on.
 *
 * `fixtures/store/schema-<n>.json` is the settings file as that schema's release stored it: one
 * member per stored key, a number for an Int and a string for a String. The string is the stored
 * text itself, escaped, not a nested object, so a fixture can hold any text a file can hold.
 * A released fixture is never edited: a step writes to a copy in memory.
 *
 * The steps of every one end in schema 7, so each style has a Zone look (KE-206): Text in the
 * fixtures without a zone.
 */
class StoreFixtureTest {
    @Test
    fun schemaOneDecodes() {
        val kv = Fixture(1)
        assertEquals(1, kv.int("schema"))
        Migrations.run(1, kv)
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(
            listOf(
                FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED")),
                FieldConfig(ValueId("HEART_RATE")),
                FieldConfig(ValueId("doppio:TO_POI"), ValueId("doppio:TIME_TO_POI")),
                FieldConfig(second = ValueId("CADENCE")),
                FieldConfig(),
                FieldConfig(),
                FieldConfig(),
                FieldConfig(),
                FieldConfig(),
                FieldConfig(ValueId("SUNRISE"), ValueId("doppio:DRAIN")),
            ) + List(5) { FieldConfig() },
            read.snapshot.fields,
        )
        assertEquals(
            StyleSettings(
                layout = Layout.HEADER,
                iconOrder = IconOrder.SECONDARY_FIRST,
                // Size 2 of schema 1, at the step whose look is nearest.
                secondarySize = SecondarySize.PLUS_1,
                secondaryFont = SecondaryFont.VALUE,
                secondaryLine = Line.ABOVE,
                longNames = LongNames.WRAP,
                mainSize = MainSize.PER_FIELD,
                colour = ColourId("forest"),
                highlight = Highlight.SECONDARY,
                zoneColours = ZoneColours.KAROO,
                zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
                lapAvgBar = true,
                zoneLook = ZoneLook.BAR,
            ),
            read.snapshot.style,
        )
        assertEquals(
            AppSettings(
                language = Lang("de"),
                fieldNamesEnglish = true,
                updateNotices = false,
                dataIcons = true,
                animateExamples = false,
                topButtonArrows = true,
                buttonText = true,
            ),
            read.snapshot.app,
        )
        assertEquals(
            AppState(introDone = true, seenOnRide = true, whatsNewSeen = "1.0.0", kitSeen = true),
            read.snapshot.state,
        )
    }

    /**
     * Schema 2 as a Karoo stored it before KE-99: a Header style on the Left side, which reads as
     * Right after the step from 2 to 3. Every other key keeps its stored value.
     */
    @Test
    fun schemaTwoDecodesWithItsLeftSideOnTheRight() {
        val kv = Fixture(2)
        assertEquals(2, kv.int("schema"))
        Migrations.run(2, kv)
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(
            listOf(
                FieldConfig(ValueId("LAP_SPEED"), ValueId("AVERAGE_SPEED")),
                FieldConfig(ValueId("POWER")),
            ) + List(13) { FieldConfig() },
            read.snapshot.fields,
        )
        assertEquals(
            StyleSettings(
                layout = Layout.HEADER,
                secondarySize = SecondarySize.PLUS_2,
                secondaryFont = SecondaryFont.NARROW,
                // The record holds Same for all and Default, no longer the defaults (KE-105).
                mainSize = MainSize.SAME,
                mainTone = MainTone.DEFAULT,
                zoneLook = ZoneLook.BAR,
            ),
            read.snapshot.style,
        )
        // The fixture stores the switch Off: a stored Off stays Off (KE-112).
        assertEquals(
            AppSettings(language = Lang("en"), fieldNamesEnglish = false),
            read.snapshot.app,
        )
        assertEquals(
            AppState(introDone = true, whatsNewSeen = "1.0.0", kitSeen = true),
            read.snapshot.state,
        )
    }

    /**
     * Schema 3 as a tablet stored it before KE-145: Icon marks at Bottom, which the step from 3 to
     * 4 deletes. Every other key keeps its stored value.
     */
    @Test
    fun schemaThreeDecodesWithoutItsIconMarks() {
        val kv = Fixture(3)
        assertEquals(3, kv.int("schema"))
        Migrations.run(3, kv)
        assertFalse("markPlace" in checkNotNull(kv.string("style")))
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(
            listOf(FieldConfig(ValueId("AVERAGE_HR"), ValueId("MAX_HR_LAP"))) +
                List(14) { FieldConfig() },
            read.snapshot.fields,
        )
        assertEquals(
            StyleSettings(
                secondarySize = SecondarySize.PLUS_1,
                colour = ColourId("forest"),
                lapAvgBar = true,
                mainBold = Bold.PLUS_1,
                headerLapAvgBar = false,
                zoneLook = ZoneLook.BAR,
            ),
            read.snapshot.style,
        )
        assertEquals(
            AppSettings(language = Lang("uk"), reduceAnimation = true),
            read.snapshot.app,
        )
        assertEquals(
            AppState(introDone = true, seenOnRide = true, kitSeen = true, cardHelpSeen = true),
            read.snapshot.state,
        )
    }

    /**
     * Schema 4 as 1.0.0 stores it: three Blends hold a pair the step from 4 to 5 gives its
     * auto-switch value (KE-184), the third holds one that stays. Every other key is as it was.
     */
    @Test
    fun schemaFourDecodesWithItsAutoSwitchValues() {
        val kv = Fixture(4)
        assertEquals(4, kv.int("schema"))
        Migrations.run(4, kv)
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(
            listOf(
                FieldConfig(
                    ValueId("TIME_OF_ARRIVAL"), ValueId("doppio:AUTO_SUN"),
                    tap = TapIds.OPEN_BLEND, tapIcon = true,
                ),
                FieldConfig(ValueId("doppio:AUTO_CLIMB_LEFT"), ValueId("DISTANCE_TO_TOP")),
                FieldConfig(ValueId("ELEVATION_REMAINING"), ValueId("DESCENT_REMAINING")),
            ) + List(6) { FieldConfig() } +
                FieldConfig(
                    ValueId("doppio:AUTO_CLIMB_TO_POI"), ValueId("doppio:AUTO_CLIMB_LEFT"),
                ) + List(5) { FieldConfig() },
            read.snapshot.fields,
        )
        assertEquals(
            StyleSettings(
                layout = Layout.HEADER,
                secondaryFont = SecondaryFont.NARROW,
                colour = ColourId("forest"),
                zoneLook = ZoneLook.BAR,
            ),
            read.snapshot.style,
        )
        assertEquals(AppSettings(language = Lang("uk")), read.snapshot.app)
        assertEquals(
            AppState(
                introDone = true, seenOnRide = true, whatsNewSeen = "1.0.0", kitSeen = true,
                cardHelpSeen = true,
            ),
            read.snapshot.state,
        )
    }

    /**
     * Schema 5 with Zone meter off for all Blends and on in the style of two of them. Off is Text
     * for all Blends now, and the one of the two with a zone keeps its bar (KE-206). Every other
     * key is as it was.
     */
    @Test
    fun schemaFiveDecodesWithTheLookItsZonesHad() {
        val kv = Fixture(5)
        assertEquals(5, kv.int("schema"))
        Migrations.run(5, kv)
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(
            listOf(
                FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
                FieldConfig(
                    ValueId("POWER"), ValueId("POWER_ZONE"),
                    style = StylePatch(layout = Layout.HEADER, zoneLook = ZoneLook.BAR),
                ),
                FieldConfig(ValueId("SPEED"), ValueId("CADENCE")),
                FieldConfig(
                    ValueId("POWER"), ValueId("HR_ZONE"),
                    tap = TapIds.RING_BELL, bellVolume = 3,
                    style = StylePatch(colour = ColourId("karoo")),
                ),
            ) + List(Blends.COUNT - 4) { FieldConfig() },
            read.snapshot.fields,
        )
        assertEquals(
            StyleSettings(
                colour = ColourId("forest"), lapAvgBar = true, zoneLook = ZoneLook.TEXT,
            ),
            read.snapshot.style,
        )
        assertEquals(AppSettings(language = Lang("uk")), read.snapshot.app)
        assertEquals(
            AppState(introDone = true, seenOnRide = true, whatsNewSeen = "1.0.0", kitSeen = true),
            read.snapshot.state,
        )
        for (key in listOf("style", "field.2", "field.3")) {
            assertFalse(key, "zoneMeter" in checkNotNull(kv.string(key)))
        }
        assertEquals(emptyList<String>(), kv.textsWith("zoneDetail"))
    }

    /** A file as 1.1.1 wrote it: a Trio has its names and its icons as before, and no average. */
    @Test
    fun schemaSevenDecodesWithNoAverageAsATitle() {
        val kv = Fixture(7)
        assertEquals(7, kv.int("schema"))
        Migrations.run(7, kv)
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        val power = FieldConfig(ValueId("SMOOTHED_3S_AVERAGE_POWER"), ValueId("AVERAGE_POWER"))
        assertEquals(
            listOf(
                SpecialConfig(
                    SpecialIds.TRIO,
                    listOf(
                        power, FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED")),
                        FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
                    ),
                    CardNames.SMALLER, secondIcon = true, averageTitle = AverageTitle.OFF,
                    averageColour = AverageColour.AUTO,
                ),
                SpecialConfig(SpecialIds.POWER, listOf(power, FieldConfig(), FieldConfig())),
            ),
            read.snapshot.specials.take(2),
        )
        assertEquals(
            StyleSettings(
                colour = ColourId("forest"), zoneLook = ZoneLook.BAR, averageBar = true,
            ),
            read.snapshot.style,
        )
    }

    /**
     * Schema 6, which stored what stood beside each zone in its Blend and in each card of a Trio
     * (KE-202). Three fields have the bar, two have the number alone and one has tenths: the bar is
     * every Blend's, and the other three keep theirs as their own, beside what was their own
     * already (KE-206). A Trio has the look of its first card with a zone. Tenths beside a cadence
     * were never drawn and are gone. Every other key is as it was.
     */
    @Test
    fun schemaSixDecodesWithAZoneLook() {
        val kv = Fixture(6)
        assertEquals(6, kv.int("schema"))
        Migrations.run(6, kv)
        val read = SettingsCodec(Colours).read(kv)
        assertEquals(emptyList<String>(), read.corrupt)
        assertEquals(
            StyleSettings(
                colour = ColourId("forest"), lapAvgBar = true, zoneLook = ZoneLook.BAR,
            ),
            read.snapshot.style,
        )
        assertEquals(
            listOf(
                FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
                FieldConfig(
                    ValueId("SMOOTHED_3S_AVERAGE_POWER"), ValueId("POWER_ZONE"),
                    style = StylePatch(layout = Layout.HEADER),
                ),
                FieldConfig(
                    ValueId("SPEED"), ValueId("HR_ZONE"),
                    style = StylePatch(colour = ColourId("karoo"), zoneLook = ZoneLook.TEXT),
                ),
                FieldConfig(ValueId("SPEED"), ValueId("CADENCE")),
            ) + List(7) { FieldConfig() } +
                FieldConfig(
                    ValueId("CADENCE"), ValueId("HR_ZONE"),
                    style = StylePatch(zoneLook = ZoneLook.TEXT),
                ) + List(Blends.COUNT - 12) { FieldConfig() },
            read.snapshot.fields,
        )
        assertEquals(
            listOf(
                SpecialConfig(
                    SpecialIds.TRIO,
                    listOf(
                        FieldConfig(
                            ValueId("SPEED"), ValueId("AVERAGE_SPEED"),
                            tap = TapIds.RING_BELL, bellVolume = 3,
                        ),
                        FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
                        FieldConfig(ValueId("POWER"), ValueId("POWER_ZONE")),
                    ),
                    names = CardNames.SMALLER,
                    style = StylePatch(zoneLook = ZoneLook.TENTHS),
                ),
                SpecialConfig(
                    SpecialIds.TRIO,
                    listOf("SPEED", "CADENCE", "POWER").map { FieldConfig(ValueId(it)) },
                    style = StylePatch(colour = ColourId("karoo")),
                ),
                SpecialConfig(),
                SpecialConfig(
                    SpecialIds.TRIO,
                    listOf(
                        FieldConfig(ValueId("POWER"), ValueId("POWER_ZONE")),
                        FieldConfig(ValueId("SPEED")),
                        FieldConfig(ValueId("CADENCE")),
                    ),
                ),
                SpecialConfig(),
            ),
            read.snapshot.specials,
        )
        assertEquals(
            AppSettings(language = Lang("uk"), nightMode = NightMode.DARK), read.snapshot.app,
        )
        assertEquals(
            AppState(
                introDone = true, seenOnRide = true, whatsNewSeen = "1.0.0", kitSeen = true,
                voiceAsked = true, nightAsked = true,
            ),
            read.snapshot.state,
        )
        assertEquals(emptyList<String>(), kv.textsWith("zoneDetail"))
    }

    /** The keys whose text holds [word]. */
    private fun KeyValue.textsWith(word: String): List<String> =
        keys().filter { word in string(it).orEmpty() }

    private class Fixture(schema: Int) : KeyValue {
        private val values = Json.parseToJsonElement(
            checkNotNull(javaClass.getResource("/fixtures/store/schema-$schema.json")).readText(),
        ).jsonObject.mapValues { (_, value) ->
            value.jsonPrimitive.let { if (it.isString) it.content else it.int }
        }.toMutableMap<String, Any>()

        override fun string(key: String): String? = values[key] as? String
        override fun int(key: String): Int? = values[key] as? Int
        override fun keys(): Set<String> = values.keys
        override fun write(changes: Map<String, Any?>) = changes.forEach { (key, value) ->
            if (value == null) values.remove(key) else values[key] = value
        }
    }

    private object Colours : ColourTable {
        override val rows = listOf("karoo", "forest").map {
            ColourDef(ColourId(it), null, "#000000", "#FFFFFF", offered = true)
        }

        override fun byId(id: ColourId): ColourDef? = rows.firstOrNull { it.id == id }
    }
}
