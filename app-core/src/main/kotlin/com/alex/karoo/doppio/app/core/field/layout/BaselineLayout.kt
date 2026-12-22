package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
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
import com.alex.karoo.doppio.app.core.field.SecondaryFit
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
 * - [extraAt]: where the extra's ops go in the plan's list.
 * - [main]: the main value's size as drawn, in px.
 * - [freeRight]: where the dial's room ends, left of the ink of the leftmost value drawn.
 * - [dial]: whether the dial may be drawn. [dialTop]: its top limit, `null` without one.
 * - [valuesLeft]: the left edge of the values' advance boxes, and half the outline of the value
 *   there further left: under bold its ink reaches that much further past its box.
 */
internal class PairRoom(
    val plan: FieldPlan,
    val extraAt: Int,
    val main: Int,
    val freeRight: Double,
    val dial: Boolean,
    val dialTop: Double?,
    val valuesLeft: Double,
)

/**
 * What the Baseline fit decided: the sizes of the two values in px and the [step] that gave them.
 * [second] is 0 where no second value is drawn. [same] is the one main size of the cell that
 * capped the fit, `null` where each field has its own.
 */
internal data class BaselineFit(val main: Int, val second: Int, val step: Int, val same: Int?) {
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
 * placed from the main's advance box, not its ink, so it keeps still while the digits change.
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
     */
    fun planWords(
        spec: FieldSpec,
        values: FieldContent.Values,
        words: DrawOp.Line,
        le: LayoutEnv,
    ): FieldPlan {
        val number = MainText.Text(values.nameProbe?.main ?: NO_NUMBER, live = true)
        val numbers = values.copy(main = number)
        val pair = planValues(
            this, spec.copy(content = numbers), numbers, ColourRole.MainIcon, le,
        ).plan
        val fit = pair.fit
        val dashes = values.second is Second.Missing || values.second is Second.Held
        val second = SecondNumber.of(fitSecond(values))?.takeIf { fit.second > 0 }
        val right = words.x - spec.style.secondaryRules.baselineGap(fit.main, le.tokens)
        val placed = second?.let {
            val at = BaselineFit(fit.main, fit.second, fit.step, fit.sameSize)
            placeInRoom(it, dashes, at, WORDS_FLOOR, right, words.baseline, spec, le)
        }
        val shown = if (placed == null) null else if (dashes) NO_NUMBER else fit.secondText
        return pair.copy(
            ops = EmptyLayout.headerOps(pair.ops) + words + placed?.ops.orEmpty(),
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
        val mainText = fitText(values)
        val fitted = fitted(layout, spec, values, mainText, le)
        val fit = fitted.fit
        val second = SecondNumber.of(fitSecond(values))?.takeIf { fit.second > 0 }
        val dashes = values.second is Second.Missing || values.second is Second.Held
        val rules = style.secondaryRules
        val dx = NameLines.inkDx(cell, rules, le)
        val icons = icons(values, iconRole, second, style)
        // A Header single's icon is wider than its square (KE-141); every Baseline icon is square.
        val legends = icons.map { NameLines.legendPx(it.id, cell.m.iconBox.toDouble(), le) }
        // A pair beside a dial or a ladder is a Baseline pair in either style; a single is its
        // own style's.
        val look = if (layout === SingleLayout) style.layout else Layout.BASELINE
        val drop = rules.iconDrop(cell.m, look)
        val headerOps = icons.mapIndexed { i, icon ->
            // With the rider's rules each icon's shape, not its box, is centred on the name, or
            // the drop under it.
            val off =
                if (rules.baselineIconsByShape) NameLines.shapeOffset(cell, icon.id, le) else 0.0
            val box = NameLines.iconBox(cell, i, shift = drop - off, gap = rules.iconPairGap)
            DrawOp.Icon(icon.id, box.x + dx + legends.take(i).sum(), box.y, box.size, icon.role)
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
            val smaller =
                if (dashes) placeInRoom(it, dashes, fit, 1, right, baseline, spec, le) else null
            smaller ?: place(it, dashes, fit, right, baseline, style, le)
        }

        val ops = headerOps + mainRun.ops(ColourRole.Text) + placed?.ops.orEmpty()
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
            extraAt = ops.size,
            main = m,
            freeRight = (placed?.inkLeft ?: mainRun.inkLeft) - EXTRA_CLEAR,
            dial = true,
            dialTop = null,
            valuesLeft = placed?.let { it.left - it.stroke / 2 } ?: (mainLeft - mainRun.stroke / 2),
        )
    }

