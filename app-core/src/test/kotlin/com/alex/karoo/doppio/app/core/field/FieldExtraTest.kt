package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.GearLadder
import com.alex.karoo.doppio.app.core.field.layout.PairRoom
import com.alex.karoo.doppio.app.core.field.layout.WindDial
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two example fields of the introduction: the wind dial and the gear ladder beside a Baseline
 * pair, over [FakeMetrics]. The recorded wind dials are in [PlanParityTest]; [FitParityTest]
 * holds the fit of their pairs. The gear ladder has no recorded line: the prototype's drawing is
 * its oracle, worked out here on its own, never by the code under test.
 */
class FieldExtraTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private val dial = FieldExtra.WindDial(200.0)
    private val ladder = FieldExtra.GearLadder(cogs = 12, current = 6, mainPx = 60)

    private val wind = FieldContent.Values(
        name = FieldName("WIND", emptyList()),
        icons = listOf(IconIds.WIND),
        main = MainText.Text("18", live = true),
        second = Second.Text("-2", IconIds.WIND, live = true),
    )
    private val gears = FieldContent.Values(
        name = FieldName("GEAR RATIO", emptyList()),
        icons = emptyList(),
        main = MainText.Text("2.94", live = true),
        second = Second.Text("17", icon = null, live = true),
    )

    /** So wide that no extra has room beside it. */
    private val wide = FieldContent.Values(
        name = FieldName("WIND", emptyList()),
        icons = listOf(IconIds.WIND),
        main = MainText.Text("88:88:88", live = true),
        second = Second.Text("88:88:88", IconIds.WIND, live = true),
    )

    private fun spec(
        content: FieldContent,
        extra: FieldExtra,
        style: FieldStyle = baselineStyle,
        cell: String = "238x126",
    ) = FieldSpec(engine.cell(cell), content, style, FieldEnv(cardsOff = false, extra = extra))

    /** The pair as the extra's layout object plans it. */
    private fun room(spec: FieldSpec): PairRoom = when (val extra = spec.env.extra) {
        is FieldExtra.WindDial -> room(spec, WindDial)
        is FieldExtra.GearLadder -> room(spec, GearLadder, extra.mainPx)
        null -> error("no extra in $spec")
    }

    private fun room(spec: FieldSpec, layout: FieldLayout, mainPx: Int? = null): PairRoom =
        BaselineLayout.planPair(engine.placed(spec, layout), engine.envFor(spec.style), mainPx)

    // The gear ladder.

    /** One bar as the prototype draws it: a rectangle with round corners and its colour. */
    private data class Bar(
        val x: Double,
        val y: Double,
        val w: Double,
        val h: Double,
        val rx: Double,
        val inUse: Boolean,
    )

    /**
     * The prototype's ladder: the room from 14 px to 8 px before the values, at most 9 px a cog,
     * none under 40 px. Bars 72 % of their step wide, the biggest 95 % of the digits tall, the
     * smallest 20 % of that, their bottoms on [baseline] (120 in its fixed box).
     */
    private fun prototype(
        cogs: Int,
        cur: Int,
        m: Int,
        freeR: Double,
        baseline: Double = 120.0,
    ): List<Bar> {
        val dh = m * 0.723
        val room = min(freeR - 8 - 14, 9.0 * cogs)
        val top = 0.95 * dh
        if (room < 40) return emptyList()
        val step = room / cogs
        val bw = step * 0.72
        return (0 until cogs).map { i ->
            val bh = top * (1 - 0.8 * i / (cogs - 1))
            Bar(14 + i * step, baseline - bh, bw, bh, 1.5, i == cur)
        }
    }

    private fun bars(ops: List<DrawOp>): List<Bar> = ops.map {
        val box = it as DrawOp.Box
        val inUse = when (box.role) {
            ColourRole.MainIcon -> true
            ColourRole.DialTrack -> false
            else -> error("a bar in ${box.role}")
        }
        Bar(box.l, box.t, box.r - box.l, box.b - box.t, box.radius, inUse)
    }

    /** The prototype prints one decimal: 0.05 px. */
    private fun assertBars(expected: List<Bar>, actual: List<Bar>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEachIndexed { i, (e, a) ->
            val near = listOf(e.x to a.x, e.y to a.y, e.w to a.w, e.h to a.h, e.rx to a.rx)
                .all { (x, y) -> abs(x - y) <= BAR_PX }
            assertTrue("bar $i: expected $e, was $a", near && e.inUse == a.inUse)
        }
    }

    /** At most 9 px a cog, less where the values leave less, none under 40 px. */
    @Test
    fun theLadderIsThePrototypes() {
        assertEquals(0.723, FieldTokensGen.type.number.digitHeight, 0.0)
        // 9 px a cog; between 40 and 108 px of room; exactly 40; under 40.
        val drawn = mapOf(150.0 to 12, 100.0 to 12, 62.0 to 12, 61.9 to 0, 60.0 to 0)
        for ((valuesLeft, count) in drawn) {
            val expected = prototype(cogs = 12, cur = 6, m = 60, freeR = valuesLeft)
            val actual = GearLadder.bars(
                cogs = 12,
                current = 6,
                mainPx = 60,
                valuesLeft = valuesLeft,
                digitHeight = FieldTokensGen.type.number.digitHeight,
                baseline = 120.0,
            )
            assertEquals("valuesLeft $valuesLeft", count, actual.size)
            assertBars(expected, bars(actual))
        }
        val full = bars(GearLadder.bars(12, 6, 60, 150.0, 0.723, 120.0))
        assertEquals(listOf(6), full.indices.filter { full[it].inUse })
        assertEquals(14.0 + 11 * 9.0 + 0.72 * 9.0, full.last().x + full.last().w, BAR_PX)
    }

    /** The main at 60 px, the second value at its fitted size, the bars after the pair's ops. */
    @Test
    fun theExampleHasItsLadder() {
        val spec = spec(gears, ladder)
        val room = room(spec)
        val plan = engine.plan(spec)
        assertEquals(60, plan.fit.main)
        assertEquals(room.plan.fit, plan.fit)
        assertEquals(room.plan.ops, plan.ops.take(room.extraAt))
        val baseline = spec.cell.baseline.toDouble()
        val expected = prototype(cogs = 12, cur = 6, m = 60, room.valuesLeft, baseline)
        assertEquals(12, expected.size)
        assertBars(expected, bars(plan.ops.drop(room.extraAt)))
    }

    // The wind dial.

    /**
     * The kit's wind arrow, in its own terms: angles in radians from 12 o'clock, turned into a
     * canvas's from 3 o'clock, then into degrees.
     */
    private fun kitDial(spec: FieldSpec, room: PairRoom, arrow: Double): List<DrawOp> {
        val cell = spec.cell
        val dh = room.main * 0.723
        val d = min(0.8 * dh, room.freeRight - cell.m.iconLeft - 4)
        if (d < 26) return emptyList()
        val sw = max(3.0, 0.15 * d)
        val r = d / 2 - sw / 2
        val cx = cell.m.iconLeft + 4 + d / 2
        val cy = cell.baseline - dh / 2
        val from = ((arrow + 180) % 360) * PI / 180
        val ang = from - PI / 2
        val r0 = r - sw / 2 - 0.06 * d
        val r1 = r + sw / 2 + 0.02 * d
        val needle = listOf(
            cx + r0 * cos(ang), cy + r0 * sin(ang), cx + r1 * cos(ang), cy + r1 * sin(ang),
        )
        val k = 0.13 * d
        val deg = 180 / PI
        return listOf(
            DrawOp.Arc(cx, cy, r, 0.0, 360.0, sw, ColourRole.DialTrack),
            DrawOp.Arc(cx, cy, r, (ang - 0.5) * deg, 1.0 * deg, sw, ColourRole.MainIcon),
            DrawOp.Stroke(needle, 0.16 * d, ColourRole.Cell),
            DrawOp.Stroke(needle, 0.075 * d, ColourRole.Text),
            DrawOp.Stroke(
                listOf(cx - k, cy + k * 0.55, cx, cy - k * 0.45, cx + k, cy + k * 0.55),
                0.07 * d,
                ColourRole.Text,
            ),
        )
    }

    /** Five ops after the pair's, from any side, the angles never wrapped into a range. */
    @Test
    fun theDialIsTheKits() {
        for (arrow in listOf(200.0, 0.0, 90.0, 180.0, 350.0, -30.0)) {
            val spec = spec(wind, FieldExtra.WindDial(arrow))
            val room = room(spec)
            val expected = kitDial(spec, room, arrow)
            assertEquals(5, expected.size)
            val diff = Diff().apply { ops(room.plan.ops + expected, engine.plan(spec).ops) }
            assertEquals("arrow $arrow", emptyList<String>(), diff.lines)
        }
        // The band of the example starts near -98.65°, as the plans' angles are written.
        val band = engine.plan(spec(wind, dial)).ops.filterIsInstance<DrawOp.Arc>()[1]
        assertEquals(-98.648, band.startDeg, 0.001)
        assertEquals(57.296, band.sweepDeg, 0.001)
    }

    // Both in every style.

    /** Line × Side × Main size, each at every Secondary size and in both Secondary fonts. */
    private val headerStyles = Line.entries.flatMap { line ->
        Side.entries.flatMap { side ->
            MainSize.entries.map { size ->
                val header = baselineStyle.copy(layout = Layout.HEADER, mainSize = size)
                header.copy(line = line, side = side)
            }
        }
    }.flatMap { header ->
        SecondarySize.entries.flatMap { step ->
            SecondaryFont.entries.map { font ->
                header.copy(secondarySize = step.step, secondaryFont = font)
            }
        }
    }

    /**
     * Both stay a Baseline pair when the rider picked Header: the same ops and the same fit, at
     * every Secondary size and in both Secondary fonts (a Header preset picks the narrow one).
     * At Secondary size Default the extra is drawn in every one of them.
     */
    @Test
    fun bothExtrasLookTheSameUnderHeader() {
        for ((content, extra) in listOf(wind to dial, gears to ladder)) {
            for (header in headerStyles) {
                val baseline = header.copy(
                    layout = Layout.BASELINE, line = Line.BELOW, side = Side.LEFT,
                )
                val expected = engine.plan(spec(content, extra, baseline))
                val actual = engine.plan(spec(content, extra, header))
                if (header.secondarySize == SecondarySize.DEFAULT.step) {
                    val pair = room(spec(content, extra, baseline)).plan.ops
                    assertTrue("$extra, $header: no extra", expected.ops.size > pair.size)
                }
                assertEquals("$extra, $header", expected.ops, actual.ops)
                assertEquals("$extra, $header", expected.fit, actual.fit)
            }
        }
    }

    // Without room.

    /** 0.8 of the digits of a 44 px main are 25.4 px: no dial. Of a 45 px main, 26.0 px. */
    @Test
    fun theDialNeedsTwentySixPx() {
        for ((size, dialOps) in listOf(44 to 0, 45 to 5)) {
            val row = engine.cell("238x126").m.copy(valueSize = size)
            val cell = engine.cell(ResolvedCell(row, exact = false, note = "by hand"))
            val spec = FieldSpec(cell, wind, baselineStyle, FieldEnv(false, extra = dial))
            val room = room(spec)
            assertEquals(size, room.main)
            assertEquals("main $size", dialOps, engine.plan(spec).ops.size - room.plan.ops.size)
        }
    }

    /**
     * Beside a wider main the pair's room sets the dial's size, not the digits: it ends 4 px
     * before the ink of the leftmost value, never at the values' advance boxes.
     */
    @Test
    fun theDialEndsWhereThePairsRoomEnds() {
        val wider = FieldContent.Values(
            name = FieldName("WIND", emptyList()),
            icons = listOf(IconIds.WIND),
            main = MainText.Text("188", live = true),
            second = Second.Text("-2", IconIds.WIND, live = true),
        )
        val spec = spec(wider, dial)
        val room = room(spec)
        val left = spec.cell.m.iconLeft + 4.0
        val d = room.freeRight - left
        assertTrue("dial $d px", d >= 26 && d < 0.8 * 0.723 * room.main - 1)
        // The advance boxes would give the dial another size, or none.
        assertTrue("valuesLeft ${room.valuesLeft}", abs(room.valuesLeft - left - d) > 1)
        val expected = kitDial(spec, room, dial.deg)
        assertEquals(5, expected.size)
        val diff = Diff().apply { ops(room.plan.ops + expected, engine.plan(spec).ops) }
        assertEquals(emptyList<String>(), diff.lines)
    }

    /** The dial under 26 px and the ladder under 40 px are left out, in both styles. */
    @Test
    fun aPairWithoutRoomHasNoExtra() {
        for (layout in Layout.entries) {
            val style = baselineStyle.copy(layout = layout)
            val windy = spec(wide, dial, style)
            val windRoom = room(windy)
            val d = min(
                0.8 * 0.723 * windRoom.main,
                windRoom.freeRight - windy.cell.m.iconLeft - 4,
            )
            assertTrue("dial $d px", d < 26)
            assertEquals(windRoom.plan.ops, engine.plan(windy).ops)

            val geared = spec(wide, ladder, style)
            val gearRoom = room(geared)
            assertTrue("room ${gearRoom.valuesLeft - 22}", gearRoom.valuesLeft - 22 < 40)
            assertEquals(gearRoom.plan.ops, engine.plan(geared).ops)
        }
    }

    private companion object {
        /** How close a bar comes to the prototype's, in px. */
        const val BAR_PX = 0.05
    }
}
