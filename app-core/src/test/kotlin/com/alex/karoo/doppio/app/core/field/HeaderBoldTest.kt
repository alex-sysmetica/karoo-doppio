package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderFit
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules
import com.alex.karoo.doppio.app.core.field.layout.HeaderSecond
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.field.layout.inkRight
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Header's clears that are worked out, not measured, count the outline of Bold main value and
 * Bold second value: the room the second value needs, its line beside the main, the name under
 * a second value above it, the main's cap under that name and the words of Keep second. A zone
 * chip is no glyph and gets none of it. Over [BoxRowsMetrics], so the measured gaps follow the
 * outline too: below and above the name, Long names Wrap, the narrow face and a second value on
 * the left. A heavier value only ever makes the sizes smaller, but for the main's room (see
 * [raisingBoldSecondValueNeverGrowsTheSecond]).
 *
 * Once for each [HeaderPlace]: the clears hold on the ink the place counts, the outlined ink
 * but under [HeaderPlace.PREVIEW], which counts the ink without the outline and fits as without
 * bold. Under [HeaderPlace.INK_EDGE] the main moves left by half its outline.
 */
@RunWith(Parameterized::class)
class HeaderBoldTest(private val place: HeaderPlace) {
    private val counts = place != HeaderPlace.PREVIEW

    @Test
    fun raisingBoldMainValueNeverGrowsASize() {
        var cases = 0
        var smaller = 0
        for (case in cases(all, listOf("text", "big", "held", "zone", "words"))) {
            for (second in 0..BoldStroke.MAX) {
                for (main in 0 until BoldStroke.MAX) {
                    val lo = case.kept(main, second) ?: continue
                    val hi = case.kept(main + 1, second) ?: continue
                    cases++
                    val at = "${case.name} $main→${main + 1}/$second"
                    assertTrue("$at: main ${lo.main} → ${hi.main}", hi.main <= lo.main)
                    assertTrue("$at: second ${lo.second} → ${hi.second}", hi.second <= lo.second)
                    if (!counts) assertEquals(at, lo, hi)
                    if (hi.main < lo.main) smaller++
                }
            }
        }
        assertTrue("$cases", cases > 0)
        if (counts) assertTrue("no main gave up a px to its outline", smaller > 0)
    }

    /**
     * A heavier second value never grows its own size. The main can: where it makes room, it is
     * the size whose gap to the second value is the name's gap to it, and the outline shrinks
     * both gaps, each to the whole row.
     */
    @Test
    fun raisingBoldSecondValueNeverGrowsTheSecond() {
        var cases = 0
        for (case in cases(all, listOf("text", "big", "held", "words"))) {
            for (main in 0..BoldStroke.MAX) {
                for (second in 0 until BoldStroke.MAX) {
                    val lo = case.kept(main, second) ?: continue
                    val hi = case.kept(main, second + 1) ?: continue
                    cases++
                    val at = "${case.name} $main/$second→${second + 1}"
                    assertTrue("$at: second ${lo.second} → ${hi.second}", hi.second <= lo.second)
                    if (!counts) assertEquals(at, lo, hi)
                }
            }
        }
        assertTrue("$cases", cases > 0)
    }

    /** A chip, live or held, and the words beside one, fit and sit as without the outline. */
    @Test
    fun aChipGetsNoOutlineInTheFit() {
        var cases = 0
        for (case in cases(all, listOf("zone", "chipHeld", "chipWords"))) {
            for (main in 0..BoldStroke.MAX) {
                val plain = case.plan(main, 0)
                val bold = case.plan(main, BoldStroke.MAX)
                cases++
                assertEquals("${case.name} $main", plain.fit, bold.fit)
                // A held chip's "--" is a glyph: drawn with its outline, set by its ink.
                assertEquals("${case.name} $main", others(plain.ops), others(bold.ops))
            }
        }
        assertTrue("$cases", cases > 0)
    }

