package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.FitKey
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.iconDrop
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.IconId
import kotlin.math.max
import kotlin.math.min

/**
 * A pair's plan with the room that its values leave free: what an extra beside them is planned
 * with.
 *
 * - [main]: the main value's size as drawn, in px.
 * - [freeRight]: where the dial's room ends, left of the ink of the leftmost value drawn.
 * - [valuesLeft]: the left edge of the values' advance boxes, and half the outline of the value
 *   there further left: under bold its ink reaches that much further past its box.
 */
internal class PairRoom(
    val plan: FieldPlan,
    val main: Int,
    val freeRight: Double,
    val valuesLeft: Double,
)

/**
 * What the Baseline fit decided: the sizes of the two values in px and the [step] that gave them.
 * [second] is 0 where no second value is drawn. [same] is the one main size of the cell that
 * capped the fit, `null` where each field has its own. [whole]: a zone chip is drawn without its
 * tenth, as it had no room with it (KE-223), and so is a temperature (KE-240).
 */
internal data class BaselineFit(
    val main: Int,
    val second: Int,
    val step: Int,
    val same: Int?,
    val whole: Boolean = false,
) {
    /** The second value's [text] as this fit draws it: with its decimals or without them. */
    fun shown(text: String): String = if (step == TOGETHER) text else ValueRun.shorten(text)

    companion object {
        /** There is no second value to fit. */
        const val ALONE = 0

        /** Both at the second value's share of the main. */
        const val TOGETHER = 1

        /** The same without the second value's decimals, which every later step leaves out too. */
        const val SHORTENED = 2

        /** The main held, the second value takes what is left, down to its floor. */
        const val MAIN_HELD = 3

        /** The second value at its floor, the main gets smaller. */
        const val SECOND_AT_FLOOR = 4

        /** The second value has no room. */
        const val DROPPED = 5
    }
}

/**
 * The Baseline pair: the second value left of the main, on its baseline. A second value without
 * a number is drawn as "--" with its icon, as in Header, in the room its number will have: the
 * main keeps its size when the number comes (KE-120). A "--" wider than that room gets smaller.
 *
 * The main's right edge and the baseline are the cell's and never move; under Bold main value
 * the main ends half its outline in from that edge ([baselineMainInset]). The second value is
 * placed from the main's advance box, not its ink, so it keeps still while the digits change. It
 * also keeps still while there are fewer of them, where the main has a least room of its own
 * ([FieldContent.Values.mainRoom]): beside 0 watts it stands where it does beside 245.
 */
internal object BaselineLayout : FieldLayout {
    private const val NO_NUMBER = "--"

    /**
     * The line where the icons' ink starts on their grid, and no second value's ink starts left
     * of: the cell's right inset under [SecondaryRules.baselineInkAtInset], else where the cell's
     * icon box puts it.
     */
    private fun inkLine(m: CellMetrics, style: FieldStyle, le: LayoutEnv): Double =
        if (style.secondaryRules.baselineInkAtInset) {
            m.rightInset.toDouble()
        } else {
            ValueRun.iconInkLeft(m, le.tokens)
        }

    /** The smallest second value beside words, in px. */
    private const val WORDS_FLOOR = 25

    /** The clear px between an extra and the values' ink. */
    private const val EXTRA_CLEAR = 8

    /** [FitKey.part] of a field whose name makes room for the tap icon; [BarPlace] has 1. */
    private const val BESIDE_TAP_ICON = 2

    /** Below a whole px by less than this is that px: what a double's error can take off. */
    private const val WHOLE = 1e-9

