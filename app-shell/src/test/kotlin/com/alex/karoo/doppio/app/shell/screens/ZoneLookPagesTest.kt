package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Zone look, Zone number and Average bar (KE-206) where a rider sets them: in the section Zones of
 * Style, for all fields and for one Blend, and Zone look in the setup. No test here needs a
 * fixture.
 */
class ZoneLookPagesTest {
    private val fresh = RecordPlan.state("fresh").ui
    private val style = Route(ScreenId.STYLE)
    private val setup = Route(ScreenId.SETUP_ZONES)

    private fun editor(look: ZoneLook = ZoneLook.BAR, layout: Layout = Layout.BASELINE) =
        FakeEditor(fresh.copy(style = StyleSettings(layout = layout, zoneLook = look)))

    private fun ctx(editor: FakeEditor, route: Route, lang: String = "en"): BuildCtx =
        RecordCtx.build(Lang(lang), editor, route, ViewState(), false, Measure, { Probe }, "")

    private fun build(editor: FakeEditor, route: Route, lang: String = "en") =
        ctx(editor, route, lang).let { Screens.screen(route).build(it) }

    private fun press(editor: FakeEditor, route: Route, id: String): Outcome? {
        val ctx = ctx(editor, route)
        return Screens.screen(route).build(ctx).stops.single { it.id.id == id }.press(ctx)
    }

    private fun ScreenFrame<BuildCtx>.settings(): List<String> =
        stops.filter { it.within == null }.map { it.id.id }

    private fun ScreenFrame<BuildCtx>.card(id: String): FieldShot =
        (elements.single { it.id.id == id } as FieldOptionCard).fields.single()

    private val FieldShot.values: FieldContent.Values get() = content as FieldContent.Values

    /** The zone of [this] example, `ZONE 2.6` as `2.6`, or `null` where it has none. */
    private fun FieldShot.zone(): String? = (values.second as? Second.Zone)?.let { zone ->
        "${zone.n}${zone.tenth?.let { ".$it" }.orEmpty()}"
    }

    // Style, of all fields.

    /**
     * The settings of the bar are there under every look: Heart rate and Power are a bar all the
     * same, and Zone number, Average bar and Bar colour are theirs too.
     */
    @Test
    fun theSettingsOfTheBarStayWhateverTheLook() {
        for (look in ZoneLook.entries) for (layout in Layout.entries) {
            val frame = build(editor(look, layout), style)
            val zones = frame.settings().filter { it.startsWith("z") || it in OF_ZONES }
            assertEquals("$look", listOf("zl", "zn", "ab", "zm", "zc", "lz", "bc", "zt"), zones)
            for ((on, off) in listOf("zn-0" to "zn-1", "ab-1" to "ab-0")) {
                val cards = frame.elements.filterIsInstance<FieldOptionCard>()
                val said = listOf(on, off).map { id -> cards.single { it.id.id == id }.caption }
                assertEquals(on, listOf(listOf("On"), listOf("Off")), said)
                assertTrue(frame.card(off).values == frame.card(on).values)
                assertTrue("both cards of $off show a bar", frame.card(off).style.zoneBar)
                assertTrue("$look: $off is $on", frame.card(off).style != frame.card(on).style)
            }
            // Average bar needs an average, which no Blend with a zone has.
            assertEquals("136", (frame.card("ab-0").values.second as Second.Text).text)
            assertTrue(frame.card("ab-0").values.bar != null)
        }
    }

    /**
     * Colour of numbers is there under every look, also without Zone number: a chip has a number of
     * its own. The examples over its strip have it as picked, the last zone among them.
     */
    @Test
    fun theColourOfNumbersIsToBeSeen() {
        for (look in ZoneLook.entries) for (number in listOf(true, false)) {
            val editor = editor(look)
            editor.style { it.copy(zoneNumber = number) }
            val there = "lz" in build(editor, style).settings()
            assertEquals("$look $number", look != ZoneLook.BAR || number, there)
            if (!there) continue
            for ((option, white) in listOf("lz-1" to false, "lz-0" to true)) {
                assertNull(press(editor, style, option))
                assertEquals(white, editor.ui.style.lastZones)
                val frame = build(editor, style)
                val rows = (frame.elements.single { it.id.id == "zx" } as ZoneRows).rows
                val shown = rows.first().let { row ->
                    row.bars.map { it.now.n to it.palette } +
                        row.chips.map { it.zone.n to it.palette }
                }
                assertEquals("$look", 5, shown.last().first)
                assertTrue("$look", shown.all { it.second.lastZones == white })
            }
        }
    }

