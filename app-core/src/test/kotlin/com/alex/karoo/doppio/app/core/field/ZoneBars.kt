package com.alex.karoo.doppio.app.core.field

/** Reads a zone bar out of a plan, for the tests of it (KE-206). */
internal object ZoneBars {
    /** Every op of a bar in [plan], its number among them; none of a chip. */
    fun ops(plan: FieldPlan): List<DrawOp> {
        val zone = plan.ops.filter { role(it).isZone }
        return if (zone.any { role(it) is ColourRole.ZoneRim }) emptyList() else zone
    }

    /** The zones of the bar in [plan], the first on the left, each once; empty without a bar. */
    fun parts(plan: FieldPlan): List<DrawOp.Box> = ops(plan).filterIsInstance<DrawOp.Box>()
        .filter { it.line == 0.0 && it.role != ColourRole.ZoneAverage }.distinctBy { it.l }

    /** The number in the bar of [plan], or `null`. */
    fun number(plan: FieldPlan): DrawOp.Line? =
        ops(plan).filterIsInstance<DrawOp.Line>().singleOrNull()

    /** The line up to the average under the bar of [plan], or `null`. */
    fun average(plan: FieldPlan): DrawOp.Box? = ops(plan).filterIsInstance<DrawOp.Box>()
        .singleOrNull { it.role == ColourRole.ZoneAverage }

    /** Left, top, right and bottom of all the zones together. */
    fun box(plan: FieldPlan): List<Double>? = parts(plan).ifEmpty { null }
        ?.let { listOf(it.first().l, it.first().t, it.last().r, it.first().b) }

    fun role(op: DrawOp): ColourRole = when (op) {
        is DrawOp.Glyph -> op.role
        is DrawOp.Line -> op.role
        is DrawOp.Box -> op.role
        is DrawOp.Poly -> op.role
        is DrawOp.Icon -> op.role
        is DrawOp.Arc -> op.role
        is DrawOp.Stroke -> op.role
    }
}