    /**
     * The sizes of [main] and [second] in [cell]: the first step of [BaselineFit] that gives both
     * room. A [second] without a number counts as none. Under Main size Same for all the steps
     * run at the cell's one main size only. Of the style it reads the main size, the meter, the
     * secondary fit, the Secondary size and font, Bold main value and Bold second value: a
     * Header style gives the same fit.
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
     */
    fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv, le: LayoutEnv): Int {
        val key = SameKey(
            le.metrics.id, cell.m, env.cardsOff, style.zoneMeter, style.secondaryFit,
            style.secondarySize, style.secondaryFont, style.secondaryRules, style.mainBold,
            style.secondBold,
        )
        return le.cache.of(key) {
            SAME_PROBES.minOf { (main, second) ->
                fitUnder(same = null, cell, main, second, style, env, le).main
            }
        }
    }

    /** What the one main size of a cell is made from: none of the fields, names or icons. */
    private data class SameKey(
        override val metricsId: String,
        val cell: CellMetrics,
        val cardsOff: Boolean,
        val zoneMeter: Boolean,
        val secondaryFit: SecondaryFit,
        val secondarySize: Int,
        val secondaryFont: SecondaryFont,
        val rules: SecondaryRules,
        val mainBold: Int,
        val secondBold: Int,
    ) : CacheKey<Int>

    /** What a tick that keeps the shape of both texts keeps. */
    private class Fitted(val fit: BaselineFit, val name: NameLayout)

    private fun fitted(
        layout: FieldLayout,
        spec: FieldSpec,
        values: FieldContent.Values,
        mainText: String,
        le: LayoutEnv,
    ): Fitted {
        val fitted = fitSecond(values)
        val second = SecondNumber.of(fitted)
        val key = FitKey.of<Fitted>(
            le, layout, spec, values, mainText, second?.text, second?.icon, second?.zone,
        )
        return le.cache.of(key) {
            val fit = fit(spec.cell, mainText, fitted, spec.style, spec.env, le)
            // The second value's icon shows with it: the name makes room.
            val secondIcon = second?.icon?.takeIf { fit.second > 0 }
            val icons = values.icons + listOfNotNull(secondIcon)
            val box = spec.cell.m.iconBox.toDouble()
            val rules = spec.style.secondaryRules
            val options = HeaderOptions(
                NameMode.of(spec.style.longNames),
                rules.iconPairGap,
                noOverflow = true,
                iconDx = NameLines.inkDx(spec.cell, rules, le),
                legends = icons.sumOf { NameLines.legendPx(it, box, le) },
            )
            Fitted(fit, NameLines.layout(spec.cell, values.name, icons.size, options, le))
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

    /** A second value that has a number. [text] is the chip's where [zone] is set. */
    private class SecondNumber(
        val text: String,
        val live: Boolean,
        val icon: IconId?,
        val zone: Second.Zone?,
    ) {
        companion object {
            /** `null` without a number: [fitSecond] gives a missing or held one its stand-in. */
            fun of(second: Second?): SecondNumber? = when (second) {
                is Second.Text -> SecondNumber(second.text, second.live, second.icon, zone = null)
                is Second.Zone ->
                    SecondNumber(ChipGeometry.text(second), second.live, second.icon, second)
                is Second.Missing, is Second.Held, null -> null
            }
        }
    }

    /**
     * A second value of [size] px at its place: the left edges of its advance box and of its
     * ink, how far left its ink can start with any digits ([ValueRun.inkStart]), and the outline
     * of its glyphs, 0.0 for a chip's.
     */
    private class PlacedSecond(
        val size: Int,
        val ops: List<DrawOp>,
        val left: Double,
        val inkLeft: Double,
        val leastInkLeft: Double,
        val stroke: Double,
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
            val chip = ChipGeometry.of(second.zone, fit.second, style.zoneMeter, le)
            val at = chip.at(Anchor.RIGHT, right, baseline)
            val ops = ZoneChip.ops(second.zone, chip, at)
            return PlacedSecond(fit.second, ops, at.left, at.left, at.left, 0.0)
        }
        val text = if (dashes) NO_NUMBER else fit.shown(second.text)
        val bold = RunBold.second(style, fit.second)
        val compact = compact(style.secondaryFit)
        val run = ValueRun.run(
            text = text,
            size = fit.second,
            anchor = Anchor.RIGHT,
            x = right,
            baseline = baseline,
            le = le,
            bold = bold,
            compact = compact,
            font = style.secondaryFont,
        )
        val start = ValueRun.inkStart(text, fit.second, compact, le, bold, style.secondaryFont)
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
     * Whether nothing of the second value reaches below the baseline but a bold glyph's outline
     * ([ValueRun]).
     */
    private fun compact(fit: SecondaryFit): Boolean = fit != SecondaryFit.SMALLER

    /**
     * The second value's share of the main at the style's Secondary size
     * ([SecondaryRules.baselineShare]). In the narrow face its digits keep the value face's height.
     */
    private fun share(cell: Cell, style: FieldStyle, number: SecondNumber, le: LayoutEnv): Double {
        val m = cell.m
        val dh = le.tokens.type.number.digitHeight
        val s0 = JsMath.round(m.caps / dh)
        val sMax = JsMath.round(0.5 * m.valueSize)
        val share = style.secondaryRules.baselineShare(style.secondarySize, s0, sMax, m.valueSize)
        return share * faceScale(style, number, le)
    }

    /** How many px of the second value's face are as tall as one of the value face. */
    private fun faceScale(style: FieldStyle, number: SecondNumber, le: LayoutEnv): Double {
        val narrow = style.secondaryFont == SecondaryFont.NARROW && number.zone == null
        val type = le.tokens.type
        return if (narrow) type.number.digitHeight / type.label.capsRatio else 1.0
    }

    /** The fit at most at [same]; without it, at most at the cell's native size. */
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
        val proposal = le.tokens.proposal
        val base = share(cell, style, number, le)
        var ratio = base
        var most = Int.MAX_VALUE
        if (style.secondaryFit != SecondaryFit.COMPACT_SLASH) {
            // Where the width held the second value with a compact slash, the smaller ways keep
            // their share of that size, so they are smaller in every cell.
            ratio = base * proposal.secRatioSmaller / proposal.secRatio
            val slash = style.copy(secondaryFit = SecondaryFit.COMPACT_SLASH)
            val slashSame = same?.let { sameMain(cell, slash, env, le) }
            val fit = fitUnder(slashSame, cell, main, second, slash, env, le)
            if (fit.step == BaselineFit.MAIN_HELD || fit.step == BaselineFit.SECOND_AT_FLOOR) {
                most = JsMath.round(fit.second * ratio / base)
            }
        }
        val scale = faceScale(style, number, le)
        return Fitter(cell, main, number, style, env, le, same, ratio, most, scale).fit()
            ?: BaselineFit(alone, second = 0, BaselineFit.DROPPED, same)
    }

    /**
     * One pair in one cell. [ratio] is the second value's share of the main, [most] the largest
     * size it may have beside that, [scale] the px of its face that are as tall as one of the
     * value face. Below half the main its floor keeps the share's part of the cell's floor, so a
     * smaller Secondary size has a lower one; above, the cell's floor holds.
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
        private val most: Int,
        private val scale: Double,
    ) {
        private val m = cell.m
        private val proposal = le.tokens.proposal
        private val cap = same ?: m.valueSize
        private val compact = compact(style.secondaryFit)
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

        private fun share(main: Int): Int = min(part(main), most)

        /**
         * The second value beside a main of [main] px at its share, whole px down. A share made
         * as px over px gives those px at that main, not one less for the double's error.
         */
        private fun part(main: Int): Int = JsMath.floor(ratio * main + WHOLE)

        /** The largest main that has its second value beside it at its share, 0 for none. */
        private fun together(text: String): Int =
            (cap downTo 1).find { fits(it, part(it), text) } ?: 0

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
            if (second.zone == null) ValueRun.em(text, le, compact, font)
            else ChipGeometry.em(second.zone, style.zoneMeter, le)

        /**
         * What stays clear on the left. The second value's ink never starts left of the line
         * where the first header icon's does, so it keeps room for how far its first character
         * can reach, its outline under Bold second value included. With the cards off nothing
         * separates two fields: it keeps twice the gap.
         */
        private fun leftClear(main: Int, s: Int, text: String): Double {
            val bold = RunBold.second(style, s)
            val lead =
                if (second.zone != null) 0.0 else ValueRun.lead(text, s, compact, le, bold, font)
            val inset = m.rightInset.toDouble()
            val edge = if (env.cardsOff) max(inset, 2 * gap(main)) else inset
            return max(iconLine + lead, edge)
        }
    }
}
