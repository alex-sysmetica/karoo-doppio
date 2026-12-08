package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.Side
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

/**
 * The screen `setup2`, Long names: an example pair of a long name, the two options with the name
 * as each of them shows it, and a footer that says why Shorten is the better pick.
 *
 * `n1` is Shorten and comes first, `n0` is Karoo (Wrap): the digits are the stored values, not
 * places. Each option's sample is the field's own answer for the example's name, asked of
 * [BuildCtx.fieldProbe]: the page shows what the field does, and joins or breaks nothing itself.
 * A pick applies at once and moves the focus to Next.
 */
object LongNamesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val current = ctx.ui.style.longNames
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.SETUP1))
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
                b = Samples.demo(ctx, DemoFieldsGen.of("${KEY}_b"), HEADER),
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
            // The footer 16 px under the options: at 534 while they are 108 high.
            val foot = FOOT.copy(y = y - OPTION_GAP + FOOT_GAP)
            fixedText("foot", TextStyle.BODY, ctx.t[StringIds.SETUP2_FOOTER], foot)
        }
    }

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

    /** The example's two fields: a Baseline field with the main icon first, a Header field. */
    private val BASELINE = StylePatch(layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST)
    private val HEADER =
        StylePatch(layout = Layout.HEADER, secondarySide = Side.RIGHT, secondaryLine = Line.BELOW)

    /** The example's rows in the demo fields: `_a` and `_b` after it. */
    private const val KEY = "setup2_pv"

    /**
     * The options from y 290: 108 high, or both as high as the taller one's lines need
     * ([Heights.option]), 12 px apart, their title and line split at 220 px. They stand 12 px
     * from either edge, as the example's fields (owner, 2026-12-08, KE-105).
     */
    private const val OPTION_Y = 290.0
    private const val OPTION_X = 12.0
    private const val OPTION_W = Dims.SCREEN_W - 2 * OPTION_X
    private const val OPTION_GAP = 12
    private const val OPTION_H = 108
    private const val SUB_W = 220.0

    /** A sample is the name beside two icons, as Baseline's example shows it. */
    private const val SAMPLE_ICONS = 2

    /** The footer, 16 px under the options; its y comes from them. */
    private val FOOT = RectPx(Dims.COL_X.toDouble(), 0.0, Dims.COL_W.toDouble(), 92.0)
    private const val FOOT_GAP = 16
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
