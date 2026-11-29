package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The app language and the field-names language for each kind of input, and [LangRule.of]. */
class LangRuleTest {
    private val en = Lang("en")
    private val de = Lang("de")
    private val pl = Lang("pl")

    private fun check(app: AppSettings, system: String, appLang: Lang, fieldLang: Lang) {
        assertEquals("app $app, system $system", appLang, LangRule.app(app, system))
        assertEquals("field $app, system $system", fieldLang, LangRule.field(app, system))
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
}
