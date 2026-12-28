package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameChars
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Specials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Every language has strings, field names and a plural rule, and characters for the field. */
class CoverageTest {
    private val categories = setOf(Plural.ONE, Plural.FEW, Plural.MANY, Plural.OTHER)

    @Test
    fun everyLanguageHasStringsFieldNamesAndAPluralRule() {
        val all = listOf("en", "de", "fr", "it", "pl", "uk", "ja")
        assertEquals(all, StringTables.langs.map { it.value })
        for (lang in StringTables.langs) {
            val strings = StringTables.strings(lang)
            val names = StringTables.fieldNames(lang)
            assertEquals(lang, strings.lang)
            assertEquals(lang, names.lang)
            assertTrue(lang.value, StringIds.SHIPS.all { strings[it].isNotBlank() })
            assertTrue(lang.value, FieldNameIds.SHIPS.all { names.name(it).full.isNotBlank() })
            assertTrue(lang.value, names.zoneWord.isNotBlank())
            assertTrue(lang.value, "7" in names.blend(7) && "{0}" !in names.blend(7))
            assertTrue(lang.value, "4" in names.special(4) && "{0}" !in names.special(4))
            assertTrue(lang.value, (0..200).all { Plural.category(lang, it) in categories })
        }
    }

    @Test
    fun aLangTheTablesLackGetsEnglish() {
        val other = Lang("es")
        assertSame(StringsEn, StringTables.strings(other))
        assertSame(StringTables.fieldNames(Lang("en")), StringTables.fieldNames(other))
        assertEquals(FieldNameChars.of(Lang("en")), FieldNameChars.of(other))
    }

    /**
     * The time left until the sunset or the sunrise never stands under the name of its clock
     * time, in any form of either: "SUNSET 8:05" would read as five past eight (KE-155).
     */
    @Test
    fun theTimeToAnEventIsNeverNamedAsItsClockTime() {
        for (lang in StringTables.langs) {
            val names = StringTables.fieldNames(lang)
            fun forms(id: FieldNameId) = names.name(id).let { listOf(it.full) + it.shorts }
            val clocks = forms(FieldNameIds.SUNSET) + forms(FieldNameIds.SUNRISE)
            val left = forms(FieldNameIds.TIME_TO_SUNSET) + forms(FieldNameIds.TIME_TO_SUNRISE)
            assertEquals(lang.value, emptySet<String>(), clocks.toSet() intersect left.toSet())
        }
    }

    /**
     * A card's short name is the last step of the name on a card, after the steps that are longer:
     * each step takes less room than the one before (KE-201).
     */
    @Test
    fun aCardNameGetsShorterStepByStep() {
        for (lang in StringTables.langs) {
            val names = StringTables.fieldNames(lang)
            for (id in FieldNameIds.SHIPS) {
                val name = names.name(id)
                val card = names.card(id)
                val where = "${lang.value} ${id.value}"
                assertEquals(where, name.full, card.full)
                assertTrue(where, card.shorts.isNotEmpty() || name.shorts.isEmpty())
                val own = card.shorts.lastOrNull().takeIf { it != name.shorts.lastOrNull() }
                val before = (listOf(card.full) + card.shorts).dropLast(1)
                if (own != null) assertTrue(where, before.all { it.length > own.length })
            }
        }
    }

    /**
     * Exactly what the field can draw: names and short steps, the cards' short names, every Blend
     * and specialty field (the templates' text and 0 to 9), the zone word, the sign of a specialty
     * field in capitals, the two hint pairs and the five no-data words. No other text.
     */
    @Test
    fun fieldNameCharsHoldExactlyWhatTheFieldDraws() {
        for (lang in StringTables.langs) {
            val chars = FieldNameChars.of(lang)
            val names = StringTables.fieldNames(lang)
            val strings = StringTables.strings(lang)
            val drawn = buildString {
                for (id in FieldNameIds.SHIPS) {
                    val name = names.name(id)
                    append(name.full)
                    name.shorts.forEach(::append)
                    names.card(id).shorts.forEach(::append)
                }
                for (n in 1..Specials.COUNT) append(names.special(n))
                for (n in 1..Blends.COUNT) append(names.blend(n))
                append(names.zoneWord)
                append(strings[StringIds.TRIO].uppercase(Locale.ROOT))
                for (id in FIELD_WORDS) append(strings[id])
            }
            val have = chars.codePoints().toArray().toSet()
            val want = drawn.codePoints().toArray().toSet()
            assertEquals("${lang.value} lacks", emptySet<String>(), text(want - have))
            assertEquals("${lang.value} holds more", emptySet<String>(), text(have - want))
            val cps = chars.codePoints().toArray().toList()
            assertEquals("${lang.value}: distinct, by code point", cps.distinct().sorted(), cps)
        }
    }

    private fun text(codePoints: Set<Int>): Set<String> =
        codePoints.map { String(Character.toChars(it)) }.toSet()

    private companion object {
        /** The field's own words: the two hint pairs and the five no-data words. */
        val FIELD_WORDS = listOf(
            StringIds.FIELD_HINT, StringIds.FIELD_HINT_SHORT, StringIds.FIELD_HINT_TAP,
            StringIds.FIELD_HINT_TAP_SHORT, StringIds.FIELD_SEARCHING,
            StringIds.FIELD_NO_ROUTE, StringIds.FIELD_NO_GPS_SIGNAL, StringIds.FIELD_NO_LAPS_YET,
            StringIds.FIELD_NO_SENSOR,
        )
    }
}
