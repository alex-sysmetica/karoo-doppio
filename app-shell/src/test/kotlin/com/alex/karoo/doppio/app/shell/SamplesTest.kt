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
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Side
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
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.shell.blocks.compareAll
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.harness.ElementLine
import com.alex.karoo.doppio.app.shell.harness.ExampleField
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `Samples` against the fixture: for every element of every line that carries an example field,
 * the `Samples` call the screen makes gives that field. The patch of each example is the one the
 * screens table names.
 */
class SamplesTest {
    @Test
    fun everyExampleFieldIsWhatSamplesGives() {
        compareAll("Samples", ScreenFixtures.lines()) { line ->
            val ctx = line.ctx()
            line.elements.filter { it.f.isNotEmpty() }.flatMap { e ->
                e.f.flatMapIndexed { i, f ->
                    val got = sampleOf(line, ctx, e, f)
                    ScreenParity.compareExample(line, "${e.id.id}.f[$i]", f, got)
                }
            }
        }
    }

    @Test
    fun theEmptyCupOfIntro2IsC2() {
        val line = ScreenFixtures.line(Lang("en"), "intro2__fresh")
        val ctx = line.ctx()
        val shot = Samples.emptyCup(ctx)
        assertNull(line.element("c2").f.single())
        assertEquals(emptyList<Any>(), ScreenParity.compareExample(line, "c2", null, shot))
        assertEquals(ctx.t[StringIds.EMPTY_CUP], shot.emptyWords)
        assertEquals(Theme.LIGHT, shot.palette.theme)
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

    @Test
    fun aZoneChipTakesTheMeterAndTheWordOfTheRider() {
        val line = ScreenFixtures.line(Lang("de"), "style__fresh")
        val ctx = line.ctx()
        val chip = Samples.chip(ctx, ZoneKind.POWER, 3, 7, 25)
        assertEquals(Second.Zone(3, 7, ZoneKind.POWER, ctx.names.zoneWord, null, true), chip.zone)
        assertEquals(ctx.ui.style.zoneMeter, chip.meter)
        assertEquals(25, chip.sizePx)
        assertEquals(Theme.LIGHT, chip.palette.theme)
    }

    private fun sampleOf(line: ScreenLine, ctx: BuildCtx, e: ElementLine, f: ExampleField?) = when {
        f?.demo != null -> Samples.demo(ctx, DemoFieldsGen.of(f.demo), patchOf(f.demo))
        line.screen == ScreenId.INTRO2 -> Samples.emptyCup(ctx)
        line.screen == ScreenId.FIELDS ->
            Samples.ofSlot(ctx, Slot(e.id.id.removePrefix("f").toInt() + 1))
        line.screen == ScreenId.FIELD -> Samples.ofSlot(ctx, requireNotNull(line.route.slot))
        line.screen == ScreenId.BLENDS ->
            Samples.ofBlend(ctx, ctx.catalogue.blends[e.id.id.removePrefix("b").toInt()])
        else -> error("${line.where}: no Samples call for ${e.id.id}")
    }

    /** The patch of an example, as the screens table names it. */
    private fun patchOf(key: String): StylePatch? {
        val (screen, element) = key.substringBefore('_') to key.substringAfter('_')
        return when {
            key == "intro1_fa" -> StylePatch(
                layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST,
                secondarySide = Side.RIGHT, secondaryLine = Line.BELOW,
                secondarySize = SecondarySize.PLUS_2, longNames = LongNames.SHORTEN,
                mainSize = MainSize.SAME,
            )
            key == "intro1_fb" -> StylePatch(
                layout = Layout.HEADER, secondarySide = Side.RIGHT, secondaryLine = Line.BELOW,
                secondarySize = SecondarySize.PLUS_2, longNames = LongNames.SHORTEN,
                mainSize = MainSize.SAME,
            )
            screen in setOf("tint", "setup2") && element == "pv_a" ->
                StylePatch(layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST)
            screen in setOf("tint", "setup2") && element == "pv_b" -> StylePatch(
                layout = Layout.HEADER, secondarySide = Side.RIGHT, secondaryLine = Line.BELOW,
            )
            screen in setOf("setup1", "presets") -> {
                val p = PresetTableGen.rows[element.removePrefix("p").toInt()]
                StylePatch(
                    layout = p.layout, iconOrder = p.iconOrder, secondarySide = p.side,
                    secondaryLine = p.line, highlight = p.highlight,
                    zoneColours = ZoneColours.SHADES, zoneTint = ZoneTint.ALWAYS_COLOUR,
                    zoneMeter = true,
                )
            }
            screen == "style" -> {
                val card = element.substringBefore('_')
                styleOption(card.substringBeforeLast('-'), card.substringAfterLast('-').toInt())
            }
            else -> null
        }
    }

    /** The one setting a card of `style` stands for, at its option [k]. */
    private fun styleOption(setting: String, k: Int): StylePatch = when (setting) {
        "hl" -> StylePatch(highlight = Highlight.entries[k])
        "sty" -> StylePatch(layout = Layout.entries[k])
        "io" -> StylePatch(iconOrder = IconOrder.entries[k])
        // The mock's six sizes, each at the step of its nearest look.
        "ss" -> StylePatch(secondarySize = SecondarySize.nearest(k + 1))
        "sd" -> StylePatch(secondarySide = Side.entries[k])
        "sl" -> StylePatch(secondaryLine = Line.entries[k])
        "ln" -> StylePatch(longNames = LongNames.entries[k])
        "ms" -> StylePatch(mainSize = MainSize.entries[k])
        "zc" -> StylePatch(zoneColours = ZoneColours.entries[k])
        "zt" -> StylePatch(zoneTint = ZoneTint.entries[k])
        "zm" -> StylePatch(zoneMeter = k == 1)
        "mp" -> StylePatch(markPlace = MarkPlace.entries[k])
        "lb" -> StylePatch(lapAvgBar = k == 1)
        else -> error("no setting $setting on style")
    }
}
