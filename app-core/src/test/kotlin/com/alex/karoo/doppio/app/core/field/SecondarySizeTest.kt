package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.inkRight
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Secondary size −3 … 3 and Secondary font on the rider's rules ([SecondaryRules.CURRENT]), by
 * hand: the sizes are literals, so a rule that changes is noticed.
 */
class SecondarySizeTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val le = FieldFixtures.layoutEnv(FakeMetrics)
    private val header = baselineStyle.copy(layout = Layout.HEADER, secondarySize = 0)
    private val env = FieldEnv(cardsOff = false)
    private val steps = (-3..3).toList()

    /** The rider's rules, each line of Header fitted on its own. */
    private val lineAlone = object : SecondaryRules by SecondaryRules.CURRENT {
        override val linesAlike: Boolean = false
    }

    /**
     * Header's second value at −3 … 3 in a full-width cell: capitals 25 px, which 35 px of the
     * value face match, main 180 px. Default is 15 % above that.
     */
    private val full = listOf(28, 32, 36, 40, 57, 73, 90)

    /** The same in a half-width cell: capitals 23 px (32 px), main 94 px. */
    private val half = listOf(26, 30, 33, 37, 40, 44, 47)

    /** Baseline's second value beside a native main, from Header's Default to 65 %. */
    private val baselineFull = listOf(40, 56, 73, 90, 99, 108, 117)
    private val baselineHalf = listOf(37, 40, 43, 47, 51, 56, 61)

    private fun spec(second: Second, cell: String, style: FieldStyle) = FieldSpec(
        cell = engine.cell(cell),
        content = FieldContent.Values(
            name = FieldName("SPEED", listOf("SPD")),
            icons = listOf(IconIds.SPEED),
            main = MainText.Text("8", live = true),
            second = second,
            nameProbe = null,
        ),
        style = style,
        env = env,
    )

    private fun text(t: String) = Second.Text(t, IconIds.AC_AVG_TIPS_SPEED, live = true)

    // The rules.

    @Test
    fun headersStepsRunFromDefaultDownATenthAndUpToHalfTheMain() {
        val rules = SecondaryRules.CURRENT
        assertEquals(full, steps.map { rules.second(it, s0 = 35, sMax = 90) })
        assertEquals(half, steps.map { rules.second(it, s0 = 32, sMax = 47) })
    }

    /** Only a plus step takes room from the main: 90, 80, 70 % of it. */
    @Test
    fun theMainMakesRoomForPlusStepsOnly() {
        val rules = SecondaryRules.CURRENT
        assertEquals(listOf(1.0, 1.0, 1.0, 1.0, 0.9, 0.8, 0.7), steps.map(rules::mainShare))
        assertEquals(0.7, rules.leastShare, 0.0)
    }

    /** Default is half the main; the minus steps reach Header's Default, the plus steps 65 %. */
    @Test
    fun baselinesStepsRunAroundHalfTheMain() {
        val rules = SecondaryRules.CURRENT
        val shares = steps.map { rules.baselineShare(it, s0 = 35, sMax = 90, n = 180) }
        assertEquals(40.0 / 180, shares[0], 1e-12)
        listOf(0.5, 0.55, 0.6, 0.65).forEachIndexed { i, share ->
            assertEquals(share, shares[3 + i], 1e-12)
        }
        assertEquals(shares.sorted(), shares)
    }

    /** The second value starts after its icon as the name does after the icons. */
    @Test
    fun theIconGapIsTheNames() =
        assertEquals(le.tokens.type.label.iconGap, SecondaryRules.CURRENT.iconGap(le.tokens))

    @Test
    fun aStoredSizeIsItsStep() {
        assertEquals(steps, SecondarySize.entries.map { it.step })
        assertEquals(SecondarySize.DEFAULT, SecondarySize.entries.single { it.step == 0 })
    }

    /** Header's riders keep their nearest look; Baseline never read the size: Default. */
    @Test
    fun anEarlierSizeMovesByItsStyle() {
        val header = (1..6).map { SecondarySize.migrated(it, Layout.HEADER) }
        assertEquals((1..6).map { SecondarySize.nearest(it) }, header)
        val baseline = (1..6).map { SecondarySize.migrated(it, Layout.BASELINE) }
        assertEquals(List(6) { SecondarySize.DEFAULT }, baseline)
        assertEquals(null, SecondarySize.migrated(0, Layout.BASELINE))
        assertEquals(null, SecondarySize.migrated(7, Layout.HEADER))
    }

    // Header.

    @Test
    fun headerDrawsTheSecondValueAtItsStep() {
        for ((cell, px) in listOf("478x200" to full, "238x148" to half)) {
            val drawn = steps.map { step ->
                // Each line on its own: [HeaderOneMainSizeTest] holds the two lines alike.
                val style = header.copy(secondarySize = step, secondaryRules = lineAlone)
                val fit = engine.plan(spec(text("5"), cell, style)).fit
                assertEquals("$cell $step", 0, fit.stepDown)
                fit.second
            }
            assertEquals(cell, px, drawn)
        }
    }

    /**
     * A second value too long for its line steps down a size at a time to 0 at most, from the
     * rider's plus step; at 0 or a minus step it keeps its size and loses its decimals.
     */
    @Test
    fun aLongSecondStepsDownToZeroAtMost() {
        val texts = (1..14).map { "8".repeat(it) + ".5" }
        for (cell in listOf("478x200", "238x148", "478x148")) {
            for (step in steps) {
                val style = header.copy(secondarySize = step)
                val downs = texts.map { engine.plan(spec(text(it), cell, style)).fit.stepDown }
                val at = "$cell $step: $downs"
                assertTrue(at, downs.all { it in 0..maxOf(step, 0) })
                if (step <= 0) assertEquals(at, List(texts.size) { 0 }, downs)
            }
        }
    }

    /**
     * The narrow face keeps the value face's digit height: at Default 40 and 37 px of the value
     * face are 41 and 38 px of it. Its glyphs are in the label face, the main's stay in the
     * value face.
     */
    @Test
    fun headerDrawsTheNarrowFaceAtTheValueFacesHeight() {
        for ((cell, px) in listOf("478x200" to 41, "238x148" to 38)) {
            val style = header.copy(secondaryFont = SecondaryFont.NARROW)
            val plan = engine.plan(spec(text("21.5"), cell, style))
            assertEquals(cell, px, plan.fit.second)
            val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>()
            val second = glyphs.filter { it.role == ColourRole.Secondary }
            assertEquals(cell, "21.5", second.joinToString("") { "${it.ch}" })
            assertTrue(cell, second.all { it.face == Face.LABEL && it.size == px.toDouble() })
            val main = glyphs.filter { it.role == ColourRole.Text }
            assertTrue(cell, main.all { it.face == Face.VALUE })
            assertTrue(cell, plan.ops.none { it is DrawOp.Box && it.role == ColourRole.Secondary })
        }
    }

    /**
     * Header's second value stands on the right under every Long names setting: its ink ends by
     * the cell's right ink edge, and a short value starts well past the place just after its
     * icon, where the mock set it under Wrap (KE-114: Header has no left).
     */
    @Test
    fun headerSetsTheSecondValueRightUnderEveryLongNames() {
        for (cell in listOf("478x200", "238x148")) {
            for (names in LongNames.entries) {
                val spec = spec(text("21.5"), cell, header.copy(longNames = names))
                val plan = engine.plan(spec)
                val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>()
                    .filter { it.role == ColourRole.Secondary }
                val right = glyphs.maxOf {
                    it.x + FakeMetrics.text(it.face, it.size, "${it.ch}").inkRight
                }
                val icon = plan.ops.filterIsInstance<DrawOp.Icon>().last()
                val afterIcon = icon.x + icon.box + le.tokens.type.label.iconGap
                val at = "$cell $names"
                assertTrue(at, right <= spec.cell.inkRight + 1e-9)
                assertTrue(at, glyphs.first().x > afterIcon + MIN_SHIFT)
            }
        }
    }

    /** A zone chip keeps its own face and the value face's size. */
    @Test
    fun aZoneChipKeepsItsFaceInTheNarrowStyle() {
        val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)
        for (layout in Layout.entries) {
            val style = header.copy(layout = layout)
            val value = engine.plan(spec(zone, "478x200", style))
            val narrow =
                engine.plan(spec(zone, "478x200", style.copy(secondaryFont = SecondaryFont.NARROW)))
            assertEquals(layout.name, value, narrow)
        }
    }

    // Baseline.

    private fun baselineSecond(cell: String, step: Int, font: SecondaryFont): Int {
        val style = baselineStyle.copy(secondarySize = step, secondaryFont = font)
        return BaselineLayout.fit(engine.cell(cell), "8", text("5"), style, env, le).second
    }

    /** Beside a main at its native size: Header's Default at −3, half the main at Default. */
    @Test
    fun baselineSetsTheSecondValueAroundHalfTheMain() {
        for ((cell, px) in listOf("478x200" to baselineFull, "238x148" to baselineHalf)) {
            assertEquals(cell, px, steps.map { baselineSecond(cell, it, SecondaryFont.VALUE) })
        }
    }

    @Test
    fun baselineDrawsTheNarrowFaceAtTheValueFacesHeight() {
        assertEquals(93, baselineSecond("478x200", 0, SecondaryFont.NARROW))
        assertEquals(48, baselineSecond("238x148", 0, SecondaryFont.NARROW))
        val style = baselineStyle.copy(secondaryFont = SecondaryFont.NARROW)
        val plan = engine.plan(spec(text("21.5"), "478x200", style))
        val second = plan.ops.filterIsInstance<DrawOp.Glyph>().filter {
            it.role == ColourRole.Secondary
        }
        assertEquals("21.5", second.joinToString("") { "${it.ch}" })
        assertTrue(second.all { it.face == Face.LABEL })
    }

    /** The one main size of a cell is made at the style's size and font. */
    @Test
    fun theOneMainSizeFollowsTheSizeAndTheFont() {
        val cell = engine.cell("238x148")
        val same = baselineStyle.copy(mainSize = MainSize.SAME)
        val mains = steps.map { engine.sameMainSize(cell, same.copy(secondarySize = it), env) }
        assertEquals(mains.sortedDescending(), mains)
        assertTrue("$mains", mains.first() > mains.last())
    }

    /**
     * A field with a style of its own keeps to the one main size of all the others (KE-199): its
     * second value takes the room that is left, and gives none of its place away.
     */
    @Test
    fun theOneMainSizeIsThatOfAllFieldsAlsoForAStyleOfItsOwn() {
        val all = baselineStyle.copy(mainSize = MainSize.SAME, secondarySize = 0)
        for (cell in listOf("238x126", "238x148", "478x148", "478x200").map(engine::cell)) {
            val one = engine.sameMainSize(cell, all, env)
            val styles = steps.map { all.copy(secondarySize = it) }
            for (own in styles + all.copy(zoneMeter = !all.zoneMeter)) {
                val size = engine.sameMainSize(cell, own.copy(ofAll = all), env)
                assertEquals("${cell.m.key} $own", one, size)
            }
        }
    }

    /** The main gives way only where the second value would go, and as little as that takes. */
    @Test
    fun theOneMainSizeNeverCostsTheSecondValueItsPlace() {
        val small = baselineStyle.copy(mainSize = MainSize.SAME, secondarySize = -3)
        val pairs = listOf("88:88" to text("88:88"), "888" to text("-8%/h"))
        for (key in listOf("238x126", "238x148", "478x148")) {
            for (step in steps) {
                val own = small.copy(secondarySize = step)
                val held = own.copy(ofAll = small)
                assertTrue(
                    engine.sameMainSize(engine.cell(key), held, env) <=
                        engine.sameMainSize(engine.cell(key), small, env),
                )
                for ((main, second) in pairs) {
                    fun kept(style: FieldStyle) = BaselineLayout
                        .fit(engine.cell(key), main, second, style, env, le).second > 0
                    if (kept(own)) assertTrue("$key $step $main", kept(held))
                }
            }
        }
    }

    private companion object {
        /** The px a short value on the right starts past the spot just after its icon, at least. */
        const val MIN_SHIFT = 20.0
    }
}
