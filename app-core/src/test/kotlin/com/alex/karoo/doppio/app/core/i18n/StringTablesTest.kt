package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringsDe
import com.alex.karoo.doppio.app.core.i18n.gen.StringsDeMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEnMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJa
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJaMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPl
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPlMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUk
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUkMechanic
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StringId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Locale

/**
 * The string tables: every shipped and spoken id has a value in every language, the
 * placeholder sets of a template are equal in all, the plural forms are complete, and the
 * English-only ids and the languages without texts of their own ([StringTables.standIns]) are
 * listed on every run and fail with `doppio.strictStrings=true`.
 */
class StringTablesTest {
    private val rows: Map<Lang, StringRows> =
        listOf(StringsEn.rows, StringsDe.rows, StringsPl.rows, StringsUk.rows, StringsJa.rows)
            .associateBy { it.lang }

    /** The mechanic's tables, in the languages that have one (KE-189). */
    private val mechanics: Map<Lang, Strings> = StringTables.langs
        .mapNotNull { lang -> StringTables.voices(lang)?.let { lang to it.mechanic } }.toMap()

    /**
     * Every table by its name, the café's and the mechanic's. A plural form that is missing shows
     * only in the rows: [Strings.plural] takes the form "other" in its place.
     */
    private val tables: Map<String, StringRows> = rows.mapKeys { it.key.value } + listOf(
        StringsEnMechanic.rows, StringsDeMechanic.rows, StringsPlMechanic.rows,
        StringsUkMechanic.rows, StringsJaMechanic.rows,
    ).associateBy { "${it.lang.value} mechanic" }

    private fun placeholders(text: String): Set<String> =
        Regex("""\{\d\}""").findAll(text).map { it.value }.toSet()

    @Test
    fun everyShippedAndSpokenIdHasAValueInEveryLanguage() {
        val missing = mutableListOf<String>()
        for (lang in StringTables.langs) {
            val table = StringTables.strings(lang)
            for (id in StringIds.SHIPS + StringIds.SPOKEN) {
                val text = runCatching { table[id] }.getOrNull()
                if (text.isNullOrBlank()) missing += "${lang.value} ${id.value}"
            }
        }
        assertTrue("no text: $missing", missing.isEmpty())
        assertEquals(7, StringTables.langs.size)
    }

    @Test
    fun theClassListsHoldEveryIdOnce() {
        val all = StringIds.SHIPS + StringIds.SPOKEN + StringIds.EXTRA_EN
        assertEquals(all.size, all.toSet().size)
        for (r in rows.values) {
            val ids = all.map { it.value }.toSet()
            assertEquals("${r.lang.value} holds exactly the listed ids", ids, r.texts.keys)
        }
    }

    @Test
    fun placeholderSetsAreEqualPerTemplate() {
        val differ = mutableListOf<String>()
        for (id in StringIds.SHIPS + StringIds.SPOKEN + StringIds.EXTRA_EN) {
            val english = placeholders(StringsEn[id])
            for (lang in StringTables.langs) {
                val set = placeholders(StringTables.strings(lang)[id])
                if (set != english) differ += "${lang.value} ${id.value}: $set, English $english"
            }
        }
        assertTrue("placeholders differ: $differ", differ.isEmpty())
    }

    /**
     * The mechanic's table of a language has the ids of the café's, each with a text, the same
     * placeholders and the same plural forms, so the app can show either in every place (KE-189).
     */
    @Test
    fun theMechanicHasATextWhereverTheCafeHasOne() {
        assertEquals("every language has both voices", StringTables.langs.toSet(), mechanics.keys)
        val problems = mutableListOf<String>()
        for ((lang, mechanic) in mechanics) {
            val cafe = StringTables.strings(lang)
            assertEquals(lang, mechanic.lang)
            for (id in StringIds.SHIPS + StringIds.SPOKEN + StringIds.EXTRA_EN) {
                val text = runCatching { mechanic[id] }.getOrNull()
                if (text.isNullOrBlank()) {
                    problems += "${lang.value} ${id.value}: no text"
                } else if (placeholders(text) != placeholders(cafe[id])) {
                    problems += "${lang.value} ${id.value}: ${placeholders(text)}"
                }
            }
            for (id in PluralIds.SHIPS + PluralIds.SPOKEN + PluralIds.EXTRA_EN) {
                for (n in listOf(0, 1, 2, 5, 11, 21, 22, 25)) {
                    val text = runCatching { mechanic.plural(id, n) }.getOrNull().orEmpty()
                    if (n.toString() !in text) problems += "${lang.value} ${id.value} $n: $text"
                }
            }
        }
        assertTrue("$problems", problems.isEmpty())
    }

    /** The introduction says how many Blends there are, in every language and both voices. */
    @Test
    fun theIntroductionCountsTheBlends() {
        assertEquals("the words below are for this count", 15, Blends.COUNT)
        val words = mapOf(
            "en" to "fifteen", "de" to "fünfzehn", "pl" to "piętnaście", "uk" to "п’ятнадцять",
            "ja" to "15",
        )
        val tables = StringTables.langs.map { it to StringTables.strings(it) } + mechanics.toList()
        for ((lang, table) in tables) {
            val text = table[StringIds.INTRO2_BODY].lowercase(Locale.ROOT)
            assertTrue("${lang.value}: $text", words.getValue(lang.value) in text)
        }
    }

