package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.BaselineFit
import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.ChipGeometry
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.PairRoom
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the recorded Baseline cases do not show by themselves: the room a pair leaves free, the
 * forced main, what a tick keeps, and the ways to fit a second value that the app does not offer
 * yet. The fits and the display lists are in [FitParityTest] and [PlanParityTest].
 */
class BaselineLayoutTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)

    private val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)

    private fun spec(
        main: MainText = MainText.Text("28.4", live = true),
        second: Second? = text,
        cell: String = "238x126",
        style: FieldStyle = baselineStyle,
        probe: NameProbe? = null,
    ) = FieldSpec(
        cell = engine.cell(cell),
        content = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
            nameProbe = probe,
        ),
        style = style,
        env = FieldEnv(cardsOff = false),
    )

    private fun le(metrics: FieldMetrics = FakeMetrics): LayoutEnv =
        FieldFixtures.layoutEnv(metrics)

    private fun room(spec: FieldSpec, mainPx: Int? = null): PairRoom =
        BaselineLayout.planPair(spec, le(), mainPx)

    /** The rider's room between the main and the second value: a tenth of the main, 8 px least. */
    private fun gap(m: Int): Double = max(8.0, 0.1 * m)

    /**
     * The rider's rules as the script the layout rules come from worked out the sizes some tests
     * pin: the mock's room, a fifth of the main and 12 px at least, and the icon line where the
     * cell's icon box puts it, not at the right inset ([SecondaryRules.baselineInkAtInset]).
     */
    private val script = object : SecondaryRules by SecondaryRules.CURRENT {
        override fun baselineGap(main: Int, tokens: FieldTokens): Double =
            max(tokens.proposal.gapMin.toDouble(), tokens.proposal.gapRatio * main)

        override val baselineInkAtInset: Boolean = false
    }

    private fun mainLeft(spec: FieldSpec, main: String, m: Int): Double =
        spec.cell.valueRight - ValueRun.em(main, le()) * m

    // The one main size of a cell.

    /** Every recorded Baseline size: each cell, with and without the cards and the meter. */
    @Test
    fun theOneMainSizeIsAsRecorded() = FieldFixtures.read(FieldFixtures.FITS) { gz ->
        val engine = FieldFixtures.engine()
        var sizes = 0
        FixtureLoader.fits(gz).filterIsInstance<SameCase>()
            .filter { it.style.layout == Layout.BASELINE }
            .forEach {
                val size = engine.sameMainSize(engine.cell(it.cellKey), it.style, it.env)
                assertEquals(it.id, it.main, size)
                sizes++
            }
        println("BaselineLayoutTest: $sizes sizes of Same for all")
        assertTrue("$sizes sizes", sizes > 0)
    }

    /**
     * A Header field may ask the same fit: only the main size, the meter, the fit and the
     * Secondary size and font count.
     */
    @Test
    fun theFitDoesNotReadTheLayout() {
        val same = baselineStyle.copy(mainSize = MainSize.SAME)
        for (style in listOf(baselineStyle, same)) {
            val header = style.copy(layout = Layout.HEADER, line = Line.ABOVE)
            val fits = listOf(style, header).map {
                val cell = engine.cell("238x126")
                BaselineLayout.fit(cell, "12:34", text, it, FieldEnv(cardsOff = false), le())
            }
            assertEquals(fits[0], fits[1])
            assertTrue("${fits[0]}", fits[0].second > 0)
        }
    }

    /**
     * No cell of the table tells it from rounding: four fifths of 82 are 65.6. With the icon line
     * where the cell's box puts it, as the case was built ([script]).
     */
    @Test
    fun theHeldMainIsFourFifthsRoundedDown() {
        val row = engine.cell("238x126").m.copy(valueSize = 82)
        val cell = engine.cell(ResolvedCell(row, exact = false, note = "by hand"))
        val time = text.copy(text = "88:88")
        val env = FieldEnv(cardsOff = false)
        val style = baselineStyle.copy(secondaryRules = script)
        val held = listOf("88:88", "888", "88.8")
            .map { BaselineLayout.fit(cell, it, time, style, env, le()) }
            .filter { it.step == 3 }
        assertEquals(setOf(65), held.map { it.main }.toSet())
    }

    /**
     * Four fifths of the native size are still large enough, so the second value has its full
     * share there. No recorded pair gets to that very size: four fifths of 180 are 144.
     */
    @Test
    fun fourFifthsOfTheNativeSizeAreLargeEnough() {
        val native = engine.cell("478x200").m
        assertEquals(180, native.valueSize)
        val sizes = (200..native.w).map { w ->
            val row = native.copy(w = w)
            val cell = engine.cell(ResolvedCell(row, exact = false, note = "by hand"))
            val env = FieldEnv(cardsOff = false)
            BaselineLayout.fit(cell, "888", text.copy(text = "88"), baselineStyle, env, le())
        }.filter { it.step == 1 }
        assertEquals(144, sizes.minOf { it.main })
        assertEquals(72, sizes.first { it.main == 144 }.second)
    }

    // What each layout takes.

    @Test
    fun aPairAndASingleHaveTheirOwnLayout() {
        assertThrows(IllegalArgumentException::class.java) { room(spec(second = null)) }
        assertThrows(IllegalArgumentException::class.java) { SingleLayout.plan(spec(), le()) }
    }

    // The room beside a pair.

    @Test
    fun thePlanOfAPairIsItsRoomsPlan() {
        for (second in listOf(text, zone, Second.Missing(null), Second.Held(text))) {
            val spec = spec(second = second)
            val room = room(spec)
            assertEquals(BaselineLayout.plan(spec, le()), room.plan)
            assertEquals(room.plan.ops.size, room.extraAt)
            assertEquals(room.plan.fit.main, room.main)
            assertEquals(true, room.dial)
            assertEquals(null, room.dialTop)
        }
    }

    /** The fake font's ink fills its advance, so the ink of a run is known by hand. */
    @Test
    fun theRoomEndsLeftOfTheLeftmostValueDrawn() {
        val pair = spec()
        val room = room(pair)
        val fit = room.plan.fit
        val left = mainLeft(pair, "28.4", fit.main) - gap(fit.main) -
            ValueRun.em("21.5", le()) * fit.second
        assertEquals(left, room.valuesLeft, Diff.PX)
        // A digit is centred in an advance of 0.46: its ink of 0.5 starts 0.02 further left, and
        // a '2' ends its ink 0.02 before that.
        assertEquals(left - 0.04 * fit.second - 8, room.freeRight, Diff.PX)

        val chip = room(spec(second = zone))
        val rim = chip.plan.ops.first { it is DrawOp.Box && it.role is ColourRole.ZoneRim }
            as DrawOp.Box
        assertEquals(rim.l, chip.valuesLeft, 0.0)
        assertEquals(rim.l - 8, chip.freeRight, 0.0)

        // Without a number the "--" is the leftmost value.
        val missing = room(spec(second = Second.Missing(null)))
        val dashes = missing.plan.fit
        val dashesLeft = mainLeft(pair, "28.4", dashes.main) - gap(dashes.main) -
            ValueRun.em("--", le()) * dashes.second
        assertEquals(dashesLeft, missing.valuesLeft, Diff.PX)

        // A second value that has no room leaves the main alone.
        val alone = room(spec(second = Second.Text("8".repeat(30), icon = null, live = true)))
        assertEquals(0, alone.plan.fit.second)
        val m = alone.main
        assertEquals(mainLeft(pair, "28.4", m), alone.valuesLeft, Diff.PX)
        assertEquals(alone.valuesLeft - 0.04 * m - 8, alone.freeRight, Diff.PX)
    }

    /**
     * The recorded pairs with a wind dial: the dial comes after the pair's ops, and it has the
     * room. Every recorded one is as large as the main's digits let it be, so none of them
     * touches the room's end: that is worked out by hand above.
     */
    @Test
    fun theRecordedDialsFitTheRoom() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val engine = FieldFixtures.engine()
        val le = FieldFixtures.layoutEnv()
        var dials = 0
        FixtureLoader.plans(gz)
            .filter {
                it.case.palette.theme == Theme.LIGHT && it.case.env.extra is FieldExtra.WindDial
            }
            .filter { it.case.style.layout == Layout.BASELINE }
            .forEach {
                val placed = engine.placed(it.case.spec(engine), BaselineLayout)
                val room = BaselineLayout.planPair(placed, le)
                val diff = Diff().apply { ops(it.ops.take(room.extraAt), room.plan.ops) }
                assertEquals(it.case.id, emptyList<String>(), diff.lines)
                val track = it.ops[room.extraAt] as DrawOp.Arc
                val left = placed.cell.m.iconLeft + 4
                val size = 2 * (track.cx - left)
                assertEquals(it.case.id, 0.8 * 0.723 * room.main, size, Diff.PX)
                assertTrue("${it.case.id}: $size", left + size <= room.freeRight)
                dials++
            }
        println("BaselineLayoutTest: $dials dials")
        assertTrue("no dial in the fixtures", dials > 0)
    }

    @Test
    fun aForcedMainKeepsTheSecondValueAsItWasFitted() {
        for (second in listOf(text, zone)) {
            for (size in MainSize.entries) {
                val spec = spec(second = second, style = baselineStyle.copy(mainSize = size))
                val fitted = room(spec)
                val forced = room(spec, mainPx = 60)
                assertNotEquals(60, fitted.main)
                assertEquals(60, forced.main)
                assertEquals(fitted.plan.fit.copy(main = 60), forced.plan.fit)
                // The header does not move, the main keeps its right edge and its baseline.
                val header = { room: PairRoom ->
                    room.plan.ops.filter {
                        it is DrawOp.Icon || (it is DrawOp.Line && it.face == Face.LABEL)
                    }
                }
                assertEquals(header(fitted), header(forced))
                val main = ValueRun.place(
                    "28.4", 60, Anchor.RIGHT, spec.cell.valueRight, spec.cell.baseline.toDouble(),
                    ColourRole.Text, le(), RunBold.OFF,
                )
                assertTrue("${forced.plan.ops}", forced.plan.ops.containsAll(main))
                // The gap is the drawn main's: 8 px here, the least.
                val width = if (second is Second.Zone) {
                    ChipGeometry.of(second, forced.plan.fit.second, meter = true, le()).w
                } else {
                    ValueRun.em("21.5", le()) * forced.plan.fit.second
                }
                val left = mainLeft(spec, "28.4", 60) - gap(60) - width
                assertEquals(left, forced.valuesLeft, Diff.PX)
            }
        }
        val large = room(spec(cell = "478x200"), mainPx = 100)
        val left = mainLeft(spec(cell = "478x200"), "28.4", 100) - gap(100) -
            ValueRun.em("21.5", le()) * large.plan.fit.second
        assertEquals(left, large.valuesLeft, Diff.PX)
    }

    // What is drawn.

    /** "--" takes the place of the number the pair was fitted with: nothing else moves. */
    @Test
    fun dashesKeepTheFitOfTheNumber() {
        val number = spec(main = MainText.Text("12:34", live = true))
        val dashes = spec(main = MainText.Dashes, probe = NameProbe("12:34", "21.5"))
        val withNumber = room(number).plan
        val withDashes = room(dashes).plan
        assertEquals(withNumber.fit, withDashes.fit)
        fun rest(plan: FieldPlan) = plan.ops.filter {
            !(it is DrawOp.Glyph && it.role == ColourRole.Text) &&
                !(it is DrawOp.Box && it.role == ColourRole.Text)
        }
        assertEquals(rest(withNumber), rest(withDashes))
        val main = withDashes.ops.filter { it is DrawOp.Glyph && it.role == ColourRole.Text }
        val expected = ValueRun.place(
            "--", withDashes.fit.main, Anchor.RIGHT, dashes.cell.valueRight,
            dashes.cell.baseline.toDouble(), ColourRole.Text, le(), RunBold.OFF,
        )
        assertEquals(expected, main)
    }

    /** The name makes room for an icon that is drawn, not for the second value itself. */
    @Test
    fun aSecondValueWithoutAnIconLeavesTheNameItsRoom() {
        fun plan(icon: IconId?): FieldPlan {
            val spec = spec(second = text.copy(icon = icon))
            val name = FieldName("AVERAGE PACE", listOf("PACE"))
            val content = (spec.content as FieldContent.Values).copy(name = name)
            return room(spec.copy(content = content)).plan
        }
        assertTrue(plan(icon = null).fit.second > 0)
        assertEquals("AVERAGE PACE", plan(icon = null).fit.name)
        assertEquals("PACE", plan(text.icon).fit.name)
    }

    @Test
    fun onlyAnIconOfAValueThatIsNotLiveIsIdle() {
        fun roles(main: Boolean, second: Boolean, zone: Boolean, order: IconOrder): List<Any> {
            val value = if (zone) this.zone.copy(live = second) else text.copy(live = second)
            val style = baselineStyle.copy(iconOrder = order)
            return room(spec(MainText.Text("28.4", main), value, style = style)).plan.ops
                .filterIsInstance<DrawOp.Icon>().map { it.role }
        }
        val main = ColourRole.MainIcon
        val idle = ColourRole.IdleIcon
        val second = ColourRole.Secondary
        for (zone in listOf(false, true)) {
            val first = IconOrder.MAIN_FIRST
            assertEquals(listOf(main, second), roles(main = true, second = true, zone, first))
            assertEquals(listOf(idle, second), roles(main = false, second = true, zone, first))
            assertEquals(listOf(main, idle), roles(main = true, second = false, zone, first))
            assertEquals(
                listOf(second, idle),
                roles(main = false, second = true, zone, IconOrder.SECONDARY_FIRST),
            )
        }
        val single = spec(MainText.Text("28.4", live = false), second = null)
        val icon = engine.plan(single).ops.first() as DrawOp.Icon
        assertEquals(ColourRole.IdleIcon, icon.role)
    }

    // What a tick keeps.

    /**
     * Two texts of one shape share a fit, and each is drawn as it is: without its decimals where
     * the fit has no room for them.
     */
    @Test
    fun aTickKeepsTheFitAndDrawsItsOwnText() {
        val le = le()
        fun second(value: String, spec: FieldSpec): FieldPlan {
            val content = (spec.content as FieldContent.Values).copy(second = text.copy(value))
            return BaselineLayout.plan(spec.copy(content = content), le)
        }
        val roomy = spec(cell = "478x200")
        assertEquals("9.4", second("9.4", roomy).fit.secondText)
        assertEquals("9.6", second("9.6", roomy).fit.secondText)
        val tight = CellTableGen.all.map { spec(MainText.Text("12:34", true), cell = it.key) }
            .first { second("123.4", it).fit.let { fit -> fit.second > 0 && fit.step > 1 } }
        assertEquals("123", second("123.4", tight).fit.secondText)
        assertEquals("124", second("123.6", tight).fit.secondText)
    }

    /** With the shapes kept, a tick measures no name again: it only places glyphs. */
    @Test
    fun aTickDoesNotFitTheNameAgain() {
        var labels = 0
        val counting = object : FieldMetrics by FakeMetrics {
            override fun text(face: Face, sizePx: Double, text: String): TextBox {
                if (face == Face.LABEL) labels++
                return FakeMetrics.text(face, sizePx, text)
            }
        }
        val le = le(counting)
        BaselineLayout.plan(spec(), le)
        assertTrue("$labels", labels > 0)
        labels = 0
        val tick = spec(MainText.Text("29.5", live = true), text.copy(text = "30.6"))
        BaselineLayout.plan(tick, le)
        assertEquals(0, labels)
        BaselineLayout.plan(spec(MainText.Text("129.5", live = true)), le)
        assertTrue("$labels", labels > 0)
    }

    // The ways to fit a second value. The app has the compact slash only.

    /** A font whose '/' leans and whose '1' has a stem, so it has a compact slash. */
    private object SlashMetrics : FieldMetrics by FakeMetrics {
        override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
            List(2 * sizePx) { y -> RowInk(y, 0.08 * sizePx, sizePx - 0.3 * y) }
    }

    private fun fitted(way: SecondaryFit, cell: String, main: String, second: Second): FieldPlan =
        BaselineLayout.plan(
            spec(
                MainText.Text(main, live = true), second, cell,
                baselineStyle.copy(secondaryFit = way),
            ),
            le(SlashMetrics),
        )

    @Test
    fun theSmallerWaysTakeASmallerShareOfTheMain() {
        fun size(way: SecondaryFit) = fitted(way, "478x200", "28", text.copy(text = "21")).fit
        val native = engine.cell("478x200").m.valueSize
        for (way in SecondaryFit.entries) {
            assertEquals(native, size(way).main)
            assertEquals(1, size(way).step)
        }
        assertEquals(90, size(SecondaryFit.COMPACT_SLASH).second)
        assertEquals(81, size(SecondaryFit.SMALLER).second)
        assertEquals(81, size(SecondaryFit.BOTH).second)
    }

    /** Where the width held the second value, the smaller ways stay under nine tenths of it. */
    @Test
    fun theSmallerWaysAreSmallerInEveryCell() {
        val steps = mutableSetOf<Int>()
        val pairs = listOf("88:88" to "88:88", "888" to "88:88", "88:88" to "888.8")
        for (cell in CellTableGen.all) {
            for ((main, second) in pairs) {
                val value = text.copy(text = second)
                val slash = fitted(SecondaryFit.COMPACT_SLASH, cell.key, main, value).fit
                if (slash.step != 3 && slash.step != 4) continue
                for (way in listOf(SecondaryFit.SMALLER, SecondaryFit.BOTH)) {
                    val fit = fitted(way, cell.key, main, value).fit
                    val most = (slash.second * 0.9 + 0.5).toInt()
                    assertTrue("$cell $main $second $way: $fit", fit.second in 1..most)
                    // The floor is smaller by the same share.
                    val floor = (cell.secFloor * 0.9 + 0.5).toInt()
                    assertTrue("$cell $main $second $way: $fit", fit.second >= floor)
                    steps += slash.step
                }
            }
        }
        assertEquals(setOf(3, 4), steps)
    }

    /**
     * Under Same for all each way has its own main size, and the share is of what the compact
     * slash gets under its own. The sizes are worked out apart from this code, by the script
     * that the layout rules come from, with this font, from the cell's own icon line
     * ([script]).
     */
    @Test
    fun eachWayHasItsOwnOneMainSize() {
        val le = le(SlashMetrics)
        fun fit(way: SecondaryFit, cell: String, main: String, second: String): BaselineFit {
            val style = baselineStyle.copy(
                mainSize = MainSize.SAME,
                secondaryFit = way,
                secondaryRules = script,
            )
            val env = FieldEnv(cardsOff = false)
            return BaselineLayout.fit(
                engine.cell(cell), main, text.copy(text = second), style, env, le,
            )
        }
        val slash = fit(SecondaryFit.COMPACT_SLASH, "474x167", "88:88", "-8%/h")
        assertEquals(BaselineFit(main = 137, second = 64, step = 3, same = 137), slash)
        assertEquals(
            listOf(
                BaselineFit(main = 141, second = 55, step = 3, same = 141),
                BaselineFit(main = 141, second = 58, step = 3, same = 141),
                BaselineFit(main = 129, second = 49, step = 3, same = 129),
                BaselineFit(main = 70, second = 25, step = 3, same = 70),
            ),
            listOf(
                fit(SecondaryFit.SMALLER, "474x167", "88:88", "-8%/h"),
                fit(SecondaryFit.BOTH, "474x167", "88:88", "-8%/h"),
                fit(SecondaryFit.SMALLER, "478x148", "1:23:45", "888"),
                fit(SecondaryFit.BOTH, "236x125", "88:88", "88:88"),
            ),
        )
    }

    @Test
    fun onlyTheSmallerWayKeepsTheFontsSlash() {
        val rate = text.copy(text = "-6%/h")
        fun slashes(way: SecondaryFit) = fitted(way, "478x200", "28", rate).ops
            .filter { it is DrawOp.Poly || (it is DrawOp.Glyph && it.ch == '/') }
        assertTrue(slashes(SecondaryFit.COMPACT_SLASH).single() is DrawOp.Poly)
        assertTrue(slashes(SecondaryFit.BOTH).single() is DrawOp.Poly)
        assertTrue(slashes(SecondaryFit.SMALLER).single() is DrawOp.Glyph)
    }
}
