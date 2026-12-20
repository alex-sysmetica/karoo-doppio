package com.alex.karoo.doppio.app.core.field

import kotlin.math.ceil
import kotlin.math.floor

/**
 * A plan with its tap icon ([TapMark]) on a picture of its own (KE-216).
 *
 * In a row that gets lower than its frame, what is under the header shrinks toward the bottom right
 * corner, and an icon among it would leave the header's first icon, under which it stands
 * (`TapIconPlace`). On a layer of its own it shrinks as much and keeps its middle.
 *
 * [rest]: the plan without the icon. [column]: the icon alone, on a picture as high as the plan
 * that starts at the same left edge and has the icon's middle in its own. [topPx]: the row from
 * which [column] shrinks: the header band's end, or the icon's top where a name reaches lower than
 * that.
 */
class TapLayer private constructor(
    val rest: FieldPlan,
    val column: FieldPlan,
    val topPx: Int,
) {
    companion object {
        /**
         * `null`: [plan] has no tap icon, or one that keeps its place under the first icon as it
         * is: in the header band, which never shrinks, or in a plan that shrinks as one, its
         * header too ([FieldPlan.headerBandPx] 0).
         */
        fun of(plan: FieldPlan): TapLayer? {
            if (plan.headerBandPx <= 0) return null
            val icons = plan.ops.filterIsInstance<DrawOp.Icon>().filter { it.isTaps }
            val icon = icons.firstOrNull() ?: return null
            // By the ink of any tap icon, so a tick in its place changes nothing.
            val scale = icon.box / ICON_UNITS
            if (icon.y + TapMark.LOWEST * scale <= plan.headerBandPx) return null
            val top = floor(icon.y + TapMark.HIGHEST * scale).toInt()
            return TapLayer(
                rest = plan.copy(ops = plan.ops.filterNot { it is DrawOp.Icon && it.isTaps }),
                column = plan.copy(
                    w = ceil(2 * icon.x + icon.box).toInt(), ops = icons, fit = FitInfo.NONE,
                    cards = emptyList(),
                ),
                topPx = minOf(plan.headerBandPx, top),
            )
        }

        private val DrawOp.Icon.isTaps: Boolean
            get() = role is ColourRole.TapIcon || role in SIGNS

        /** What a sign of a tap icon is drawn in ([TapSign]). */
        private val SIGNS =
            setOf(ColourRole.RecordDot, ColourRole.Warning, ColourRole.WarningInk)
    }
}
