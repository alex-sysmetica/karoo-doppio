package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A second value with a "/" in Header's full-width cells (KE-207). The "/" reaches under its line:
 * above the name it brings the name down, and in the lowest rows the main then had too little
 * room, so "4/8" was dropped with its icon where "198" was drawn. It gets smaller instead, in that
 * line alone.
 */
class SlashSecondTest {
    private val engine = FieldFixtures.engine(BoxRowsMetrics(PlexMetrics))
    private val full = CellTableGen.all.filter { it.labelLines < 2 }.map { it.key }
    private val half = CellTableGen.all.filter { it.labelLines >= 2 }.map { it.key }
    private val slashes = listOf("4/8", "12/16", "-9%/h")
    private val steps = -3..3

    private val looks = SecondaryFont.entries.flatMap { font ->
        listOf(0, BoldStroke.MAX).map { bold ->
            baselineStyle.copy(
                layout = Layout.HEADER, secondaryFont = font, mainBold = bold, secondBold = bold,
            )
        }
    }

    private fun values(second: String) = FieldContent.Values(
        name = FieldName("POWER", emptyList()),
        icons = listOf(IconIds.BOLT),
        main = MainText.Text("245", live = true),
        second = Second.Text(second, IconIds.AC_AVG_TIPS_BOLT, live = true),
    )

    private fun plan(key: String, content: FieldContent, style: FieldStyle): FieldPlan =
        engine.plan(FieldSpec(engine.cell(key), content, style, FieldEnv(cardsOff = false)))

    private fun plan(key: String, second: String, style: FieldStyle): FieldPlan =
        plan(key, values(second), style)

    /**
     * At every Secondary size, on both lines, in both fonts, with and without the bolds, its icon
     * too. The main stays the larger number.
     */
    @Test
    fun aSlashIsDrawnInEveryFullWidthCell() {
        val all = looks.flatMap { look -> LongNames.entries.map { look.copy(longNames = it) } }
        for (key in full) for (look in all) for (line in Line.entries) for (step in steps) {
            for (text in slashes) {
                val plan = plan(key, text, look.copy(line = line, secondarySize = step))
                val fit = plan.fit
                val at = "$key $line $step $text $look: $fit"
                assertEquals(at, text, fit.secondText)
                val icons = plan.ops.filterIsInstance<DrawOp.Icon>().map { it.role }
                assertEquals(at, listOf(ColourRole.MainIcon, ColourRole.Secondary), icons)
                assertTrue(at, step - fit.stepDown >= -3)
                assertTrue(at, fit.main >= HeaderRules.FULL_FLOOR * valueSize(key, step, fit))
            }
        }
    }

    /** The three rows of a Trio are as low as the lowest full-width field in these fields. */
    @Test
    fun aSlashIsDrawnInTheLowRowsOfATrio() {
        for (w in listOf(474, 478)) for (h in 373..411) for (step in steps) {
            val view = ViewInfo(
                w, h, textSizeSp = 55, gridW = 60, gridH = 60, boundaries = true, Align.RIGHT,
                preview = false,
            )
            val row = FieldSpec(
                engine.cell(CellResolver.resolve(view, CellTableGen)),
                FieldContent.Cards(slashes.map(::values)),
                looks.first().copy(line = Line.ABOVE, secondarySize = step),
                FieldEnv(cardsOff = false),
            )
            val cards = engine.plan(row).cards
            assertEquals("$w x $h", listOf(0, 0, 0), cards.map { it.x })
            assertEquals("$w x $h $step", slashes, cards.map { it.plan.fit.secondText })
        }
    }

    /** The second value's size in px of the value face, whatever font it is drawn in. */
    private fun valueSize(key: String, step: Int, fit: FitInfo): Int {
        val m = engine.cell(key).m
        return SecondaryRules.CURRENT.second(
            step - fit.stepDown,
            s0 = JsMath.round(m.caps / FieldTokensGen.type.number.digitHeight),
            sMax = JsMath.round(0.5 * m.valueSize),
        )
    }

    /** A half-width cell has room for a "/" as it is: nothing gets smaller there for it. */
    @Test
    fun aHalfWidthCellNeedsNoSmallerSize() {
        for (key in half) for (look in looks) for (line in Line.entries) for (step in steps) {
            for (text in slashes) {
                val fit = plan(key, text, look.copy(line = line, secondarySize = step)).fit
                val at = "$key $line $step $text $look: $fit"
                assertEquals(at, text, fit.secondText)
                assertTrue(at, fit.stepDown <= maxOf(step, 0))
            }
        }
    }