    /**
     * The widest kinds of pair a field shows: a time with a time, a value with a rate that
     * reaches below the line, and a value with a zone chip. Under Main size Same for all every
     * main of a cell has the size that all of these reach. They have no icons, so the size
     * follows neither the rider's fields nor their language.
     */
    private val SAME_PROBES: List<Pair<String, Second>> = listOf(
        "88:88" to Second.Text("88:88", icon = null, live = true),
        "888" to Second.Text("-8%/h", icon = null, live = true),
        "888" to Second.Zone(
            n = 7,
            of = 7,
            kind = ZoneKind.POWER,
            word = NameRules.SAME_PROBE_ZONE_WORD,
            icon = null,
            live = true,
            tenth = 9,
        ),
    )

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan = planPair(spec, le).plan

    /**
     * The pair and the room beside it. With [mainPx] the pair is fitted as without it, then the
     * main is drawn at that size; the second value keeps its own.
     */
    fun planPair(spec: FieldSpec, le: LayoutEnv, mainPx: Int? = null): PairRoom {
        val values = spec.content
        require(values is FieldContent.Values && values.second != null) {
            "BaselineLayout plans a pair, not $values"
        }
        return planValues(this, spec, values, ColourRole.MainIcon, le, mainPx)
    }

    /**
     * A pair whose main shows [words] in place of its number (KE-122): both icons and the name as
     * the pair has them with its numbers, and the second value left of the words, on their
     * baseline, at the pair's size or as much smaller as it needs, down to [WORDS_FLOOR], as the
     * words have one size in every cell. Where long words leave it no room it is left out; its
     * icon stays. The room is judged with any digits ([placeInRoom]), so neither its size nor
     * whether it is there changes as it ticks (KE-155).
     *
     * A zone bar keeps its place and its size where the words leave it there. Where they do not,
     * the zone is a chip or "--" as any second value: never a bar of a second size (KE-206).
     */
    fun planWords(
        spec: FieldSpec,
        values: FieldContent.Values,
        words: DrawOp.Line,
        le: LayoutEnv,
    ): FieldPlan {
        val numbers = values.copy(
            main = MainText.Text(values.nameProbe?.main ?: NO_NUMBER, live = true),
        )
        val pair = planValues(
            this, spec.copy(content = numbers), numbers, ColourRole.MainIcon, le,
        ).plan
        val fit = pair.fit
        val dashes = values.second is Second.Missing || values.second is Second.Held
        // As beside the number, and what has no room here with its tenth without it.
        val fitted = fitted(this, spec, numbers, roomText(this, spec, numbers, le), le)
        val tries = listOf(fitted.fit.whole, true)
            .mapNotNull { SecondNumber.of(fitSecond(values), spec.style.zoneBar, it) }
            .distinctBy { it.text }.takeIf { fit.second > 0 }.orEmpty()
        val right = words.x - spec.style.secondaryRules.baselineGap(fit.main, le.tokens)
        val at = BaselineFit(fit.main, fit.second, fit.step, fit.sameSize)
        val clear = words.x - BarPlace.WORDS_CLEAR
        val bar = tries.firstOrNull()
            ?.let { zoneBar(at, spec, numbers, le) }?.takeIf { it.right <= clear }
        val (number, placed) = tries.firstNotNullOfOrNull { second ->
            val there = bar
                ?: placeInRoom(second, dashes, at, WORDS_FLOOR, right, words.baseline, spec, le)
            there?.let { second to it }
        } ?: (null to null)
        val shown = when {
            number == null -> null
            dashes -> NO_NUMBER
            number.zone != null -> number.text
            else -> at.shown(number.text)
        }
        return pair.copy(
            ops = EmptyLayout.headerOps(pair.ops) + words + placed?.ops.orEmpty() +
                valueBar(spec, numbers, fitted.name, le),
            fit = fit.copy(
                main = 0,
                second = placed?.size ?: 0,
                secondText = shown,
                step = 0,
                sameSize = null,
                secondBaseline = placed?.let { words.baseline },
            ),
        )
    }

    /** A pair's name, where its main icons are [ColourRole.MainIcon]; a single's is text. */
    private fun nameRole(iconRole: ColourRole): ColourRole =
        if (iconRole == ColourRole.MainIcon) ColourRole.Name else ColourRole.Text

