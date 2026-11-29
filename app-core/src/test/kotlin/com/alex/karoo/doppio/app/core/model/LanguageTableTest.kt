package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every language of the app has a script that fits the letters of its own name, and its flag
 * slot `flag_<lang>`.
 */
class LanguageTableTest {
    private val rows = LanguageTableGen.rows

    @Test
    fun theTableHoldsLanguages() {
        assertFalse("LanguageTableGen holds no language", rows.isEmpty())
        assertEquals("a language is listed twice", rows.size, rows.map { it.id }.toSet().size)
    }

    @Test
    fun everyLanguageHasTheScriptOfItsOwnName() {
        for (row in rows) {
            val letters = row.nativeName.codePoints().toArray().filter { Character.isLetter(it) }
            assertFalse("${row.id.value} has no own name", letters.isEmpty())
            val fits = letters.all { Character.UnicodeScript.of(it) in scriptsOf(row.script) }
            assertTrue("${row.id.value}: ${row.nativeName} is not written in ${row.script}", fits)
        }
    }

    @Test
    fun everyLanguageHasItsFlagSlot() {
        for (row in rows) {
            val slot = IconSlot("flag_${row.id.value}")
            assertEquals("the flag slot of ${row.id.value}", slot, row.flagSlot)
        }
    }

    private fun scriptsOf(script: Script): Set<Character.UnicodeScript> = when (script) {
        Script.LATIN -> setOf(Character.UnicodeScript.LATIN)
        Script.CYRILLIC -> setOf(Character.UnicodeScript.CYRILLIC)
        Script.JAPANESE -> setOf(
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
        )
    }
}
