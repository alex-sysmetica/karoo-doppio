package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldExtra
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The wind dial of the introduction's example field: a fixed drawing left of a Baseline pair,
 * also under the Header style. Never on a ride page. [FieldExtra.WindDial.deg] says where the
 * air moves, in degrees clockwise from up.
 *
 * The dial is 80 % as tall as the main's digits, 4 px right of the icon column, centred on the
 * digits. It ends where the pair's room ends, and is left out under [SMALLEST] px. Its ops come
 * after the pair's: a round track, the side the wind comes from as a band in the main icons'
 * colour, a needle that cuts a gap through the track, and a chevron for the riding direction.
 */
internal object WindDial : FieldLayout {
    /** Below this size, in px, the dial is left out. */
    private const val SMALLEST = 26

    /** The clear px between the icon column and the dial. */
    private const val INSET = 4

    /** Half of the band's arc, in radians. */
    private const val BAND = 0.5

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val extra = spec.env.extra as FieldExtra.WindDial
        val pair = BaselineLayout.planPair(spec, le)
        val digits = pair.main * le.tokens.type.number.digitHeight
        val d = min(0.8 * digits, pair.freeRight - spec.cell.m.iconLeft - INSET)
        if (!pair.dial || d < SMALLEST) return pair.plan
        val dial = dial(spec.cell, digits, d, extra.deg)
        return pair.plan.copy(
            ops = pair.plan.ops.toMutableList().apply { addAll(pair.extraAt, dial) },
        )
    }

    /** The dial of size [d] beside digits [digits] px tall: track, band, needle and chevron. */
    private fun dial(cell: Cell, digits: Double, d: Double, deg: Double): List<DrawOp> {
        val width = max(3.0, 0.15 * d)
        val r = d / 2 - width / 2
        val cx = cell.m.iconLeft + INSET + d / 2
        val cy = cell.baseline - digits / 2
        // The side the wind comes from, as a canvas angle: those start at 3 o'clock, the
        // wind's at 12. Never wrapped into a range.
        val from = (deg + 180) % 360 - 90
        val band = BAND * 180 / PI
        val angle = from * PI / 180
        // It stands on the track, a little longer than the track is wide, most of that inwards.
        val needle = listOf(r - width / 2 - 0.06 * d, r + width / 2 + 0.02 * d)
            .flatMap { out -> listOf(cx + out * cos(angle), cy + out * sin(angle)) }
        val k = 0.13 * d
        val chevron = listOf(cx - k, cy + 0.55 * k, cx, cy - 0.45 * k, cx + k, cy + 0.55 * k)
        return listOf(
            DrawOp.Arc(cx, cy, r, 0.0, 360.0, width, ColourRole.DialTrack),
            DrawOp.Arc(cx, cy, r, from - band, 2 * band, width, ColourRole.MainIcon),
            DrawOp.Stroke(needle, 0.16 * d, ColourRole.Cell),
            DrawOp.Stroke(needle, 0.075 * d, ColourRole.Text),
            DrawOp.Stroke(chevron, 0.07 * d, ColourRole.Text),
        )
    }
}