    /**
     * The field of [layout]: a pair, or a single, which is drawn the same way without a second
     * value. [iconRole] is the role of the main icons. They keep it also where the second value
     * has no room or either value has no number.
     */
    fun planValues(
        layout: FieldLayout,
        spec: FieldSpec,
        values: FieldContent.Values,
        iconRole: ColourRole,
        le: LayoutEnv,
        mainPx: Int? = null,
    ): PairRoom {
        val cell = spec.cell
        val style = spec.style
        val mainText = roomText(layout, spec, values, le)
        val fitted = fitted(layout, spec, values, mainText, le)
        val fit = fitted.fit
        val second = SecondNumber.of(fitSecond(values), style.zoneBar, fit.whole)
            ?.takeIf { fit.second > 0 }
        val dashes = values.second is Second.Missing || values.second is Second.Held
        val rules = style.secondaryRules
        val dx = NameLines.inkDx(cell, rules, le)
        val icons = icons(values, iconRole, second, style)
        val ids = icons.map { it.id }
        // A pair beside a dial or a ladder is a Baseline pair in either style; a single is its
        // own style's.
        val look = if (layout === SingleLayout) style.layout else Layout.BASELINE
        val drop = rules.iconDrop(cell.m, look)
        val headerOps = icons.mapIndexed { i, icon ->
            // Each icon's shape, not its box, is centred on the name, or the drop under it.
            val x = NameLines.iconX(cell, ids, i, rules.iconPairGap, dx, le)
            val y = NameLines.iconY(cell, shift = drop - NameLines.shapeOffset(cell, icon.id, le))
            DrawOp.Icon(icon.id, x, y, cell.m.iconBox.toDouble(), icon.role)
        } + fitted.name.lines.map { it.op(nameRole(iconRole)) }

        val m = mainPx ?: fit.main
        val baseline = cell.baseline.toDouble()
        val main = values.main
        val mainRun = ValueRun.run(
            text = if (main is MainText.Text) main.text else NO_NUMBER,
            size = m,
            anchor = Anchor.RIGHT,
            x = cell.baselineMainRight(style, m),
            baseline = baseline,
            le = le,
            bold = RunBold.main(style, m),
        )
        val mainLeft = cell.baselineMainRight(style, m) - ValueRun.em(mainText, le) * m
        val room = style.secondaryRules.baselineGap(m, le.tokens)
        val right = mainLeft - room
        val placed = second?.let {
            // The fit has room for the number. "--" can be wider: it alone gets smaller (KE-155).
            val own = zoneBar(fit, spec, values, le)
                ?: if (dashes) placeInRoom(it, dashes, fit, 1, right, baseline, spec, le) else null
            own ?: place(it, dashes, fit, right, baseline, style, le)
        }

        val mainRole = BarPlace.mainRole(values, spec.style)
        val ops = headerOps + mainRun.ops(mainRole) + placed?.ops.orEmpty() +
            valueBar(spec, values, fitted.name, le)
        return PairRoom(
            plan = FieldPlan(
                w = cell.m.w,
                h = cell.m.h,
                ops = ops,
                fit = FitInfo(
                    main = m,
                    second = placed?.size ?: 0,
                    secondText = second?.let { if (dashes) NO_NUMBER else fit.shown(it.text) },
                    step = fit.step,
                    stepDown = 0,
                    name = fitted.name.text,
                    nameSize = fitted.name.size,
                    sameSize = fit.same,
                    cellExact = cell.exact,
                    secondBaseline = second?.let { baseline },
                    labelTop = null,
                    iconY = null,
                ),
                headerBandPx = 0,
            ),
            main = m,
            freeRight = (placed?.inkLeft ?: mainRun.inkLeft) - EXTRA_CLEAR,
            valuesLeft = placed?.let { it.left - it.stroke / 2 } ?: (mainLeft - mainRun.stroke / 2),
        )
    }

