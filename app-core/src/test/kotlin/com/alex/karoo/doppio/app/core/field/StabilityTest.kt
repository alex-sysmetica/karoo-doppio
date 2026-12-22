package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import org.junit.Test

/**
 * A value that ticks does not move the field: every case of `fits.jsonl.gz` tagged `stab` is a
 * case of the matrix with each digit of both texts replaced. The engine plans the case and the
 * variant, and the two plans have the same sizes, the same step and every op at the same height.
 *
 * Heights only: a value placed by its ink moves sideways with its digits. The y of an op is its
 * baseline for a glyph or a line of text, its top and bottom for a box, the y of its top-left
 * corner for an icon, the centre for an arc, and every y of its points for a polygon or a stroke.
 *
 * Header's second value is placed by its live ink: it moves sideways only. The recording has no
 * variant with the second value above the name; `HeaderOneMainSizeTest` ticks one by hand.
 */
class StabilityTest {
    @Test
    fun headerLayout() = run().check(Group.HEADER)

    @Test
    fun baselineLayout() = run().check(Group.BASELINE)

    private companion object {
        /** A variant follows its case within this many lines. */
        const val WINDOW = 64

        private var run: Parity? = null

        /** One pass over the file for all tests of the class. */
        fun run(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("StabilityTest")
            val recent = object : LinkedHashMap<String, FieldSpec>() {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FieldSpec>) =
                    size > WINDOW
            }
            FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { it.isPlan }.forEach {
                val spec = it.case.spec(engine)
                val base = it.stab
                if (base == null) {
                    recent[it.id] = spec
                } else {
                    parity.case(Group.of(engine, spec), it.id) {
                        val of = recent[base] ?: return@case listOf("no case $base before it")
                        diffs(engine.plan(of), engine.plan(spec))
                    }
                }
            }
            parity
        }.also { run = it }

        fun diffs(base: FieldPlan, variant: FieldPlan): List<String> =
            Diff().apply {
                same("main", base.fit.main, variant.fit.main)
                same("second", base.fit.second, variant.fit.second)
                same("step", base.fit.step, variant.fit.step)
                same("stepDown", base.fit.stepDown, variant.fit.stepDown)
                same("count of ops", base.ops.size, variant.ops.size)
                base.ops.zip(variant.ops).forEachIndexed { i, (b, v) ->
                    same("ops[$i] kind", b::class.simpleName, v::class.simpleName)
                    val ys = ys(b).zip(ys(v))
                    ys.forEachIndexed { j, (y0, y1) -> near("ops[$i].y$j of $b", y0, y1) }
                }
            }.lines

        fun ys(op: DrawOp): List<Double> = when (op) {
            is DrawOp.Glyph -> listOf(op.baseline)
            is DrawOp.Line -> listOf(op.baseline)
            is DrawOp.Box -> listOf(op.t, op.b)
            is DrawOp.Icon -> listOf(op.y)
            is DrawOp.Arc -> listOf(op.cy)
            is DrawOp.Poly -> op.pts.filterIndexed { i, _ -> i % 2 == 1 }
            is DrawOp.Stroke -> op.pts.filterIndexed { i, _ -> i % 2 == 1 }
        }
    }
}
