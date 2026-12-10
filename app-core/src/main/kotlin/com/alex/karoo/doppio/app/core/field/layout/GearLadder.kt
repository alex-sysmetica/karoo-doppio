package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldExtra
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import kotlin.math.min

/**
 * The cassette ladder of the introduction's example field: a fixed drawing left of a Baseline
 * pair whose main value is drawn at [FieldExtra.GearLadder.mainPx], also under the Header style.
 * Never on a ride page.
 *
 * One bar per cog, the biggest at the left, their bottoms on the main's baseline. The cog in use
 * is in the main icons' colour, the rest in the dial track's. The bars come after the pair's ops.
 */
internal object GearLadder : FieldLayout {
    /** With less room than this, in px, the ladder is left out. */
    private const val SMALLEST = 40

    /** The ladder's left edge in the cell, in px: the example's own place, tied to no token. */
    private const val LEFT = 14

    /**
     * The clear px between the ladder and the values' advance boxes, and their outlines under
     * bold ([PairRoom.valuesLeft]).
     */
    private const val CLEAR = 8

    /** The most room one cog takes, in px. */
    private const val PER_COG = 9

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val gears = spec.env.extra as FieldExtra.GearLadder
        val pair = BaselineLayout.planPair(spec, le, gears.mainPx)
        val bars = bars(
            cogs = gears.cogs,
            current = gears.current,
            mainPx = pair.main,
            valuesLeft = pair.valuesLeft,
            digitHeight = le.tokens.type.number.digitHeight,
            baseline = spec.cell.baseline.toDouble(),
        )
        return if (bars.isEmpty()) pair.plan else pair.plan.copy(ops = pair.plan.ops + bars)
    }

    /**
     * The ladder's bars, [cogs] of them, [current] counted from the biggest from 0, beside a main
     * drawn at [mainPx] whose digits are [digitHeight] of its size tall. The room runs from
     * [LEFT] to [CLEAR] px before [valuesLeft], at most [PER_COG] px a cog. None with less room
     * than [SMALLEST] px.
     *
     * Each bar is 72 % of its step wide. The biggest is 95 % of the digits tall, each next one
     * shorter by an even part, down to a fifth of that. Their bottoms are on [baseline].
     */
    internal fun bars(
        cogs: Int,
        current: Int,
        mainPx: Int,
        valuesLeft: Double,
        digitHeight: Double,
        baseline: Double,
    ): List<DrawOp.Box> {
        val room = min(valuesLeft - CLEAR - LEFT, PER_COG.toDouble() * cogs)
        if (room < SMALLEST) return emptyList()
        val step = room / cogs
        val highest = 0.95 * mainPx * digitHeight
        return (0 until cogs).map { i ->
            val left = LEFT + i * step
            DrawOp.Box(
                l = left,
                t = baseline - highest * (1 - 0.8 * i / (cogs - 1)),
                r = left + 0.72 * step,
                b = baseline,
                radius = 1.5,
                role = if (i == current) ColourRole.MainIcon else ColourRole.DialTrack,
            )
        }
    }
}