    /** The zone bar in place of the pair's second value, `null` where that is none. */
    private fun zoneBar(
        fit: BaselineFit,
        spec: FieldSpec,
        values: FieldContent.Values,
        le: LayoutEnv,
    ): PlacedSecond? {
        val bar = BarPlace.ofZone(values.second, spec.style) ?: return null
        val box = BarPlace.beside(spec, values, fitText(values), le) ?: return null
        val ops = BarDrawing.ops(box, bar, spec.style, le)
        return PlacedSecond(fit.second, ops, box.l, box.l, box.l, 0.0, right = box.r)
    }

    /** The bar of a pair's own zones, under its icons ([FieldContent.Values.bar]). */
    private fun valueBar(
        spec: FieldSpec,
        values: FieldContent.Values,
        name: NameLayout,
        le: LayoutEnv,
    ): List<DrawOp> {
        val bar = values.bar?.takeIf { values.second != null } ?: return emptyList()
        val box = BarPlace.underIcons(spec, values, fitText(values), name, le)
            ?: return emptyList()
        return BarDrawing.ops(box, bar, spec.style, le)
    }

    /**
     * The sizes of [main] and [second] in [cell]: the first step of [BaselineFit] that gives both
     * room. A [second] without a number counts as none. Under Main size Same for all the steps
     * run at the cell's one main size only. Of the style it reads the main size, the secondary
     * fit, the Secondary size and font, Bold main value and Bold second value: a Header style
     * gives the same fit. A bar is no chip: give the second value as [BarPlace.sizeSecond] has it.
     */
    fun fit(
        cell: Cell,
        main: String,
        second: Second?,
        style: FieldStyle,
        env: FieldEnv,
        le: LayoutEnv,
    ): BaselineFit {
        val same = if (style.mainSize == MainSize.SAME) sameMain(cell, style, env, le) else null
        return fitUnder(same, cell, main, second, style, env, le)
    }