    /**
     * The page that asks for the voice shows its own texts in whichever voice is in use, so they
     * are the same in both; what each card quotes differs (KE-193).
     */
    @Test
    fun theVoicePageSaysTheSameInBothVoicesAndQuotesTwoThatDiffer() {
        val page = (StringIds.SHIPS + StringIds.SPOKEN).filter { it.value.startsWith("voice_") }
        assertEquals(8, page.size)
        for ((lang, mechanic) in mechanics) {
            val cafe = StringTables.strings(lang)
            for (id in page + StringIds.SETTINGS_ACCESSIBILITY_SUB) {
                assertEquals("${lang.value} ${id.value}", cafe[id], mechanic[id])
            }
            for (id in listOf(StringIds.SETUP1_HEADING, StringIds.HOME_NEWS_HEADING)) {
                assertNotEquals("${lang.value} ${id.value}", cafe[id], mechanic[id])
            }
        }
    }

    /** The mechanic's texts on request, where the language has them; else the café's. */
    @Test
    fun theMechanicTalksOnlyWhereTheLanguageHasBothVoices() {
        for (lang in StringTables.langs) {
            val cafe = StringTables.strings(lang)
            assertSame(mechanics[lang] ?: cafe, StringTables.strings(lang, mechanic = true))
            assertSame(cafe, StringTables.voices(lang)?.cafe ?: cafe)
        }
        assertNotEquals(
            StringTables.strings(Lang("en"))[StringIds.SETUP1_HEADING],
            StringTables.strings(Lang("en"), mechanic = true)[StringIds.SETUP1_HEADING],
        )
    }

    @Test
    fun theSettingsFooterHasZeroAndOneInEveryLanguage() {
        for (lang in StringTables.langs) {
            val footer = StringTables.strings(lang)[StringIds.SETTINGS_FOOTER]
            assertEquals(lang.value, setOf("{0}", "{1}"), placeholders(footer))
        }
    }

    @Test
    fun formatFillsEveryPlaceholder() {
        val text = StringsEn.format(StringIds.SETTINGS_FOOTER, "1.0.0", "short/address")
        assertTrue(text, "1.0.0" in text && "short/address" in text && '{' !in text)
    }

    @Test
    fun pluralFormsAreComplete() {
        // A stand-in has no table of its own: it answers with the English rows.
        val own = StringTables.langs - StringTables.standIns.toSet()
        assertEquals("every table is here", 2 * own.size, tables.size)
        val lacking = mutableListOf<String>()
        for ((table, r) in tables) {
            val categories = (0..1000).map { Plural.category(r.lang, it) }.toSet()
            for (id in PluralIds.SHIPS + PluralIds.SPOKEN) {
                val forms = r.plurals[id.value]
                if (forms == null) {
                    lacking += "$table ${id.value}: no forms"
                    continue
                }
                for (c in categories) if (c !in forms) lacking += "$table ${id.value}: $c"
            }
        }
        assertTrue("plural forms missing: $lacking", lacking.isEmpty())
    }

    @Test
    fun everyPluralFormHoldsTheCount() {
        val lacking = mutableListOf<String>()
        for ((table, r) in tables) {
            for ((id, forms) in r.plurals) {
                for ((category, form) in forms) {
                    if ("{n}" !in form) lacking += "$table $id $category: $form"
                }
            }
        }
        assertTrue("plural forms without {n}: $lacking", lacking.isEmpty())
    }

    @Test
    fun pluralPutsTheCountIntoTheForm() {
        val wrong = mutableListOf<String>()
        for (lang in StringTables.langs) {
            for (id in PluralIds.SHIPS + PluralIds.SPOKEN + PluralIds.EXTRA_EN) {
                for (n in listOf(0, 1, 2, 5, 11, 21, 22, 25)) {
                    val text = StringTables.strings(lang).plural(id, n)
                    if (n.toString() !in text || "{n}" in text) {
                        wrong += "${lang.value} ${id.value} $n: $text"
                    }
                }
            }
        }
        assertTrue("count not filled in: $wrong", wrong.isEmpty())
    }

    @Test
    fun englishOnlyIdsHoldTheEnglishTextInEveryTable() {
        for (lang in StringTables.langs) {
            for (id in StringIds.EXTRA_EN) {
                val text = StringTables.strings(lang)[id]
                assertEquals("${lang.value} ${id.value}", StringsEn[id], text)
            }
        }
    }

    @Test
    fun englishOnlyIdsAreListedAndFailWhenStrict() {
        val ids = StringIds.EXTRA_EN.map(StringId::value)
        println("StringTablesTest: ${ids.size} id(s) in English only: ${ids.joinToString()}")
        if (System.getProperty("doppio.strictStrings") == "true" && ids.isNotEmpty()) {
            fail("doppio.strictStrings=true: these ids ship in English only: ${ids.joinToString()}")
        }
    }

    /** A language the app offers in English words only: fine for a trial, never for a release. */
    @Test
    fun languagesWithoutTextsAreListedAndFailWhenStrict() {
        val langs = StringTables.standIns.map { it.value }
        println("StringTablesTest: ${langs.size} language(s) without texts: $langs")
        if (System.getProperty("doppio.strictStrings") == "true" && langs.isNotEmpty()) {
            fail("doppio.strictStrings=true: no texts of their own yet: $langs")
        }
    }
}
