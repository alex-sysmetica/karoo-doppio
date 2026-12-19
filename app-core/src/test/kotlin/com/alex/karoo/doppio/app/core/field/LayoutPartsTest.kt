package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.layout.Cells
import com.alex.karoo.doppio.app.core.field.layout.ChipGeometry
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderIcon
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.SafePlan
import com.alex.karoo.doppio.app.core.field.layout.SlashRule
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.field.layout.baselineMainRight
import com.alex.karoo.doppio.app.core.field.layout.inkRight
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The parts that every layout object shares, each against the recorded display lists: a second
 * value's run in both styles, a zone chip and the words without data. The main values' runs are
 * in [InvariantTest], the names in [NameParityTest].
 */
class LayoutPartsTest {
    /** Runs [check] on every recorded plan that shows a second value with a live main. */
    private fun seconds(check: (PlanCase, FieldSpec, FieldContent.Values, LayoutEnv) -> Diff?) =
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine()
            val le = FieldFixtures.layoutEnv()
            var passed = 0
            val failed = mutableListOf<String>()
            FixtureLoader.plans(gz).filter { it.case.palette.theme == Theme.LIGHT }.forEach {
                val values = it.case.content as? FieldContent.Values ?: return@forEach
                if (it.chip != null || values.main !is MainText.Text) return@forEach
                val diff = check(it, it.case.spec(engine), values, le) ?: return@forEach
                if (diff.lines.isEmpty()) passed++
                else failed += "${it.case.id}\n    ${diff.lines.joinToString("\n    ")}"
            }
            assertEquals(failed.take(12).joinToString("\n  ", "\n  "), 0, failed.size)
            passed
        }

    /** The text that [ops] are the run of: the second value with or without its decimals. */
    private fun shown(text: String, ops: List<DrawOp>): String {
        // The narrow face draws its points as glyphs; the value face as boxes.
        val glyphs = ops.filterIsInstance<DrawOp.Glyph>().count { it.ch !in PUNCTUATION }
        return if (text.count { it !in PUNCTUATION } == glyphs) text
        else ValueRun.shorten(text)
    }

    private fun secondOps(ops: List<DrawOp>) = ops.filter {
        (it is DrawOp.Glyph && it.role == ColourRole.Secondary) ||
            (it is DrawOp.Box && it.role == ColourRole.Secondary) ||
            it is DrawOp.Poly
    }

    /**
     * Left of the main's advance box, on its baseline, with the compact slash. A Bold main stands
     * by its ink (`baselineMainRight`), and its box with it.
     */
    @Test
    fun aBaselineSecondIsACompactRun() {
        var slashes = 0
        val passed = seconds { plan, spec, values, le ->
            val second = values.second as? Second.Text ?: return@seconds null
            val ops = secondOps(plan.ops)
            if (spec.style.layout != Layout.BASELINE || ops.isEmpty()) return@seconds null
            val main = (values.main as MainText.Text).text
            val m = plan.ops.first { it is DrawOp.Glyph && it.role == ColourRole.Text }
                .let { (it as DrawOp.Glyph).size }
            val gap = spec.style.secondaryRules.baselineGap(m.toInt(), le.tokens)
            val x = spec.cell.baselineMainRight(spec.style, m.toInt()) - ValueRun.em(main, le) * m -
                gap
            val size = ops.filterIsInstance<DrawOp.Glyph>().first().size.toInt()
            slashes += ops.count { it is DrawOp.Poly }
            val run = ValueRun.place(
                text = shown(second.text, ops),
                size = size,
                anchor = Anchor.RIGHT,
                x = x,
                baseline = spec.cell.baseline.toDouble(),
                role = ColourRole.Secondary,
                le = le,
                bold = RunBold.second(spec.style, size),
                compact = true,
                font = spec.style.secondaryFont,
            )
            Diff().apply { ops(run, ops) }
        }
        println("LayoutPartsTest: $passed Baseline seconds, $slashes compact slashes")
        assertTrue("$passed seconds, $slashes slashes", passed > 0 && slashes > 0)
    }

    /** By its ink, behind its icon or against the cell's ink edge, with the font's own slash. */
    @Test
    fun aHeaderSecondIsPlacedByItsInk() {
        val sides = mutableMapOf<Anchor, Int>()
        val passed = seconds { plan, spec, values, le ->
            val second = values.second as? Second.Text ?: return@seconds null
            val ops = secondOps(plan.ops)
            // An example field with an extra stays a Baseline pair in every style.
            if (spec.style.layout != Layout.HEADER || spec.env.extra != null || ops.isEmpty()) {
                return@seconds null
            }
            // Header sets its second value on the right in every style (KE-114).
            val anchor = Anchor.INK_RIGHT
            sides.merge(anchor, 1, Int::plus)
            val x = spec.cell.inkRight
            val first = ops.filterIsInstance<DrawOp.Glyph>().first()
            val run = ValueRun.place(
                text = shown(second.text, ops),
                size = first.size.toInt(),
                anchor = anchor,
                x = x.toDouble(),
                baseline = first.baseline,
                role = ColourRole.Secondary,
                le = le,
                bold = RunBold.second(spec.style, first.size.toInt()),
                font = spec.style.secondaryFont,
            )
            Diff().apply { ops(run, ops) }
        }
        println("LayoutPartsTest: $passed Header seconds, $sides")
        assertEquals(setOf(Anchor.INK_RIGHT), sides.keys)
    }

    /** The chip's rim, its fill, its word and its bars, in a field and alone. */
    @Test
    fun aZoneChipIsDrawnAsRecorded() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val le = FieldFixtures.layoutEnv()
        var chips = 0
        FixtureLoader.plans(gz).filter { it.case.palette.theme == Theme.LIGHT }.forEach { plan ->
            val at = plan.ops.indexOfFirst { it is DrawOp.Box && it.role is ColourRole.ZoneRim }
            if (at < 0) return@forEach
            val zone = (plan.case.content as FieldContent.Values).second as Second.Zone
            val rim = plan.ops[at] as DrawOp.Box
            val meter = plan.case.style.zoneMeter
            val size = (rim.b - rim.t) / le.tokens.type.number.digitHeight
            val chip = ChipGeometry.of(zone, Math.round(size).toInt(), meter, le)
            val place = chip.at(Anchor.INK_LEFT, rim.l, rim.b)
            val right = chip.at(Anchor.RIGHT, rim.r, rim.b)
            assertEquals(plan.case.id, place.left, right.left, Diff.PX)
            val ink = ColourRole.ZoneInk(zone.n, zone.of, zone.kind)
            val expected = listOf(
                DrawOp.Box(
                    place.left, place.top, place.right, place.bottom, chip.radius, rim.role,
                ),
                DrawOp.Box(
                    place.left + chip.rim, place.top + chip.rim, place.right - chip.rim,
                    place.bottom - chip.rim, chip.radius - chip.rim,
                    ColourRole.ZoneFill(zone.n, zone.of, zone.kind),
                ),
                DrawOp.Line(
                    chip.text, place.textX, place.textBaseline, chip.textSize, Face.CHIP, ink,
                    chip.outline,
                ),
            ) + place.bars.mapIndexed { i, bar ->
                DrawOp.Box(bar.l, bar.t, bar.r, bar.b, 0.0, ink, if (i < zone.n) 1.0 else 0.3)
            }
            val drawn = plan.ops.subList(at, at + expected.size)
            val diff = Diff().apply { ops(drawn, expected) }
            assertEquals(plan.case.id + diff.lines.joinToString("\n  ", "\n  "), 0, diff.lines.size)
            chips++
        }
        println("LayoutPartsTest: $chips zone chips")
        assertTrue("no chip in the fixtures", chips > 0)
    }

    /**
     * The words in the main's place, also beside a live second value (no recorded one is so tall
     * that it moves them down). And a Header pair whose second value has no number: its header is
     * the one of the same pair with its numbers, wherever both are recorded.
     */
    @Test
    fun theWordsAndTheirHeaderAreWhereRecorded() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val engine = FieldFixtures.engine()
        val le = FieldFixtures.layoutEnv()
        val pairs = HashMap<String, List<DrawOp>>()
        var words = 0
        var headers = 0
        FixtureLoader.plans(gz).filter { it.case.palette.theme == Theme.LIGHT }.forEach { plan ->
            val id = plan.case.id
            if (".nd-" !in id) pairs[id] = plan.ops
            val text = (plan.case.content as? FieldContent.Values)?.main as? MainText.Words
                ?: return@forEach
            val spec = plan.case.spec(engine)
            val drawn = plan.ops.filter { it is DrawOp.Line && it.text == text.text }
            val diff = Diff()
            diff.ops(drawn, listOf(EmptyLayout.wordsOp(text.text, spec.cell, le)))
            val second = (plan.case.content as FieldContent.Values).second
            // Above the name, the name's place follows the second value's own rows, which "--"
            // has fewer of: only below it is the header the pair's.
            if (plan.case.style.layout == Layout.HEADER && plan.case.style.line == Line.BELOW &&
                (second is Second.Missing || second is Second.Held)
            ) {
                // The pair's own header comes first; the second value's icon and "--" follow it,
                // and the words come last (KE-122).
                pairs[id.substringBefore(".nd-")]?.let { pair ->
                    val header = EmptyLayout.headerOps(pair)
                    diff.ops(plan.ops.take(header.size), header)
                    headers++
                }
            }
            assertEquals(id + diff.lines.joinToString("\n  ", "\n  "), 0, diff.lines.size)
            words++
        }
        println("LayoutPartsTest: $words words, $headers headers of a pair")
        assertTrue("$words words, $headers headers", words > 0 && headers > 0)
    }

    /**
     * The numbers that a Header pair's header is made with while words stand in the main's place:
     * the texts it was last fitted with. A held second value brings its own, with its zone.
     */
    @Test
    fun theHeaderOfWordsIsMadeWithThePairsNumbers() {
        val icon = IconIds.AC_AVG_TIPS_SPEED
        val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", icon, live = true)
        val words = FieldContent.Values(
            name = FieldName("HR", emptyList()),
            icons = listOf(IconIds.HR_HEART),
            main = MainText.Words("Searching..."),
            second = null,
            nameProbe = NameProbe("142", "136"),
        )
        fun numbers(second: Second, probe: NameProbe? = words.nameProbe) =
            EmptyLayout.withNumbers(words.copy(nameProbe = probe), second)
                .let { it.main to it.second }
        val main = MainText.Text("142", live = true)
        assertEquals(main to zone, numbers(Second.Held(zone)))
        assertEquals(main to Second.Text("136", icon, live = true), numbers(Second.Missing(icon)))
        val dashes = MainText.Text("--", live = true)
        assertEquals(
            dashes to Second.Text("--", null, live = true), numbers(Second.Missing(null), null),
        )
    }

    /** An icon is centred on the capitals of its line, and moves down by the header's shift. */
    @Test
    fun theIconsFollowTheirLineAndTheirShift() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        val cell = FieldFixtures.engine(FakeMetrics).cell("238x126")
        val m = cell.m
        val name = FieldName("HR", emptyList())
        val icons = List(2) { HeaderIcon(IconIds.HR_HEART, ColourRole.MainIcon) }
        fun tops(capsTop: Double?, shift: Double): List<Pair<Double, Double>> {
            val options = HeaderOptions(NameMode.WRAP, 0.0, iconCapsTop = capsTop, iconShift = shift)
            val header = NameLines.header(cell, name, icons, options, le)
            assertEquals(m.iconLeft + 2.0 * m.iconBox, header.iconsEnd, 0.0)
            return header.ops.filterIsInstance<DrawOp.Icon>().map { it.x to it.y }
        }
        val y = m.capsTop1 + m.caps / 2.0 + m.iconDy - m.iconBox / 2.0
        val xs = listOf(m.iconLeft.toDouble(), (m.iconLeft + m.iconBox).toDouble())
        assertEquals(xs.map { it to y }, tops(null, 0.0))
        assertEquals(xs.map { it to y - 1.5 }, tops(null, -1.5))
        assertEquals(xs.map { it to y + 12.25 }, tops(m.capsTop1 + 10.0, 2.25))
    }

    /**
     * Header with the second value's line above the name: the name and the icons sit at the
     * recorded place, which no other header has.
     */
    @Test
    fun aHeaderTakesTheNamesPlaceFromItsLayout() {
        val tops = HashMap<String, Double>()
        FieldFixtures.read(FieldFixtures.FITS) { gz ->
            FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { it.isPlan }
                .forEach { case -> case.out.labelTop?.let { tops[case.id] = it } }
        }
        val passed = seconds { plan, spec, values, le ->
            val top = tops[plan.case.id] ?: return@seconds null
            val header = NameLines.header(
                cell = spec.cell,
                name = values.name,
                icons = plan.ops.takeWhile { it is DrawOp.Icon }
                    .map { HeaderIcon((it as DrawOp.Icon).id, ColourRole.MainIcon) },
                options = HeaderOptions(
                    NameMode.of(spec.style.longNames),
                    spec.style.secondaryRules.iconPairGap,
                    capsTop = top,
                    iconCapsTop = top,
                    iconDx = HeaderLayout.iconDx(spec.cell, spec.style, le).toDouble(),
                ),
                le = le,
                nameRole = ColourRole.Name,
            )
            Diff().apply { ops(EmptyLayout.headerOps(plan.ops), header.ops) }
        }
        println("LayoutPartsTest: $passed headers above the name")
        assertTrue("no such header in the fixtures", passed > 0)
    }

    /** The band of every recorded display list, from its ops alone. */
    @Test
    fun theHeaderBandIsWorkedOutAsRecorded() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val engine = FieldFixtures.engine()
        val bands = mutableMapOf<Boolean, Int>()
        val failed = mutableListOf<String>()
        FixtureLoader.plans(gz)
            .filter { it.case.palette.theme == Theme.LIGHT && it.chip == null }
            .forEach { plan ->
                val words = ((plan.case.content as? FieldContent.Values)?.main as? MainText.Words)
                val name = plan.ops.filterIsInstance<DrawOp.Line>()
                    .filter { it.face == Face.LABEL && it.text != words?.text }
                    .joinToString("\n") { it.text }
                val fit = FitInfo(0, 0, null, 0, 0, name, 0.0, null, true, null, null, null)
                val drawn = FieldPlan(plan.w, plan.h, plan.ops, fit, headerBandPx = 0)
                val band = engine.headerBandPx(drawn, plan.case.spec(engine))
                bands.merge(plan.headerBandPx > 0, 1, Int::plus)
                if (band != plan.headerBandPx) {
                    failed += "${plan.case.id}: expected ${plan.headerBandPx}, was $band"
                }
            }
        println("LayoutPartsTest: ${bands[true]} header bands, ${bands[false]} plans without one")
        assertEquals(failed.take(12).joinToString("\n  ", "\n  "), 0, failed.size)
        assertEquals(setOf(true, false), bands.keys)
    }

    /** The recorded fallback fits: the main alone, and the name on one line by the best fit. */
    @Test
    fun aValueAloneAndANameByBestFitAreAsRecorded() = FieldFixtures.read(FieldFixtures.FITS) { gz ->
        val engine = FieldFixtures.engine()
        val le = FieldFixtures.layoutEnv()
        var passed = 0
        FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { it.safe }.forEach { case ->
            val values = case.case.content as FieldContent.Values
            // Words stand alone, without a main value's size.
            if (values.main is MainText.Words) return@forEach
            val cell = engine.cell(case.case.cellKey)
            val main = (values.main as? MainText.Text)?.text ?: "--"
            // The name starts past a Header drawing's legend (KE-141): place the icons first.
            val spec = FieldSpec(cell, case.case.content, case.case.style, case.case.env)
            val placed = engine.placed(spec, SafePlan).content as FieldContent.Values
            val box = cell.m.iconBox.toDouble()
            val legends = placed.icons.sumOf { NameLines.legendPx(it, box, le) }
            val options = SafePlan.nameOptions(cell, case.case.style.secondaryRules, le)
                .copy(legends = legends)
            val name = NameLines.layout(cell, values.name, values.icons.size, options, le)
            assertEquals(case.id, case.out.m, ValueRun.aloneSize(cell, main, le))
            assertEquals(case.id, case.out.name, name.text)
            assertEquals(case.id, case.out.nameSize, name.size, 0.0)
            passed++
        }
        println("LayoutPartsTest: $passed fallback fits")
        assertTrue("no fallback fit in the fixtures", passed > 0)
    }

    @Test
    fun theSlashRunsOnTheRecordedRows() {
        val le = FieldFixtures.layoutEnv()
        val slash = SlashRule.of(FieldFixtures.metrics(), FieldTokensGen)
        assertEquals(slash, ValueRun.slash(le))
        // A little narrower than the font's own, as tall as a digit, leaning right.
        assertTrue("$slash", slash.adv < ValueRun.em("/", le))
        assertTrue("$slash", slash.h in 0.6..0.75)
        assertTrue("$slash", slash.slope > 0 && slash.th > slash.stem && slash.lsb > 0)
    }

    @Test
    fun aChipIsAsWideAsItsWidestNumber() {
        val le = FieldFixtures.layoutEnv()
        for (meter in listOf(true, false)) {
            val widths = (1..7).map { n ->
                ChipGeometry.em(zone(n), meter, FieldFixtures.layoutEnv())
            }
            assertEquals(1, widths.toSet().size)
            assertEquals(widths[0], ChipGeometry.em(zone(7), meter, le), 0.0)
        }
    }

    /** A rider with ten zones or more: the widest number has two digits, also in zone 1. */
    @Test
    fun aChipOfTenZonesHasRoomForTwoDigits() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        fun chip(n: Int, of: Int) = ChipGeometry.of(zone(n, of), 44, meter = false, le)
        val digit = chip(1, 9).textSize / 2
        assertEquals(chip(1, 9).w, chip(9, 9).w, 0.0)
        assertEquals(chip(1, 9).w + digit, chip(1, 10).w, Diff.PX)
        assertEquals(chip(1, 10).w, chip(10, 10).w, 0.0)
        // The text with its outline starts behind the padding, as in every other chip.
        assertEquals(chip(9, 9).textX, chip(10, 10).textX, Diff.PX)
    }

    private fun zone(n: Int, of: Int = 7) =
        Second.Zone(n, of, ZoneKind.POWER, "ZONE", null, live = true)

    @Test
    fun onlyAGlyphBelowTheBaselineIsLeftOutOfAFlatRun() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        fun ops(flat: Boolean) = ValueRun.place(
            "-6%/h", 100, Anchor.INK_LEFT, 4.5, 60.25, ColourRole.Secondary, le, RunBold.OFF,
            flat = flat,
        )
        assertEquals("-6%/h", ops(false).joinToString("") { "${(it as DrawOp.Glyph).ch}" })
        assertEquals(ops(false).filter { (it as DrawOp.Glyph).ch != '/' }, ops(true))
        assertTrue(ValueRun.descends('/', le))
        assertFalse(ValueRun.descends('%', le))
        assertFalse(ValueRun.descends('.', le))
    }

    /**
     * A glyph below the baseline in a compact run, other than '/': it ends on the baseline, and
     * one that is taller than the digits is squeezed to their height. No recorded value has one.
     */
    @Test
    fun aCompactRunHasNothingBelowTheBaseline() {
        val recorded = FieldFixtures.metrics()
        val le = FieldFixtures.layoutEnv(
            object : FieldMetrics by recorded {
                override fun text(face: Face, sizePx: Double, text: String): TextBox {
                    val k = sizePx / 100
                    return when (text) {
                        "," -> TextBox(20 * k, 0.0, 20 * k, ascent = 10 * k, descent = 15 * k)
                        "(" -> TextBox(30 * k, 0.0, 30 * k, ascent = 80 * k, descent = 20 * k)
                        else -> recorded.text(face, sizePx, text)
                    }
                }
            },
        )
        fun glyph(ch: String, compact: Boolean) = ValueRun.place(
            ch, 100, Anchor.RIGHT, 100.0, 60.0, ColourRole.Secondary, le, RunBold.OFF, compact,
        ).single() as DrawOp.Glyph
        // Centred in an advance of 46.
        val comma = DrawOp.Glyph(',', 100 - 33.0, 45.0, 100.0, ColourRole.Secondary)
        assertEquals(emptyList<String>(), differences(comma, glyph(",", compact = true)))
        assertEquals(60.0, glyph(",", compact = false).baseline, 0.0)
        val k = ValueRun.slash(le).h
        val bracket = DrawOp.Glyph('(', 100 - 38.0, 60 - 20 * k, 100.0, ColourRole.Secondary, k)
        assertTrue("$k", k < 1)
        assertEquals(emptyList<String>(), differences(bracket, glyph("(", compact = true)))
    }

    private fun differences(expected: DrawOp, actual: DrawOp): List<String> =
        Diff().apply { ops(listOf(expected), listOf(actual)) }.lines

    /** A value that starts with a digit keeps the room of the worst one. */
    @Test
    fun theLeadOfAValueDoesNotFollowItsFirstDigit() {
        val le = FieldFixtures.layoutEnv()
        val leads = (0..9).map { ValueRun.lead("$it:59", 88, true, le, RunBold.OFF) }.toSet()
        assertEquals(1, leads.size)
        assertTrue("$leads", leads.first() >= 0.0)
    }

    /**
     * The bearing of a value that is placed by its ink: a '0' for every last digit, so nothing
     * moves as it ticks, and the own one of any other last character.
     */
    @Test
    fun theBearingFollowsALetterAndNeverADigit() {
        val le = FieldFixtures.layoutEnv(
            object : FieldMetrics by FakeMetrics {
                override fun text(face: Face, sizePx: Double, text: String): TextBox {
                    val box = FakeMetrics.text(face, sizePx, text)
                    val inset = mapOf("1" to 0.2, "%" to 0.1)[text] ?: 0.0
                    return box.copy(inkRight = box.inkRight - inset * sizePx)
                }
            },
        )
        // The Karoo's digit is 0.46 wide, the fake font's 0.5.
        assertEquals(-2.0, ValueRun.bearing("200", 100, le), Diff.PX)
        assertEquals(-2.0, ValueRun.bearing("211", 100, le), Diff.PX)
        assertEquals(10.0, ValueRun.bearing("82%", 100, le), Diff.PX)
    }

    /** The top of a run is its tallest glyph's, wherever in the text that is. */
    @Test
    fun theTopOfARunIsItsTallestGlyphs() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        fun top(text: String) =
            ValueRun.run(text, 100, Anchor.RIGHT, 229.0, 120.0, le, RunBold.OFF).top
        assertEquals(50.0, top("8"), Diff.PX)
        assertTrue("${top(".")}", top(".") > 100)
        assertEquals(50.0, top(".8"), Diff.PX)
        assertEquals(50.0, top("8."), Diff.PX)
    }

    /** The grid's own line, 4 of 38 units into the first icon's box. */
    @Test
    fun theIconsInkStartsFourUnitsIntoTheBox() {
        val m = checkNotNull(CellTableGen.byKey("238x126"))
        assertEquals(m.iconLeft + 4 * 29 / 38.0, ValueRun.iconInkLeft(m, FieldTokensGen), 0.0)
    }

    /**
     * The last steps of the unset tile's hint, which no recorded text takes: the short hint down
     * to 60 % of the words' size, and at 60 % also where it is still too wide.
     */
    @Test
    fun aShortHintGetsSmallerDownToItsFloor() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        val cell = FieldFixtures.engine(FakeMetrics).cell("238x126")
        val full = EmptyLayout.wordsSize(le)
        val room = cell.valueRight - cell.m.iconLeft
        fun hint(letters: Int): DrawOp.Line {
            val unset = FieldContent.Unset(
                FieldName("BLEND 1", emptyList()), IconIds.DP_GLYPH, "x".repeat(99),
                "y".repeat(letters),
            )
            val style = FieldStyle(
                Layout.BASELINE, IconOrder.MAIN_FIRST, 4, Line.BELOW,
                LongNames.SHORTEN, MainSize.SAME, zoneMeter = true, dataIcons = true,
                markPlace = MarkPlace.PER_CATEGORY, lapAvgBar = false,
            )
            val spec = FieldSpec(cell, unset, style, FieldEnv(cardsOff = false))
            return EmptyLayout.plan(spec, le).ops.last() as DrawOp.Line
        }
        // A fake letter is half its size wide. Steps of 1 px, the first one that fits.
        val floor = Math.round(full * 0.6).toDouble()
        for (letters in 10..30) {
            val fits = generateSequence(full) { it - 1 }.takeWhile { it >= floor }
                .firstOrNull { letters * it / 2 <= room }
            assertEquals("$letters letters", fits ?: floor, hint(letters).size, 0.0)
        }
        assertEquals(full, hint(10).size, 0.0)
        assertTrue("${hint(19).size}", hint(19).size < 0.65 * full)
        assertEquals(floor, hint(30).size, 0.0)
    }

    /** A run without a glyph has no ink: its edges are the infinities of an empty list. */
    @Test
    fun anEmptyTextHasNoInk() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        val run = ValueRun.run("", 88, Anchor.RIGHT, 229.0, 120.0, le, RunBold.OFF)
        assertEquals(Double.POSITIVE_INFINITY, run.inkLeft, 0.0)
        assertEquals(Double.NEGATIVE_INFINITY, run.inkRight, 0.0)
        assertEquals(229.0, run.right, 0.0)
        assertEquals(0.0, ValueRun.lead("", 88, true, le, RunBold.OFF), 0.0)
    }

    @Test
    fun everyRowOfAPageLayoutNamesACell() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        fun key(name: String, full: Boolean, on: Boolean, large: Boolean = false) =
            Cells.layoutKey(name, full, on, large, le)
        for (on in listOf(true, false)) {
            val layouts = FieldTokensGen.page.layouts.let { if (on) it.on else it.off }
            for (name in layouts.keys) {
                val half = key(name, full = false, on = on)
                val full = key(name, full = true, on = on)
                // A grid has half-width rows, a list full-width ones; a mixed page has both.
                val known = listOf(half, full).filter { CellTableGen.byKey(it) != null }
                assertTrue("$name on=$on: $half, $full", known.isNotEmpty())
            }
        }
        assertEquals("238x126", key("2x5", full = false, on = true))
        assertEquals("238x126L", key("2x5", full = false, on = true, large = true))
        assertEquals("478x148", key("4", full = true, on = true, large = true))
        assertEquals("236x125", key("map3", full = false, on = true))
        assertEquals("474x125", key("map3", full = true, on = true))
    }
}

/** The characters of a value that are no digit. */
private val PUNCTUATION = setOf('.', ':', '/')
