package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app language and the field-names language for each kind of input, and [LangRule.of],
 * [LangRule.ofZone] and [LangRule.karoo].
 */
class LangRuleTest {
    private val en = Lang("en")
    private val de = Lang("de")
    private val pl = Lang("pl")

    private val uk = Lang("uk")
    private val ja = Lang("ja")

    private fun check(
        app: AppSettings,
        system: String,
        appLang: Lang,
        fieldLang: Lang,
        zone: String = "UTC",
    ) {
        val at = "app $app, system $system, zone $zone"
        assertEquals(at, appLang, LangRule.app(app, system, zone))
        assertEquals(at, fieldLang, LangRule.field(app, system, zone))
    }

    @Test
    fun noPickFollowsTheKaroosLanguage() = check(AppSettings(), "pl", pl, pl)

    @Test
    fun noPickWithFieldNamesInEnglish() =
        check(AppSettings(fieldNamesEnglish = true), "pl", pl, en)

    @Test
    fun noPickAndAKarooLanguageOutsideTheFiveGivesEnglish() {
        check(AppSettings(), "fr-FR", en, en)
        check(AppSettings(fieldNamesEnglish = true), "fr-FR", en, en)
    }

    @Test
    fun aPickedLanguageWinsOverTheKaroo() {
        for (system in listOf("pl", "uk-UA", "fr", "")) {
            check(AppSettings(language = de), system, de, de)
        }
    }

    @Test
    fun aPickedLanguageWithFieldNamesInEnglish() {
        for (system in listOf("pl", "fr")) {
            check(AppSettings(language = de, fieldNamesEnglish = true), system, de, en)
        }
    }

    @Test
    fun englishPickedIsEnglishBothWays() {
        for (fieldsEnglish in listOf(false, true)) {
            val app = AppSettings(language = en, fieldNamesEnglish = fieldsEnglish)
            for (system in listOf("pl", "ja-JP", "fr")) check(app, system, en, en)
        }
    }

    @Test
    fun regionalTagsAreReadByTheirLanguagePart() {
        check(AppSettings(), "uk-UA", Lang("uk"), Lang("uk"))
        check(AppSettings(), "en-US", en, en)
        check(AppSettings(), "ja_JP", Lang("ja"), Lang("ja"))
    }

    @Test
    fun aStoredLanguageOutsideTheFiveIsNeverReturned() =
        check(AppSettings(language = Lang("fr")), "pl", pl, pl)

    @Test
    fun ofIsTheTagRuleAlone() {
        assertEquals(Lang("uk"), LangRule.of("uk-UA"))
        assertEquals(en, LangRule.of("en-US"))
        assertEquals(de, LangRule.of("DE"))
        assertEquals(Lang("ja"), LangRule.of("ja_JP"))
        assertEquals(pl, LangRule.of("pl-PL_x"))
        assertNull(LangRule.of("pt-BR"))
        assertNull(LangRule.of("english"))
        assertNull(LangRule.of(""))
    }

    @Test
    fun aKarooInEnglishInPolandOrUkraineGivesThatLanguage() {
        for (system in listOf("en", "en-US", "en-GB")) {
            // Field names stay the Karoo's English until the rider switches them off (KE-112).
            check(AppSettings(), system, pl, en, zone = "Europe/Warsaw")
            check(AppSettings(), system, uk, en, zone = "Europe/Kyiv")
            val off = AppSettings(fieldNamesEnglish = false)
            check(off, system, pl, pl, zone = "Europe/Warsaw")
            check(off, system, uk, uk, zone = "Europe/Kyiv")
        }
    }

    @Test
    fun aKarooInEnglishElsewhereStaysEnglish() {
        for (zone in listOf("UTC", "Europe/Berlin", "Europe/London", "Europe/Minsk", "")) {
            check(AppSettings(), "en", en, en, zone = zone)
        }
    }

    @Test
    fun theZoneNeverOverridesAnotherKarooLanguage() {
        check(AppSettings(), "de-DE", de, de, zone = "Europe/Warsaw")
        check(AppSettings(), "ja-JP", ja, ja, zone = "Europe/Kyiv")
        // A language the app does not have stays English, as before: the rider chose it.
        check(AppSettings(), "es-ES", en, en, zone = "Europe/Warsaw")
        check(AppSettings(), "", en, en, zone = "Europe/Kyiv")
    }

    @Test
    fun aPickedLanguageWinsOverTheZone() {
        check(AppSettings(language = en), "en", en, en, zone = "Europe/Warsaw")
        check(AppSettings(language = de), "en", de, en, zone = "Europe/Kyiv")
        check(AppSettings(language = de, fieldNamesEnglish = false), "en", de, de, "Europe/Kyiv")
    }

    /**
     * Field names in English: the rider's switch when stored, else on while the Karoo is in
     * English, whatever the app language (owner, 2026-12-10, KE-112).
     */
    @Test
    fun fieldNamesInEnglishFollowAKarooInEnglishUntilSwitched() {
        assertTrue(LangRule.fieldNamesEnglish(AppSettings(), karooEnglish = true))
        assertFalse(LangRule.fieldNamesEnglish(AppSettings(), karooEnglish = false))
        for (karooEnglish in listOf(false, true)) {
            val on = AppSettings(fieldNamesEnglish = true)
            val off = AppSettings(fieldNamesEnglish = false)
            assertTrue(LangRule.fieldNamesEnglish(on, karooEnglish))
            assertFalse(LangRule.fieldNamesEnglish(off, karooEnglish))
        }
        for (picked in listOf(pl, uk, de, ja)) {
            check(AppSettings(language = picked), "en-US", picked, en)
            check(AppSettings(language = picked), "pt-BR", picked, picked)
        }
        check(AppSettings(), "de", de, de, zone = "Europe/Warsaw")
        check(AppSettings(), "ja-JP", ja, ja)
    }

    @Test
    fun karooEnglishReadsTheLanguagePart() {
        for (tag in listOf("en", "en-US", "EN_gb")) assertTrue(tag, LangRule.karooEnglish(tag))
        for (tag in listOf("", "de", "pl-PL", "english", "es")) {
            assertFalse(tag, LangRule.karooEnglish(tag))
        }
    }

    @Test
    fun ofZoneKnowsTheOlderNames() {
        for (zone in listOf("Europe/Kyiv", "Europe/Kiev", "Europe/Uzhgorod", "Europe/Zaporozhye")) {
            assertEquals(zone, uk, LangRule.ofZone(zone))
        }
        assertEquals(pl, LangRule.ofZone("Europe/Warsaw"))
        assertEquals(pl, LangRule.ofZone("Poland"))
        assertNull(LangRule.ofZone("europe/warsaw"))
        assertNull(LangRule.ofZone("Europe/Vilnius"))
    }

    @Test
    fun karooIsTheKaroosLanguageWithTheZoneGuess() {
        assertEquals(pl, LangRule.karoo("en", "Europe/Warsaw"))
        assertEquals(en, LangRule.karoo("en", "Europe/Paris"))
        assertEquals(de, LangRule.karoo("de", "Europe/Warsaw"))
        assertNull(LangRule.karoo("fr", "Europe/Warsaw"))
    }
}
