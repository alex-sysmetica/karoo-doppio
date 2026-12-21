package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderIcon as Lead
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.BaselineIconIds
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Header's own icon set (KE-141): Header draws a marked icon with its Header twin, whose legend
 * column stands right of the shape, each mark in one place; the lap average bar as the style
 * says; a zone's heart or bolt as its zone twin. Baseline, and the pair beside a wind dial or a
 * gear ladder in either style, draw none of it ([BaselineIconsTest]).
 */
class HeaderIconsTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val cell = engine.cell("236x125")

    private val style = FieldStyle(
        layout = Layout.HEADER,
        iconOrder = IconOrder.MAIN_FIRST,
        secondarySize = 0,
        line = Line.BELOW,
        longNames = LongNames.SHORTEN,
        mainSize = MainSize.PER_FIELD,
        zoneMeter = true,
        dataIcons = true,
        lapAvgBar = true,
    )

    private fun values(icon: IconId, second: Second? = null) = FieldContent.Values(
        FieldName("MAX SPEED", emptyList()), listOf(icon), MainText.Text("48.2", live = true),
        second,
    )

    private fun spec(content: FieldContent, s: FieldStyle = style, extra: FieldExtra? = null) =
        FieldSpec(cell, content, s, FieldEnv(cardsOff = false, extra = extra))

    private fun placed(spec: FieldSpec, layout: FieldLayout) =
        engine.placed(spec, layout).content as FieldContent.Values

    @Test
    fun headerDrawsTheTwinOfTheTopDrawing() {
        val got = placed(spec(values(IconIds.MAX_SPEED)), SingleLayout).icons.single()
        assertEquals(HeaderIconIds.SP_TR_MAX_SPEED, got)
    }

    @Test
    fun headersLapAverageBarFollowsTheStyle() {
        fun icon(bar: Boolean) = placed(
            spec(values(IconIds.LAP_AVG_SPEED), style.copy(lapAvgBar = bar)), SingleLayout,
        ).icons.single()
        assertEquals(HeaderIconIds.LS_BADGE_AVG_SPEED, icon(true))
        assertEquals(HeaderIconIds.LS_BADGE_SPEED, icon(false))
    }

    @Test
    fun aDrawingWithoutMarksIsDrawnAsItIs() {
        val got = placed(spec(values(IconIds.SPEED)), SingleLayout).icons.single()
        assertEquals(IconIds.SPEED, got)
        assertNull(HeaderIconsGen.of(IconIds.SPEED))
    }

    /** A zone has its own icon in each style, live, in a blip and before the first reading. */
    @Test
    fun aZoneDrawsItsZoneTwin() {
        val twins = mapOf(
            Layout.HEADER to listOf(HeaderIconIds.ZONE_HEART, HeaderIconIds.ZONE_BOLT),
            Layout.BASELINE to listOf(BaselineIconIds.ZONE_HEART, BaselineIconIds.ZONE_BOLT),
        )
        val heart = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)
        val zones = listOf(heart, heart.copy(kind = ZoneKind.POWER, icon = IconIds.BOLT))
        for ((look, icons) in twins) for ((zone, twin) in zones.zip(icons)) {
            val layout = if (look == Layout.HEADER) HeaderLayout else BaselineLayout
            fun second(z: Second) =
                placed(spec(values(IconIds.SPEED, z), style.copy(layout = look)), layout).second
            assertEquals(zone.copy(icon = twin), second(zone))
            assertEquals(Second.Held(zone.copy(icon = twin)), second(Second.Held(zone)))
            val missing = Second.Missing(zone.icon, zone = true)
            assertEquals(missing.copy(icon = twin), second(missing))
            // The value's own heart or bolt stays the plain one, with a number and without.
            val value = Second.Missing(zone.icon)
            assertEquals(value, second(value))
            val text = Second.Text("142", zone.icon, live = true)
            assertEquals(text, second(text))
        }
    }

    /**
     * A zone's twin moves nothing in Header: in every cell a zone's field is planned as it is
     * with the plain icon, which stands where the twin does.
     */
    @Test
    fun aZonesTwinMovesNothing() {
        val plain = object : HeaderIcons by HeaderIconsGen {
            override fun zone(icon: IconId): HeaderIcon? = null
        }
        val without = FieldFixtures.engine(FakeMetrics, headerIcons = plain)
        val env = FieldEnv(cardsOff = false)
        var drawn = 0
        for (row in CellTableGen.all) for ((icon, twin) in ZONES) {
            for (z in listOf(zone(icon), Second.Missing(icon, zone = true))) {
                val content = values(IconIds.SPEED, z)
                val spec = FieldSpec(engine.cell(row.key), content, style, env)
                val plan = engine.plan(spec)
                val home = without.plan(spec).ops
                assertEquals(row.key, home, plan.ops.map { op ->
                    if (op is DrawOp.Icon && op.id == twin) op.copy(id = icon) else op
                })
                if (plan.ops.any { it is DrawOp.Icon && it.id == twin }) drawn++
            }
        }
        // A chip without room goes with its icon, as it does with the plain one.
        assertTrue("$drawn", drawn > CellTableGen.all.size * ZONES.size)
    }

    private fun zone(icon: IconId) = Second.Zone(3, 5, ZoneKind.HR, "ZONE", icon, live = true)

    /** Every drawing Header can show with marks has a twin; one without marks needs none. */
    @Test
    fun everyMarkedDrawingHeaderCanShowHasATwin() {
        val shown = ValueTableGen.rows.flatMap { it.icons + listOfNotNull(it.secondIcon) }
            .flatMap { id ->
                listOf(false, true).map { IconChoicesGen.place(id, it) }
            }
            .toSet()
        val twins = shown.filter { HeaderIconsGen.of(it) != null }
        assertTrue("twins: ${twins.size}", twins.size >= 40)
        for (id in shown - twins.toSet()) {
            // Without a twin: a plain drawing, which both styles share.
            assertNotNull(id.value, IconInkGen.of(id))
        }
    }

    @Test
    fun aTwinsWidthTakesItsLegendAndIsReadAsTheIconsWidth() {
        val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        for (icon in HeaderIconsGen.all) {
            assertEquals(icon.width, ink.widthOf(icon.id))
            assertEquals(icon.ink, ink.of(icon.id))
            assertEquals(icon.shape, ink.shapeOf(icon.id))
        }
        assertNull(ink.widthOf(IconIds.SPEED))
        assertEquals(IconInkGen.of(IconIds.SPEED), ink.of(IconIds.SPEED))
        assertNull("drawn by its twins alone", ink.of(IconIds.SP_TR_MAX_SPEED))
        assertNotNull(HeaderIconsGen.of(IconIds.SP_TR_MAX_SPEED))
    }

    /**
     * In every cell and under both ways of long names, a Header field's name keeps clear of its
     * icon's legend: a value alone, a pair, words in the main's place and the safe plan.
     */
    @Test
    fun noNameRunsIntoALegend() {
        val engine = FieldFixtures.engine(FakeMetrics)
        val name = FieldName("LAP AVG SPEED", listOf("LAP SPEED", "LAP"))
        // No short form fits: a value alone and words shrink it to just the room they have.
        val long = FieldName("AN AVERAGE SPEED THAT FILLS ITS WHOLE ROOM", emptyList())
        val icons = listOf(IconIds.LAP_AVG_SPEED)
        val live = MainText.Text("28.4", live = true)
        val second = Second.Text("31.5", IconIds.SPEED, live = true)
        val contents = listOf(
            FieldContent.Values(name, icons, live, null),
            FieldContent.Values(long, icons, live, null),
            FieldContent.Values(name, icons, live, second),
            FieldContent.Values(long, icons, MainText.Words("No Sensor"), null),
        )
        val width = checkNotNull(HeaderIconsGen.of(IconIds.LS_BADGE_AVG_SPEED)).width
        for (row in CellTableGen.all) for (names in LongNames.entries) for (content in contents) {
            val s = style.copy(longNames = names)
            val spec = FieldSpec(engine.cell(row.key), content, s, FieldEnv(cardsOff = false))
            for (plan in listOf(engine.plan(spec), engine.safePlan(spec))) {
                val icon = plan.ops.filterIsInstance<DrawOp.Icon>()
                    .first { it.id == HeaderIconIds.LS_BADGE_AVG_SPEED }
                val end = icon.x + icon.box * width / 38.0
                val line = plan.ops.filterIsInstance<DrawOp.Line>().first { it.face == Face.LABEL }
                val ink = line.x - FakeMetrics.text(line.face, line.size, line.text).inkLeft
                assertTrue("${row.key} $names ${line.text}: $ink, legend to $end", ink >= end - 1e-6)
            }
        }
    }

    /**
     * In every cell, the name beside a Header drawing starts the label's icon gap right of its
     * legend, not of its square: the legend's px past the box, `(width − 38) · box ÷ 38`.
     */
    @Test
    fun theNameBesideALegendStartsPastIt() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        val name = FieldName("LAP AVG SPEED", emptyList())
        val twin = checkNotNull(HeaderIconsGen.of(IconIds.LS_BADGE_AVG_SPEED))
        val options = HeaderOptions(NameMode.SHORTEN, SecondaryRules.CURRENT.iconPairGap)
        for (row in CellTableGen.all) {
            val c = engine.cell(row.key)
            val box = c.m.iconBox.toDouble()
            val legend = (twin.width - 38.0) * box / 38.0
            val gap = le.tokens.type.label.iconGap
            val lead = listOf(Lead(twin.id, ColourRole.MainIcon))
            val header = NameLines.header(c, name, lead, options, le)
            assertEquals(row.key, c.m.iconLeft + box + gap + legend, header.name.left, 1e-9)
            assertEquals(row.key, c.m.iconLeft + box + legend, header.iconsEnd, 1e-9)
            val today = NameLines.header(
                c, name, listOf(Lead(IconIds.LS_BADGE_AVG_SPEED, ColourRole.MainIcon)), options, le,
            )
            assertEquals(row.key, c.m.iconLeft + box + gap, today.name.left, 1e-9)
        }
    }

    private companion object {
        /** The icon each zone's value names, and its twin in Header. */
        val ZONES = mapOf(
            IconIds.HR_HEART to HeaderIconIds.ZONE_HEART,
            IconIds.BOLT to HeaderIconIds.ZONE_BOLT,
        )
    }
}
