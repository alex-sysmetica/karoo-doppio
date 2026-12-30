package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tap icon on a layer of its own (KE-216): in a row that gets lower than its frame it keeps its
 * middle under the first icon, and meets nothing.
 */
class TapLayerTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private val pair = FieldContent.Values(
        name = FieldName("SPEED", emptyList()),
        icons = listOf(IconIds.SPEED),
        main = MainText.Text("28.4", live = true),
        second = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true),
    )

    private val zones = pair.copy(
        bar = ZoneBar(ZoneKind.HR, 5, ZoneSpot(3, 5), average = ZoneSpot(2, 5)),
        nameProbe = NameProbe("245", "198"),
        widest = "0000",
    )

    private fun plan(
        cell: String,
        layout: Layout,
        icon: TapIcon?,
        content: FieldContent = pair,
    ): FieldPlan = engine.plan(
        FieldSpec(
            engine.cell(cell), content, baselineStyle.copy(layout = layout),
            FieldEnv(cardsOff = false), icon,
        ),
    )

    private val icons = listOf(TapMark.BELL, TapMark.CAMERA, TapMark.VIDEO)
        .flatMap { id -> TapSign.entries.map { TapIcon(id, sign = it) } }

    private fun everyPlan(check: (at: String, plan: FieldPlan) -> Unit) {
        for (cell in CellTableGen.all) for (layout in Layout.entries) for (icon in icons) {
            check("${cell.key} $layout ${icon.id.value} ${icon.sign}", plan(cell.key, layout, icon))
        }
    }

    @Test
    fun theTwoPicturesTogetherAreThePlan() {
        var layers = 0
        everyPlan { at, plan ->
            val layer = TapLayer.of(plan)
            // A plan that never splits gets lower as one, its first icon too.
            assertEquals(at, plan.headerBandPx > 0, layer != null)
            if (layer != null) {
                layers++
                assertEquals(at, plan.ops, layer.rest.ops + layer.column.ops)
                assertEquals(at, plan, layer.rest.copy(ops = plan.ops))
                assertEquals(at, plan.h, layer.column.h)
                assertTrue(at, layer.column.w < plan.w)
                assertTrue(at, layer.topPx in 1..plan.headerBandPx)
            }
        }
        assertTrue("$layers", layers > 0)
    }

    /** Centred in its picture, which starts at the field's edge: so it keeps its middle. */
    @Test
    fun itsMiddleIsTheFirstIcons() = everyPlan { at, plan ->
        val layer = TapLayer.of(plan) ?: return@everyPlan
        val first = layer.rest.ops.first { it is DrawOp.Icon } as DrawOp.Icon
        assertEquals(at, first.x + first.box / 2, layer.column.w / 2.0, 0.5)
    }

    /**
     * Rows as low as the Karoo makes them while it navigates, and lower. The body gets smaller
     * toward the bottom right corner, the icon toward its own middle.
     */
    @Test
    fun inALowerRowItMeetsNoNumber() = everyPlan { at, plan ->
        val layer = TapLayer.of(plan) ?: return@everyPlan
        for (share in listOf(1.0, 0.95, 0.87, 0.8)) {
            val h = plan.h * share
            val body = (h - plan.headerBandPx) / (plan.h - plan.headerBandPx)
            val own = (h - layer.topPx) / (plan.h - layer.topPx)
            val icon = layer.column.ops.first() as DrawOp.Icon
            val scale = icon.box / ICON_UNITS
            val middle = layer.column.w / 2.0
            val half = icon.box / 2 * own
            val top = h - (plan.h - icon.y - TapMark.HIGHEST * scale) * own
            val bottom = h - (plan.h - icon.y - TapMark.LOWEST * scale) * own
            assertTrue("$at $share: under the header", top >= layer.topPx - 1e-9)
            for (op in layer.rest.ops.filterIsInstance<DrawOp.Glyph>()) {
                val box = FakeMetrics.text(op.face, op.size, op.ch.toString())
                val left = plan.w - (plan.w - op.x) * body
                val inkTop = h - (plan.h - op.baseline + box.ascent * op.scaleY) * body
                val inkBottom = h - (plan.h - op.baseline) * body
                val apart = left >= middle + half || inkTop >= bottom || inkBottom <= top
                assertTrue("$at $share: '${op.ch}'", apart)
            }
        }
    }

    /** Beside a bar of the rider's zones the icon is in the header, which keeps its size. */
    @Test
    fun anIconInTheHeaderNeedsNoLayer() {
        for (cell in CellTableGen.all) {
            val plan = plan(cell.key, Layout.BASELINE, TapIcon(TapMark.VIDEO), zones)
            assertTrue(cell.key, plan.ops.any { it is DrawOp.Icon && it.id == TapMark.VIDEO })
            assertNull(cell.key, TapLayer.of(plan))
        }
    }

    @Test
    fun aFieldWithoutATapIconHasNone() {
        for (cell in CellTableGen.all) assertNull(TapLayer.of(plan(cell.key, Layout.HEADER, null)))
        assertNotNull(TapLayer.of(plan("238x126", Layout.BASELINE, TapIcon(TapMark.BELL))))
    }
}