    /**
     * A count can come without its total (KE-231), "3" for "3/12": in every cell it is drawn with
     * its icon, and never smaller than with the total.
     */
    @Test
    fun aCountWithoutItsTotalIsDrawnAsAnyNumber() {
        val styles = looks.flatMap { look ->
            Line.entries.flatMap { line ->
                steps.map { look.copy(line = line, secondarySize = it) }
            }
        }
        for (key in full + half) for (style in styles) {
            val alone = plan(key, "3", style)
            val at = "$key $style: ${alone.fit}"
            assertEquals(at, "3", alone.fit.secondText)
            val icons = alone.ops.filterIsInstance<DrawOp.Icon>().map { it.role }
            assertEquals(at, listOf(ColourRole.MainIcon, ColourRole.Secondary), icons)
            val ofTotal = plan(key, "3/12", style).fit
            assertTrue(at, alone.fit.second >= ofTotal.second)
        }
    }

    /** While the value is held its "--" is where the value was, and nothing else moves. */
    @Test
    fun aHeldSlashKeepsItsPlace() {
        for (key in full) for (look in looks) for (line in Line.entries) for (step in steps) {
            for (text in slashes) {
                val style = look.copy(line = line, secondarySize = step)
                val live = values(text)
                val held = plan(key, live.copy(second = Second.Held(live.second!!)), style).fit
                val at = "$key $line $step $text $look"
                assertEquals(at, "--", held.secondText)
                assertEquals(at, plan(key, live, style).fit, held.copy(secondText = text))
            }
        }
    }

    /** Above the name, the name's capitals start under the foot of the "/". */
    @Test
    fun theNameIsClearOfTheSlash() {
        var smaller = 0
        for (key in full) for (look in looks) for (step in steps) for (text in slashes) {
            val fit = plan(key, text, look.copy(line = Line.ABOVE, secondarySize = step)).fit
            val foot = fit.secondBaseline!! + PlexMetrics.SLASH_FOOT * fit.second
            assertTrue("$key $step $text $look: $fit", fit.labelTop!! > foot)
            if (fit.stepDown > maxOf(step, 0)) smaller++
        }
        assertTrue("no second value came down for its slash", smaller > 0)
    }

    /**
     * Only the line without room comes down. Below the name the "/" keeps the rider's own size, or
     * the one it steps down to there: the size it has where each line is fitted for itself.
     */
    @Test
    fun theOtherLineKeepsItsSize() {
        val alone = object : SecondaryRules by SecondaryRules.CURRENT {
            override val linesAlike: Boolean = false
        }
        var apart = 0
        for (key in full) for (look in looks) for (step in steps) for (text in slashes) {
            val below = look.copy(line = Line.BELOW, secondarySize = step)
            val above = plan(key, text, below.copy(line = Line.ABOVE)).fit
            if (above.stepDown <= maxOf(step, 0)) continue
            val at = "$key $step $text $look"
            val plan = plan(key, text, below)
            assertEquals(at, plan(key, text, below.copy(secondaryRules = alone)), plan)
            if (plan.fit.second > above.second) apart++
        }
        assertTrue("no line kept a larger second value", apart > 0)
    }

    /** What has no "/" never gets smaller than the rider's own size, or Default. */
    @Test
    fun nothingElseComesDownThatFar() {
        for (key in full) for (look in looks) for (line in Line.entries) for (step in steps) {
            for (text in listOf("198", "21.5", "45:07", "1:05:30", "-6%")) {
                val fit = plan(key, text, look.copy(line = line, secondarySize = step)).fit
                val at = "$key $line $step $text $look: $fit"
                assertEquals(at, text, fit.secondText)
                assertTrue(at, fit.stepDown <= maxOf(step, 0))
            }
        }
    }

    /**
     * The proportions of the app's own font, in em: digits 0.54 wide and 0.7 high, the round ones
     * 0.012 under the line, and a "/" that reaches 0.151 under it.
     */
    private object PlexMetrics : FieldMetrics by FakeMetrics {
        const val SLASH_FOOT = 0.151
        override val id: String = "fake/plex"

        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val advance = text.sumOf { ch ->
                when (ch) {
                    '/' -> 0.349
                    '%' -> 0.837
                    '-' -> 0.36
                    ':', '.' -> 0.29
                    else -> 0.54
                }
            } * sizePx
            val foot = when {
                '/' in text -> SLASH_FOOT
                text.any { it in "035689%" } -> 0.012
                else -> 0.0
            }
            val top = if ('/' in text || 'h' in text) 0.74 else 0.71
            return TextBox(
                advance = advance, inkLeft = 0.0, inkRight = advance, ascent = top * sizePx,
                descent = foot * sizePx,
            )
        }
    }
}
