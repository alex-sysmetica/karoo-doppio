package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.ColourDef
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Every released schema still decodes to the records it was written from.
 *
 * `fixtures/store/schema-<n>.json` is the settings file as that schema's release stored it: one
 * member per stored key, a number for an Int and a string for a String. The string is the stored
 * text itself, escaped, not a nested object, so a fixture can hold any text a file can hold.
 * A released fixture is never edited.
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
            ),
            read.snapshot.fields,
        )
        assertEquals(
            StyleSettings(
                layout = Layout.HEADER,
                iconOrder = IconOrder.SECONDARY_FIRST,
                secondarySize = 2,
                secondarySide = Side.RIGHT,
                secondaryLine = Line.ABOVE,
                longNames = LongNames.WRAP,
                mainSize = MainSize.PER_FIELD,
                colour = ColourId("forest"),
                highlight = Highlight.SECONDARY,
                zoneColours = ZoneColours.KAROO,
                zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
                zoneMeter = false,
                markPlace = MarkPlace.TOP,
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

    private class Fixture(schema: Int) : KeyValue {
        private val values = Json.parseToJsonElement(
            checkNotNull(javaClass.getResource("/fixtures/store/schema-$schema.json")).readText(),
        ).jsonObject.mapValues { (_, value) ->
            value.jsonPrimitive.let { if (it.isString) it.content else it.int }
        }

        override fun string(key: String): String? = values[key] as? String
        override fun int(key: String): Int? = values[key] as? Int
        override fun keys(): Set<String> = values.keys
        override fun write(changes: Map<String, Any?>) = error("a fixture is never edited")
    }

    private object Colours : ColourTable {
        override val rows = listOf("karoo", "forest").map {
            ColourDef(ColourId(it), null, "#000000", "#FFFFFF", offered = true)
        }

        override fun byId(id: ColourId): ColourDef? = rows.firstOrNull { it.id == id }
    }
}
