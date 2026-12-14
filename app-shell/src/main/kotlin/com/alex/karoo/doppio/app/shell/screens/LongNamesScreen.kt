package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil

/**
 * The screen `setup2`, Long names: an example pair of a long name, the two options with the name
 * as each of them shows it, and a footer that says why Shorten is the better pick.
 *
 * `n1` is Shorten and comes first, `n0` is Karoo (Wrap): the digits are the stored values, not
 * places. Each option's sample is the field's own answer for the example's name, asked of
 * [BuildCtx.fieldProbe]: the page shows what the field does, and joins or breaks nothing itself.
 * A pick applies at once and moves the focus to Next, which goes on to `setupZones`. The setup
 * shows the page after Which cup is yours? only for a Baseline style (owner, 2026-12-09, KE-105).
 */
object LongNamesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val current = ctx.ui.style.longNames
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.SETUP_ZONES))
        }
        val a = DemoFieldsGen.of("${KEY}_a")
        // Both fields of the example share one name: its samples are the field's own answers.
        val name = ctx.names.name(a.label)
        val samples = OPTIONS.associate {
            it.value to ctx.fieldProbe.shownName(name, SAMPLE_ICONS, it.value)
        }
        val titles = OPTIONS.map {
            Lines.split(ctx.t[it.title], TextStyle.TITLE, SUB_W, ctx.measure)
        }
        val descs = OPTIONS.map { Lines.split(ctx.t[it.desc], TextStyle.SUB, SUB_W, ctx.measure) }
        // Both options are as high as the taller one needs.
        val optionH = OPTIONS.indices.maxOf {
            Heights.option(titles[it].size, descs[it].size, OPTION_H)
        }
        return firstRunPage(ctx, SkipKind.SETUP, next, StopId(idOf(current))) {
            heading(ctx.t[StringIds.SETUP2_HEADING])
            fixedText("desc", TextStyle.SMALL, ctx.t[StringIds.SETUP2_DESC], DESC)
            examplePair(
                a = Samples.demo(ctx, a, BASELINE),
                b = Samples.demo(ctx, sunsetAndArrival(ctx), BASELINE),
                spoken = ctx.t.format(
                    StringIds.SETUP2_EXAMPLE_LABEL,
                    samples.getValue(current).joinToString(" "),
                ),
            )
            y = OPTION_Y
            optionList(
                this,
                OPTIONS.mapIndexed { i, option ->
                    val id = ElementId(idOf(option.value))
                    val selected = option.value == current
                    val title = ctx.t[option.title]
                    val desc = ctx.t[option.desc]
                    PickerItem(
                        Option(
                            id = id,
                            rect = Column.rect(optionH, x = OPTION_X, w = OPTION_W),
                            variant = OptionVariant.SAMPLE,
                            title = titles[i],
                            sub = descs[i],
                            lead = null,
                            flag = null,
                            sample = samples.getValue(option.value),
                            selected = selected,
                            enabled = true,
                        ),
                        Stop(
                            id = StopId(id.id),
                            element = id,
                            pill = if (selected) null else PillWord.SELECT,
                            spoken = Speak.option(
                                ctx,
                                ctx.texts.joinPeriod(title, desc),
                                selected,
                                ctx.texts.positionOption(i + 1, OPTIONS.size),
                            ),
                            press = { c ->
                                if (!selected) c.editor.style { it.copy(longNames = option.value) }
                                Outcome(focus = NEXT)
                            },
                        ),
                    )
                },
                OPTION_GAP,
            )
            // The footer 12 px under the options: at 524 while they are 108 high. Its box is as
            // high as its lines, so a short footer leaves no empty box that makes the page scroll.
            val footer = ctx.t[StringIds.SETUP2_FOOTER]
            val footLines = Lines.split(footer, TextStyle.BODY, FOOT.w, ctx.measure).size
            val foot = FOOT.copy(
                y = y - OPTION_GAP + FOOT_GAP,
                h = ceil(footLines * TextStyle.BODY.pitchPx),
            )
            fixedText("foot", TextStyle.BODY, footer, foot)
        }
    }

    /**
     * The second example: the time to sunset with the time to the destination beside it, home well
     * before dark, in the catalogue's own name and icons. Its name differs between the two options
     * in every language: SUNSET IN, or TIME TO SUNSET on two lines (owner, 2026-12-14, KE-121).
     * ETA AT POI, before it, fits one line and looked the same in both.
     */
    private fun sunsetAndArrival(ctx: BuildCtx): DemoField {
        val sunset = requireNotNull(ctx.catalogue.byId(ValueIds.TIME_TO_SUNSET))
        val arrival = requireNotNull(ctx.catalogue.byId(ValueIds.TIME_TO_DESTINATION))
        return DemoField(
            label = sunset.fieldName,
            main = sunset.id,
            second = arrival.id,
            icons = sunset.icons,
            secondIcon = arrival.secondIcon ?: arrival.icons.firstOrNull(),
            mainText = SUNSET_TEXT,
            secondText = ARRIVAL_TEXT,
            zone = null,
            extra = null,
        )
    }

    /** The example's times: 2 h 51 min to sunset, 48 min to the destination. */
    private const val SUNSET_TEXT = "2:51"
    private const val ARRIVAL_TEXT = "48:00"

    /** An option's stop and element id: `n` and the stored value. */
    private fun idOf(value: LongNames): String = "n" + when (value) {
        LongNames.WRAP -> 0
        LongNames.SHORTEN -> 1
    }

    /** One option: its stored value, its title and its line under the title. */
    private class LongNamesOption(val value: LongNames, val title: StringId, val desc: StringId)

    /** Shorten first, the default, then Karoo (Wrap). */
    private val OPTIONS = listOf(
        LongNamesOption(LongNames.SHORTEN, StringIds.SHORTEN, StringIds.SHORTEN_DESC),
        LongNamesOption(LongNames.WRAP, StringIds.KAROO_WRAP, StringIds.KAROO_WRAP_DESC),
    )

    /** The example's two fields, both Baseline with the main icon first (owner, 2026-12-08). */
    private val BASELINE = StylePatch(layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST)

    /** The example's rows in the demo fields: `_a` and `_b` after it. */
    private const val KEY = "setup2_pv"

    /**
     * The options from y 288, 14 px under the example as the example is under the line below
     * the heading: 108 high, or both as high as the taller one's lines need ([Heights.option]),
     * 8 px apart. They stand 12 px from either edge, as the example's fields (owner, 2026-12-08,
     * KE-105: so the page fits in every language).
     */
    private const val OPTION_Y = 288.0
    private const val OPTION_X = 12.0
    private const val OPTION_W = Dims.SCREEN_W - 2 * OPTION_X
    private const val OPTION_GAP = 8
    private const val OPTION_H = 108

    /**
     * Their title and line split at the room the sample leaves: the card less the room in front
     * of the text (20), the tick's place (56) and the sample's room, its widest name on two lines
     * (about 100) and a gap: 270. At 220 a short title such as "Karoo (перенос)" broke onto two
     * lines beside empty space (owner, 2026-12-08, KE-105).
     */
    private const val SAMPLE_ROOM = 110.0
    private const val SUB_W = OPTION_W - 20 - 56 - SAMPLE_ROOM

    /** A sample is the name beside two icons, as Baseline's example shows it. */
    private const val SAMPLE_ICONS = 2

    /** The footer, 12 px under the options; its y comes from them, its height from its lines. */
    private val FOOT = RectPx(Dims.COL_X.toDouble(), 0.0, Dims.COL_W.toDouble(), 92.0)
    private const val FOOT_GAP = 12
}

/**
 * The example pair `pv` of a setup page, where `tint` has its own: two fields across the screen
 * under the heading's line, at 95 %, 12 px from each edge, with one spoken text. [loop]: the
 * looping zone examples, `null` for the still frame alone.
 */
internal fun Column<BuildCtx>.examplePair(
    a: FieldShot,
    b: FieldShot,
    spoken: String,
    loop: ZoneLoop? = null,
) {
    put(
        FieldPair(
            id = ElementId("pv"),
            rect = RectPx(0.0, PAIR_Y, Dims.SCREEN_W.toDouble(), PAIR_H),
            a = a,
            b = b,
            scale = PAIR_SCALE,
            pad = PAIR_PAD,
            loop = loop,
            spoken = Speak.image(spoken),
        ),
    )
}

private const val PAIR_Y = 154.0
private const val PAIR_H = 120.0
private const val PAIR_SCALE = 0.95
private const val PAIR_PAD = 12