    /**
     * A second value set against the right edge ends its outlined ink at the cell's ink edge and
     * starts it clear of its icon. Below the name in a half-width cell, its outlined ink ends
     * above the main's: a second value whose line and half its outline come within 4 px of the
     * main's outlined top is beside the main, and the main makes room.
     */
    @Test
    fun aRightPlacedSecondsInkEndsAtTheEdgeAboveTheMain() {
        var half = 0
        for (case in cases(listOf("below", "narrow", "above"), listOf("text", "big"))) {
            for ((main, second) in bolds) {
                val plan = case.plan(main, second)
                val secondInk = glyphs(plan, ColourRole.Secondary).ifEmpty { null } ?: continue
                val end = secondInk.maxOf { right(it) }
                val edge = case.cell.inkRight.toDouble()
                val at = "${case.name} $main/$second"
                assertTrue("$at: $end, not $edge", near(end, edge))
                val icon = plan.ops.filterIsInstance<DrawOp.Icon>().singleOrNull { it.id == ICON }
                if (icon != null) {
                    val left = icon.x + icon.box + header.secondaryRules.iconGap(FieldTokensGen)
                    val start = secondInk.minOf { left(it) }
                    assertTrue("$at: $start, left of $left", start >= left - 1e-6)
                }
                if (plan.fit.labelTop != null || case.cell.m.labelLines < 2) continue
                half++
                val mainInk = glyphs(plan, ColourRole.Text)
                assertTrue("$at: beside the main", rows(mainInk).first > rows(secondInk).second)
            }
        }
        assertTrue("$half", half > 0)
    }

    /**
     * Above the name, the name keeps the header's line gap from the second value's outlined ink,
     * and in a half-width cell the main's outlined top keeps 6 px from the name's capitals.
     */
    @Test
    fun aboveTheNameTheNameAndTheMainClearTheOutlinedSecond() {
        var cases = 0
        for (case in cases(listOf("above"), listOf("text", "big"))) {
            val row = case.cell.m
            val lines = row.capsTop2 ?: listOf(
                row.capsTop1,
                row.capsTop1 + JsMath.round(row.labelSize * HeaderRules.FULL_PITCH),
            )
            for ((main, second) in bolds) {
                val plan = case.plan(main, second)
                val fit = plan.fit
                val secondInk = glyphs(plan, ColourRole.Secondary).ifEmpty { null } ?: continue
                val labelTop = checkNotNull(fit.labelTop)
                val bottom = secondInk.maxOf { bottom(it) }
                val least = maxOf(lines[1], ceil(bottom).toInt() + lines[1] - lines[0] - row.caps)
                val at = "${case.name} $main/$second"
                assertTrue("$at: name at $labelTop over $least", labelTop >= least)
                if (row.labelLines >= 2) {
                    val top = mainInkTop(case.cell, plan, main)
                    val clear = least + row.caps + TOP_CLEAR
                    assertTrue("$at: main top $top over $clear", top >= clear)
                }
                cases++
            }
        }
        assertTrue("$cases", cases > 0)
    }

    /**
     * Under Long names Wrap the second value sits on the left, below the name, where the clear
     * rows from the name's ink to its outlined ink and from there to the main's outlined ink come
     * closest to equal: within a row, or it sits as high as it goes.
     */
    @Test
    fun wrapKeepsEvenGapsOnTheOutlinedInk() {
        var even = 0
        var moved = 0
        for (case in cases(listOf("wrap"), listOf("text", "big"))) {
            val off = gaps(case.plan(0, 0))
            for ((main, second) in bolds) {
                val plan = case.plan(main, second)
                val (up, down) = gaps(plan) ?: continue
                val at = "${case.name} $main/$second"
                assertTrue("$at: $up above, $down below", abs(up - down) <= 1 || up > down)
                if (abs(up - down) <= 1 && main + second > 0) {
                    even++
                    if (off != null && off != up to down) moved++
                }
            }
        }
        assertTrue("$even", even > 0)
        if (counts) {
            assertTrue("the outline moved no gap", moved > 0)
        } else {
            assertEquals("a place without the outline moved a gap", 0, moved)
        }
    }

