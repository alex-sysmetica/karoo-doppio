package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.shell.blocks.compareAll
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.harness.ElementLine
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `Samples`: the empty cup, the clock samples in 12 hours, the zone chips. The recorded example
 * fields are `Samples`' own since the fixtures are recorded from the code: the screen tests
 * compare them.
 */
class SamplesTest {
    @Test
    fun theEmptyCupOfIntro2IsC2() {
        val line = ScreenFixtures.line(Lang("en"), "intro2__fresh")
        val ctx = line.ctx()
        val shot = Samples.emptyCup(ctx)
        val recorded = line.element("c2").f.single()
        assertNull(recorded.content)
        assertEquals(emptyList<Any>(), ScreenParity.compareExample(line, "c2", recorded, shot))
        assertEquals(ctx.t[StringIds.EMPTY_CUP], shot.emptyWords)
        assertEquals(Theme.LIGHT, shot.palette.theme)
    }

    /** On a page in night colours every example field is in the dark theme (KE-176). */
    @Test
    fun theExampleFieldsOfANightPageAreDark() {
        val line = ScreenFixtures.line(Lang("en"), "fields__night")
        val ctx = line.ctx()
        assertEquals(Theme.DARK, Samples.palette(ctx).theme)
        assertEquals(Theme.DARK, Samples.ofSlot(ctx, Slot(1)).palette.theme)
        val recorded = line.elements.flatMap { it.f }
        assertEquals(setOf(Theme.DARK), recorded.map { it.palette.theme }.toSet())
    }

    /** In 12 hours a clock sample is what the formatter gives, whatever its mark is. */
    @Test
    fun aClockSampleFollowsThe12HourClock() {
        val line = ScreenFixtures.line(Lang("en"), "fields__fresh")
        val ctx = line.ctx()
        val clock = ctx.catalogue.values
            .first { it.format == FormatId.CLOCK && it.sample is Sample.Text }
        val ui = ctx.ui.copy(fields = listOf(FieldConfig(clock.id)) + ctx.ui.fields.drop(1))
        val twelve = with(ctx) {
            BuildCtx(
                ui, route, view, t, valueNames, names, measure, fieldProbe, catalogue,
                env.copy(clock24h = false), root, editor, texts,
            )
        }
        val main = (Samples.ofSlot(twelve, Slot(1)).content as FieldContent.Values).main
        val sample = (clock.sample as Sample.Text).text
        assertEquals(MainText.Text(Formatter.clockText(sample, false), live = true), main)
    }

    /** A Blend whose value this build does not know is the empty cup; its record stays. */
    @Test
    fun anUnknownBlendIsTheEmptyCup() {
        val line = ScreenFixtures.line(Lang("en"), "fields__fresh")
        val ctx = line.ctx()
        val unknown = FieldConfig(ValueId("NOT_A_VALUE"))
        val ui = ctx.ui.copy(fields = listOf(unknown) + ctx.ui.fields.drop(1))
        val with = with(ctx) {
            BuildCtx(
                ui, route, view, t, valueNames, names, measure, fieldProbe, catalogue, env, root,
                editor, texts,
            )
        }
        val shot = Samples.ofSlot(with, Slot(1))
        assertNull(shot.content)
        assertEquals(ctx.t[StringIds.EMPTY_CUP], shot.emptyWords)
        assertEquals(unknown, with.ui.fields.first())
    }

    /** An empty place of the specialty fields has a cup of its own. */
    @Test
    fun anEmptySpecialtyFieldIsASpecialtyCup() {
        val ctx = ScreenFixtures.line(Lang("en"), "specials__fresh").ctx()
        val shot = Samples.ofSpecial(ctx, SpecialSlot(1))
        assertNull(shot.content)
        assertEquals("Specialty cup", shot.emptyWords)
    }

    @Test
    fun aZoneChipIsItsNumberAloneInTheWordOfTheRider() {
        val line = ScreenFixtures.line(Lang("de"), "style__fresh")
        val ctx = line.ctx()
        val chip = Samples.chip(ctx, ZoneKind.POWER, 3, 7, 25)
        assertEquals(Second.Zone(3, 7, ZoneKind.POWER, ctx.names.zoneWord, null, true), chip.zone)
        assertEquals(25, chip.sizePx)
        assertEquals(Theme.LIGHT, chip.palette.theme)
    }
}
