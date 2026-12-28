package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.CardPage
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import io.hammerhead.karooext.models.SystemNotification
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Control Center cards (KE-113), with no Android type: two blue cards, Fields and Style,
 * headed "<page> · Doppio", the line under saying what a tap does, Fields posted last, each
 * opening its page; the same ids in every language; the field names' language.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DrawerCardsTest {
    private val langs = LanguageTableGen.rows.map { it.id }
    private val config = ConfigStore(MemoryKeyValue(), "1.0.0")
    private val locale = FakeLocale()
    private val texts = DrawerCardTexts(config, locale, StringTables::strings, PKG)

    @Test
    fun twoCardsWithFieldsPostedLast() {
        val cards = texts.cards(blue("en"))
        assertEquals(
            listOf(
                "Tap to quickly open the style settings.",
                "Tap to quickly open the fields’ settings.",
            ),
            cards.map { it.message },
        )
        assertEquals(
            listOf("$PKG.OPEN_STYLE", "$PKG.OPEN_FIELDS"),
            cards.map { it.actionIntent },
        )
        assertEquals(
            listOf("Style · Doppio", "Fields · Doppio"),
            cards.map { it.header },
        )
        for (card in cards) assertEquals("Open", card.action)
    }

    /** With both apps on one Karoo, each card says which one it opens. */
    @Test
    fun theCardsOfDoppioDevSaySo() {
        val dev = DrawerCardTexts(config, locale, StringTables::strings, "$PKG.dev", mark = " DEV")
        val cards = dev.cards(blue("en"))
        assertEquals(listOf("Style · Doppio DEV", "Fields · Doppio DEV"), cards.map { it.header })
        assertEquals("$PKG.dev.OPEN_STYLE", cards.first().actionIntent)
    }

    @Test
    fun eachCardOpensThePageItNames() {
        val en = StringTables.strings(Lang("en"))
        for (card in texts.cards(blue("en"))) {
            val page = checkNotNull(PageLink.of(card.actionIntent, PKG)?.page)
            assertTrue(card.header, card.header.startsWith(en[page.title] + " · "))
            assertEquals(en[page.help], card.message)
        }
    }

    @Test
    fun theIdsAreTheSameInEveryLanguageAndNotTheUpdateCards() {
        val ids = langs.map { lang -> texts.cards(CardLook(lang, CardColour.BLUE)).map { it.id } }
            .distinct()
        assertEquals(1, ids.size)
        assertEquals(2, ids.single().toSet().size)
        assertFalse("$PKG.update" in ids.single())
    }

    @Test
    fun eachLanguageTakesItsOwnTable() {
        for (lang in langs) {
            val table = StringTables.strings(lang)
            val cards = texts.cards(CardLook(lang, CardColour.BLUE))
            val pages = listOf(CardPage.STYLE, CardPage.FIELDS)
            assertEquals(pages.map { table[it.help] }, cards.map { it.message })
            assertEquals(
                pages.map {
                    table.format(StringIds.JOIN_DOT, table[it.title], table[StringIds.DOPPIO])
                },
                cards.map { it.header },
            )
            for (card in cards) assertEquals(table[StringIds.OPEN], card.action)
        }
    }

    @Test
    fun theLanguageIsThePickElseTheKaroos() = runBlocking {
        locale.system.value = "de-DE"
        assertEquals(Lang("de"), texts.looks().first().lang)
        config.edit { app { it.copy(language = Lang("pl")) } }
        assertEquals(Lang("pl"), texts.looks().first().lang)
    }

    /** The zone can give the language while the Karoo is in English (KE-112). */
    @Test
    fun theLanguageFollowsAChangeOfTheTimeZone() = runTest {
        config.edit { app { it.copy(fieldNamesEnglish = false) } }
        val looks = mutableListOf<CardLook>()
        backgroundScope.launch { texts.looks().toList(looks) }
        runCurrent()
        locale.timeZone = ZoneId.of("Europe/Warsaw")
        locale.tell()
        runCurrent()
        assertEquals(listOf(Lang("en"), Lang("pl")), looks.map { it.lang })

        // A change that gives the same look posts nothing again.
        locale.is24 = false
        locale.tell()
        runCurrent()
        assertEquals(2, looks.size)
    }

    /** The line stays for good, also for a rider whose record says that a card was used. */
    @Test
    fun theLineIsAlwaysThere() = runBlocking {
        val fresh = texts.cards(texts.looks().first())
        config.edit { state { it.copy(cardHelpSeen = true) } }
        assertEquals(fresh, texts.cards(texts.looks().first()))
        assertTrue(fresh.all { it.message.isNotEmpty() })
    }

    /** Show in Control Center, off for a new rider: the look says whether the cards are posted. */
    @Test
    fun theCardsAreShownOnceTurnedOn() = runBlocking {
        assertEquals(false, texts.looks().first().shown)
        config.edit { app { it.copy(controlCenterCards = true) } }
        assertEquals(true, texts.looks().first().shown)
    }

    /** Another voice is another look, so the posted cards change with it (KE-189). */
    @Test
    fun theLookFollowsTheVoice() = runBlocking {
        assertEquals(false, texts.looks().first().mechanic)
        config.edit { app { it.copy(mechanicTexts = true) } }
        assertEquals(true, texts.looks().first().mechanic)
    }

    /** The Control Center is the Karoo's own: the cards follow Field names in English. */
    @Test
    fun fieldNamesInEnglishMakesTheCardsEnglish() = runBlocking {
        config.edit { app { it.copy(language = Lang("uk"), fieldNamesEnglish = true) } }
        assertEquals(Lang("en"), texts.looks().first().lang)
        config.edit { app { it.copy(fieldNamesEnglish = false) } }
        assertEquals(Lang("uk"), texts.looks().first().lang)
    }

    @Test
    fun theCardsAreBlueUntilTheRiderPicksPurple() = runBlocking {
        assertEquals(CardColour.BLUE, texts.looks().first().colour)
        config.edit { app { it.copy(cardColour = CardColour.PURPLE) } }
        val look = texts.looks().first()
        assertEquals(CardColour.PURPLE, look.colour)
        for (card in texts.cards(look)) {
            assertEquals(SystemNotification.Style.UPDATE, card.notification().style)
        }
    }

    @Test
    fun theNotificationCarriesTheCard() {
        val card = texts.cards(blue("en")).last()
        val notification = card.notification()
        assertEquals(card.id, notification.id)
        assertEquals(card.header, notification.header)
        assertEquals(card.message, notification.message)
        assertEquals(null, notification.subText)
        assertEquals(card.action, notification.action)
        assertEquals(card.actionIntent, notification.actionIntent)
        assertEquals(SystemNotification.Style.EDUCATION, notification.style)
    }

    private fun blue(lang: String) = CardLook(Lang(lang), CardColour.BLUE)

    private companion object {
        const val PKG = "com.alex.karoo.doppio"
    }
}
