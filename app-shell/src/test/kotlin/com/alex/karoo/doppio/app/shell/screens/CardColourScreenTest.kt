package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.shell.NoticeGeometry
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Settings › Card colour (KE-113): the page against every fixture line of it. The tests below
 * build it in English with widths of their own: the choice is the cards themselves, Blue then
 * Purple, each the Fields card as the Karoo draws it, open, under its name; the picked one has
 * the tick.
 */
class CardColourScreenTest {
    private fun frame(editor: FakeEditor = FakeEditor(SettingsAndTextPages.ui())) =
        CardColourScreen.build(SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = editor))

    private fun previews(editor: FakeEditor = FakeEditor(SettingsAndTextPages.ui())) =
        frame(editor).elements.filterIsInstance<NoticePreview>()

    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.CARD_COLOUR)
        println("cardColour: $lines fixture lines equal")
    }

    @Test
    fun theTwoChoicesAreTheFieldsCardInBlueAndInPurple() {
        val frame = frame()
        val cards = frame.elements.filterIsInstance<NoticePreview>()
        assertEquals(listOf(CardColour.BLUE, CardColour.PURPLE), cards.map { it.colour })
        assertEquals(listOf("colour-0", "colour-1"), cards.map { it.id.id })
        val names = frame.elements.filterIsInstance<Text>().filter { it.id.id.startsWith("l-") }
        assertEquals(listOf("Blue", "Purple"), names.map { it.lines.joinToString(" ") })
        for (preview in cards) {
            val card = preview.cards.single()
            assertEquals("FIELDS · DOPPIO", card.header.joinToString(" "))
            assertEquals("OPEN", card.action)
            assertEquals(FIELDS_LINE, card.body.joinToString(" "))
            assertTrue(card.header.size <= NoticeGeometry.MAX_HEADER_LINES)
        }
    }

    @Test
    fun eachCardStandsUnderItsNameCentredAsTheKaroosPanel() {
        val frame = frame()
        val cards = frame.elements.filterIsInstance<NoticePreview>()
        for ((k, preview) in cards.withIndex()) {
            val name = frame.elements.single { it.id.id == "l-$k" }
            assertTrue(name.rect.y + name.rect.h <= preview.rect.y)
            assertEquals(NoticeGeometry.height(preview.cards), preview.rect.h, 0.0)
            assertEquals(Dims.SCREEN_W.toDouble(), 2 * preview.rect.x + preview.rect.w, 0.0)
        }
        assertTrue(cards[0].rect.y + cards[0].rect.h < cards[1].rect.y)
        assertTrue(cards[1].rect.y + cards[1].rect.h <= Dims.BOTTOM)
    }

    @Test
    fun blueIsPickedOnAFreshInstallAndPurpleTakesTheTick() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        assertEquals(listOf(true, false), previews(editor).map { it.selected })
        val before = frame(editor)
        assertEquals("colour-0", before.start?.id)
        assertNull(before.stops.single { it.id.id == "colour-0" }.pill)
        assertEquals(PillWord.SELECT, before.stops.single { it.id.id == "colour-1" }.pill)
        before.stops.single { it.id.id == "colour-1" }
            .press(SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = editor))
        assertEquals(CardColour.PURPLE, editor.ui.app.cardColour)
        assertEquals(listOf(false, true), previews(editor).map { it.selected })
    }

    @Test
    fun theColourAlreadyPickedDoesNothing() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        val blue = frame(editor).stops.single { it.id.id == "colour-0" }
        assertNull(blue.press(SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = editor)))
        assertEquals(CardColour.BLUE, editor.ui.app.cardColour)
    }

    @Test
    fun theCardsSpeakTheFieldNamesLanguage() {
        val ui = SettingsAndTextPages.ui().copy(
            app = AppSettings(language = LangIds.UK, fieldNamesEnglish = true),
        )
        val ctx = SettingsAndTextPages.ctx(
            ScreenId.CARD_COLOUR,
            editor = FakeEditor(ui),
            t = StringTables.strings(LangIds.UK),
            valueNames = StringTables.strings(LangIds.EN),
        )
        val card = CardColourScreen.card(ctx)
        assertEquals("FIELDS · DOPPIO", card.header.joinToString(" "))
    }

    /** Once a card has opened the app, the drawn cards have no line under the header either. */
    @Test
    fun theCardsDropTheirLineOnceUsed() {
        val fresh = SettingsAndTextPages.ui()
        val ui = fresh.copy(state = fresh.state.copy(cardHelpSeen = true))
        val ctx = SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = FakeEditor(ui))
        val card = CardColourScreen.card(ctx)
        assertTrue(card.body.isEmpty())
    }

    /** A header wider than two lines keeps two: the rest joins the second, which the view cuts. */
    @Test
    fun aLongHeaderKeepsTwoLines() {
        val wide = object : TextMeasure {
            override fun width(text: String, style: TextStyle): Double = text.length * 40.0
        }
        val ctx = SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, measure = wide)
        val header = CardColourScreen.card(ctx).header
        assertEquals(NoticeGeometry.MAX_HEADER_LINES, header.size)
        // The first line as split, the second the rest of the text, words kept whole.
        assertEquals("FIELDS · DOPPIO".removePrefix(header[0]).trimStart(), header[1])
    }

    @Test
    fun alonePageDrawsTheExitMark() {
        val back = frame().elements.single { it.id.id == "back" } as Pill
        assertEquals(MarkIds.EXIT, back.icon)
    }

    private companion object {
        const val FIELDS_LINE =
            "Tap to quickly open the fields’ settings. You can turn these cards off in Settings."
    }
}
