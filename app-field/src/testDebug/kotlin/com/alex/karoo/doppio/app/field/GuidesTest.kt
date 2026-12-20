package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidesTest {
    /** Ink as a box from the op alone: caps 0.7 of the size tall, glyphs 0.46 wide. */
    private val ink = object : InkMeasure {
        override fun line(op: DrawOp.Line): Ink? = if (op.text.isBlank()) {
            null
        } else {
            val right = op.x + op.text.length * op.size * 0.5
            Ink(op.x, op.baseline - op.size * 0.7, right, op.baseline)
        }

        override fun glyph(op: DrawOp.Glyph): Ink? = if (op.ch == ' ') {
            null
        } else {
            Ink(op.x, op.baseline - op.size * 0.7 * op.scaleY, op.x + op.size * 0.46, op.baseline)
        }
    }

    private val fit = FitInfo(
        main = 94, second = 47, secondText = "21.5", step = 0, stepDown = 0, name = "SPEED",
        nameSize = 33.0, sameSize = null, cellExact = true, secondBaseline = 138.0,
        labelTop = 11.0, iconY = 10.0,
    )

    private fun glyph(
        ch: Char,
        x: Double,
        size: Double,
        role: ColourRole,
        baseline: Double = 138.0,
    ) = DrawOp.Glyph(ch, x, baseline, size, role)

    private fun plan(ops: List<DrawOp>, band: Int = 0) = FieldPlan(238, 148, ops, fit, band)

    private val cell = requireNotNull(CellTableGen.byKey("238x148"))

    @Test
    fun theCellGivesItsEdgeAndMargins() {
        // 238x148: icons from column 8, ink to column 228 (inset 9), caps tops 26 for one line
        // and 11, 41 for two, digits down to row 138.
        val set = Guides.of(plan(emptyList(), band = 52), cell, ink)
        assertEquals(listOf(GuideBox(GuideKind.EDGE, 0.0, 0.0, 238.0, 148.0)), set.boxes)
        val down = set.lines.filter { !it.across }.map { it.at }
        assertEquals(listOf(8.0, 228.0), down)
        val across = set.lines.filter { it.across && it.kind == GuideKind.MARGIN }.map { it.at }
        assertEquals(listOf(11.0, 26.0, 41.0, 138.0), across)
        assertEquals(listOf(52.0), set.lines.filter { it.kind == GuideKind.BAND }.map { it.at })
    }

    @Test
    fun noCellNoMarginsAndNoBandAtZero() {
        val set = Guides.of(plan(emptyList()), null, ink)
        assertTrue(set.lines.isEmpty())
    }

    @Test
    fun eachRunOfValueGlyphsIsOneBoxTheLargestTheMain() {
        val ops = listOf(
            glyph('2', 40.0, 47.0, ColourRole.Secondary),
            glyph('1', 61.6, 47.0, ColourRole.Secondary),
            glyph('2', 120.0, 94.0, ColourRole.Text),
            glyph('7', 163.2, 94.0, ColourRole.Text),
            glyph(' ', 200.0, 94.0, ColourRole.Text),
        )
        val boxes = Guides.of(plan(ops), cell, ink).boxes.filter { it.kind != GuideKind.EDGE }
        val second = GuideBox(GuideKind.SECOND, 40.0, 138.0 - 47 * 0.7, 61.6 + 47 * 0.46, 138.0)
        val main = GuideBox(GuideKind.MAIN, 120.0, 138.0 - 94 * 0.7, 163.2 + 94 * 0.46, 138.0)
        assertEquals(listOf(second, main), boxes)
    }

    @Test
    fun aSecondValueAloneIsTheSecondAndTheMainsWordsAreTheMain() {
        val ops = listOf(
            DrawOp.Line("SPEED", 100.0, 40.0, 33.0, Face.LABEL, ColourRole.Text),
            glyph('2', 10.0, 47.0, ColourRole.Secondary, baseline = 80.0),
            glyph('1', 31.6, 47.0, ColourRole.Secondary, baseline = 80.0),
            DrawOp.Line("Searching...", 60.0, 138.0, 40.0, Face.LABEL, ColourRole.Text),
            DrawOp.Line("Z3", 150.0, 120.0, 30.0, Face.CHIP, ColourRole.Text, outline = 2.0),
        )
        val kinds = Guides.of(plan(ops), null, ink).boxes.drop(1).map { it.kind }
        val expected = listOf(GuideKind.SECOND, GuideKind.NAME, GuideKind.MAIN, GuideKind.SECOND)
        assertEquals(expected, kinds)
    }

    @Test
    fun theSecondIconIsAlignedOnItsValuesCentreAndShowsItsIdealPlaceWhenNot() {
        // Digits 28 px tall, 52 to 80: the centre is 66. No shape: the box's edges, 0 and 38.
        val digits = listOf(
            glyph('2', 40.0, 40.0, ColourRole.Secondary, baseline = 80.0),
            glyph('1', 58.4, 40.0, ColourRole.Secondary, baseline = 80.0),
            glyph('2', 120.0, 94.0, ColourRole.Text),
        )
        fun icon(y: Double) = DrawOp.Icon(IconIds.SPEED, 8.0, y, 38.0, ColourRole.Secondary)
        val shape = { _: IconId -> null }
        fun lines(y: Double) = Guides.alignment(plan(digits + icon(y)), null, shape, ink).lines

        val on = lines(66.0 - 19)
        assertEquals(
            listOf(
                GuideLine(GuideKind.ALIGNED, true, 66.0),
                GuideLine(GuideKind.ALIGNED, true, 47.0, dashed = true),
                GuideLine(GuideKind.ALIGNED, true, 84.0, dashed = true),
            ),
            on,
        )
        val off = lines(69.0 - 19)
        assertEquals(
            listOf(
                GuideLine(GuideKind.NOT_ALIGNED, true, 69.0),
                GuideLine(GuideKind.NOT_ALIGNED, true, 50.0, dashed = true),
                GuideLine(GuideKind.NOT_ALIGNED, true, 87.0, dashed = true),
                GuideLine(GuideKind.IDEAL, true, 66.0),
                GuideLine(GuideKind.IDEAL, true, 47.0, dashed = true),
                GuideLine(GuideKind.IDEAL, true, 84.0, dashed = true),
            ),
            off,
        )
    }

    /** Baseline's icons belong [drop][Guides.alignment] px under the name in a one-line cell. */
    @Test
    fun anIconIsAlignedWhereTheDropPutsIt() {
        val cell = checkNotNull(CellTableGen.byKey("478x168"))
        val name = DrawOp.Line("SPEED", 400.0, 38.0, 36.0, Face.LABEL, ColourRole.Name)
        val centre = name.baseline - cell.caps / 2.0 + cell.iconDy
        fun kinds(y: Double, drop: Double) = Guides.alignment(
            plan(listOf(DrawOp.Icon(IconIds.SPEED, 5.0, y - 19, 38.0, ColourRole.MainIcon), name)),
            cell, { null }, ink, baseline = true, drop = drop,
        ).lines.map { it.kind }
        assertEquals(listOf(GuideKind.ALIGNED), kinds(centre, drop = 0.0))
        assertEquals(listOf(GuideKind.ALIGNED), kinds(centre + 2, drop = 2.0))
        val off = listOf(GuideKind.NOT_ALIGNED, GuideKind.IDEAL)
        assertEquals(off, kinds(centre + 2, drop = 0.0))
        assertEquals(off, kinds(centre, drop = 2.0))
    }

    @Test
    fun aStrokeGrowsTheInkByHalfItsWidthAndTheSqueeze() {
        val plain = Ink(10.0, 20.0, 40.0, 60.0)
        assertEquals(Ink(8.0, 18.0, 42.0, 62.0), plain.stroked(4.0, 1.0))
        assertEquals(Ink(8.0, 18.4, 42.0, 61.6), plain.stroked(4.0, 0.8))
        assertEquals(plain, plain.stroked(0.0, 0.8))

        // A run's box is the union of its stroked glyphs.
        val stroked = object : InkMeasure by ink {
            override fun glyph(op: DrawOp.Glyph) = ink.glyph(op)?.stroked(op.stroke, op.scaleY)
        }
        val ops = listOf(
            DrawOp.Glyph('2', 40.0, 80.0, 40.0, ColourRole.Text, 0.8, stroke = 1.2),
            DrawOp.Glyph('1', 58.4, 80.0, 40.0, ColourRole.Text, 0.8, stroke = 1.2),
        )
        val main = Guides.of(plan(ops), null, stroked).boxes.single { it.kind == GuideKind.MAIN }
        val down = 1.2 * 0.8 / 2
        val t = 80.0 - 40 * 0.7 * 0.8 - down
        val r = 58.4 + 40 * 0.46 + 0.6
        assertEquals(GuideBox(GuideKind.MAIN, 40.0 - 0.6, t, r, 80.0 + down), main)
    }

    @Test
    fun aNewRoleStartsANewRun() {
        val ops = listOf(
            glyph('4', 10.0, 40.0, ColourRole.Text),
            glyph('5', 28.4, 40.0, ColourRole.Secondary),
        )
        val kinds = Guides.of(plan(ops), null, ink).boxes.drop(1).map { it.kind }
        assertEquals(listOf(GuideKind.MAIN, GuideKind.SECOND), kinds)
    }

    @Test
    fun aRunEndsAtANewBaseline() {
        val ops = listOf(
            glyph('4', 10.0, 40.0, ColourRole.Text, baseline = 60.0),
            glyph('5', 10.0, 40.0, ColourRole.Text, baseline = 120.0),
        )
        val kinds = Guides.of(plan(ops), null, ink).boxes.map { it.kind }
        assertEquals(listOf(GuideKind.EDGE, GuideKind.MAIN, GuideKind.MAIN), kinds)
    }

    @Test
    fun iconsNamesAndShapesGetTheirBoxes() {
        val ops = listOf(
            DrawOp.Icon(IconId("speed"), 8.0, 10.0, 33.0, ColourRole.MainIcon),
            DrawOp.Line("SPEED", 100.0, 40.0, 33.0, Face.LABEL, ColourRole.Text),
            DrawOp.Line(" ", 0.0, 40.0, 33.0, Face.LABEL, ColourRole.Text),
            DrawOp.Box(5.0, 6.0, 15.0, 16.0, 2.0, ColourRole.Cell),
            DrawOp.Poly(emptyList(), ColourRole.Text),
            DrawOp.Poly(listOf(1.0, 9.0, 4.0, 2.0, 7.0, 9.0), ColourRole.Text),
            DrawOp.Stroke(listOf(10.0, 20.0, 30.0, 20.0), 4.0, ColourRole.Text),
            DrawOp.Arc(50.0, 60.0, 10.0, 0.0, 360.0, 4.0, ColourRole.DialTrack),
        )
        val boxes = Guides.of(plan(ops), null, ink).boxes.drop(1)
        assertEquals(
            listOf(
                GuideBox(GuideKind.ICON, 8.0, 10.0, 41.0, 43.0),
                GuideBox(GuideKind.NAME, 100.0, 40.0 - 33 * 0.7, 100.0 + 5 * 33 * 0.5, 40.0),
                GuideBox(GuideKind.SHAPE, 5.0, 6.0, 15.0, 16.0),
                GuideBox(GuideKind.SHAPE, 1.0, 2.0, 7.0, 9.0),
                GuideBox(GuideKind.SHAPE, 8.0, 18.0, 32.0, 22.0),
                GuideBox(GuideKind.SHAPE, 38.0, 48.0, 62.0, 72.0),
            ),
            boxes,
        )
    }
}