    /** Each look is drawn with one and the same zone, a bit over half way through it. */
    @Test
    fun theThreeLooksDrawTheSameZone() {
        for (now in ZoneLook.entries) {
            val frame = build(editor(now), style)
            val shots = (0..2).map { frame.card("zl-$it") }
            assertEquals(listOf("2.6", "2", "2.6"), shots.map { it.zone() })
            val bars = shots.map { it.style.zoneBar }
            assertEquals("the bar first", listOf(true, false, false), bars)
            val looks = listOf(ZoneLook.BAR, ZoneLook.TEXT, ZoneLook.TENTHS)
            for ((k, look) in looks.withIndex()) {
                val editor = editor(now)
                assertNull(press(editor, style, "zl-$k"))
                assertEquals(StyleSettings(zoneLook = look), editor.ui.style)
            }
        }
    }

    /** What is under the looks follows the one picked: the colours' cards and the examples. */
    @Test
    fun theRestOfTheSectionFollowsTheLook() {
        val zones = mapOf(ZoneLook.TEXT to "4", ZoneLook.TENTHS to "4.3", ZoneLook.BAR to "4.3")
        for ((look, zone) in zones) {
            val bar = look == ZoneLook.BAR
            val frame = build(editor(look), style)
            for (k in 0..2) {
                assertEquals("$look", zone, frame.card("zc-$k").zone())
                assertEquals(bar, frame.card("zc-$k").style.zoneBar)
            }
            // Beside a bar the average's grey shows what Follow highlight takes.
            assertEquals(bar, frame.card("zt-0").values.bar != null)
            assertEquals(bar, frame.card("zt-0").style.zoneBar)
            val rows = (frame.elements.single { it.id.id == "zx" } as ZoneRows).rows
            assertEquals(if (bar) listOf(5) else listOf(5, 7), rows.map { it.of })
            assertTrue("$look", rows.all { it.bars.isNotEmpty() == bar })
            assertTrue("$look", rows.all { it.chips.isEmpty() == bar })
        }
    }

    // Style, of one Blend.

    /** Its own look is over that of all fields, and with it Zone number comes and goes. */
    @Test
    fun aBlendHasALookOfItsOwn() {
        val route = Route(ScreenId.STYLE, Slot(1))
        for (zone in listOf(ValueIds.HR_ZONE, ValueIds.POWER_ZONE)) {
            val editor = editor(ZoneLook.TEXT)
            editor.field(Slot(1)) { FieldConfig(ValueIds.HEART_RATE, zone) }
            fun zones() =
                build(editor, route).settings().filter { it.startsWith("z") || it in OF_ZONES }
            assertEquals(listOf("zl", "zm", "zc", "lz", "zt"), zones())
            press(editor, route, "zl-0")
            assertEquals(StylePatch(zoneLook = ZoneLook.BAR), editor.ui.fields[0].style)
            assertEquals(ZoneLook.TEXT, editor.ui.style.zoneLook)
            assertEquals(listOf("zl", "zn", "zm", "zc", "lz", "bc", "zt"), zones())
            press(editor, route, "zl-1")
            assertNull(editor.ui.fields[0].style)
        }
    }

    // The setup.

