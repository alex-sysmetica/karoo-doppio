package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Header counts its gaps on rows painted with the outline: the main's probe with Bold main
 * value's, the second value's with Bold second value's, each at its own size. A zone chip is no
 * glyph and is never probed with one. Over [BoxRowsMetrics], below and above the name, Wrap too.
 */
class HeaderProbeBoldTest {
    @Test
    fun eachProbeHasItsValuesOutline() {
        for ((mainBold, secondBold) in listOf(3 to 3, 1 to 3, 3 to 0, 0 to 2)) {
            val metrics = BoxRowsMetrics()
            plans(metrics, listOf(text, held), mainBold, secondBold)
            val values = metrics.probes.filter { it.key is RowKey.Value }
            assertTrue(values.any { (it.key as RowKey.Value).grey })
            assertTrue(values.any { !(it.key as RowKey.Value).grey })
            for (probe in values) {
                val key = probe.key as RowKey.Value
                val step = if (key.grey) secondBold else mainBold
                val stroke = BoldStroke.stroke(step, key.sizePx)
                assertEquals("$mainBold/$secondBold: $key", stroke, key.stroke, 0.0)
                for (glyph in probe.ops.filterIsInstance<DrawOp.Glyph>()) {
                    assertEquals("$key: $glyph", stroke, glyph.stroke, 0.0)
                }
            }
        }
    }

    @Test
    fun aChipIsNeverProbedWithAnOutline() {
        val metrics = BoxRowsMetrics()
        plans(metrics, listOf(zone, chipHeld), 0, 3)
        val grey = metrics.probes.map { it.key }.filterIsInstance<RowKey.Value>()
            .filter { it.grey }
        assertEquals(emptyList<RowKey.Value>(), grey.filter { it.stroke != 0.0 })
    }

    /** At Off every probe is the unstroked one, to the bit: the recorded keys still match. */
    @Test
    fun offProbesHaveNoOutline() {
        val metrics = BoxRowsMetrics()
        plans(metrics, listOf(text, held, zone), 0, 0)
        val keys = metrics.probes.map { it.key }.filterIsInstance<RowKey.Value>()
        assertTrue(keys.isNotEmpty())
        for (key in keys) assertEquals("$key", 0L, key.stroke.toRawBits())
    }

    /** The outline reaches the fit through the rows: some Header fit moves with it. */
    @Test
    fun theStrokedRowsMoveSomeFit() {
        val off = plans(BoxRowsMetrics(), listOf(text), 0, 0).map { it.fit }
        val bold = plans(BoxRowsMetrics(), listOf(text), 3, 3).map { it.fit }
        assertEquals(off.size, bold.size)
        assertTrue(off.indices.any { off[it] != bold[it] })
    }

    /** A glyph's rows grow by half its outline, squeezed as it is, above and below. */
    @Test
    fun boxRowsFollowTheOutline() {
        val metrics = BoxRowsMetrics()
        // FakeMetrics: 0.7 × 40 = 28 up, 0.1 × 40 = 4 down.
        fun rows(stroke: Double, scaleY: Double): RowSpan {
            val glyph =
                DrawOp.Glyph('8', 50.0, 60.0, 40.0, ColourRole.Text, scaleY, stroke = stroke)
            return metrics.rows(RowProbe(listOf(glyph), 100, 80, 60, anyKey))
        }
        assertEquals(RowSpan(-28, 3), rows(0.0, 1.0))
        assertEquals(RowSpan(-30, 5), rows(4.0, 1.0))
        // 28 × 0.5 + 4 × 0.5 / 2 = 15 up, 4 × 0.5 + 1 = 3 down.
        assertEquals(RowSpan(-15, 2), rows(4.0, 0.5))
        assertEquals(RowSpan(-60, -60), metrics.rows(RowProbe(emptyList(), 100, 80, 60, anyKey)))
    }

    private fun plans(
        metrics: BoxRowsMetrics,
        contents: List<FieldContent>,
        mainBold: Int,
        secondBold: Int,
    ): List<FieldPlan> {
        val engine = FieldFixtures.engine(metrics)
        val header = baselineStyle.copy(layout = Layout.HEADER, side = Side.RIGHT)
        val styles = listOf(
            header,
            header.copy(line = Line.ABOVE),
            header.copy(longNames = LongNames.WRAP),
            header.copy(secondaryFont = SecondaryFont.NARROW),
        ).map { it.copy(mainBold = mainBold, secondBold = secondBold) }
        return CellTableGen.all.flatMap { m ->
            val cell = engine.cell(m.key)
            styles.flatMap { style ->
                contents.map { engine.plan(FieldSpec(cell, it, style, FieldEnv(false))) }
            }
        }
    }

    private companion object {
        val anyKey = RowKey.Label("", Face.LABEL, 0.0, 0.0, 0.0)

        fun pair(second: Second?) = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = MainText.Text("27.8", live = true),
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        val second = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
        val chip = Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true)
        val text = pair(second)
        val held = pair(Second.Held(second))
        val zone = pair(chip)
        val chipHeld = pair(Second.Held(chip))
    }
}