    /** Keep second's words keep 4 px from the second value's line and half its outline. */
    @Test
    fun wordsKeepTheirClearUnderTheOutlinedSecond() {
        val engine = FieldFixtures.engine(FakeMetrics)
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        val cell = engine.cell("478x200")
        val native = EmptyLayout.baseline(cell, le)
        val ascent = le.metrics.text(Face.LABEL, EmptyLayout.wordsSize(le), "No Sensor").ascent
        val head = JsMath.floor(native - ascent - WORDS_CLEAR) + 6
        val plain = HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, head), le)
        assertEquals(JsMath.ceil(head + WORDS_CLEAR + ascent).toDouble(), plain)
        assertEquals(plain, HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, head), le, 0.0))
        val stroked = HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, head), le, 3.0)
        assertEquals(JsMath.ceil(head + 1.5 + WORDS_CLEAR + ascent).toDouble(), stroked)
        // Just clear of the words: an outline that reaches their clear moves them.
        val clear = JsMath.floor(native - ascent - WORDS_CLEAR)
        assertEquals(
            native.toDouble(),
            HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, clear), le, 0.0),
        )
        val pushed = HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, clear), le, 3.0)
        assertTrue("$pushed", checkNotNull(pushed) > native)
        // Above the name the second value is not over the words.
        val above = fit(cell, head, labelTop = clear - cell.m.caps)
        assertEquals(
            HeaderLayout.wordsBaseline(cell, "No Sensor", above, le),
            HeaderLayout.wordsBaseline(cell, "No Sensor", above, le, 3.0),
        )

        // In every plan: the words' ink starts at least 4 px under the outlined second value.
        var cases = 0
        for (case in cases(listOf("below", "wrap"), listOf("words"))) {
            for ((main, second) in bolds) {
                val plan = case.plan(main, second)
                val line = plan.ops.filterIsInstance<DrawOp.Line>()
                    .singleOrNull { it.text == "No Sensor" } ?: continue
                val secondInk = glyphs(plan, ColourRole.Secondary).ifEmpty { null } ?: continue
                val top = line.baseline - FakeMetrics.text(line.face, line.size, line.text).ascent
                val head2 = checkNotNull(plan.fit.secondBaseline) + counted(secondInk.first()) / 2
                cases++
                assertTrue("${case.name} $main/$second: $top", top >= head2 + WORDS_CLEAR)
            }
        }
        assertTrue("$cases", cases > 0)
    }

    /**
     * The main ends its advance box at the cell's, or under [HeaderPlace.INK_EDGE] half its
     * outline further left: its outlined ink then ends where its ink ends without bold.
     */
    @Test
    fun theMainEndsWhereThePlaceSays() {
        var moved = 0
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        for (case in cases(listOf("below", "above", "wrap"), listOf("text", "big"))) {
            val values = case.content as FieldContent.Values
            val text = (values.main as MainText.Text).text
            for ((main, second) in bolds) {
                val plan = case.plan(main, second)
                val m = plan.fit.main
                val style = case.style.copy(mainBold = main)
                val edge = place == HeaderPlace.INK_EDGE
                val half = if (edge) BoldStroke.stroke(main, m) / 2 else 0.0
                val want = ValueRun.place(
                    text, m, Anchor.RIGHT, case.cell.valueRight - half,
                    case.cell.baseline.toDouble(), ColourRole.Text, le, RunBold.main(style, m),
                )
                val got = plan.ops.filter {
                    it is DrawOp.Glyph && it.role == ColourRole.Text ||
                        it is DrawOp.Box && it.role == ColourRole.Text
                }
                assertEquals("${case.name} $main/$second", want, got)
                if (half > 0.0) moved++
            }
        }
        if (place == HeaderPlace.INK_EDGE) assertTrue("$moved", moved > 0)
    }

    // The cases.

    private class Case(
        val name: String,
        val engine: FieldEngine,
        val cell: Cell,
        val content: FieldContent,
        val style: FieldStyle,
    ) {
        private val plans = HashMap<Triple<Line, Int, Int>, FieldPlan>()

        fun plan(main: Int, second: Int, line: Line = style.line): FieldPlan =
            plans.getOrPut(Triple(line, main, second)) {
                val bold = style.copy(line = line, mainBold = main, secondBold = second)
                engine.plan(FieldSpec(cell, content, bold, FieldEnv(false)))
            }

        /**
         * The fit at [main]/[second] where no line drops the second value: a line that drops it
         * gives the main its whole size, and the lines share the main.
         */
        fun kept(main: Int, second: Int): FitInfo? {
            if (Line.entries.any { plan(main, second, it).fit.second == 0 }) return null
            return plan(main, second).fit
        }
    }

    /** Every cell in each of [styles] with each of [contents], named by their keys. */
    private fun cases(styles: List<String>, contents: List<String>): List<Case> =
        CellTableGen.all.flatMap { m ->
            val engine = FieldFixtures.engine(BoxRowsMetrics())
            val cell = engine.cell(m.key)
            styles.flatMap { style ->
                contents.map {
                    val content = HeaderBoldTest.contents.getValue(it)
                    val ruled = styleOf.getValue(style).copy(secondaryRules = rules)
                    Case("${m.key} $style $it", engine, cell, content, ruled)
                }
            }
        }

    /** The rider's rules with this run's place. */
    private val rules = BoldLooks.rules(BoldLook.DEFAULT.copy(headerPlace = place))

    // What the ops show, over FakeMetrics: a glyph's ink is its advance box. The outline is
    // counted as the place counts it.

    /** A glyph's outline as the place counts it: none under [HeaderPlace.PREVIEW]. */
    private fun counted(op: DrawOp.Glyph): Double = if (counts) op.stroke else 0.0

    private fun glyphs(plan: FieldPlan, role: ColourRole): List<DrawOp.Glyph> =
        plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role == role }

    private fun box(op: DrawOp.Glyph): TextBox = FakeMetrics.text(op.face, op.size, "${op.ch}")

    private fun left(op: DrawOp.Glyph): Double = op.x + box(op).inkLeft - counted(op) / 2

    private fun right(op: DrawOp.Glyph): Double = op.x + box(op).inkRight + counted(op) / 2

    private fun bottom(op: DrawOp.Glyph): Double = op.baseline + box(op).descent + counted(op) / 2

    /** The main's top as the fit counts it: its digits' height and half its outline. */
    private fun mainInkTop(cell: Cell, plan: FieldPlan, bold: Int): Double {
        val m = plan.fit.main
        val outline = if (counts) BoldStroke.stroke(bold, m) else 0.0
        return cell.baseline - m * DH - outline / 2
    }

    /**
     * The clear rows between the name's ink and the second value's, and between the second
     * value's and the main's, counted as [BoxRowsMetrics] counts them. `null` without a second
     * value below the name.
     */
    private fun gaps(plan: FieldPlan): Pair<Int, Int>? {
        val second = plan.ops.filter {
            it is DrawOp.Glyph && it.role == ColourRole.Secondary ||
                it is DrawOp.Box && it.role == ColourRole.Secondary
        }
        val main = plan.ops.filter {
            it is DrawOp.Glyph && it.role == ColourRole.Text ||
                it is DrawOp.Box && it.role == ColourRole.Text
        }
        val name = plan.ops.filter { it is DrawOp.Line && it.role == ColourRole.Name }
        if (second.isEmpty() || main.isEmpty() || name.isEmpty() || plan.fit.labelTop != null) {
            return null
        }
        val n = rows(name.take(1))
        val s = rows(second)
        val m = rows(main)
        return (s.first - n.second - 1) to (m.first - s.second - 1)
    }

    private fun rows(ops: List<DrawOp>): Pair<Int, Int> {
        val tops = ops.map { span(it) }
        val first = tops.minOf { ceil(it.first - 0.5).toInt() }
        val last = tops.maxOf { floor(it.second - 0.5).toInt() }
        return first to last
    }

    private fun span(op: DrawOp): Pair<Double, Double> = when (op) {
        is DrawOp.Glyph -> {
            val b = box(op)
            val grow = counted(op) * op.scaleY / 2
            op.baseline - b.ascent * op.scaleY - grow to op.baseline + b.descent * op.scaleY + grow
        }
        is DrawOp.Line -> {
            val b = FakeMetrics.text(op.face, op.size, op.text)
            op.baseline - b.ascent - op.outline / 2 to op.baseline + b.descent + op.outline / 2
        }
        is DrawOp.Box -> op.t to op.b
        else -> error("no span for $op")
    }

    /** [ops] without the second value's glyphs. */
    private fun others(ops: List<DrawOp>): List<DrawOp> =
        ops.filterNot { it is DrawOp.Glyph && it.role == ColourRole.Secondary }

    private fun near(a: Double, b: Double): Boolean = abs(a - b) < 1e-6

    /** A fit with a second value on [secondBaseline], for the words by hand. */
    private fun fit(cell: Cell, secondBaseline: Int, labelTop: Int? = null): HeaderFit {
        val options = HeaderOptions(NameMode.SHORTEN, 0.0, topLine = true)
        val second = HeaderSecond(
            "21.5", 40, 1, 8, 0.0, 46, 400.0, false, secondBaseline, SecondaryFont.VALUE,
        )
        return HeaderFit(
            main = 100,
            alone = 100,
            second = second,
            step = 1,
            stepDown = 0,
            lines = listOf(cell.m.capsTop1, cell.m.capsTop1 + 30),
            full = true,
            own = false,
            beside = false,
            above = labelTop != null,
            labelTop = labelTop,
            shiftUp = 0.0,
            name = NameLines.layout(cell, name, 1, options, FieldFixtures.layoutEnv(FakeMetrics)),
            options = options,
        )
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun places(): List<HeaderPlace> = HeaderPlace.entries

        /** HeaderLayout's clears, in px. */
        const val TOP_CLEAR = 6
        const val WORDS_CLEAR = 4

        val DH: Double = FieldTokensGen.type.number.digitHeight

        val bolds = listOf(0 to 0, 0 to 1, 1 to 0, 1 to 2, 2 to 2, 3 to 0, 0 to 3, 3 to 3)

        val header = baselineStyle.copy(layout = Layout.HEADER, side = Side.RIGHT)
        val styleOf: Map<String, FieldStyle> = linkedMapOf(
            "below" to header,
            "above" to header.copy(line = Line.ABOVE),
            "wrap" to header.copy(longNames = LongNames.WRAP),
            "narrow" to header.copy(secondaryFont = SecondaryFont.NARROW),
            "left" to header.copy(side = Side.LEFT),
        )
        val all = styleOf.keys.toList()

        val name = FieldName("LAP AVG SPEED", listOf("LAP SPEED"))

        fun pair(main: MainText, second: Second?) = FieldContent.Values(
            name = name,
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        val ICON = IconIds.AC_AVG_TIPS_SPEED
        val second = Second.Text("21.5", ICON, live = true)
        val chip = Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true)
        val live = MainText.Text("27.8", live = true)
        val contents: Map<String, FieldContent> = mapOf(
            "text" to pair(live, second),
            "big" to pair(MainText.Text("128", live = true), Second.Text("188.8", null, true)),
            "held" to pair(live, Second.Held(second)),
            "zone" to pair(live, chip),
            "chipHeld" to pair(live, Second.Held(chip)),
            "words" to pair(MainText.Words("No Sensor"), second),
            "chipWords" to pair(MainText.Words("No Sensor"), chip),
        )
    }
}
