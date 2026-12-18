package com.alex.karoo.doppio.app.debug.fieldapp

import android.util.Log
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import kotlin.math.max

/**
 * DEBUG ONLY, a proof of concept ([HeaderLegend]): Header's second icon closer to the main icons
 * where the modifiers stand in a legend column, done on the plan after the engine, which is not
 * changed.
 *
 * The engine keeps the second icon in one place per cell, its shape's centre this far under the
 * main icons': 3 px more than the tallest shape, or 1 px more than today's marks reach between
 * the rows (21.5 units below a shape's centre, 22.54 above), whichever is more; the marks win.
 * In a legend column the marks stand beside the shape and reach less ([HeaderLegend.reach]), so
 * the second icon moves up by the difference, still in one place per cell. Only where the second
 * value's line is below the name, with the second icon in its fixed place.
 */
object LegendSpacing {
    /** [plan] with its second icon moved up, as the object says; else [plan] as it is. */
    fun tighter(plan: FieldPlan, state: FieldAppState): FieldPlan {
        if (state.style.layout != Layout.HEADER) return plan
        if (state.style.secondaryLine == Line.ABOVE) return plan
        if (state.secondIcon != SecondIconProbe.FIXED) return plan
        val variant = HeaderLegend.Variant.entries.firstOrNull { it.probe == state.avgBar }
            ?: return plan
        val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
        if (icons.size < 2) return plan
        // The second icon: the lowest, a row under the main icons.
        val second = icons.maxBy { it.y }
        val main = icons.minBy { it.y }
        if (second.y - main.y < main.box / 2) return plan
        val k = second.box / UNITS
        val today = max(ROW_CLEAR + TALLEST_SHAPE * k, MARK_ROW_CLEAR + MARK_REACH * k)
        val legend = max(
            ROW_CLEAR + TALLEST_SHAPE * k,
            MARK_ROW_CLEAR + HeaderLegend.reach(variant) * k,
        )
        val up = today - legend
        if (up <= 0.0) return plan
        Log.d(TAG, "second icon up ${"%.2f".format(up)} px (box ${second.box})")
        return plan.copy(
            ops = plan.ops.map { if (it == second) second.copy(y = second.y - up) else it },
        )
    }

    private const val TAG = "LegendSpacing"
    private const val UNITS = 38.0

    /** As Header's layout: the clear px between two rows of shapes, and of marks. */
    private const val ROW_CLEAR = 3.0
    private const val MARK_ROW_CLEAR = 1.0

    /** As Header's layout: the tallest shape, and how far today's marks reach, in units. */
    private const val TALLEST_SHAPE = 33.84
    private const val MARK_REACH = 21.5 + 22.54
}