    /**
     * The one main size of [cell] under Main size Same for all: the smallest main the
     * [SAME_PROBES] get. [HeaderLayout] has none: the engine plans it at Per field.
     *
     * A field with a style of its own takes the size of all the others ([FieldStyle.ofAll],
     * KE-199), and its second value the room that leaves. Only where a larger second value or a
     * bolder one would then lose its place is the main smaller, by as little as keeps it. The
     * probes decide that, never the field's own numbers, so a tick does not change the size.
     *
     * The probe's zone chip always has a tenth, the widest a chip gets: a field may have a Zone
     * look of its own (KE-206), and the size must not tell them apart.
     */
    fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv, le: LayoutEnv): Int {
        val key = SameKey(
            le.metrics.id, cell.m, env.cardsOff, SameParts.of(style),
            style.ofAll?.let(SameParts::of),
        )
        fun fitAt(same: Int?, probe: Pair<String, Second?>) =
            fitUnder(same, cell, probe.first, probe.second, style, env, le)
        return le.cache.of(key) {
            val all = style.ofAll
            if (all == null) {
                SAME_PROBES.minOf { fitAt(same = null, it).main }
            } else {
                val most = sameMain(cell, all, env, le)
                fun keeps(same: Int?, probe: Pair<String, Second?>) =
                    fitAt(same, probe).step != BaselineFit.DROPPED
                val pairs = SAME_PROBES.filter { keeps(same = null, it) }
                (most downTo 1).firstOrNull { size -> pairs.all { keeps(size, it) } } ?: most
            }
        }
    }

    /**
     * What the one main size of a cell is made from, of the field's style and of that of all
     * fields: none of the fields, names or icons.
     */
    private data class SameKey(
        override val metricsId: String,
        val cell: CellMetrics,
        val cardsOff: Boolean,
        val own: SameParts,
        val all: SameParts?,
    ) : CacheKey<Int>

    /** The settings of a style the one main size of a cell reads. */
    private data class SameParts(
        val secondarySize: Int,
        val secondaryFont: SecondaryFont,
        val rules: SecondaryRules,
        val mainBold: Int,
        val secondBold: Int,
    ) {
        companion object {
            fun of(style: FieldStyle) = SameParts(
                style.secondarySize, style.secondaryFont, style.secondaryRules, style.mainBold,
                style.secondBold,
            )
        }
    }

    /** What a tick that keeps the shape of both texts keeps. */
    private class Fitted(val fit: BaselineFit, val name: NameLayout)

    private fun fitted(
        layout: FieldLayout,
        spec: FieldSpec,
        values: FieldContent.Values,
        mainText: String,
        le: LayoutEnv,
    ): Fitted {
        val fitted = BarPlace.sizeSecond(values, spec.style)
        val second = SecondNumber.of(fitted, spec.style.zoneBar)
        // Beside a bar of the rider's zones the tap icon is the third in the row (TapIconPlace).
        val tapIcon = spec.tapIcon != null && values.bar != null
        val key = FitKey.of<Fitted>(
            le, layout, spec, values, mainText, second?.text, second?.icon, second?.zone,
            part = if (tapIcon) BESIDE_TAP_ICON else 0,
        )
        return le.cache.of(key) {
            val fit = fit(spec.cell, mainText, fitted, spec.style, spec.env, le)
            // The second value's icon shows with it: the name makes room.
            val secondIcon = second?.icon?.takeIf { fit.second > 0 }
            val icons = values.icons + listOfNotNull(secondIcon)
            val rules = spec.style.secondaryRules
            val options = HeaderOptions(
                NameMode.of(spec.style.longNames),
                rules.iconPairGap,
                noOverflow = true,
                iconDx = NameLines.inkDx(spec.cell, rules, le),
                legends = NameLines.legendsPx(spec.cell, icons, icons.size, le),
            )
            val row = icons.size + if (tapIcon) 1 else 0
            Fitted(fit, NameLines.layout(spec.cell, values.name, row, options, le))
        }
    }

    /** The main icons in [mainRole] and the icon of the [second] value that is drawn, in order. */
    private fun icons(
        values: FieldContent.Values,
        mainRole: ColourRole,
        second: SecondNumber?,
        style: FieldStyle,
    ): List<HeaderIcon> {
        val main = values.main
        val idle = main is MainText.Text && !main.live
        val mainIcons =
            values.icons.map { HeaderIcon(it, if (idle) ColourRole.IdleIcon else mainRole) }
        val secondIcon = second?.icon
            ?.let { HeaderIcon(it, if (second.live) ColourRole.Secondary else ColourRole.IdleIcon) }
        return when {
            secondIcon == null -> mainIcons
            style.iconOrder == IconOrder.SECONDARY_FIRST -> listOf(secondIcon) + mainIcons
            else -> mainIcons + secondIcon
        }
    }

    /**
     * The text the main is fitted with. "--" keeps the fit of the main's number, so nothing
     * moves when it comes.
     */
    private fun fitText(values: FieldContent.Values): String = when (val main = values.main) {
        is MainText.Text -> main.text
        MainText.Dashes -> values.nameProbe?.main ?: NO_NUMBER
        is MainText.Words -> throw IllegalArgumentException("words are EmptyLayout's: $main")
    }

    /**
     * The text whose room the main takes: its own ([fitText]), or the least room it has beside a
     * second value ([FieldContent.Values.mainRoom]) where that is wider. The fit is made with it
     * too, so neither value changes its size as the digit comes. Where the second value would have
     * no place beside that room, it gives up a digit at a time: no second value goes for it.
     */
    private fun roomText(
        layout: FieldLayout,
        spec: FieldSpec,
        values: FieldContent.Values,
        le: LayoutEnv,
    ): String {
        val text = fitText(values)
        val room = values.mainRoom?.takeIf { values.second != null } ?: return text
        val own = ValueRun.em(text, le)
        return room.indices.map(room::drop)
            .filter { it.first() != '.' && ValueRun.em(it, le) > own }
            .firstOrNull { fitted(layout, spec, values, it, le).fit.second > 0 } ?: text
    }

    /**
     * A second value that has a number. [text] is the chip's where [zone] is set; a bar has the
     * text of the chip without its tenth, for whoever reads the field out.
     */
    private class SecondNumber(
        val text: String,
        val live: Boolean,
        val icon: IconId?,
        val zone: Second.Zone?,
    ) {
        companion object {
            /**
             * `null` without a number: [fitSecond] gives a missing or held one its stand-in.
             * [whole]: a chip or a temperature without its tenth ([BaselineFit.whole]).
             */
            fun of(
                second: Second?,
                bar: Boolean = false,
                whole: Boolean = false,
            ): SecondNumber? = when (second) {
                is Second.Text -> {
                    val degrees = whole && second.text.endsWith('°')
                    val text = if (degrees) ValueRun.least(second.text) else second.text
                    SecondNumber(text, second.live, second.icon, zone = null)
                }
                is Second.Zone -> {
                    val zone = if (bar || whole) second.copy(tenth = null) else second
                    SecondNumber(ChipGeometry.text(zone), zone.live, zone.icon, zone)
                }
                is Second.Missing, is Second.Held, null -> null
            }
        }
    }

    /**
     * A second value of [size] px at its place: the left edges of its advance box and of its
     * ink, how far left its ink can start with any digits ([ValueRun.inkStart]), and the outline
     * of its glyphs, 0.0 for a chip's. [right]: where it ends, of a bar.
     */
    private class PlacedSecond(
        val size: Int,
        val ops: List<DrawOp>,
        val left: Double,
        val inkLeft: Double,
        val leastInkLeft: Double,
        val stroke: Double,
        val right: Double = 0.0,
    )

    /**
     * [second] as [place] sets it, at the largest size from [fit]'s down to [floor] at which no
     * digits could start their ink left of the [inkLine]; `null` where even [floor] is too wide.
     * A [fit] under [floor] has its own size only.
     */
    private fun placeInRoom(
        second: SecondNumber,
        dashes: Boolean,
        fit: BaselineFit,
        floor: Int,
        right: Double,
        baseline: Double,
        spec: FieldSpec,
        le: LayoutEnv,
    ): PlacedSecond? {
        val least = inkLine(spec.cell.m, spec.style, le)
        return (fit.second downTo min(fit.second, floor)).firstNotNullOfOrNull { px ->
            place(second, dashes, fit.copy(second = px), right, baseline, spec.style, le)
                .takeIf { it.leastInkLeft >= least }
        }
    }

    /** [second] at its place; with [dashes] a "--" there, also in place of a chip. */
    private fun place(
        second: SecondNumber,
        dashes: Boolean,
        fit: BaselineFit,
        right: Double,
        baseline: Double,
        style: FieldStyle,
        le: LayoutEnv,
    ): PlacedSecond {
        if (second.zone != null && !dashes) {
            val chip = ChipGeometry.of(second.zone, fit.second, le)
            val at = chip.at(Anchor.RIGHT, right, baseline)
            val ops = ZoneChip.ops(second.zone, chip, at)
            return PlacedSecond(fit.second, ops, at.left, at.left, at.left, 0.0)
        }
        val text = if (dashes) NO_NUMBER else fit.shown(second.text)
        val bold = RunBold.second(style, fit.second)
        val run = ValueRun.run(
            text = text,
            size = fit.second,
            anchor = Anchor.RIGHT,
            x = right,
            baseline = baseline,
            le = le,
            bold = bold,
            compact = true,
            font = style.secondaryFont,
        )
        val start = ValueRun.inkStart(text, fit.second, true, le, bold, style.secondaryFont)
        return PlacedSecond(
            size = fit.second,
            ops = run.ops(ColourRole.Secondary),
            left = run.left,
            inkLeft = run.inkLeft,
            leastInkLeft = run.left + start,
            stroke = run.stroke,
        )
    }

    /**
     * The second value's share of the main at the style's Secondary size
     * ([SecondaryRules.baselineShare]). In the narrow face its digits keep the value face's height.
     */
    private fun share(cell: Cell, style: FieldStyle, number: SecondNumber, le: LayoutEnv): Double =
        share(cell, style, le) * faceScale(style, number, le)

    /** The same share in the value face, whatever the second value's own. */
    private fun share(cell: Cell, style: FieldStyle, le: LayoutEnv): Double {
        val m = cell.m
        val dh = le.tokens.type.number.digitHeight
        val s0 = JsMath.round(m.caps / dh)
        val sMax = JsMath.round(0.5 * m.valueSize)
        return style.secondaryRules.baselineShare(style.secondarySize, s0, sMax, m.valueSize)
    }

    /**
     * How far a second value reaches up from its baseline at the cell's native size, in px: the
     * furthest of all that [style] can draw in [cell], a digit, the 'h' of a rate or a zone chip.
     * [digitsOnly]: of a value that is never more than digits, as an average.
     */
    fun secondReach(
        cell: Cell,
        style: FieldStyle,
        le: LayoutEnv,
        digitsOnly: Boolean = false,
    ): Double {
        val type = le.tokens.type
        val narrow = style.secondaryFont == SecondaryFont.NARROW
        val scale = if (narrow) type.number.digitHeight / type.label.capsRatio else 1.0
        val share = share(cell, style, le) * cell.m.valueSize
        val size = JsMath.floor(share * scale + WHOLE)
        val face = if (narrow) Face.LABEL else Face.VALUE
        val texts = if (digitsOnly) listOf("0") else listOf("0", "h")
        val text = texts.maxOf { le.metrics.text(face, size.toDouble(), it).ascent } +
            BoldStroke.stroke(style.secondBold, size) / 2
        val chip = type.number.digitHeight * share
        return if (digitsOnly) text else max(text, chip)
    }

    /** How many px of the second value's face are as tall as one of the value face. */
    private fun faceScale(style: FieldStyle, number: SecondNumber, le: LayoutEnv): Double {
        val narrow = style.secondaryFont == SecondaryFont.NARROW && number.zone == null
        val type = le.tokens.type
        return if (narrow) type.number.digitHeight / type.label.capsRatio else 1.0
    }

    /**
     * The fit at most at [same]; without it, at most at the cell's native size. A zone chip or a
     * temperature that has no room with its tenth is tried without it before it is dropped, as a
     * number gives up its decimals (KE-223, KE-240).
     */
    private fun fitUnder(
        same: Int?,
        cell: Cell,
        main: String,
        second: Second?,
        style: FieldStyle,
        env: FieldEnv,
        le: LayoutEnv,
    ): BaselineFit {
        val reach = { size: Int -> baselineMainReach(style, size) }
        val alone = min(same ?: cell.m.valueSize, ValueRun.aloneSize(cell, main, le, reach))
        val number = SecondNumber.of(second)
            ?: return BaselineFit(alone, second = 0, BaselineFit.ALONE, same)
        val ratio = share(cell, style, number, le)
        val scale = faceScale(style, number, le)
        fun fitOf(number: SecondNumber) =
            Fitter(cell, main, number, style, env, le, same, ratio, scale).fit()
        return fitOf(number)
            ?: SecondNumber.of(second, whole = true)?.takeIf { it.text != number.text }
                ?.let(::fitOf)?.copy(whole = true)
            ?: BaselineFit(alone, second = 0, BaselineFit.DROPPED, same)
    }

    /**
     * One pair in one cell. [ratio] is the second value's share of the main, [scale] the px of
     * its face that are as tall as one of the value face. Below half the main its floor keeps the
     * share's part of the cell's floor, so a smaller Secondary size has a lower one; above, the
     * cell's floor holds.
     */
    private class Fitter(
        cell: Cell,
        main: String,
        private val second: SecondNumber,
        private val style: FieldStyle,
        private val env: FieldEnv,
        private val le: LayoutEnv,
        private val same: Int?,
        private val ratio: Double,
        private val scale: Double,
    ) {
        private val m = cell.m
        private val proposal = le.tokens.proposal
        private val cap = same ?: m.valueSize
        private val font = style.secondaryFont
        private val mainEm = ValueRun.em(main, le)
        private val right = cell.inkRight
        private val iconLine = inkLine(m, style, le)

        /** The first step that holds; `null` when the second value has no room. */
        fun fit(): BaselineFit? {
            val whole = together(second.text)
            if (holds(whole)) return fit(whole, share(whole), BaselineFit.TOGETHER)
            val short = ValueRun.shorten(second.text)
            if (short != second.text) {
                val size = together(short)
                if (holds(size)) return fit(size, share(size), BaselineFit.SHORTENED)
            }
            // Counted in the value face, then turned into px of the second value's face.
            val capped = min(ratio / scale, proposal.secRatio)
            val floor = JsMath.round(m.secFloor * capped / proposal.secRatio * scale)
            val held = same ?: JsMath.floor(proposal.step1Min * m.valueSize)
            for (s in share(held) downTo floor) {
                if (fits(held, s, short)) return fit(held, s, BaselineFit.MAIN_HELD)
            }
            val least = same?.toDouble() ?: (proposal.step3Min * m.valueSize)
            var size = held
            while (size >= least) {
                if (fits(size, floor, short)) return fit(size, floor, BaselineFit.SECOND_AT_FLOOR)
                size--
            }
            return null
        }

        private fun fit(main: Int, second: Int, step: Int) = BaselineFit(main, second, step, same)

        /** Same for all is the same for all: only the cap counts, also under 80 % of native. */
        private fun holds(main: Int): Boolean =
            if (same != null) main == cap else main >= proposal.step1Min * m.valueSize

        /**
         * The second value beside a main of [main] px at its share, whole px down. A share made
         * as px over px gives those px at that main, not one less for the double's error.
         */
        private fun share(main: Int): Int = JsMath.floor(ratio * main + WHOLE)

        /** The largest main that has its second value beside it at its share, 0 for none. */
        private fun together(text: String): Int =
            (cap downTo 1).find { fits(it, share(it), text) } ?: 0

        /** A main moved in from the edge ([baselineMainInset]) needs that much more room. */
        private fun fits(main: Int, s: Int, text: String): Boolean {
            val need = main * mainEm + s * em(text) + gap(main)
            val inset = baselineMainInset(style, main)
            return (if (inset == 0.0) need else need + inset) <= right - leftClear(main, s, text)
        }

        /**
         * The room between a main of [main] px and its second value ([SecondaryRules]). Bold
         * adds none: the outlines take from the clear ink.
         */
        private fun gap(main: Int): Double = style.secondaryRules.baselineGap(main, le.tokens)

        /** A zone chip is wider than its text. */
        private fun em(text: String): Double =
            if (second.zone == null) ValueRun.em(text, le, compact = true, font)
            else ChipGeometry.em(second.zone, le)

        /**
         * What stays clear on the left. The second value's ink never starts left of the line
         * where the first header icon's does, so it keeps room for how far its first character
         * can reach, its outline under Bold second value included. With the cards off nothing
         * separates two fields: it keeps twice the gap.
         */
        private fun leftClear(main: Int, s: Int, text: String): Double {
            val bold = RunBold.second(style, s)
            val lead =
                if (second.zone != null) 0.0 else ValueRun.lead(text, s, true, le, bold, font)
            val inset = m.rightInset.toDouble()
            val edge = if (env.cardsOff) max(inset, 2 * gap(main)) else inset
            return max(iconLine + lead, edge)
        }
    }
}
