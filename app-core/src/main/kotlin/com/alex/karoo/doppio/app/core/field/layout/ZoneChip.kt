package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.max

/**
 * A zone chip as ops: the box in the zone's colour with a darker rim, and the word with the zone's
 * number in heavy bold. [ChipGeometry] says where each part sits.
 */
internal object ZoneChip {
    /** The chip alone, as a plan of its own size: its top-left corner is the plan's. */
    fun plan(zone: Second.Zone, sizePx: Int, le: LayoutEnv): FieldPlan {
        val chip = ChipGeometry.of(zone, sizePx, le)
        return FieldPlan(
            w = JsMath.ceil(chip.w),
            h = JsMath.ceil(chip.h),
            ops = ops(zone, chip, chip.at(Anchor.INK_LEFT, 0.0, chip.h)),
            fit = FitInfo(
                main = 0,
                second = sizePx,
                secondText = chip.text,
                step = 0,
                stepDown = 0,
                name = "",
                nameSize = 0.0,
                sameSize = null,
                cellExact = true,
                secondBaseline = chip.h,
                labelTop = null,
                iconY = null,
            ),
            headerBandPx = 0,
        )
    }

    /** The ops of [zone]'s chip at its place in a cell: the rim, the fill, the word. */
    fun ops(zone: Second.Zone, chip: ChipGeometry, at: ChipPlace): List<DrawOp> =
        listOf(
            DrawOp.Box(
                l = at.left,
                t = at.top,
                r = at.right,
                b = at.bottom,
                radius = chip.radius,
                role = ColourRole.ZoneRim(zone.n, zone.of, zone.kind),
            ),
            DrawOp.Box(
                l = at.left + chip.rim,
                t = at.top + chip.rim,
                r = at.right - chip.rim,
                b = at.bottom - chip.rim,
                radius = max(0.0, chip.radius - chip.rim),
                role = ColourRole.ZoneFill(zone.n, zone.of, zone.kind),
            ),
            DrawOp.Line(
                text = chip.text,
                x = at.textX,
                baseline = at.textBaseline,
                size = chip.textSize,
                face = Face.CHIP,
                role = ColourRole.ZoneInk(zone.n, zone.of, zone.kind),
                outline = chip.outline,
            ),
        )
}
