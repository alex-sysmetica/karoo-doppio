package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shapes a field shows before its first frame (KE-198): grey, inside the cell, apart from each
 * other, and where the field then draws its icons, its name and its values. In every cell of the
 * Karoo and in every look that moves these parts.
 */
class WaitingPlanTest {
    private data class Look(val style: FieldStyle, val second: Boolean)

    private val looks: List<Look> = run {
        val base = FieldAssembler.style(StyleSettings(), AppSettings())
        val pairs = IconOrder.entries.map { base.copy(layout = Layout.BASELINE, iconOrder = it) } +
            Line.entries.map { base.copy(layout = Layout.HEADER, line = it) } +
            base.copy(layout = Layout.HEADER, line = Line.ABOVE, longNames = LongNames.WRAP)
        val sizes = pairs.flatMap { style ->
            SecondarySize.entries.map { style.copy(secondarySize = it.step) }
        }
        sizes.map { Look(it, second = true) } +
            Layout.entries.map { Look(base.copy(layout = it), second = false) }
    }

    /** The Karoo's cells, and cells it makes of them: a page of two rows, and lower rows. */
    private val cells: List<CellMetrics> = CellTableGen.all +
        listOf(ViewSize(478, 417, 96), ViewSize(238, 208, 50)).map {
            val view = ViewInfo(
                it.w, it.h, it.text, 60, 15, boundaries = true, Align.RIGHT, preview = false,
            )
            CellResolver.resolve(view, CellTableGen).metrics
        }

    private class ViewSize(val w: Int, val h: Int, val text: Int)

    @Test
    fun aPairHasSevenShapesAndASingleFour() = forEach { m, look, boxes ->
        // The icons, the name, and two digits a value.
        assertEquals("$m $look", if (look.second) 7 else 4, boxes.size)
    }

    @Test
    fun everyShapeIsTheTextColourThinnedOutOnWholePixels() = forEach { m, look, boxes ->
        for (b in boxes) {
            assertEquals("${m.key} $look", ColourRole.Text, b.role)
            assertTrue("${m.key} $look $b", b.alpha in 0.1..0.4)
            assertTrue("$b", listOf(b.l, b.t, b.r, b.b).all { it % 1.0 == 0.0 })
        }
    }

    /** The icons' tiles are rounder than the name's line and the digits. */
    @Test
    fun everyShapeHasRoundCorners() = forEach { m, look, boxes ->
        for (b in boxes) {
            val part = b.radius / minOf(b.r - b.l, b.b - b.t)
            assertEquals("${m.key} $look $b", if (b.isTile) 0.25 else 0.15, part, 1e-9)
        }
    }

    @Test
    fun everyShapeIsInsideTheCardAndClearOfItsCorners() = forEach { m, look, boxes ->
        val border = FieldTokensGen.page.borderWidth
        val r = FieldTokensGen.page.cornerRadius.toDouble()
        for (b in boxes) for (x in listOf(b.l, b.r)) for (y in listOf(b.t, b.b)) {
            val dx = x - x.coerceIn(r, m.w - r)
            val dy = y - y.coerceIn(r, m.h - r)
            assertTrue("${m.key} $look $b", hypot(dx, dy) <= r - border)
        }
    }

