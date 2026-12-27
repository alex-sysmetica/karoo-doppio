package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fallback plan: it never throws, and it is the recorded one.
 *
 * The recording has one fit of it per cell, style layout, name, icons and main value ([Key]),
 * worked out for every case that has these. Words without a number and the unset tile have none:
 * their plan is compared with the display lists of the same look.
 */
class SafePlanTest {
    private data class Key(
        val cell: String,
        val layout: Layout,
        val name: FieldName,
        val icons: List<IconId>,
        val main: MainText,
    )

    /** Every case of the file, whatever its tags. */
    @Test
    fun itNeverThrowsAndHasTheRecordedFit() = FieldFixtures.read(FieldFixtures.FITS) { gz ->
        val engine = FieldFixtures.engine()
        val recorded = HashMap<Key, FitOut>()
        val waiting = HashSet<Key>()
        val failed = mutableListOf<String>()
        var cases = 0
        var compared = 0
        FixtureLoader.fits(gz).filterIsInstance<FitCase>().forEach { line ->
            cases++
            val spec = line.case.spec(engine)
            val plan = try {
                engine.safePlan(spec)
            } catch (e: Throwable) {
                failed += "${line.id}: threw $e at ${e.stackTrace.firstOrNull()}"
                return@forEach
            }
            val values = line.case.content as? FieldContent.Values ?: return@forEach
            if (values.main is MainText.Words) return@forEach
            val key = Key(
                line.case.cellKey, spec.style.layout, values.name, values.icons, values.main,
            )
            if (line.safe) {
                assertEquals("${line.id}: a second line of one fit", null, recorded[key])
                recorded[key] = line.out
                waiting -= key
            }
            // The first case of a fit comes before its line, which has the same field.
            val out = recorded[key]
            if (out == null) {
                waiting += key
                return@forEach
            }
            compared++
            val diffs = differences(out, spec, plan)
            if (diffs.isNotEmpty()) failed += "${line.id}\n    ${diffs.joinToString("\n    ")}"
        }
        println(
            "SafePlanTest: $cases cases planned, ${recorded.size} recorded fits, " +
                "$compared cases compared with them, ${failed.size} failed",
        )
        assertEquals(failed.take(12).joinToString("\n  ", "\n  "), 0, failed.size)
        assertEquals("cases without a recorded fit", emptySet<Key>(), waiting)
        assertTrue("no recorded fit", recorded.isNotEmpty())
    }

    private fun differences(out: FitOut, spec: FieldSpec, plan: FieldPlan): List<String> =
        Diff().apply {
            same("w", spec.cell.m.w, plan.w)
            same("h", spec.cell.m.h, plan.h)
            same("m", out.m, plan.fit.main)
            same("s", out.s, plan.fit.second)
            same("secText", out.secText, plan.fit.secondText)
            same("step", out.step, plan.fit.step)
            same("stepDown", out.stepDown, plan.fit.stepDown)
            same("baseline", out.baseline, spec.cell.baseline.toDouble())
            near("secondBaseline", out.secondBaseline, plan.fit.secondBaseline)
            near("labelTop", out.labelTop, plan.fit.labelTop)
            near("iconY", out.iconY, plan.fit.iconY)
            same("name", out.name, plan.fit.name)
            same("nameSize", out.nameSize, plan.fit.nameSize)
            same("same", out.same, plan.fit.sameSize)
            same("cellExact", spec.cell.exact, plan.fit.cellExact)
        }.lines

