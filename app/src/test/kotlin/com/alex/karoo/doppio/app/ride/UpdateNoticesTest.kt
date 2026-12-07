package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import com.alex.karoo.doppio.kit.UpdateTexts
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The parts of the update notices with no Android type: the card's texts follow the app
 * language at the moment the card is made, the message is the app name, a space and the latest
 * version in every language, and the switch `app.updateNotices` is read at each call.
 */
class UpdateNoticesTest {
    private val five = listOf("en", "de", "pl", "uk", "ja").map(::Lang)
    private val config = ConfigStore(MemoryKeyValue(), "1.0.0")
    private val locale = FixedLocale("en-US")

    private fun pick(lang: Lang?) = config.edit { app { it.copy(language = lang) } }

    /** Texts that name their language and id, so a test sees which table answered. */
    private val tagged = UpdateNoticeTexts(config, locale, ::TaggedStrings, "Doppio")

    /** Texts from the generated tables, as the app has them. */
    private val real = UpdateNoticeTexts(config, locale, StringTables::strings, "Doppio")

    @Test
    fun thePickedLanguageWinsOverTheKaroos() {
        locale.system.value = "ja-JP"
        for (lang in five.filter { it.value != "ja" }) {
            pick(lang)
            assertEquals(tagged(lang), tagged.texts("1.1.0", "1.0.0"))
        }
        pick(Lang("ja"))
        locale.system.value = "de-DE"
        assertEquals(tagged(Lang("ja")), tagged.texts("1.1.0", "1.0.0"))
    }

    @Test
    fun noPickFollowsTheKaroosLanguage() {
        pick(null)
        for (lang in five) {
            for (tag in listOf(lang.value, "${lang.value}-XX", "${lang.value.uppercase()}_XX")) {
                locale.system.value = tag
                assertEquals(tag, tagged(lang), tagged.texts("1.1.0", "1.0.0"))
            }
        }
    }

    @Test
    fun aKarooLanguageOutsideTheFiveGivesEnglish() {
        pick(null)
        for (tag in listOf("fr-FR", "es", "zh-Hans-CN", "", "und")) {
            locale.system.value = tag
            assertEquals(tag, tagged(Lang("en")), tagged.texts("1.1.0", "1.0.0"))
        }
    }

    @Test
    fun theLanguageIsReadWhenTheCardIsMade() {
        pick(null)
        locale.system.value = "pl-PL"
        assertEquals(tagged(Lang("pl")), tagged.texts("1.1.0", "1.0.0"))
        locale.system.value = "uk-UA"
        assertEquals(tagged(Lang("uk")), tagged.texts("1.1.0", "1.0.0"))
        pick(Lang("de"))
        assertEquals(tagged(Lang("de")), tagged.texts("1.1.0", "1.0.0"))
    }

    @Test
    fun theVersionsLandInTheirTextsInEveryLanguage() {
        locale.system.value = "en-US"
        for (lang in five) {
            pick(lang)
            val table = StringTables.strings(lang)
            val card = real.texts("1.10.2", "1.9.0")
            assertEquals(
                lang.value,
                UpdateTexts(
                    header = table[StringIds.UPDATE_HEADER],
                    message = "Doppio 1.10.2",
                    subText = table.format(StringIds.UPDATE_TEXT, "1.9.0"),
                    action = table[StringIds.UPDATE_ACTION],
                ),
                card,
            )
            assertTrue(card.subText, "1.9.0" in card.subText)
            assertFalse(card.subText, "1.10.2" in card.subText)
            assertFalse(card.subText, "{0}" in card.subText)
            for (text in listOf(card.header, card.subText, card.action)) {
                assertTrue(lang.value, text.isNotBlank())
            }
        }
    }

    @Test
    fun theMessageIsTheAppNameASpaceAndTheLatestVersion() {
        for (lang in five) {
            pick(lang)
            assertEquals("Doppio 1.1.0", real.texts("1.1.0", "1.0.0").message)
            assertEquals("Doppio 2.0.0-rc1", tagged.texts("2.0.0-rc1", "1.0.0").message)
        }
        val other = UpdateNoticeTexts(config, locale, StringTables::strings, "Name")
        assertEquals("Name 1.1.0", other.texts("1.1.0", "1.0.0").message)
    }

    @Test
    fun theSwitchIsReadAtEachCall() {
        assertTrue("On by default", tagged.enabled())
        config.edit { app { it.copy(updateNotices = false) } }
        assertFalse(tagged.enabled())
        config.edit { app { it.copy(updateNotices = true) } }
        assertTrue(tagged.enabled())
    }

    /** The card [tagged] makes in [lang] for version 1.1.0 over 1.0.0. */
    private fun tagged(lang: Lang) = UpdateTexts(
        header = "${lang.value}:update_header",
        message = "Doppio 1.1.0",
        subText = "${lang.value}:update_text(1.0.0)",
        action = "${lang.value}:update_action",
    )

    private class FixedLocale(tag: String) : LocaleSource {
        override val system = MutableStateFlow(tag)

        override fun clock24h(): Boolean = true

        override fun zone(): ZoneId = ZoneOffset.UTC
    }

    private class TaggedStrings(override val lang: Lang) : Strings {
        override fun get(id: StringId): String = "${lang.value}:${id.value}"

        override fun format(id: StringId, vararg args: Any): String =
            "${lang.value}:${id.value}(${args.joinToString(",")})"

        override fun plural(id: PluralId, n: Int): String = "${lang.value}:${id.value}#$n"
    }
}
