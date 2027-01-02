package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.TrimGeometry
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Trim the peaks (KE-240): the row on the page of a field with a temperature of the ride, the page
 * it opens, and the tag while it is on.
 */
class TrimScreenTest {
    private val line = ScreenFixtures.line(Lang("en"), "field-1__fresh")
    private val average = FieldConfig(ValueIds.DOPPIO_AVG_TEMPERATURE, ValueIds.TEMPERATURE)
    private val blend = Slot(1)
    private val trio = SpecialSlot(1)

    private fun editor(
        field: FieldConfig,
        special: SpecialConfig = SpecialConfig(SpecialIds.TRIO),
    ) = FakeEditor(
        line.ui.copy(
            fields = listOf(field) + line.ui.fields.drop(1),
            specials = listOf(special) + line.ui.specials.drop(1),
        ),
    )

    private fun ctx(editor: FakeEditor, route: Route): BuildCtx =
        HomeFieldChecks.measuredByLength(line.ctx(editor, route = route))

    private fun build(editor: FakeEditor, route: Route): ScreenFrame<BuildCtx> =
        Screens.screen(route).build(ctx(editor, route))

    private fun ScreenFrame<BuildCtx>.row(): Row? =
        elements.filterIsInstance<Row>().singleOrNull { it.id.id == "rTrim" }

