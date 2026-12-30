package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `fields` against the fixture in every recorded state and five languages, and what no fixture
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
        val recorded = ScreenFixtures.lines().count { it.screen == ScreenId.FIELDS }
        assertEquals(recorded, HomeFieldChecks.parity(ScreenId.FIELDS, FieldsScreen))
    }

    /** Fifteen cards, Blend 1 first, each with a chevron and a preview of 174 px; ● opens it. */
    @Test
    fun everyBlendHasACardThatOpensIt() {
        val line = ScreenFixtures.line(en, "fields__filled")
        val ctx = line.ctx()
        val frame = FieldsScreen.build(ctx)
        val cards = frame.elements.filterIsInstance<FieldCard>()
        assertEquals((0 until Blends.COUNT).map { "f$it" }, cards.map { it.id.id })
        assertTrue(cards.all { it.chevron && it.previewW == 174 && !it.selected })
        assertEquals(StopId("f0"), frame.start)
        frame.stops.forEachIndexed { i, stop ->
            assertEquals(Route(ScreenId.FIELD, slot = Slot(i + 1)), stop.press(ctx)?.go)
        }
    }

    /** A list of cards, each 12 px from the screen's sides, as from the next (KE-146). */
    @Test
    fun theSidesAreAsWideAsTheGaps() {
        val ctx = HomeFieldChecks.measuredByLength(ScreenFixtures.line(en, "fields__fresh").ctx())
        val frame = FieldsScreen.build(ctx)
        assertTrue(frame.onGrey)
        val cards = frame.elements.filterIsInstance<FieldCard>()
        cards.zipWithNext { a, b -> assertEquals(GAP, b.rect.y - a.rect.y - a.rect.h, 0.0) }
        cards.forEach {
            assertEquals(GAP, it.rect.x, 0.0)
            assertEquals(GAP, Dims.SCREEN_W - it.rect.x - it.rect.w, 0.0)
        }
    }

    /**
     * A Blend that holds a value this build does not know is an empty cup: its card says Empty
     * cup and shows the empty cup. The record stays as stored.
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
        assertEquals(listOf("ブレンド1"), card.sub)
    }

    /**
     * A card grows past 124 px when its title needs more room: here four title lines and one
     * second line, 9 + 4 × 36 + 2 + 30 + 10 = 195 (Heights.card). The next card starts 12 px under
     * it. The widths are a stand-in, [WIDE] px a character, that breaks the title this far.
     */
    @Test
    fun aCardGrowsWithItsTitle() {
        val line = ScreenFixtures.line(en, "fields__fresh")
        val pair = FieldConfig(ValueId("AVERAGE_SPEED_LAP"), ValueId("AVERAGE_SPEED_LAST_LAP"))
        val ctx = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, pair)))
        val frame = FieldsScreen.build(HomeFieldChecks.measuredByLength(ctx, WIDE))
        val grown = frame.card("f0")
        assertEquals(listOf("Lap avg", "speed +", "Last lap", "speed"), grown.title)
        assertEquals(GROWN_H, grown.rect.h, 0.0)
        val next = frame.card("f1")
        assertEquals(grown.rect.y + GROWN_H + GAP, next.rect.y, 0.0)
        assertEquals(MIN_H, next.rect.h, 0.0)
    }

    /** A card's second line is its Blend's number, for a house blend as for any other pair. */
    @Test
    fun theSecondLineIsTheNumberOfTheBlend() {
        val line = ScreenFixtures.line(en, "fields__filled")
        val house = FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED"))
        val ctx = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, house)))
        assertNotNull(ctx.catalogue.blendOf(house.main, house.second))
        val frame = FieldsScreen.build(HomeFieldChecks.measuredByLength(ctx))
        val cards = frame.elements.filterIsInstance<FieldCard>()
        assertEquals((1..15).map { listOf("Blend $it") }, cards.map { it.sub })
        assertEquals("Blend 1. Speed + Avg speed", frame.stops.first().spoken.label)
    }

    /**
     * Every tag of a Blend stands on its card, one under the other: it switches by itself, then
     * its style is custom (KE-199). The card grows by a line for each, and says them. With a
     * colour of the Blend's own both are in it, as the field beside them is (KE-221).
     */
    @Test
    fun aCardShowsEveryTagOfItsBlend() {
        val line = ScreenFixtures.line(en, "fields__fresh")
        val auto = FieldConfig(ValueId("doppio:AUTO_SUN"))
        val own = StylePatch(colour = ColourIds.CHERRY)
        val speed = FieldConfig(ValueId("SPEED"))
        val fields = listOf(
            speed, auto, speed.copy(style = own), auto.copy(style = own),
            FieldConfig(style = own), speed.copy(style = StylePatch()),
        )
        val ui = line.ui.copy(fields = fields + line.ui.fields.drop(fields.size))
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(FakeEditor(ui)))
        val frame = FieldsScreen.build(ctx)
        val cards = frame.elements.filterIsInstance<FieldCard>()
        val none = emptyList<String>()
        val one = listOf("Auto-switch")
        val custom = listOf("Custom style")
        // An empty cup has no tag, and a style with nothing in it is none.
        assertEquals(
            listOf(none, one, custom, one + custom, none, none),
            cards.take(fields.size).map { card -> card.tags.map { it.text } },
        )
        assertTrue(cards.flatMap { it.tags }.all { it.at == TagAt.BELOW })
        assertEquals(MarkIds.PAINT, cards[2].tags.single().mark)
        val cherry = ColourIds.CHERRY.ref()
        assertEquals(
            listOf(listOf(null), listOf(cherry), listOf(cherry, cherry)),
            cards.slice(1..3).map { card -> card.tags.map { it.colour } },
        )
        for ((card, tags) in cards.take(fields.size).zip(listOf(0, 1, 1, 2, 0, 0))) {
            assertEquals(Heights.card(card.title.size, card.sub.size, tags), card.rect.h, 0.0)
        }
        val said = frame.stops[3].spoken.label
        assertTrue(said, said.endsWith("Auto-switch, Custom style"))
        assertEquals("Blend 1. Speed", frame.stops[0].spoken.label)
    }

    private fun ScreenFrame<BuildCtx>.card(id: String): FieldCard =
        elements.single { it.id.id == id } as FieldCard

    private companion object {
        /** A card with one line of each text, and one grown to four title lines. */
        const val MIN_H = 124.0
        const val GROWN_H = 195.0

        /** Between two cards. */
        const val GAP = 12.0

        /** The stand-in width of a character that breaks a long title word by word. */
        const val WIDE = 20.0
    }
}
