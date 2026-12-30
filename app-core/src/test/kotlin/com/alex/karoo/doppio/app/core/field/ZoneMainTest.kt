package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.colour.argb
import com.alex.karoo.doppio.app.core.field.colour.contrast
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Main value in zone colour (KE-228): the main value has the colour of the zone its field shows,
 * and nothing else about the field changes.
 */
class ZoneMainTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private val number = MainText.Text("142", live = true)
    private val zone =
        Second.Zone(4, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true, tenth = 6)
    private val average = Second.Text("136", IconIds.AC_AVG_TIPS_HEART, live = true)

    private fun values(main: MainText, second: Second?, bar: ZoneBar? = null) = FieldContent.Values(
        name = FieldName("HR", emptyList()),
        icons = listOf(IconIds.HR_HEART),
        main = main,
        second = second,
        widest = "000",
        bar = bar,
    )

    private fun bar(now: ZoneSpot?) = ZoneBar(ZoneKind.HR, 5, now, ZoneSpot(2, 4))

    /** What a field with a zone can show, with the zone its main value takes the colour of. */
    private val contents = listOf(
        values(number, zone) to 4,
        values(number, average, bar(ZoneSpot(3, 10))) to 3,
        // Without a zone, a number or a word in its place the text colour stays.
        values(number, average, bar(null)) to null,
        values(number, average) to null,
        values(number, null) to null,
        values(number, Second.Missing(IconIds.HR_HEART, zone = true, chip = zone)) to null,
        values(number, Second.Held(zone)) to null,
        values(MainText.Dashes, zone) to null,
        values(MainText.Words("Searching..."), average, bar(null)) to null,
    )

    private val styles = listOf(baselineStyle, baselineStyle.copy(layout = Layout.HEADER))
        .flatMap { listOf(it.copy(zoneBar = true), it.copy(zoneBar = false)) }

    private fun plan(key: String, content: FieldContent, style: FieldStyle) =
        engine.plan(FieldSpec(engine.cell(key), content, style, FieldEnv(cardsOff = false)))

    private fun DrawOp.inText(): DrawOp = when (this) {
        is DrawOp.Glyph -> if (role.isMain) copy(role = ColourRole.Text) else this
        is DrawOp.Box -> if (role.isMain) copy(role = ColourRole.Text) else this
        else -> this
    }

    private fun FieldPlan.inText(): FieldPlan = copy(
        ops = ops.map { it.inText() },
        cards = cards.map { it.copy(plan = it.plan.inText()) },
    )

    private fun FieldPlan.mains(): Set<ColourRole> =
        ops.filterIsInstance<DrawOp.Glyph>().map { it.role }.filter { it.isMain }.toSet()

    /** In every cell, both layouts, with a bar and with a chip; the header's band stays as well. */
    @Test
    fun onlyTheColourOfTheMainValueChanges() {
        for (cell in CellTableGen.all) for (style in styles) for ((content, n) in contents) {
            val at = "${cell.key} ${style.layout} ${style.zoneBar} $content"
            val off = plan(cell.key, content, style)
            val on = plan(cell.key, content, style.copy(zoneMain = true))
            assertEquals(at, off, on.inText())
            if (content.main !is MainText.Text) continue
            val role = n?.let { ColourRole.ZoneMain(it, 5, ZoneKind.HR) } ?: ColourRole.Text
            assertEquals(at, setOf(role), on.mains())
            assertEquals(at, setOf(ColourRole.Text), off.mains())
        }
    }

    /** Each card of a Trio has the colour of its own zone, in small on a list as well. */
    @Test
    fun aCardHasTheColourOfItsOwnZone() {
        val cards = listOf(contents[0].first, contents[3].first, contents[1].first)
        val style = styles.last().copy(zoneBar = true)
        for (look in listOf(null) + RowSign.Look.entries) {
            val row = FieldContent.Cards(cards, sign = look?.let { RowSign("TRIO", it) })
            for (key in listOf(SpecialCell.KEY, PreviewCell.KEY)) {
                val off = plan(key, row, style)
                val on = plan(key, row, style.copy(zoneMain = true))
                assertEquals("$look $key", off, on.inText())
            }
        }
        val on = plan(SpecialCell.KEY, FieldContent.Cards(cards), style.copy(zoneMain = true))
        fun of(n: Int) = setOf<ColourRole>(ColourRole.ZoneMain(n, 5, ZoneKind.HR))
        val expected = listOf(of(4), setOf(ColourRole.Text), of(3))
        assertEquals(expected, on.cards.map { it.plan.mains() })
    }

    // The colours.

    private fun palette(theme: Theme, colour: ColourId, zones: ZoneColours) = FieldPalette.of(
        PaletteSpec(
            theme, colour, Highlight.MAIN, zones, ZoneTint.ALWAYS_COLOUR, MainTone.MUTED,
            lastZones = true,
        ),
        ColourTableGen,
        FieldTokensGen,
    )

    private fun FieldPalette.mains(of: Int): List<String> =
        (1..of).map { hexOf(fill(ColourRole.ZoneMain(it, of, ZoneKind.POWER))).take(7) }

    private fun FieldPalette.fills(of: Int): List<String> =
        (1..of).map { hexOf(fill(ColourRole.ZoneFill(it, of, ZoneKind.POWER))).take(7) }

    /** The pale ones deeper on white, the dark ones brighter on black, the others as they are. */
    @Test
    fun theKaroosColoursStayThemselves() {
        val white = palette(Theme.LIGHT, ColourIds.KAROO, ZoneColours.KAROO)
        assertEquals(
            listOf("#45D79C", "#00B284", "#EBC400", "#F98158", "#FE581F", "#D60404", "#B700A2"),
            white.mains(7),
        )
        val black = palette(Theme.DARK, ColourIds.KAROO, ZoneColours.KAROO)
        assertEquals(black.fills(7).take(5) + listOf("#E21A1A", "#C41FB0"), black.mains(7))
        // A rider with five zones has the same five of the seven as on the bar.
        assertEquals(listOf(0, 1, 2, 3, 5).map { white.mains(7)[it] }, white.mains(5))
    }

    /**
     * Under Shades the zones still go up to the colour itself, from nearer to it than those of a
     * bar, so each reads better on the page than its part of the bar. One colour is one colour.
     */
    @Test
    fun theShadesStartNearerToTheColour() {
        for (row in ColourTableGen.rows.filter { it.offered }) for (theme in Theme.entries) {
            val at = "${row.id} $theme"
            val page = argb(if (theme == Theme.LIGHT) "#FFFFFF" else "#000000")
            val shades = palette(theme, row.id, ZoneColours.SHADES)
            val mains = shades.mains(7)
            val fills = shades.fills(7)
            assertEquals(at, fills.last(), mains.last())
            assertEquals(at, 7, mains.toSet().size)
            val reads = mains.map { contrast(argb(it), page) }
            assertEquals(at, reads.sorted(), reads)
            for ((main, fill) in reads.zip(fills.map { contrast(argb(it), page) })) {
                assertTrue("$at $main $fill", main >= fill)
            }
            val one = palette(theme, row.id, ZoneColours.ONE)
            assertEquals(at, one.fills(7), one.mains(7))
        }
    }

    /** A zone out of the rider's count takes the nearest one's, as a part of a bar does. */
    @Test
    fun aZoneOutOfCountTakesTheNearest() {
        for (zones in ZoneColours.entries) {
            val palette = palette(Theme.LIGHT, ColourIds.CHERRY, zones)
            fun hex(n: Int) = hexOf(palette.fill(ColourRole.ZoneMain(n, 5, ZoneKind.HR)))
            assertEquals(hex(1), hex(0))
            assertEquals(hex(5), hex(9))
        }
    }
}