    private fun press(editor: FakeEditor, route: Route, stop: String): Outcome? {
        val ctx = ctx(editor, route)
        return Screens.screen(route).build(ctx).stops.single { it.id.id == stop }.press(ctx)
    }

    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.TRIM)
        println("trim: $lines fixture lines equal")
    }

    /** First of the rows, and only with the lowest, the highest or the average, on either side. */
    @Test
    fun theRowIsThereWhileThereIsSomethingToTrim() {
        val route = Route(ScreenId.FIELD, slot = blend)
        fun rows(field: FieldConfig) =
            build(editor(field), route).elements.filterIsInstance<Row>().map { it.id.id }
        val speed = FieldConfig(ValueIds.SPEED)
        for (id in listOf(
            ValueIds.DOPPIO_MIN_TEMPERATURE, ValueIds.DOPPIO_MAX_TEMPERATURE,
            ValueIds.DOPPIO_AVG_TEMPERATURE,
        )) {
            assertEquals(id.value, "rTrim", rows(FieldConfig(id)).first())
            assertEquals(id.value, "rTrim", rows(speed.copy(second = id)).first())
        }
        val others = listOf(
            speed, FieldConfig(ValueIds.TEMPERATURE), FieldConfig(ValueIds.MAX_CORE_TEMP),
            FieldConfig(second = ValueIds.DOPPIO_AVG_TEMPERATURE), FieldConfig(),
        )
        for (field in others) {
            assertFalse("$field", "rTrim" in rows(field.copy(trimPeaks = true)))
        }
    }

    @Test
    fun theRowSaysOffOrOnWithItsTagAndOpensThePage() {
        val route = Route(ScreenId.FIELD, slot = blend)
        val off = build(editor(average), route)
        val row = checkNotNull(off.row())
        assertEquals(listOf("Trim the peaks"), row.title)
        assertEquals(listOf("Off"), row.sub)
        assertEquals(RowSlots.TRIM.ref(), row.icon)
        assertNull(row.tag)
        assertEquals("the page opens where it did", "rMain", off.start?.id)
        val on = checkNotNull(build(editor(average.copy(trimPeaks = true)), route).row())
        assertEquals(listOf("On"), on.sub)
        assertEquals("Trimmed", on.tag?.text)
        val go = press(editor(average), route, "rTrim")?.go
        assertEquals(Route(ScreenId.TRIM, slot = blend), go)
    }

    /** The ride on top from edge to edge, in the field's own colour, with the names of its peaks. */
    @Test
    fun theChartIsOnTopInTheColourOfTheField() {
        val cherry = average.copy(style = StylePatch(colour = ColourId("cherry")))
        val route = Route(ScreenId.TRIM, slot = blend)
        val shared = line.ui.style.colour.value
        for ((field, colour) in listOf(average to shared, cherry to "cherry")) {
            val frame = build(editor(field), route)
            val chart = frame.elements.filterIsInstance<Picture>().single()
            assertEquals(PictureRef("trim_peaks", ColourRef(colour)), chart.picture)
            val size = TrimGeometry.W.toDouble() to TrimGeometry.H.toDouble()
            assertEquals(size, chart.rect.w to chart.rect.h)
            assertEquals(Dims.BAR_H.toDouble() to 0.0, chart.rect.y to chart.rect.x)
            val names = frame.elements.filterIsInstance<Text>()
                .filter { it.rect.y + it.rect.h <= chart.rect.y + chart.rect.h }
            assertEquals(listOf("Home", "Café"), names.map { it.lines.single() })
            assertEquals(frame.contentHeight > Dims.SCREEN_H, frame.blursEdges)
            assertTrue(frame.wholeStart)
        }
    }

    /** Both texts, over Off and On with the stored one ticked. ● stores the other and goes back. */
    @Test
    fun aPickIsStoredAndGoesBack() {
        val route = Route(ScreenId.TRIM, slot = blend)
        val editor = editor(average)
        val ctx = ctx(editor, route)
        fun options() = build(editor, route).elements.filterIsInstance<Option>()
        val texts = build(editor, route).elements.filterIsInstance<Text>()
        assertEquals(
            listOf(StringIds.TRIM_WHEN, StringIds.TRIM_GUESS).map { ctx.t[it] },
            texts.filter { it.id.id in setOf("when", "guess") }
                .map { it.lines.joinToString(" ") },
        )
        assertEquals(listOf("Off", "On"), options().map { it.title.single() })
        assertEquals(listOf(true, false), options().map { it.selected })
        assertEquals("trim-off", build(editor, route).start?.id)
        assertEquals(Outcome(pop = 1), press(editor, route, "trim-on"))
        assertEquals(average.copy(trimPeaks = true), editor.ui.fields[0])
        assertEquals(listOf(false, true), options().map { it.selected })
        assertEquals("trim-on", build(editor, route).start?.id)
        press(editor, route, "trim-on")
        assertTrue("the same again changes nothing", editor.ui.fields[0].trimPeaks)
        press(editor, route, "trim-off")
        assertEquals(average, editor.ui.fields[0])
    }

    /** Each card of a Trio has its own, as it has its own pair. */
    @Test
    fun aCardOfATrioTrimsByItself() {
        val speed = FieldConfig(ValueIds.SPEED)
        val cards = SpecialConfig(SpecialIds.TRIO, listOf(average, average, speed))
        val editor = editor(FieldConfig(), cards)
        val route = Route(ScreenId.TRIM, special = trio, card = 1)
        val card = Route(ScreenId.SPECIAL_CARD, special = trio, card = 1)
        assertEquals(route, press(editor, card, "rTrim")?.go)
        assertNull(build(editor, card.copy(card = 2)).row())
        press(editor, route, "trim-on")
        assertEquals(
            listOf(false, true, false), editor.ui.specials[0].cards.map { it.trimPeaks },
        )
    }

    /** On Fields and on Specialty fields, after the other tags of the values. */
    @Test
    fun theListsHaveTheTagWhileItIsOn() {
        val on = average.copy(trimPeaks = true)
        val own = StylePatch(lapAvgBar = false)
        val auto = on.copy(second = ValueId("doppio:AUTO_SUN"), style = own)
        fun tags(field: FieldConfig): List<String> {
            val card = build(editor(field), Route(ScreenId.FIELDS)).elements
                .filterIsInstance<FieldCard>().first()
            return card.tags.map { it.text }
        }
        assertEquals(emptyList<String>(), tags(average))
        assertEquals(listOf("Trimmed"), tags(on))
        assertEquals(listOf("Auto-switch", "Trimmed", "Custom style"), tags(auto))
        val speed = FieldConfig(ValueIds.SPEED, trimPeaks = true)
        assertEquals("nothing to trim", emptyList<String>(), tags(speed))

        val cards = SpecialConfig(SpecialIds.TRIO, listOf(speed, on, on))
        val list = build(editor(FieldConfig(), cards), Route(ScreenId.SPECIALS))
        val card = list.elements.filterIsInstance<FieldCard>().first()
        assertEquals("once", listOf("Trimmed"), card.tags.map { it.text })
        assertTrue(list.stops.first().spoken.label.endsWith("Trimmed"))
    }
}
