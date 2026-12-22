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
 * Purple, each the Fields card as the Karoo draws it, open, over its name; the picked one has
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
        assertEquals(listOf("Blue", "Purple"), cards.map { it.caption.joinToString(" ") })
        for (preview in cards) {
            val card = preview.cards.single()
            assertEquals("FIELDS · DOPPIO", card.header.joinToString(" "))
            assertEquals("OPEN", card.action)
            assertEquals(FIELDS_LINE, card.body.joinToString(" "))
            assertTrue(card.header.size <= NoticeGeometry.MAX_HEADER_LINES)
        }
    }

    @Test
    fun eachChoiceIsACardOfAListOnGrey() {
        val frame = frame()
        assertTrue(frame.onGrey)
        val cards = frame.elements.filterIsInstance<NoticePreview>()
        for (preview in cards) {
            val height = NoticeGeometry.optionHeight(preview.cards, preview.caption.size)
            assertEquals(height, preview.rect.h, 0.0)
            assertEquals(Dims.LIST_GAP.toDouble(), preview.rect.x, 0.0)
            assertEquals(Dims.LIST_W.toDouble(), preview.rect.w, 0.0)
        }
        val under = cards[0].rect.y + cards[0].rect.h
        assertEquals(Dims.LIST_GAP.toDouble(), cards[1].rect.y - under, 0.0)
        assertTrue(cards[1].rect.y + cards[1].rect.h <= Dims.BOTTOM)
    }

    /** The line that says where the cards are is there only while Doppio shows them. */
    @Test
    fun theLineUnderTheCardsIsThereWhileTheyAreShown() {
        fun help(shown: Boolean): Text? {
            val ui = SettingsAndTextPages.ui()
            val app = ui.app.copy(controlCenterCards = shown)
            return frame(FakeEditor(ui.copy(app = app))).elements
                .firstOrNull { it.id.id == "help" } as Text?
        }
        assertNull(help(shown = false))
        assertTrue(help(shown = true)!!.lines.joinToString(" ").contains("Control Center"))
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

    /** The drawn cards keep the line under the header, also once a card has opened the app. */
    @Test
    fun theCardsAlwaysHaveTheirLine() {
        val fresh = SettingsAndTextPages.ui()
        val ui = fresh.copy(state = fresh.state.copy(cardHelpSeen = true))
        val ctx = SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = FakeEditor(ui))
        val card = CardColourScreen.card(ctx)
        assertEquals(FIELDS_LINE, card.body.joinToString(" "))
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
        const val FIELDS_LINE = "Tap to quickly open the fields’ settings."
    }
}