    @Test
    fun noTwoShapesTouch() = forEach { m, look, boxes ->
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i]
            val b = boxes[j]
            val apart = a.r < b.l || b.r < a.l || a.b < b.t || b.b < a.t
            assertTrue("${m.key} $look: $a and $b", apart)
        }
    }

    /**
     * In a row that gets lower the band keeps its size: it has the whole header and nothing of
     * the main value. Only half-width cells have none, where their main digits reach up beside
     * the second icon.
     */
    @Test
    fun theBandHoldsTheHeaderAndNoMoreThanIt() = forEach { m, look, boxes ->
        val band = WaitingPlan.of(m, look.style, look.second, FieldTokensGen).headerBandPx
        val at = "${m.key} $look: $band"
        val main = boxes.filter { it.alpha == MAIN && !it.isTile }
        if (band == 0) {
            assertTrue(at, m.w <= 238 && look.style.layout == Layout.HEADER && look.second)
            assertTrue(at, main.minOf { it.t } < boxes.filter { it.isTile }.maxOf { it.b })
            return@forEach
        }
        assertTrue(at, band <= main.minOf { it.t })
        for (b in boxes - main.toSet()) {
            val inHeader = look.style.layout == Layout.HEADER || b.isTile || b.isLine
            if (inHeader) assertTrue("$at $b", b.b <= band)
        }
    }

    /**
     * Against the plan the engine then makes, with the Karoo's recorded measurements. A few px
     * are free: the engine moves its rows by the texts, which these shapes do not know. A look
     * at a size that was not recorded is left out.
     */
    @Test
    fun theShapesStandWhereTheFieldDrawsItsParts() {
        val engine = FieldFixtures.engine()
        var compared = 0
        forEach { m, look, boxes ->
            val cell = engine.cell(ResolvedCell(m, exact = !m.derived, note = null))
            val spec = FieldSpec(cell, content(look.second), look.style, FieldEnv(false))
            val plan = try {
                engine.plan(spec)
            } catch (_: MetricsMiss) {
                return@forEach
            }
            compared++
            compare("${m.key} ${m.h} $look", m, plan, boxes)
            val band = WaitingPlan.of(m, look.style, look.second, FieldTokensGen).headerBandPx
            if (band > 0 && plan.headerBandPx > 0) {
                val at = "${m.key} ${m.h} $look"
                assertEquals(at, plan.headerBandPx.toDouble(), band.toDouble(), 6.0)
            }
        }
        assertTrue("$compared", compared > 0.95 * cells.size * looks.size)
    }

    private fun compare(at: String, m: CellMetrics, plan: FieldPlan, boxes: List<DrawOp.Box>) {
        val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
        for (second in listOf(false, true)) {
            val icon = icons.singleOrNull { (it.role == ColourRole.Secondary) == second }
            val tile = boxes.singleOrNull { it.isTile && (it.alpha != MAIN) == second }
            assertEquals(at, icon == null, tile == null)
            if (icon == null || tile == null) continue
            assertEquals(at, icon.x + icon.box / 2, (tile.l + tile.r) / 2, 5.0)
            assertEquals(at, icon.y + icon.box / 2, (tile.t + tile.b) / 2, 5.0)
        }

        val name = plan.ops.filterIsInstance<DrawOp.Line>().single()
        val line = boxes.single { it.isLine }
        assertEquals(at, name.baseline - m.caps / 2.0, (line.t + line.b) / 2, 5.0)

        val digitHeight = FieldTokensGen.type.number.digitHeight
        val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>()
        for ((role, drawn) in glyphs.groupBy { it.role }) {
            val main = role == ColourRole.Text
            val digit = boxes.first { !it.isTile && !it.isLine && (it.alpha == MAIN) == main }
            assertEquals(at, drawn.first().baseline, digit.b, 7.0)
            assertEquals(at, digitHeight * drawn.first().size, digit.b - digit.t, 11.0)
        }
    }

    private fun content(second: Boolean): FieldContent.Values {
        val speed = ValueTableGen.rows.first { it.id == ValueIds.SPEED }
        val average = ValueTableGen.rows.first { it.id == ValueIds.AVERAGE_SPEED }
        return FieldContent.Values(
            name = FieldName("SPEED", emptyList()),
            icons = speed.icons,
            main = MainText.Text("28", live = true),
            second = Second.Text("26", average.secondIcon, live = true).takeIf { second },
        )
    }

    /** The shapes by their form: an icon is a square, the name lies, a digit stands. */
    private val DrawOp.Box.isTile get() = r - l == b - t
    private val DrawOp.Box.isLine get() = r - l > b - t

    private fun forEach(check: (CellMetrics, Look, List<DrawOp.Box>) -> Unit) {
        for (m in cells) for (look in looks) {
            val plan = WaitingPlan.of(m, look.style, look.second, FieldTokensGen)
            assertEquals(m.w to m.h, plan.w to plan.h)
            check(m, look, plan.ops.map { it as DrawOp.Box })
        }
    }
    private companion object {
        /** How much of the text colour the main value's shapes have. */
        const val MAIN = 0.24
    }
}
