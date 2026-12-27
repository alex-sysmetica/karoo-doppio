package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FakeMetrics
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldFixtures
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a Blend's own Style page leaves out changes nothing on the Blend, and what it offers does:
 * asked of the field engine itself, for every value of the catalogue, in both layouts and in cells
 * of every shape.
 */
class StyleReachTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val names = StringTables.fieldNames(LangIds.EN)

    private val mains = shipped.values.filter { it.role.name != "SECOND_ONLY" }.map { it.id }
    private val seconds = shipped.values.filter { it.role.name != "MAIN_ONLY" }.map { it.id }
    private val zones = shipped.values.filter { it.source is SourceDef.ZoneStream }.map { it.id }

    private fun reach(config: FieldConfig, names: FieldNames = this.names): StyleReach =
        checkNotNull(StyleReach.of(config, shipped, names, IconChoicesGen, ::longNames)) {
            "$config"
        }

    /** As the app asks it (`AndroidFieldProbe.longNamesShow`). */
    private fun longNames(name: FieldName, icons: Int): Boolean {
        val cell = engine.cell("238x148")
        return engine.nameLines(cell, name, icons, LongNames.WRAP) !=
            engine.nameLines(cell, name, icons, LongNames.SHORTEN)
    }

    /** Everything the field draws, each op with its place and its colour. */
    private fun drawn(
        config: FieldConfig,
        style: StyleSettings,
        cell: String,
        names: FieldNames,
    ): String {
        val palette = FieldPalette.of(
            FieldAssembler.palette(style, Theme.LIGHT), ColourTableGen, FieldTokensGen,
        )
        return engine.plan(spec(config, style, cell, names)).ops.joinToString("\n") { op ->
            ROLE.replace(op.toString(), "") + palette.fill(roleOf(op))
        }
    }

    private fun spec(
        config: FieldConfig,
        style: StyleSettings,
        cell: String,
        names: FieldNames,
    ) = FieldSpec(
        cell = engine.cell(cell),
        content = FieldAssembler.sample(slot, config, assembleCtx(names = names)),
        style = FieldAssembler.style(style, AppSettings()),
        env = FieldEnv(cardsOff = false),
    )

    private fun roleOf(op: DrawOp): ColourRole = when (op) {
        is DrawOp.Glyph -> op.role
        is DrawOp.Line -> op.role
        is DrawOp.Box -> op.role
        is DrawOp.Poly -> op.role
        is DrawOp.Icon -> op.role
        is DrawOp.Arc -> op.role
        is DrawOp.Stroke -> op.role
    }

    /** The cells where [change] shows on [config], out of [CELLS], over each of [bases]. */
    private fun shows(
        config: FieldConfig,
        bases: List<StyleSettings>,
        names: FieldNames = this.names,
        change: (StyleSettings) -> StyleSettings,
    ): List<String> = bases.flatMap { base ->
        CELLS.filter { drawn(config, base, it, names) != drawn(config, change(base), it, names) }
    }

    @Test
    fun aSingleShotTakesNothingOfItsSecondValue() {
        for (main in mains) {
            val config = FieldConfig(main = main)
            assertEquals(false, reach(config).second)
            for ((name, change) in OF_THE_SECOND) {
                val changed = shows(config, BOTH, change = change)
                assertEquals("$name on ${main.value}", emptyList<String>(), changed)
            }
        }
    }

    /**
     * Layout is left to the style of all Blends for a single shot: it changes the icon and the way
     * a long name shortens, never the value (KE-199).
     */
    @Test
    fun aLayoutChangesOnlyTheHeaderOfASingleShot() {
        val header: (StyleSettings) -> StyleSettings = { it.copy(layout = Layout.HEADER) }
        for (main in mains) {
            val config = FieldConfig(main = main)
            for (cell in CELLS) {
                fun rest(style: StyleSettings) = engine.plan(spec(config, style, cell, names)).ops
                    .filterNot { it is DrawOp.Icon || it is DrawOp.Line }.map { it.toString() }
                assertEquals("${main.value} $cell", rest(BASELINE), rest(header(BASELINE)))
            }
        }
    }

    @Test
    fun aZoneTakesNoFontAndNoWeightAndNoOtherValueTakesAZonesSettings() {
        for (second in seconds) {
            val config = FieldConfig(main = other(second), second = second)
            val zone = reach(config).zone
            assertEquals(second.value, second in zones, zone != null)
            val left = if (zone == null) OF_A_ZONE else OF_A_NUMBER
            for ((name, change) in left) {
                val changed = shows(config, BOTH, change = change)
                assertEquals("$name on ${second.value}", emptyList<String>(), changed)
            }
        }
    }

    /** Offered where a name is too long for a narrow field, and nowhere else. */
    @Test
    fun longNamesIsOfferedWhereItShows() {
        val wrap: (StyleSettings) -> StyleSettings = { it.copy(longNames = LongNames.WRAP) }
        for (lang in listOf("en", "de", "pl", "uk", "ja")) {
            val names = StringTables.fieldNames(Lang(lang))
            val configs = mains.flatMap {
                listOf(FieldConfig(main = it), FieldConfig(main = it, second = other(it)))
            }
            val (long, short) = configs.partition { reach(it, names).longNames }
            for (config in short) {
                assertEquals("$lang $config", emptyList<String>(), words(config, names, wrap))
            }
            for (config in long.filterNot(::switches)) {
                assertTrue("$lang $config", words(config, names, wrap).isNotEmpty())
            }
            assertTrue("$lang: ${long.size} long, ${short.size} short", long.isNotEmpty())
        }
    }

    /** The cells where [change] gives [config] another name or other lines of it. */
    private fun words(
        config: FieldConfig,
        names: FieldNames,
        change: (StyleSettings) -> StyleSettings,
    ): List<String> = CELLS.filter { cell ->
        name(config, BASELINE, cell, names) != name(config, change(BASELINE), cell, names)
    }

    private fun name(
        config: FieldConfig,
        style: StyleSettings,
        cell: String,
        names: FieldNames,
    ): List<String> = engine.plan(spec(config, style, cell, names)).ops
        .filterIsInstance<DrawOp.Line>().filter { it.face == Face.LABEL }.map { it.text }

    /** Its sample shows one of its two sides, and the long name may be the other's. */
    private fun switches(config: FieldConfig): Boolean =
        shipped.byId(checkNotNull(config.main))?.auto == true

    @Test
    fun onlyALapAverageHasABar() {
        var bars = 0
        for (value in seconds) {
            val config = FieldConfig(main = other(value), second = value)
            val changed = shows(config, BOTH) {
                it.copy(lapAvgBar = !it.lapAvgBar, headerLapAvgBar = !it.headerLapAvgBar)
            }
            assertEquals(value.value, reach(config).lapAvgBar, changed.isNotEmpty())
            if (changed.isNotEmpty()) bars++
        }
        assertTrue("$bars values with a bar", bars > 0)
    }

    /** What the page offers does something: a setting without effect is no setting. */
    @Test
    fun whatIsOfferedShows() {
        val pair = FieldConfig(main = ValueIds.SPEED, second = ValueIds.AVERAGE_SPEED)
        for ((name, change) in OF_THE_SECOND + OF_A_NUMBER) {
            assertTrue(name, shows(pair, BOTH, change = change).isNotEmpty())
        }
        for (zone in zones) {
            val config = FieldConfig(main = other(zone), second = zone)
            for ((name, change) in OF_THE_SECOND + OF_A_ZONE) {
                if (name in OF_A_NUMBER) continue
                val changed = shows(config, BOTH, change = change)
                assertTrue("$name on ${zone.value}", changed.isNotEmpty())
            }
        }
    }

    @Test
    fun aZoneIsOfItsOwnKindAndAnEmptyBlendHasNone() {
        assertEquals(ZoneKind.HR, reach(FieldConfig(ValueIds.SPEED, ValueIds.HR_ZONE)).zone)
        assertEquals(ZoneKind.POWER, reach(FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)).zone)
        assertNull(StyleReach.of(FieldConfig(), shipped, names, IconChoicesGen, ::longNames))
        val unknown = FieldConfig(main = ValueId("not_a_value"))
        assertNull(StyleReach.of(unknown, shipped, names, IconChoicesGen, ::longNames))
    }

    /** An auto-switch value may show either side, so either side's name and icon count. */
    @Test
    fun anAutoSwitchValueCountsWithBothItsSides() {
        val autos = shipped.values.filter { it.auto }
        assertTrue(autos.isNotEmpty())
        for (auto in autos) {
            val from = auto.source as SourceDef.Auto
            if (auto.id !in mains) continue
            val sides = listOf(from.first, from.second).map { reach(FieldConfig(main = it)) }
            val both = reach(FieldConfig(main = auto.id))
            assertEquals(auto.id.value, sides.any { it.longNames }, both.longNames)
            assertEquals(auto.id.value, sides.any { it.lapAvgBar }, both.lapAvgBar)
        }
    }

    /** A main value that may stand beside [value]. */
    private fun other(value: ValueId): ValueId =
        if (value == ValueIds.SPEED) ValueIds.CADENCE else ValueIds.SPEED

    private companion object {
        /** A role as an op prints it: the colour stands in its place. */
        val ROLE = Regex("role=\\w+(\\([^)]*\\))?")

        /** Two narrow cells, whose header has two lines, and two wide ones, with one. */
        val CELLS = listOf("238x126", "238x148", "478x126", "478x148")

        val BASELINE = StyleSettings(layout = Layout.BASELINE)
        val BOTH = listOf(BASELINE, StyleSettings(layout = Layout.HEADER))

        val OF_A_NUMBER: Map<String, (StyleSettings) -> StyleSettings> = mapOf(
            "secondary font" to { it.copy(secondaryFont = SecondaryFont.NARROW) },
            "bold second value" to { it.copy(secondBold = Bold.entries.last()) },
        )
        val OF_A_ZONE: Map<String, (StyleSettings) -> StyleSettings> = mapOf(
            "zone colours" to { it.copy(zoneColours = ZoneColours.KAROO) },
            "zone tint" to { it.copy(zoneTint = ZoneTint.FOLLOW_HIGHLIGHT) },
            "zone meter" to { it.copy(zoneMeter = !it.zoneMeter) },
        )
        val OF_THE_SECOND: Map<String, (StyleSettings) -> StyleSettings> = OF_A_NUMBER + mapOf(
            "highlight" to { it.copy(highlight = Highlight.SECONDARY) },
            "main name and icon" to {
                it.copy(highlight = Highlight.SECONDARY, mainTone = MainTone.DEFAULT)
            },
            "icon order" to { it.copy(iconOrder = IconOrder.SECONDARY_FIRST) },
            "secondary line" to { it.copy(secondaryLine = Line.ABOVE) },
            "secondary size" to { it.copy(secondarySize = SecondarySize.entries.last()) },
        )
    }
}
