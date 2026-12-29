package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderFit
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.HeaderSecond
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What Header keeps while a part of the pair has no number.
 *
 * - A held second value (a live reading's blip) keeps the fit and the place of its last value and
 *   draws "--" there, its icon in the second value's colour, never idle. The recording's `held`
 *   lines are the code's fit with the text "--" (KE-123); where that fit is the kept one, the
 *   plan equals the recorded fit too. A zone bar stays, every part empty (KE-206).
 * - A missing second value is a plain "--", never a chip, in the room its number will have.
 * - Keep second: words in the main's place stay on the words' baseline, go 4 px under a tall second
 *   value, and fall back to Native where they would then reach the border. No recorded case moves
 *   or falls back, so these are checked by hand.
 * - The fit's steps that no recorded value reaches: 2 (the second value without its decimals) and
 *   4 (dropped with its icon), checked by hand.
 */
class HeaderHoldLookTest {
    // The recorded held seconds.

    @Test
    fun aHeldSecondKeepsTheFitOfItsLastValue() = held().check(Group.HEADER)

    /** Every held line of the table runs, and all are Header's ([FieldCases.heldFits]). */
    @Test
    fun theHeldLinesAreHeaders() {
        assertEquals(FieldCases.heldFits(), held().counted(Counted.HEADER_RUN))
        assertEquals(0, held().counted(Counted.BASELINE_RUN))
    }

    private companion object {
        /** A held line follows its case within this many lines. */
        const val WINDOW = 64

        private var run: Parity? = null

        fun held(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val le = FieldFixtures.layoutEnv()
            val parity = Parity("HeaderHoldLookTest")
            val recent = object : LinkedHashMap<String, FieldSpec>() {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FieldSpec>) =
                    size > WINDOW
            }
            var agree = 0
            var differ = 0
            FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { !it.safe }.forEach {
                val spec = it.case.spec(engine)
                val base = it.held
                if (base == null) {
                    if (it.stab == null) recent[it.id] = spec
                } else {
                    parity.ran(it.case.style)
                    parity.case(Group.of(engine, spec), it.id) {
                        val of = recent[base] ?: return@case listOf("no case $base before it")
                        val kept = engine.plan(of)
                        val plan = engine.plan(spec)
                        val recorded = recordedIsKept(it.out, kept.fit)
                        if (recorded) agree++ else differ++
                        val recordedLines = if (recorded) recordedDiffs(it.out, plan) else listOf()
                        diffs(spec, kept, plan, le) + recordedLines
                    }
                }
            }
            println(
                "HeaderHoldLookTest: the recorded '--' fit is the kept fit in $agree held " +
                    "lines and differs in $differ; the kept fit is checked in all",
            )
            parity
        }.also { run = it }

        /** Whether the recorded fit with "--" is the fit of the last value. */
        fun recordedIsKept(out: FitOut, kept: FitInfo): Boolean =
            out.m == kept.main && out.s == kept.second && out.step == kept.step &&
                out.stepDown == kept.stepDown && out.secondBaseline == kept.secondBaseline &&
                out.labelTop == kept.labelTop && out.iconY == kept.iconY

        fun recordedDiffs(out: FitOut, plan: FieldPlan): List<String> = Diff().apply {
            val fit = plan.fit
            same("recorded m", out.m, fit.main)
            same("recorded s", out.s, fit.second)
            same("recorded secText", out.secText, fit.secondText)
            same("recorded step", out.step, fit.step)
            same("recorded name", out.name, fit.name)
            same("recorded nameSize", out.nameSize, fit.nameSize)
            same("recorded same", out.same, fit.sameSize)
        }.lines

        /**
         * The held plan is the kept plan with "--" for the second value: the same fit, header,
         * main and icon, and "--" in the second value's colour on its line, set against the right
         * edge of the last value's ink. [dashPx]: the size of the "--".
         */
        fun diffs(
            spec: FieldSpec,
            kept: FieldPlan,
            plan: FieldPlan,
            le: LayoutEnv,
            dashPx: Int = kept.fit.second,
        ): List<String> = Diff().apply {
            val k = kept.fit
            val f = plan.fit
            same("main", k.main, f.main)
            same("second", dashPx, f.second)
            same("step", k.step, f.step)
            same("stepDown", k.stepDown, f.stepDown)
            near("secondBaseline", k.secondBaseline, f.secondBaseline)
            near("labelTop", k.labelTop, f.labelTop)
            near("iconY", k.iconY, f.iconY)
            same("name", k.name, f.name)
            same("sameSize", k.sameSize, f.sameSize)
            same("secondText", k.secondText?.let { "--" }, f.secondText)
            ops(kept.ops.filterNot(::ofSecondValue), plan.ops.filterNot(::ofSecondValue))
            val dashes = plan.ops.filter(::ofSecondValue)
            if (k.secondText == null) {
                same("second value ops", listOf<DrawOp>(), dashes)
                return@apply
            }
            val bar = ZoneBars.parts(kept)
            if (bar.isNotEmpty()) {
                val empty = bar.map { it.copy(role = ColourRole.ZoneOff) }
                same("zone bar", empty, dashes)
                return@apply
            }
            same("second value", "--", dashes.map { (it as? DrawOp.Glyph)?.ch }.joinToString(""))
            dashes.filterIsInstance<DrawOp.Glyph>().forEach {
                same("dash size", dashPx.toDouble(), it.size)
                near("dash baseline", k.secondBaseline, it.baseline)
            }
            val last = kept.ops.filter(::ofSecondValue)
            // Header's second value always stands on the right (KE-114).
            near("ink right", inkOf(last, le).second, inkOf(dashes, le).second)
        }.lines

        /** The second value's own ops: not its icon, which [Diff.ops] compares with the header. */
        fun ofSecondValue(op: DrawOp): Boolean = when (op) {
            is DrawOp.Glyph -> op.role == ColourRole.Secondary
            is DrawOp.Box -> op.role != ColourRole.Text
            is DrawOp.Line -> op.face == Face.CHIP
            else -> false
        }

        /**
         * The left and right edge of the ink of glyphs and boxes: a glyph in its own face (a Narrow
         * second value's), its outline half outside the ink.
         */
        fun inkOf(ops: List<DrawOp>, le: LayoutEnv): Pair<Double, Double> {
            var l = Double.POSITIVE_INFINITY
            var r = Double.NEGATIVE_INFINITY
            for (op in ops) {
                when (op) {
                    is DrawOp.Glyph -> {
                        val box = le.metrics.text(op.face, op.size, op.ch.toString())
                        l = minOf(l, op.x - box.inkLeft - op.stroke / 2)
                        r = maxOf(r, op.x + box.inkRight + op.stroke / 2)
                    }
                    is DrawOp.Box -> {
                        l = minOf(l, op.l)
                        r = maxOf(r, op.r)
                    }
                    else -> Unit
                }
            }
            return l to r
        }
    }

    // By hand: the look of a held or missing second value.

    private val engine = FieldFixtures.engine(FakeMetrics)
    private val le = FieldFixtures.layoutEnv(FakeMetrics)
    private val header = baselineStyle.copy(layout = Layout.HEADER, secondarySize = 2)
    private val name = FieldName("LAP AVG SPEED", listOf("LAP SPEED"))
    private val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
    private val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)

    private fun spec(
        second: Second,
        key: String = "238x126",
        main: MainText = MainText.Text("28.4", live = true),
        style: FieldStyle = header,
    ) = FieldSpec(
        cell = engine.cell(key),
        content = FieldContent.Values(
            name = name,
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        ),
        style = style,
        env = FieldEnv(cardsOff = false),
    )

    /** A chip's rim, fill, word and bars; the main's decimal point is a box too. */
    private fun ofChip(op: DrawOp): Boolean =
        op is DrawOp.Box && op.role != ColourRole.Text || op is DrawOp.Line && op.face == Face.CHIP

    private fun secondIcon(plan: FieldPlan): DrawOp.Icon? =
        plan.ops.filterIsInstance<DrawOp.Icon>().singleOrNull { it.id != IconIds.SPEED }

    @Test
    fun aHeldSecondDrawsDashesWithItsIconInTheSecondColourNeverIdle() {
        for (last in listOf(text, text.copy(live = false), zone, zone.copy(live = false))) {
            val plan = engine.plan(spec(Second.Held(last)))
            assertEquals("$last", "--", plan.fit.secondText)
            assertEquals("$last", ColourRole.Secondary, secondIcon(plan)?.role)
            val chip = plan.ops.filter(::ofChip)
            assertEquals("$last: no chip", listOf<DrawOp>(), chip)
            val dashes = plan.ops.filterIsInstance<DrawOp.Glyph>()
                .filter { it.role == ColourRole.Secondary }
            assertEquals("$last", listOf('-', '-'), dashes.map { it.ch })
        }
    }

    @Test
    fun aMissingSecondIsPlainDashesWithItsIcon() {
        val plan = engine.plan(spec(Second.Missing(IconIds.HR_HEART)))
        assertEquals("--", plan.fit.secondText)
        assertEquals(ColourRole.Secondary, secondIcon(plan)?.role)
        assertEquals(listOf<DrawOp>(), plan.ops.filter(::ofChip))
    }

    /**
     * A missing zone is fitted as its chip, which has no font, yet its "--" is the one every
     * missing second value has: in the rider's font, its digits as tall as the chip's (KE-155).
     */
    @Test
    fun aMissingZoneDrawsItsDashesInTheRidersFont() {
        val missing = Second.Missing(zone.icon, zone = true, chip = zone)
        val shown = mutableSetOf<SecondaryFont>()
        for (key in CellTableGen.all.map { it.key }) for (line in Line.entries) {
            for (size in -3..3) for (font in SecondaryFont.entries) {
                val style = header.copy(line = line, secondarySize = size, secondaryFont = font)
                val chip = engine.plan(spec(zone, key, style = style)).fit
                val plan = engine.plan(spec(missing, key, style = style))
                val dashes = plan.ops.filterIsInstance<DrawOp.Glyph>()
                    .filter { it.role == ColourRole.Secondary }
                if (chip.second == 0) {
                    assertEquals(listOf<DrawOp>(), dashes)
                    continue
                }
                val where = "$key, $line, $size, $font"
                val px = if (font == SecondaryFont.NARROW) narrow(chip.second) else chip.second
                assertEquals(where, List(2) { ValueRun.face(font) }, dashes.map { it.face })
                assertEquals(where, List(2) { px.toDouble() }, dashes.map { it.size })
                assertEquals(where, px, plan.fit.second)
                shown += font
            }
        }
        assertEquals(SecondaryFont.entries.toSet(), shown)
    }

    /** The size at which the narrow face's digits are as tall as the value face's at [px]. */
    private fun narrow(px: Int): Int = JsMath.round(
        px * le.tokens.type.number.digitHeight / le.tokens.type.label.capsRatio,
    )

    /**
     * Before the first number a pair is fitted with the sample, or with the chip a zone will
     * have, so the main, the name, the icons and the line stay when the number comes, and where
     * the number has no room there is no "--" either (KE-155). A "--" can be wider than its
     * number: it stays clear of its icon all the same.
     */
    @Test
    fun aMissingSecondIsDashesInTheRoomOfItsNumber() {
        val seconds = listOf("21.5", "6", "-9%/h", "1:05:30").map { text.copy(text = it) } + zone
        var moved = 0
        for (key in CellTableGen.all.map { it.key }) for (line in Line.entries) {
            for (size in -3..3) for (font in SecondaryFont.entries) for (live in seconds) {
                val style = header.copy(line = line, secondarySize = size, secondaryFont = font)
                fun plan(second: Second, sample: String?): FieldPlan {
                    val spec = spec(second, key, style = style)
                    val values = spec.content as FieldContent.Values
                    val probe = NameProbe("27.8", sample)
                    return engine.plan(spec.copy(content = values.copy(nameProbe = probe)))
                }
                val (missing, sample) = when (live) {
                    is Second.Text -> Second.Missing(live.icon) to live.text
                    else -> Second.Missing(zone.icon, zone = true, chip = zone) to "ZONE 3"
                }
                val number = plan(live, sample)
                val dashes = plan(missing, sample)
                val where = "$key, $line, $size, $font: $live"
                // A zone's "--" is no chip: it is in the rider's font.
                val narrow = live is Second.Zone && font == SecondaryFont.NARROW
                val px = number.fit.second.let { if (narrow) narrow(it) else it }
                val diffs = diffs(spec(live, key), number, dashes, le, px)
                assertEquals(where, listOf<String>(), diffs)
                secondIcon(dashes)?.let { icon ->
                    val left = inkOf(dashes.ops.filter(::ofSecondValue), le).first
                    assertTrue("$where: ink from $left", left >= icon.x + icon.box)
                }
                if (plan(Second.Missing(zone.icon), null).fit.main != number.fit.main) moved++
            }
        }
        assertTrue("a fit on \"--\" would do as well", moved > 0)
    }

    @Test
    fun aSecondThatIsNotLiveTakesTheIdleIcon() {
        val role = { second: Second -> secondIcon(engine.plan(spec(second)))?.role }
        assertEquals(ColourRole.IdleIcon, role(text.copy(live = false)))
        assertEquals(ColourRole.IdleIcon, role(zone.copy(live = false)))
        assertEquals(ColourRole.Secondary, role(text))
        assertEquals(ColourRole.Secondary, role(zone))
    }

    // By hand: the fit's steps 2 and 4.

    /**
     * Ever longer second values, in every cell and at every Secondary size: whole, or without
     * their decimals, until they are dropped with their icon. Once nothing fits, a longer text
     * fits nowhere either. The steps are not in order before that: a half-width cell keeps its
     * plain fit where the second value is not beside the main, and is laid out the full-width
     * way, where the whole text may fit again, where it is.
     */
    @Test
    fun aLongSecondLosesItsDecimalsThenDropsWithItsIcon() {
        val seen = mutableSetOf<Int>()
        for (key in listOf("238x126", "238x148", "478x148", "478x200")) {
            for (size in -3..3) {
                val style = header.copy(secondarySize = size)
                // With decimals, as long as a number can be; then whole numbers far too long.
                val texts = (1..15).map { "8".repeat(it) + ".5" } + (16..60).map { "8".repeat(it) }
                val steps = texts.map { long ->
                    val plan = engine.plan(spec(text.copy(text = long), key, style = style))
                    stepOf(plan, long, key)
                }
                val at = "$key size $size: $steps"
                val drop = steps.indexOf(4)
                assertTrue(at, steps[0] == 1 && drop > 0)
                assertEquals(at, List(steps.size - drop) { 4 }, steps.drop(drop))
                seen += steps
            }
        }
        assertTrue("step 2 in no cell: $seen", 2 in seen)
    }

    /** The plan's step, after checking what it draws for [long]. */
    private fun stepOf(plan: FieldPlan, long: String, key: String): Int {
        val drawn = plan.ops.filterIsInstance<DrawOp.Glyph>()
            .filter { it.role == ColourRole.Secondary }.map { it.ch }
        when (plan.fit.step) {
            1 -> assertEquals(long, plan.fit.secondText)
            2 -> {
                assertEquals(ValueRun.shorten(long), plan.fit.secondText)
                assertEquals(ValueRun.shorten(long).toList(), drawn)
            }
            4 -> dropped(plan, key)
            else -> error("$key: step ${plan.fit.step}")
        }
        return plan.fit.step
    }

    /** Dropped: no second value and no icon of it; the name and the icons on the first line. */
    private fun dropped(plan: FieldPlan, key: String) {
        val fit = plan.fit
        assertEquals(0, fit.second)
        assertNull(fit.secondText)
        assertNull(fit.secondBaseline)
        assertNull(fit.iconY)
        assertNull(fit.labelTop)
        assertNull(secondIcon(plan))
        assertTrue(plan.ops.none { it is DrawOp.Glyph && it.role == ColourRole.Secondary })
        val cell = engine.cell(key)
        val first = (cell.m.capsTop2?.get(0) ?: cell.m.capsTop1).toDouble()
        val icon = plan.ops.filterIsInstance<DrawOp.Icon>().single()
        assertEquals(NameLines.iconY(cell, first), icon.y, Diff.PX)
    }

    // By hand: Keep second, words beside a live second value.

    private fun fit(cell: Cell, secondBaseline: Int?, labelTop: Int? = null): HeaderFit {
        val options = HeaderOptions(NameMode.SHORTEN, 0.0, topLine = true)
        return HeaderFit(
            main = 100,
            alone = 100,
            second = secondBaseline?.let {
                HeaderSecond("21.5", 40, 1, 8, 0.0, 46, 400.0, it, SecondaryFont.VALUE)
            },
            step = if (secondBaseline == null) 4 else 1,
            stepDown = 0,
            lines = listOf(cell.m.capsTop1, cell.m.capsTop1 + 30),
            full = true,
            own = false,
            beside = false,
            above = labelTop != null,
            labelTop = labelTop,
            shiftUp = 0.0,
            name = NameLines.layout(cell, name, 1, options, le),
            options = options,
        )
    }

    @Test
    fun wordsStayOnTheWordsBaselineBesideASecondThatLeavesThemRoom() {
        val cell = engine.cell("478x200")
        val native = EmptyLayout.baseline(cell, le).toDouble()
        assertEquals(native, HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, 60), le))
        assertEquals(native, HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, null), le))
    }

    @Test
    fun wordsGoFourPxUnderATallSecondOrFallBackToNative() {
        val cell = engine.cell("478x200")
        val native = EmptyLayout.baseline(cell, le)
        val words = le.metrics.text(Face.LABEL, EmptyLayout.wordsSize(le), "No Sensor")
        // A second whose line ends 6 px too low for the words' ink top: they move under it.
        val head = JsMath.floor(native - words.ascent - 4) + 6
        val moved = HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, head), le)
        assertEquals(JsMath.ceil(head + 4 + words.ascent).toDouble(), moved)
        assertNotEquals(native.toDouble(), moved)
        // The same with the line above the name: the name's capitals end the header.
        val above = fit(cell, 40, labelTop = head - cell.m.caps)
        assertEquals(moved, HeaderLayout.wordsBaseline(cell, "No Sensor", above, le))
        // A second so low that the words would reach the border: the field falls back.
        assertNull(HeaderLayout.wordsBaseline(cell, "No Sensor", fit(cell, cell.m.h - 20), le))
    }

    @Test
    fun keepSecondKeepsThePairsHeaderAndSecondValue() {
        val words = MainText.Words("No Sensor")
        val pair = engine.plan(spec(text))
        val kept = engine.plan(spec(text, main = words))
        val main = { op: DrawOp ->
            (op is DrawOp.Glyph && op.role == ColourRole.Text) ||
                (op is DrawOp.Box && op.role == ColourRole.Text)
        }
        val wordsOp = kept.ops.filter { it is DrawOp.Line && it.text == "No Sensor" }
        assertEquals(1, wordsOp.size)
        assertEquals(pair.ops.filterNot(main), kept.ops - wordsOp.toSet())
        assertEquals(pair.fit, kept.fit)
    }
}
