package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageTitle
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
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.asSpecial
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.model.zoneKind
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
        content = FieldAssembler.sample(
            slot, config, assembleCtx(names = names), style.zoneLook,
        ),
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
            val zone = reach(config).zones.isNotEmpty()
            assertEquals(second.value, second in zones, zone)
            assertEquals(second.value, !zone, reach(config).text)
            val left = if (zone) OF_A_NUMBER else OF_A_ZONE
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
        for (lang in StringTables.langs) {
            val names = StringTables.fieldNames(lang)
            val configs = mains.flatMap {
                listOf(FieldConfig(main = it), FieldConfig(main = it, second = other(it)))
            }
            val (long, short) = configs.partition { reach(it, names).longNames }
            for (config in short) {
                val drawn = words(config, names, wrap)
                assertEquals("${lang.value} $config", emptyList<String>(), drawn)
            }
            for (config in long.filterNot(::switches)) {
                assertTrue("${lang.value} $config", words(config, names, wrap).isNotEmpty())
            }
            assertTrue("${lang.value}: ${long.size} long, ${short.size} short", long.isNotEmpty())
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
        val heart = reach(FieldConfig(ValueIds.SPEED, ValueIds.HR_ZONE))
        val power = reach(FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE))
        assertEquals(setOf(ZoneKind.HR), heart.zones)
        assertEquals(setOf(ZoneKind.POWER), power.zones)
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

    // The cards of a specialty field (KE-209).

    /** Everything the row, or the first card where it has no room, draws of a Trio of [cards]. */
    private fun drawn(cards: List<FieldConfig>, style: StyleSettings, cell: String): String =
        drawn(SpecialConfig(SpecialIds.TRIO, cards), style, cell)

    private fun drawn(config: SpecialConfig, style: StyleSettings, cell: String): String {
        val palette = FieldPalette.of(
            FieldAssembler.specialPalette(config, style, Theme.LIGHT, shipped), ColourTableGen,
            FieldTokensGen,
        )
        val plan = engine.plan(
            FieldSpec(
                cell = engine.cell(cell),
                content = FieldAssembler.specialSample(
                    SpecialSlot(1), config, assembleCtx(names = names),
                    look = style.asSpecial(config.kind).zoneLook,
                ),
                style = FieldAssembler.specialStyle(config, style, AppSettings()),
                env = FieldEnv(cardsOff = false),
            ),
        )
        return (plan.cards.flatMap { it.plan.ops }.ifEmpty { plan.ops }).joinToString("\n") { op ->
            ROLE.replace(op.toString(), "") + palette.fill(roleOf(op))
        }
    }

    /**
     * What the Style page of a Trio leaves out changes no card of it, and what it offers changes
     * one, also under a style of all Blends that is laid out as Baseline.
     *
     * One exception: the chip of a zone keeps the room of a digit in the weight of the second
     * value, so that its name is level with those beside it. Where every second value is a zone,
     * that weight is left out all the same, though it can take 1 px off a number.
     */
    @Test
    fun theCardsOfATrioTakeWhatOneOfThemCanShow() {
        val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
        val heart = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val cadence = FieldConfig(ValueIds.CADENCE)
        val lap = FieldConfig(ValueIds.AVERAGE_SPEED_LAP)
        val never = mapOf<String, (StyleSettings) -> StyleSettings>(
            "layout" to { it.copy(layout = Layout.entries.first { l -> l != it.layout }) },
            "icon order" to { it.copy(iconOrder = IconOrder.SECONDARY_FIRST) },
            "long names" to { it.copy(longNames = LongNames.WRAP) },
            "main size" to { it.copy(mainSize = MainSize.SAME) },
        )
        val bar: (StyleSettings) -> StyleSettings = { it.copy(headerLapAvgBar = false) }
        for (cards in listOf(
            listOf(speed, heart, cadence), listOf(cadence, cadence, cadence),
            listOf(cadence, heart, heart), listOf(speed, cadence, speed),
            listOf(cadence, lap, speed),
        )) {
            val reach = StyleReach.ofCards(cards.map(::reach))
            assertEquals("$cards", false, reach.layout || reach.longNames)
            val offered = buildMap {
                if (reach.second) putAll(OF_THE_SECOND - OF_A_NUMBER.keys - "icon order")
                if (reach.text) putAll(OF_A_NUMBER)
                if (reach.zones.isNotEmpty()) putAll(OF_A_ZONE)
                if (reach.lapAvgBar) put("lap average bar", bar)
            }
            val all = OF_THE_SECOND + OF_A_ZONE + never + ("lap average bar" to bar)
            val chips = if (reach.second && !reach.text) setOf("bold second value") else emptySet()
            for (base in BOTH) for ((name, change) in all - chips) {
                val changed = listOf("478x126", "478x148", "478x200", "238x148")
                    .filter { drawn(cards, base, it) != drawn(cards, change(base), it) }
                assertEquals("$name on $cards", name in offered, changed.isNotEmpty())
            }
        }
    }

    /**
     * With an average as the title, what the page offers of the zones changes a card of the row,
     * and no Zone look is there once all zones are bars. Secondary line is there while a card has
     * it: where that setting says nothing it is left out, though a card alone still has the line.
     */
    @Test
    fun aTrioWithAnAverageAsTheTitleHasTheSettingsOfItsBars() {
        val heart = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
        val apart = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE)
        val cadence = FieldConfig(ValueIds.CADENCE)
        for ((cards, alone) in listOf(
            listOf(heart, speed, cadence) to true, listOf(heart, heart, heart) to true,
            listOf(heart, apart, cadence) to false,
        )) for (title in listOf(AverageTitle.BAR_BELOW, AverageTitle.BAR_ABOVE)) {
            val config = SpecialConfig(SpecialIds.TRIO, cards, averageTitle = title)
            val each = StyleReach.perCard(config, ::reach)
            val reach = StyleReach.ofCards(each)
            assertEquals("$cards", true to alone, reach.bars to reach.barAlone)
            val line = each.any { it.second && !it.bars }
            val settings = OF_A_ZONE + OF_THE_SECOND.filterKeys { it == "secondary line" }
            for (look in ZoneLook.entries) for ((name, change) in settings) {
                val base = StyleSettings(zoneLook = look)
                val other: (StyleSettings) -> StyleSettings = if (name != "zone look") change else {
                    { it.copy(zoneLook = ZoneLook.entries.first { l -> l != it.zoneLook }) }
                }
                val changed = listOf("478x126", "478x148")
                    .any { drawn(config, base, it) != drawn(config, other(base), it) }
                val offered = when (name) {
                    "zone look" -> !alone
                    "secondary line" -> line
                    else -> true
                }
                assertEquals("$name $look $title on $cards", offered, changed)
            }
        }
    }

    @Test
    fun aTrioHasTheZonesOfAllItsCards() {
        val heart = FieldConfig(ValueIds.SPEED, ValueIds.HR_ZONE)
        val power = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
        val cards = listOf(heart, FieldConfig(ValueIds.CADENCE), power)
        val reach = StyleReach.ofCards(cards.map(::reach))
        assertEquals(setOf(ZoneKind.HR, ZoneKind.POWER), reach.zones)
        assertEquals(StyleReach(), StyleReach.ofCards(List(3) { StyleReach() }))
    }

    // The specialty fields of one value (KE-206).

    /**
     * Heart rate and Power show all a pair has, in both layouts, and all a zone has but its look,
     * as they are a bar in any case. Average bar is theirs alone.
     */
    @Test
    fun aFieldOfOneValueShowsItsZonesAndItsAverage() {
        val average: (StyleSettings) -> StyleSettings = { it.copy(averageBar = true) }
        val pairs = mapOf(
            SpecialIds.HEART_RATE to FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR),
            SpecialIds.POWER to FieldConfig(ValueIds.POWER, ValueIds.AVERAGE_POWER),
        )
        for ((kind, pair) in pairs) {
            val config = SpecialConfig(kind).withCard(0) { pair }
            val reach = StyleReach.ofZones(reach(pair), checkNotNull(config.zoneKind))
            assertTrue(reach.bar && reach.layout && reach.second && reach.text)
            assertEquals(setOf(config.zoneKind), reach.zones)
            val changes = OF_THE_SECOND + OF_A_ZONE + ("average bar" to average)
            for (text in listOf(false, true)) for ((name, change) in changes) {
                val bases = BOTH.map { if (text) it.copy(zoneLook = ZoneLook.TEXT) else it }
                val changed = bases.flatMap { base ->
                    CELLS.filter { drawn(config, base, it) != drawn(config, change(base), it) }
                }
                assertEquals("$name on ${kind.value}", name != "zone look", changed.isNotEmpty())
            }
            val blend = shows(FieldConfig(pair.main, ValueIds.HR_ZONE), BOTH, change = average)
            assertEquals("no Blend has a bar under an average", emptyList<String>(), blend)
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
            "zone look" to { it.copy(zoneLook = ZoneLook.TEXT) },
            "zone number" to { it.copy(zoneNumber = false) },
            "main value in zone colour" to { it.copy(zoneMain = true) },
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
