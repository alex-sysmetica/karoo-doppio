package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.shell.NoticeGeometry
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.Segmented
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Settings › Card colour (KE-113): the three Control Center cards as the Karoo draws them, in
 * the rider's colour, Fields first and open; then Blue or Purple, which redraws them.
 */
class CardColourScreenTest {
    private fun frame(editor: FakeEditor = FakeEditor(SettingsAndTextPages.ui())) =
        CardColourScreen.build(SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = editor))

    private fun preview(editor: FakeEditor = FakeEditor(SettingsAndTextPages.ui())) =
        frame(editor).elements.filterIsInstance<NoticePreview>().single()

    @Test
    fun theCardsAreFieldsStyleAndSettingsWithFieldsOpen() {
        val cards = preview().cards
        assertEquals(
            listOf("FIELDS · DOPPIO", "STYLE · DOPPIO", "SETTINGS · DOPPIO"),
            cards.map { it.header.joinToString(" ") },
        )
        assertEquals(listOf("OPEN"), cards.map { it.action }.distinct())
        assertEquals("Tap to quickly open the fields’ settings", cards[0].body.joinToString(" "))
        assertTrue(cards.drop(1).all { it.body.isEmpty() })
        assertTrue(cards.all { it.header.size <= NoticeGeometry.MAX_HEADER_LINES })
    }

    @Test
    fun thePreviewIsAsHighAsItsCardsAndCentred() {
        val p = preview()
        assertEquals(NoticeGeometry.height(p.cards), p.rect.h, 0.0)
        assertEquals(NoticeGeometry.PANEL_W, p.rect.w, 0.0)
        assertEquals(480.0, 2 * p.rect.x + p.rect.w, 0.0)
    }

    @Test
    fun blueIsPickedOnAFreshInstallAndPurpleRedrawsTheCards() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        assertEquals(CardColour.BLUE, preview(editor).colour)
        val box = frame(editor).elements.filterIsInstance<Segmented>().single()
        assertEquals(listOf("Blue", "Purple"), box.options)
        assertEquals(0, box.selected)
        val purple = frame(editor).stops.single { it.id.id == "cardColour-1" }
        purple.press(SettingsAndTextPages.ctx(ScreenId.CARD_COLOUR, editor = editor))
        assertEquals(CardColour.PURPLE, editor.ui.app.cardColour)
        assertEquals(CardColour.PURPLE, preview(editor).colour)
        assertEquals(1, frame(editor).elements.filterIsInstance<Segmented>().single().selected)
    }

    @Test
    fun theColourAlreadyPickedDoesNothing() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        val blue = frame(editor).stops.single { it.id.id == "cardColour-0" }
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
        val cards = CardColourScreen.build(ctx).elements.filterIsInstance<NoticePreview>().single()
        assertEquals("FIELDS · DOPPIO", cards.cards[0].header.joinToString(" "))
    }

    @Test
    fun alonePageDrawsTheExitMark() {
        val back = frame().elements.single { it.id.id == "back" } as Pill
        assertEquals(MarkIds.EXIT, back.icon)
    }
}
