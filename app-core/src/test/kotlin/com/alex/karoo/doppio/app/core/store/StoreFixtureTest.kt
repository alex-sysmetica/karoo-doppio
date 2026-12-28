package com.alex.karoo.doppio.app.core.store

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
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.ColourDef
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneDetail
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
     * Schema 5 with Zone meter off for all Blends and on in the style of two of them, which the
     * step from 5 to 6 turns into the Zone detail of each Blend with a zone (KE-202). Every other
     * key is as it was.
     */
    @Test
    fun schemaFiveDecodesWithAZoneDetailPerBlend() {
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
                    zoneDetail = ZoneDetail.METER, style = StylePatch(layout = Layout.HEADER),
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
            StyleSettings(colour = ColourId("forest"), lapAvgBar = true),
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
    }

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
