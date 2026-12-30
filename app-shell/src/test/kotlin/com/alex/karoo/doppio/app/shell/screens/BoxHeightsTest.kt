package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Heights
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One row component (rules 2 and 2b) on every screen that builds a row, an option, a switch or a
 * card with a title, in every English state, on widths of [WIDTHS] px a character that no fixture
 * holds. Each box is as high as its lines need, by the kit's one rule for its kind ([Heights]),
 * and no box of a list overlaps the next. At 20 and 40 px a character titles take two lines or
 * more on every one of these screens: their boxes grow, and the boxes under them move down.
 */
class BoxHeightsTest {
    @Test
    fun everyBoxIsAsHighAsItsLinesNeed() {
        val wrapped = PAGES.keys.associateWith { 0 }.toMutableMap()
        PAGES.forEach { (screen, optionMin) ->
            val lines = ScreenFixtures.lines(EN).filter { it.screen == screen }
            assertTrue("no line of ${screen.id}", lines.isNotEmpty())
            val widths = WIDTHS + listOfNotNull(ONE_WORD.takeIf { screen == ScreenId.STYLE })
            lines.forEach { line ->
                widths.forEach { px ->
                    val where = "${line.where} at $px px a character"
                    val ctx = HomeFieldChecks.measuredByLength(line.ctx(), px)
                    val boxes = Screens.screen(line.route).build(ctx).boxes()
                    assertTrue(where, boxes.isNotEmpty())
                    val options = boxes.filterIsInstance<Option>()
                    // Long names: both options take the taller one's height.
                    val optionH = options.maxOfOrNull { it.height(optionMin) }
                        .takeIf { screen == ScreenId.SETUP2 }
                    boxes.forEach { box ->
                        val h = when (box) {
                            is Option -> optionH ?: box.height(optionMin)
                            else -> box.height()
                        }
                        assertEquals("$where: ${box.id.id}", h, box.rect.h, 0.0)
                    }
                    boxes.sortedBy { it.rect.y }.zipWithNext { a, b ->
                        assertTrue(
                            "$where: ${b.id.id} at ${b.rect.y} over ${a.id.id}",
                            b.rect.y >= a.rect.y + a.rect.h,
                        )
                    }
                    wrapped[screen] = wrapped.getValue(screen) + boxes.count { it.titleLines() > 1 }
                }
            }
        }
        println("boxes with a wrapped title: $wrapped")
        wrapped.forEach { (screen, n) -> assertTrue("no title wraps on ${screen.id}", n > 0) }
    }

    /**
     * On every screen, in every recorded state, language and voice, on the recorded widths: a text
     * that keeps the box the design draws for it, such as a heading, holds no more lines than the
     * box has room for. What is under it does not move, so one line more would lie over it
     * (KE-237).
     */
    @Test
    fun noTextIsLongerThanItsFixedBoxInAnyLanguage() {
        val grow = setOf(TextStyle.BODY, TextStyle.SMALL)
        val wrong = mutableSetOf<String>()
        var checked = 0
        ScreenFixtures.lines().forEach { line ->
            Screens.screen(line.route).build(line.ctx()).elements.filterIsInstance<Text>()
                .filter { it.style !in grow && it.lines.size > 1 || it.style == TextStyle.H2 }
                .forEach { text ->
                    checked++
                    if (text.lines.size * text.style.pitchPx > text.rect.h + 1) {
                        wrong += "${line.where}: ${text.lines} in ${text.rect.h} px"
                    }
                }
        }
        assertTrue("no heading was checked", checked > 0)
        assertEquals("texts over what is under them", emptySet<String>(), wrong)
    }

    /**
     * On every screen, in every English state, at [WIDTHS] px a character: a body or small text
     * that scrolls holds its lines at its own pitch, and a setting's name is as high as its lines.
     */
    @Test
    fun everyTextHoldsItsLines() {
        val grow = setOf(TextStyle.BODY, TextStyle.SMALL)
        // Style's settings, and the setup's strips.
        val names = setOf(TextStyle.LABEL, TextStyle.TITLE)
        ScreenFixtures.lines(EN).forEach { line ->
            WIDTHS.forEach { px ->
                val ctx = HomeFieldChecks.measuredByLength(line.ctx(), px)
                val texts = Screens.screen(line.route).build(ctx).elements.filterIsInstance<Text>()
                texts.forEach { t ->
                    val where = "${line.where} at $px px a character: ${t.id.id}"
                    val need = ceil(t.pitchPx * t.lines.size)
                    when {
                        t.style in grow && !t.fixed -> assertTrue(where, t.rect.h >= need)
                        t.style in names -> assertEquals(where, need, t.rect.h, 0.0)
                    }
                }
            }
        }
    }

    /** The boxes with a title the kit sizes: rows but bands, switches, options, cards. */
    private fun ScreenFrame<BuildCtx>.boxes(): List<Element> = elements.filter {
        when (it) {
            is Row -> it.kind != RowKind.SECTION
            is SwitchBox, is Option, is FieldCard -> true
            is Card -> it.kind == CardKind.HINT
            else -> false
        }
    }

    private fun Element.height(): Double = when (this) {
        is Row -> Heights.row(title.size, sub.size, tag)
        is SwitchBox -> Heights.switchBox(title.size)
        is FieldCard -> Heights.card(title.size, sub.size, tags.size)
        is Card -> Heights.hint(title.size, lines.sumOf { it.size })
        else -> error("no box: $id")
    }

    /**
     * [min]: the least height of the page's options; `null`, the value picker's, which have none
     * ([Heights.listOption]). A language option's sub stands on its title's line, so only the title
     * adds height.
     */
    private fun Option.height(min: Int?): Double {
        if (min == null) return Heights.listOption(title.size, sub.size, tag)
        return Heights.option(
            title.size,
            if (variant == OptionVariant.LANGUAGE) 0 else sub.size,
            min,
        )
    }

    private fun Element.titleLines(): Int = when (this) {
        is Row -> title.size
        is SwitchBox -> title.size
        is Option -> title.size
        is FieldCard -> title.size
        is Card -> title.size
        else -> 0
    }

    private companion object {
        val EN = Lang("en")

        /**
         * 8 px a character: most titles and lines on one line; 20 px: many on two or more; 40 px:
         * every title of two words or more, and a long word broken.
         */
        val WIDTHS = listOf(8.0, 10.0, 20.0, 40.0)

        /**
         * Style's two rows are named by one word each, Presets and Colour: at 60 px a character
         * Presets is wider than its column and breaks, as a long word does.
         */
        const val ONE_WORD = 60.0

        /**
         * The screens with such boxes, and the least height of their options: the value pickers
         * 84, the language lists 72, Long names 108; `null` where a page has no option.
         */
        val PAGES: Map<ScreenId, Int?> = mapOf(
            ScreenId.HOME to null,
            ScreenId.SETTINGS to null,
            ScreenId.FIELDS to null,
            ScreenId.FIELD to null,
            ScreenId.BLENDS to null,
            ScreenId.PICK_VALUE to null,
            ScreenId.STYLE to null,
            ScreenId.LANG to 72,
            ScreenId.LANG_SET to 72,
            ScreenId.SETUP2 to 108,
        )
    }
}
