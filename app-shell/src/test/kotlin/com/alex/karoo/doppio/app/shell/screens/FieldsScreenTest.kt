package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `fields` against the fixture in every exported state and five languages, and what no fixture
 * line holds: the cards' chevron, and a Blend whose value this build does not know.
 */
class FieldsScreenTest {
    private val en = Lang("en")

    /**
     * Six states in five languages and `fields_en` in four (no English run): a state lost from
     * every language fails here too.
     */
    @Test
    fun everyLineOfFieldsIsTheScreen() {
        assertEquals(FIELDS_LINES, HomeFieldChecks.parity(ScreenId.FIELDS, FieldsScreen))
    }

    /** Ten cards, Blend 1 first, each with a chevron and a preview of 150 px; ● opens it. */
    @Test
    fun everyBlendHasACardThatOpensIt() {
        val line = ScreenFixtures.line(en, "fields__filled")
        val ctx = line.ctx()
        val frame = FieldsScreen.build(ctx)
        val cards = frame.elements.filterIsInstance<FieldCard>()
        assertEquals((0 until 10).map { "f$it" }, cards.map { it.id.id })
        assertTrue(cards.all { it.chevron && it.previewW == 150 && !it.selected })
        assertEquals(StopId("f0"), frame.start)
        frame.stops.forEachIndexed { i, stop ->
            assertEquals(Route(ScreenId.FIELD, slot = Slot(i + 1)), stop.press(ctx)?.go)
        }
    }

    /**
     * A Blend that holds a value this build does not know is an empty cup: its card says Empty
     * cup, shows the empty cup and is no house blend. The record stays as stored.
     */
    @Test
    fun aBlendWithAnUnknownValueIsAnEmptyCup() {
        val line = ScreenFixtures.line(en, "fields__filled")
        val unknown = FieldConfig(ValueId("SPEED"), ValueId("NOT_IN_THIS_BUILD"))
        val editor = FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, unknown))
        val frame = FieldsScreen.build(line.ctx(editor))
        val card = frame.card("f0")
        assertEquals(listOf("Empty cup"), card.title)
        assertEquals(listOf("Blend 1"), card.sub)
        assertNull(card.field.content)
        assertEquals("Empty cup", card.field.emptyWords)
        assertEquals("Blend 1. Empty cup", frame.stops.first().spoken.label)
        assertEquals(unknown, editor.ui.fields.first())
    }

    /** A second value without a main is an empty cup here too, and stays stored. */
    @Test
    fun aSecondValueWithoutAMainIsAnEmptyCup() {
        val line = ScreenFixtures.line(en, "fields__filled")
        val card = FieldsScreen.build(line.ctx()).card("f3")
        assertEquals(ValueId("CADENCE"), line.ui.fields[3].second)
        assertEquals(listOf("Empty cup"), card.title)
        assertNull(card.field.content)
    }

    /**
     * With Field names in English, the value names on a card are English and every other word
     * stays in the app language. No line holds a filled Blend in that state, so the widths here
     * are a stand-in: ten px a character.
     */
    @Test
    fun valueNamesFollowFieldNamesInEnglishAndTheRestTheAppLanguage() {
        val line = ScreenFixtures.line(Lang("ja"), "fields__fields_en")
        val pair = FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED"))
        val ctx = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, pair)))
        val card = FieldsScreen.build(HomeFieldChecks.measuredByLength(ctx)).card("f0")
        assertEquals(listOf("Speed + Avg speed"), card.title)
        assertEquals(listOf("ブレンド1 · ハウスブレンド"), card.sub)
    }

    /**
     * A card grows past 116 px when its title and second line need more room: here two title
     * lines and two second lines, 24 + 2 × 36 + 2 + 2 × 30 + 6 = 164 (Heights.card). The next card
     * starts 12 px under it. No line holds a card this tall, so the widths here are a stand-in:
     * ten px a character.
     */
    @Test
    fun aCardGrowsForTwoTitleLinesAndTwoSecondLines() {
        val line = ScreenFixtures.line(en, "fields__fresh")
        val pair = FieldConfig(ValueId("AVERAGE_SPEED_LAP"), ValueId("AVERAGE_SPEED_LAST_LAP"))
        val ctx = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, pair)))
        val frame = FieldsScreen.build(HomeFieldChecks.measuredByLength(ctx))
        val grown = frame.card("f0")
        assertEquals(listOf("Lap avg speed +", "Last lap speed"), grown.title)
        assertEquals(listOf("Blend 1 ·", "house blend"), grown.sub)
        assertEquals(GROWN_H, grown.rect.h, 0.0)
        val next = frame.card("f1")
        assertEquals(grown.rect.y + GROWN_H + GAP, next.rect.y, 0.0)
        assertEquals(MIN_H, next.rect.h, 0.0)
    }

    private fun ScreenFrame<BuildCtx>.card(id: String): FieldCard =
        elements.single { it.id.id == id } as FieldCard

    private companion object {
        /** Six states in five languages, and `fields_en` in four. */
        const val FIELDS_LINES = 34

        /** A card with one title line and one second line, and one grown to two of each. */
        const val MIN_H = 116.0
        const val GROWN_H = 164.0

        /** Between two cards. */
        const val GAP = 12.0
    }
}