    /**
     * Where a single's own plan has the name at full size and the main at its alone size, the
     * fallback is that plan, op by op. So is the unset tile's, and a single's with words.
     */
    @Test
    fun itDrawsWhatTheFieldAloneDraws() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val engine = FieldFixtures.engine()
        val parity = Parity("SafePlanTest, ops")
        FixtureLoader.plans(gz)
            .filter { it.case.palette.theme == Theme.LIGHT && it.chip == null }
            .forEach {
                val spec = it.case.spec(engine)
                val group = Group.of(engine, spec)
                val single = (spec.content as? FieldContent.Values)?.let { v -> v.second == null }
                val alone = when (group) {
                    Group.SINGLE -> spec.style.mainSize == MainSize.PER_FIELD
                    Group.EMPTY -> single != false
                    else -> false
                }
                if (!alone || !fullName(it, spec)) return@forEach
                parity.case(group, it.case.id) {
                    val plan = engine.safePlan(spec)
                    Diff().apply {
                        same("w", it.w, plan.w)
                        same("h", it.h, plan.h)
                        same("headerBandPx", it.headerBandPx, plan.headerBandPx)
                        ops(it.ops, plan.ops)
                    }.lines
                }
            }
        assertEquals(setOf(Group.SINGLE, Group.EMPTY), parity.groups)
        parity.groups.forEach(parity::check)
    }

    /** The recorded plan draws the whole name on one line at the cell's own text size. */
    private fun fullName(plan: PlanCase, spec: FieldSpec): Boolean {
        val name = when (val content = spec.content) {
            is FieldContent.Values -> content.name
            is FieldContent.Unset -> content.name
            is FieldContent.Cards -> error("no recorded case has cards")
        }
        val size = spec.cell.m.labelSize.toDouble()
        return plan.ops.any { it is DrawOp.Line && it.text == name.full && it.size == size }
    }

    // By hand, with even numbers for a font.

    private val engine = FieldFixtures.engine(FakeMetrics)
    private val cell = engine.cell("238x126")

    private val style = FieldStyle(
        layout = Layout.BASELINE,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = 3,
        line = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.SAME,
        zoneMeter = true,
        dataIcons = true,
        lapAvgBar = false,
    )

    private val live = MainText.Text("28.4", live = true)
    private val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
    private val seconds = listOf(
        null,
        text,
        Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true),
        Second.Missing(IconIds.HR_HEART),
        Second.Held(text),
    )

    private fun values(
        main: MainText = live,
        second: Second? = text,
        name: FieldName = FieldName("SPEED", emptyList()),
    ) = FieldContent.Values(name, listOf(IconIds.SPEED), main, second)

    private fun plan(
        content: FieldContent,
        layout: Layout = Layout.BASELINE,
        cell: Cell = this.cell,
        env: FieldEnv = FieldEnv(cardsOff = false),
    ) = engine.safePlan(FieldSpec(cell, content, style.copy(layout = layout), env))

    private fun icons(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Icon>()

    /** A pair whose second value is not drawn keeps the pair's colour on its main icon. */
    @Test
    fun theMainIconKeepsTheRoleOfTheFieldsOwnPlan() {
        for (main in listOf(live, MainText.Dashes, MainText.Words("Searching..."))) {
            for (second in seconds) {
                val role = if (second == null) ColourRole.SingleIcon else ColourRole.MainIcon
                val icon = icons(plan(values(main, second))).single()
                assertEquals("$main, $second", role, icon.role)
                assertEquals(IconIds.SPEED, icon.id)
            }
        }
        for (second in seconds) {
            val idle = values(live.copy(live = false), second)
            assertEquals(ColourRole.IdleIcon, icons(plan(idle)).single().role)
        }
    }

    /** No second value, no second icon, no extra, in both styles, whatever the style says. */
    @Test
    fun nothingButTheNameAndTheMainIsDrawn() {
        val expected = plan(values(second = text))
        val names = expected.ops.filterIsInstance<DrawOp.Line>().map { it.text }
        val digits = expected.ops.filterIsInstance<DrawOp.Glyph>().map { it.ch }
        assertEquals(listOf("SPEED"), names)
        assertEquals(listOf('2', '8', '4'), digits)
        // One icon, one name, three digits and the point.
        assertEquals(listOf(1, 6), listOf(icons(expected).size, expected.ops.size))
        for (layout in Layout.entries) {
            for (second in seconds.drop(1)) {
                assertEquals(expected, plan(values(second = second), layout))
            }
            val extras = listOf(
                FieldExtra.WindDial(200.0),
                FieldExtra.GearLadder(cogs = 12, current = 3, mainPx = 60),
            )
            for (extra in extras) {
                val env = FieldEnv(cardsOff = true, extra = extra)
                assertEquals(expected, plan(values(), layout, env = env))
            }
        }
    }

    /**
     * Every recorded field has one icon. A ride that has no content to fall back to has none:
     * its name and dashes. Two icons stand side by side, [SecondaryRules.iconPairGap] apart, and
     * the name starts behind them.
     */
    @Test
    fun itTakesAnyNumberOfIcons() {
        val bare = plan(
            FieldContent.Values(
                FieldName("BLEND 1", emptyList()), emptyList(), MainText.Dashes, second = null,
            ),
        )
        assertEquals(emptyList<DrawOp.Icon>(), icons(bare))
        assertEquals("BLEND 1", bare.fit.name)
        assertEquals(listOf('-', '-'), bare.ops.filterIsInstance<DrawOp.Glyph>().map { it.ch })

        val ids = listOf(IconIds.SPEED, IconIds.HR_HEART)
        val name = FieldName("ABCDE FGHIJ KL", emptyList())
        val one = plan(values(name = name))
        val two = plan(values(name = name).copy(icons = ids))
        assertEquals(ids, icons(two).map { it.id })
        val step = cell.m.iconBox + SecondaryRules.CURRENT.iconPairGap
        assertEquals(step, icons(two)[1].x - icons(two)[0].x, 0.0)
        assertTrue(two.fit.nameSize < one.fit.nameSize)
    }

    /** Best fit, where the style says two lines. A name without a short form gets smaller. */
    @Test
    fun aLongNameStaysOnOneLine() {
        // Beside one icon this cell has room for 12 letters of 14.5 px, and at 85 % for 14.
        fun name(full: String, vararg shorts: String): FitInfo =
            plan(values(name = FieldName(full, shorts.toList()))).fit

        val own = cell.m.labelSize.toDouble()
        val near = name("ABCDE FGHIJ KL")
        assertEquals("ABCDE FGHIJ KL", near.name)
        assertTrue("${near.nameSize}", near.nameSize >= 0.85 * own && near.nameSize < own)
        assertEquals("SHORT NAME", name("ABCDE FGHIJ KLMNO PQRST", "SHORT NAME").name)
        assertEquals(own, name("ABCDE FGHIJ KLMNO PQRST", "SHORT NAME").nameSize, 0.0)
        val small = name("ABCDE FGHIJ KLMNO PQRST")
        assertEquals("ABCDE FGHIJ KLMNO PQRST", small.name)
        assertTrue("${small.nameSize}", small.nameSize < 0.85 * own)
        // Under half the size too, so that a name never runs into the icon.
        val longest = name("A".repeat(60))
        assertTrue("${longest.nameSize}", 60 * longest.nameSize / 2 <= 186)
    }

    /** The recording has no main value that is too wide to stand alone, and none with a '/'. */
    @Test
    fun aWideMainGetsSmallerAndKeepsTheFontsSlash() {
        // Six digits of 0.46 em and two colons of 0.22 em in 220 px.
        val wide = plan(values(MainText.Text("12:34:56", live = true)))
        assertEquals(listOf(88, 68), listOf(cell.m.valueSize, wide.fit.main))
        assertTrue(wide.ops.filterIsInstance<DrawOp.Glyph>().all { it.size == 68.0 })
        val slash = plan(values(MainText.Text("3/9", live = true)))
            .ops.filterIsInstance<DrawOp.Glyph>().single { it.ch == '/' }
        assertEquals(listOf(cell.baseline.toDouble(), 1.0), listOf(slash.baseline, slash.scaleY))
    }

    /** The field without a number has its words, the unset tile its glyph and its hint. */
    @Test
    fun aFieldWithoutANumberKeepsItsLook() {
        val words = plan(values(MainText.Words("No Route"), text), Layout.HEADER)
        assertEquals(
            listOf("SPEED", "No Route"),
            words.ops.filterIsInstance<DrawOp.Line>().map { it.text },
        )
        assertEquals(0, words.fit.main)
        val unset = FieldContent.Unset(
            FieldName("BLEND 1", emptyList()), IconIds.DP_GLYPH,
            "Open Doppio to configure it", "Open Doppio",
        )
        val own = engine.plan(FieldSpec(cell, unset, style, FieldEnv(cardsOff = false)))
        assertEquals(own, plan(unset))
        val long = unset.copy(name = FieldName("ABCDE FGHIJ KLMNO PQRST", emptyList()))
        assertEquals("ABCDE FGHIJ KLMNO PQRST", plan(long).fit.name)
    }

    /** Every cell, and views that are no cell of the Karoo, down to one that holds nothing. */
    @Test
    fun itPlansInEveryCell() {
        val contents = listOf(
            values(),
            values(MainText.Text("", live = true)),
            values(MainText.Text("-12:34:56 km/h", live = true), name = FieldName("", emptyList())),
            values(MainText.Dashes, null),
            values(MainText.Words("No GPS Signal")),
            FieldContent.Unset(FieldName("B", emptyList()), IconId("gone"), "Open it", "Open"),
        )
        val views = listOf(238 to 126, 478 to 721, 120 to 60, 40 to 40, 1 to 1, 0 to 0)
        val cells = CellTableGen.all.map { engine.cell(it.key) } + views.map { (w, h) ->
            val view = ViewInfo(w, h, 50, 30, 12, boundaries = true, Align.RIGHT, preview = false)
            engine.cell(CellResolver.resolve(view, CellTableGen))
        }
        for (one in cells) {
            for (content in contents) {
                for (layout in Layout.entries) {
                    val plan = plan(content, layout, one)
                    assertEquals(listOf(one.m.w, one.m.h), listOf(plan.w, plan.h))
                    assertEquals(one.exact, plan.fit.cellExact)
                    val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>()
                    assertTrue(glyphs.all { it.size >= 1.0 })
                }
            }
        }
    }
}