    /** A new look is stored and keeps the ring; the one picked already goes on to Next. */
    @Test
    fun theSetupAsksForTheLook() {
        val editor = editor()
        fun strip() = build(editor, setup).elements.single { it.id.id == "seg-zl" } as Segmented
        assertEquals(listOf("Zone bar", "Text", "Tenths"), strip().options)
        assertEquals("a new rider starts with the bar", 0, strip().selected)
        assertEquals(Outcome(focus = NEXT), press(editor, setup, "zl-0"))
        assertNull(press(editor, setup, "zl-2"))
        assertEquals(StyleSettings(zoneLook = ZoneLook.TENTHS), editor.ui.style)
        assertEquals(2, strip().selected)
        assertEquals(Outcome(focus = NEXT), press(editor, setup, "zl-2"))
        val order = build(editor, setup).stops.map { it.id.id }
        assertTrue("$order", order.indexOf("zc-2") + 1 == order.indexOf("zl-0"))
        assertTrue("$order", order.indexOf("zl-2") + 1 == order.indexOf("sZt"))
    }

    /**
     * Both examples show the look picked, still and in every frame of their climb. Each frame
     * stands at a place of its own in its zone, so the bar fills as it goes (KE-206).
     */
    @Test
    fun theSetupsExamplesClimbInTheLookPicked() {
        for (look in ZoneLook.entries) {
            val pair = build(editor(look), setup).elements.filterIsInstance<FieldPair>().single()
            val loop = checkNotNull(pair.loop)
            val (hr, power) = when (look) {
                ZoneLook.TEXT -> "1 2 3 4 5" to "1 2 3 4 5 6 7"
                else -> "1.8 2.2 3.5 4.1 5.1" to "1.8 2.4 3.1 4.0 5.5 6.2 7.2"
            }
            assertEquals("$look", hr.split(" "), loop.a.map { it.zone() })
            assertEquals("$look", power.split(" "), loop.b.map { it.zone() })
            val shots = loop.a + loop.b + pair.a + pair.b
            assertEquals(setOf(look == ZoneLook.BAR), shots.map { it.style.zoneBar }.toSet())
            assertEquals("HR", pair.a.values.name.full)
            assertEquals(setOf("3S POWER"), (loop.b + pair.b).map { it.values.name.full }.toSet())
            // The still frame is one of the climb.
            assertTrue(pair.a.values in loop.a.map { it.values })
            assertTrue(pair.b.values in loop.b.map { it.values })
        }
    }

    /**
     * The page ends above the pills in every language and both voices: with two strips it has 13 px
     * to spare, less than one more line. `ZonesScreenTest` checks the recorded widths.
     */
    @Test
    fun theSetupPageFitsInEveryLanguageAndVoice() {
        for (lang in RecordPlan.LANGS) for (mechanic in listOf(false, true)) {
            val app = fresh.app.copy(mechanicTexts = mechanic)
            val frame = build(FakeEditor(fresh.copy(app = app)), setup, lang.value)
            assertFits("${lang.value}, mechanic $mechanic", frame)
        }
    }

    /** About as wide as Plex Sans: a bit under half its size a letter, less in the narrow face. */
    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double {
            val share = if (style.family == TextFamily.CONDENSED) NARROW else SANS
            return text.sumOf { if (it.code >= JAPANESE) 1.0 else share } * style.sizePx
        }

        private const val SANS = 0.48
        private const val NARROW = 0.42

        /** From here on a letter is as wide as it is high. */
        private const val JAPANESE = 0x3000
    }

    private object Probe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int): Double =
            word.length * sizePx * .5

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = false
    }

    companion object {
        /** The settings of the zones whose keys do not start with a z. */
        val OF_ZONES = listOf("lz", "ab", "bc")

        /** `setupZones` ends above the pills, does not scroll, and has both names on one line. */
        internal fun assertFits(where: String, frame: ScreenFrame<BuildCtx>) {
            val last = frame.elements.filter { !it.fixed }.maxBy { it.rect.y + it.rect.h }
            val end = last.rect.y + last.rect.h
            assertTrue("$where: ${last.id.id} ends at $end", end <= Dims.BOTTOM)
            assertEquals(where, Dims.SCREEN_H, frame.contentHeight)
            for (id in listOf("l-zc", "l-zl")) {
                val name = frame.elements.single { it.id.id == id } as Text
                assertEquals("$where: ${name.lines}", 1, name.lines.size)
            }
        }
    }
}
