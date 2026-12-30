package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import org.junit.Test

/**
 * What holds for every plan, whatever its sizes: on each case of `fits.jsonl.gz`, held seconds
 * included, and on each recorded display list.
 *
 * - The ink of every op is inside the cell. One foot may reach out below: that of a '/' in the main
 *   value (KE-231). The recording has the stand-in's face, whose '/' goes under the line. On a Karoo
 *   the values are in its own face, whose '/' stands on it.
 * - The main value sits on the cell's baseline, its advance box ends at the cell's right edge for
 *   values, and its glyphs are the ones a value run of that text places.
 * - The header band holds the ink of the whole header and none of the main value's, or it is 0.
 */
class InvariantTest {
    @Test
    fun theRecordedPlansHold() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val engine = FieldFixtures.engine()
        val le = FieldFixtures.layoutEnv()
        val parity = Parity("InvariantTest, recorded")
        FixtureLoader.plans(gz)
            .filter { it.case.palette.theme == Theme.LIGHT && it.chip == null }
            .forEach {
                val spec = it.case.spec(engine)
                parity.case(Group.of(engine, spec), it.case.id) {
                    violations(spec, it.ops, it.headerBandPx, le)
                }
            }
        parity.groups.forEach(parity::check)
    }

    @Test
    fun emptyLayout() = plans().check(Group.EMPTY)

    @Test
    fun baselineLayout() = plans().check(Group.BASELINE)

    @Test
    fun singleLayout() = plans().check(Group.SINGLE)

    @Test
    fun headerLayout() = plans().check(Group.HEADER)

    @Test
    fun windDial() = plans().check(Group.WIND_DIAL)

    private companion object {
        private var run: Parity? = null

        /** Today's ink with both legends' drawings first (KE-141, KE-145). */
        private val ICON_INK: IconInk = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)

        private val BASELINE_IDS = BaselineIconsGen.all.map { it.id }.toSet()

        /** The right edge of Baseline's marks, in units (`BaselineIconPathsGenTest`). */
        private const val BASELINE_RIGHT = 41.121

        /** The plans of the engine's own layouts, made in one pass for all tests of the class. */
        fun plans(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val le = FieldFixtures.layoutEnv()
            val parity = Parity("InvariantTest")
            FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { !it.safe }.forEach {
                val spec = it.case.spec(engine)
                parity.case(Group.of(engine, spec), it.id) {
                    val plan = engine.plan(spec)
                    violations(spec, plan.ops, plan.headerBandPx, le)
                }
            }
            parity
        }.also { run = it }

        fun violations(
            spec: FieldSpec,
            ops: List<DrawOp>,
            band: Int,
            le: LayoutEnv,
        ): List<String> =
            outside(spec, ops, le) + main(spec, ops, le) + band(spec, ops, band, le)

        private fun outside(spec: FieldSpec, ops: List<DrawOp>, le: LayoutEnv): List<String> {
            val w = spec.cell.m.w + Diff.PX
            val h = spec.cell.m.h + Diff.PX
            return ops.mapNotNull { op ->
                val ink = ink(op, le)
                val foot = op is DrawOp.Glyph && op.ch == '/' && isMain(op)
                val inside = ink.l >= -Diff.PX && ink.t >= -Diff.PX && ink.r <= w &&
                    (ink.b <= h || foot)
                if (inside) null else "$ink is outside the cell: $op"
            }
        }

        /**
         * The main value is the run of its text at some size, in the cell's one place for it. A
         * Bold main stands by its ink, not its advance: the `Bold…` tests place it.
         */
        private fun main(spec: FieldSpec, ops: List<DrawOp>, le: LayoutEnv): List<String> {
            val text = when (val main = (spec.content as? FieldContent.Values)?.main) {
                is MainText.Text -> main.text
                MainText.Dashes -> "--"
                is MainText.Words, null -> null
            }
            val drawn = ops.filter { isMain(it) }
            if (text == null) {
                return drawn.map { "the main value has no text, but it is drawn: $it" }
            }
            val size = drawn.filterIsInstance<DrawOp.Glyph>().firstOrNull()?.size
                ?: return listOf("no main value")
            if (spec.style.mainBold > 0) return emptyList()
            val cell = spec.cell
            val run = ValueRun.place(
                text = text,
                size = size.toInt(),
                anchor = Anchor.RIGHT,
                x = cell.valueRight,
                baseline = cell.baseline.toDouble(),
                role = ColourRole.Text,
                le = le,
                bold = RunBold.of(spec.style.mainBold, size.toInt()),
            )
            return Diff().apply { ops(run, drawn) }.lines
        }

        private fun isMain(op: DrawOp): Boolean =
            (op is DrawOp.Glyph && op.role == ColourRole.Text) ||
                (op is DrawOp.Box && op.role == ColourRole.Text)

        private fun band(
            spec: FieldSpec,
            ops: List<DrawOp>,
            band: Int,
            le: LayoutEnv,
        ): List<String> {
            if (spec.content is FieldContent.Unset) {
                return if (band == 0) emptyList() else listOf("the unset tile has the band $band")
            }
            val words = ((spec.content as FieldContent.Values).main as? MainText.Words)?.text
            val inHeader = spec.style.layout == Layout.HEADER
            val header = ops.filter { op ->
                when (op) {
                    is DrawOp.Icon -> true
                    is DrawOp.Line -> op.face == Face.LABEL && op.text != words
                    is DrawOp.Glyph -> inHeader && op.role == ColourRole.Secondary
                    is DrawOp.Box -> inHeader && op.role.isZone
                    else -> false
                }
            }
            val bottom = header.maxOf { ink(it, le).b }
            val mainTop = ops.filter { isMain(it) }.minOfOrNull { ink(it, le).t }
            val fits = mainTop == null || mainTop >= bottom
            return when {
                !fits && band != 0 -> listOf("band $band, but the main value starts at $mainTop")
                fits && band - bottom !in 0.0..<1.0 -> listOf("band $band, ink down to $bottom")
                else -> emptyList()
            }
        }

        private data class Ink(val l: Double, val t: Double, val r: Double, val b: Double)

        private fun ink(op: DrawOp, le: LayoutEnv): Ink = when (op) {
            // In its own face (a Narrow second value's), its outline half outside the ink.
            is DrawOp.Glyph -> {
                val box = le.metrics.text(op.face, op.size, op.ch.toString())
                val out = op.stroke / 2
                Ink(
                    op.x - box.inkLeft - out, op.baseline - box.ascent * op.scaleY - out,
                    op.x + box.inkRight + out, op.baseline + box.descent * op.scaleY + out,
                )
            }
            is DrawOp.Line -> {
                val box = le.metrics.text(op.face, op.size, op.text)
                Ink(
                    op.x - box.inkLeft, op.baseline - box.ascent,
                    op.x + box.inkRight, op.baseline + box.descent,
                )
            }
            is DrawOp.Box -> Ink(op.l, op.t, op.r, op.b)
            is DrawOp.Icon -> {
                val ink = checkNotNull(ICON_INK.of(op.id)) { "no drawing ${op.id}" }
                val k = op.box / 38
                // A Header drawing's legend makes it wider than its square (KE-141); a Baseline
                // drawing's marks end past it (KE-145).
                val marks = if (BASELINE_IDS.contains(op.id)) BASELINE_RIGHT else 38.0
                val wide = (ICON_INK.widthOf(op.id) ?: marks) * k
                Ink(op.x, op.y + ink.top * k, op.x + wide, op.y + ink.bottom * k)
            }
            is DrawOp.Poly -> around(op.pts, 0.0)
            is DrawOp.Arc -> (op.r + op.width / 2).let {
                Ink(op.cx - it, op.cy - it, op.cx + it, op.cy + it)
            }
            is DrawOp.Stroke -> around(op.pts, op.width / 2)
        }

        private fun around(pts: List<Double>, by: Double): Ink {
            val xs = pts.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = pts.filterIndexed { i, _ -> i % 2 == 1 }
            return Ink(xs.min() - by, ys.min() - by, xs.max() + by, ys.max() + by)
        }
    }
}
