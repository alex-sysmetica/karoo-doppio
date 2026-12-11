package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.CardPage
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import io.hammerhead.karooext.models.SystemNotification
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Control Center cards (KE-113), with no Android type: two blue cards, Fields and Style,
 * headed "<page> · Doppio", the line under saying what a tap does, Fields posted last, each
 * opening its page; the same ids in every language; the field names' language.
 */
class DrawerCardsTest {
    private val five = listOf("en", "de", "pl", "uk", "ja").map(::Lang)
    private val config = ConfigStore(MemoryKeyValue(), "1.0.0")
    private val locale = object : LocaleSource {
        override val system = MutableStateFlow("en-US")

        override fun clock24h(): Boolean = true

        override fun zone(): ZoneId = ZoneOffset.UTC
    }
    private val rides = MutableStateFlow(RidePhase.IDLE)
    private val texts = DrawerCardTexts(config, locale, StringTables::strings, PKG, rides)

    @Test
    fun twoCardsWithFieldsPostedLast() {
        val cards = texts.cards(blue("en"))
        assertEquals(
            listOf(
                "Tap to quickly open the style settings. $OFF",
                "Tap to quickly open the fields’ settings. $OFF",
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
        val ids = five.map { lang -> texts.cards(CardLook(lang, CardColour.BLUE)).map { it.id } }
            .distinct()
        assertEquals(1, ids.size)
        assertEquals(2, ids.single().toSet().size)
        assertFalse("$PKG.update" in ids.single())
    }

    @Test
    fun eachLanguageTakesItsOwnTable() {
        for (lang in five) {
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

    /** A card used during a ride keeps its line until the next ride starts. */
    @Test
    fun theLineStaysUntilTheNextRide() = runBlocking {
        rides.value = RidePhase.RECORDING
        val seen = mutableListOf<Boolean>()
        val job = launch(Dispatchers.Unconfined) { texts.looks().collect { seen += it.helpSeen } }
        assertEquals(listOf(false), seen)
        config.edit { state { it.copy(cardHelpSeen = true) } } // a card used mid-ride
        assertEquals(listOf(false), seen)
        rides.value = RidePhase.PAUSED
        rides.value = RidePhase.RECORDING // a resume is no new ride
        assertEquals(listOf(false), seen)
        rides.value = RidePhase.IDLE // the ride ends
        assertEquals(listOf(false), seen)
        rides.value = RidePhase.RECORDING // the next ride
        assertEquals(listOf(false, true), seen)
        job.cancel()
    }

    /** Once a card has opened its page, the next start of the service drops the line. */
    @Test
    fun theLineGoesAtTheNextStart() = runBlocking {
        assertEquals(false, texts.looks().first().helpSeen)
        config.edit { state { it.copy(cardHelpSeen = true) } }
        val look = texts.looks().first()
        assertEquals(true, look.helpSeen)
        assertEquals(listOf("", ""), texts.cards(look).map { it.message })
        val headers = texts.cards(look).map { it.header }
        assertEquals(listOf("Style · Doppio", "Fields · Doppio"), headers)
    }

    /** Show in Control Center off: the look says so, and the cards are not posted. */
    @Test
    fun turnedOffTheCardsAreNotShown() = runBlocking {
        assertEquals(true, texts.looks().first().shown)
        config.edit { app { it.copy(controlCenterCards = false) } }
        assertEquals(false, texts.looks().first().shown)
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
        const val OFF = "You can turn these cards off in Settings."
    }
}
