package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import io.hammerhead.karooext.models.SystemNotification
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * The Control Center cards (KE-113), with no Android type: three cards headed "Doppio · <page>",
 * Fields posted last, each opening its page; the same ids in every language; the texts of the app
 * language, the picked one, else the Karoo's.
 */
class DrawerCardsTest {
    private val five = listOf("en", "de", "pl", "uk", "ja").map(::Lang)
    private val config = ConfigStore(MemoryKeyValue(), "1.0.0")
    private val locale = object : LocaleSource {
        override val system = MutableStateFlow("en-US")

        override fun clock24h(): Boolean = true

        override fun zone(): ZoneId = ZoneOffset.UTC
    }
    private val texts = DrawerCardTexts(config, locale, StringTables::strings, PKG)

    @Test
    fun threeCardsWithFieldsPostedLast() {
        val cards = texts.cards(Lang("en"))
        assertEquals(listOf("Settings", "Style", "Fields"), cards.map { it.message })
        assertEquals(
            listOf("$PKG.OPEN_SETTINGS", "$PKG.OPEN_STYLE", "$PKG.OPEN_FIELDS"),
            cards.map { it.actionIntent },
        )
        assertEquals(
            listOf("Doppio · Settings", "Doppio · Style", "Doppio · Fields"),
            cards.map { it.header },
        )
        for (card in cards) assertEquals("Open", card.action)
    }

    @Test
    fun eachCardOpensThePageItNames() {
        for (card in texts.cards(Lang("en"))) {
            val link = PageLink.of(card.actionIntent, PKG)
            assertEquals(card.message, StringTables.strings(Lang("en"))[link!!.title])
        }
    }

    @Test
    fun theIdsAreTheSameInEveryLanguageAndNotTheUpdateCards() {
        val ids = five.map { lang -> texts.cards(lang).map { it.id } }.distinct()
        assertEquals(1, ids.size)
        assertEquals(3, ids.single().toSet().size)
        assertFalse("$PKG.update" in ids.single())
    }

    @Test
    fun eachLanguageTakesItsOwnTable() {
        for (lang in five) {
            val table = StringTables.strings(lang)
            val cards = texts.cards(lang)
            assertEquals(
                listOf(StringIds.SETTINGS, StringIds.STYLE, StringIds.FIELDS).map { table[it] },
                cards.map { it.message },
            )
            for (card in cards) {
                val header = table.format(StringIds.JOIN_DOT, table[StringIds.DOPPIO], card.message)
                assertEquals(header, card.header)
                assertEquals(table[StringIds.OPEN], card.action)
            }
        }
    }

    @Test
    fun theLanguageIsThePickElseTheKaroos() = runBlocking {
        locale.system.value = "de-DE"
        assertEquals(Lang("de"), texts.lang().first())
        config.edit { app { it.copy(language = Lang("pl")) } }
        assertEquals(Lang("pl"), texts.lang().first())
    }

    @Test
    fun theNotificationCarriesTheCard() {
        val card = texts.cards(Lang("en")).last()
        val notification = card.notification()
        assertEquals(card.id, notification.id)
        assertEquals(card.header, notification.header)
        assertEquals(card.message, notification.message)
        assertEquals(null, notification.subText)
        assertEquals(card.action, notification.action)
        assertEquals(card.actionIntent, notification.actionIntent)
        assertEquals(SystemNotification.Style.EVENT, notification.style)
    }

    private companion object {
        const val PKG = "com.alex.karoo.doppio"
    }
}
