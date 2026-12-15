package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hash of a string table's copy: what it reads, and in which order. */
class I18nHashOfTest {
    private fun rows(
        texts: Map<String, String>,
        plurals: Map<String, Map<String, String>> = emptyMap(),
    ) = StringRows(Lang("en"), texts, plurals)

    @Test
    fun theHashIsTheSha256OfTheWrittenCopy() {
        // "t1:a1:B" + "p1:n" + "f3:one1:x" + "f5:other1:y", as `shasum -a 256` hashes it.
        assertEquals(
            "f8457c1e373ef168f026b2ff87f351fc62bcf2b7051fe0a512cff0dfbcfe3b52",
            I18nHash.of(rows(mapOf("a" to "B"), mapOf("n" to mapOf("other" to "y", "one" to "x")))),
        )
    }

    @Test
    fun aLengthCountsUtf16UnitsAndTheBytesAreUtf8() {
        // "t2:id2:Äö" and "t2:id2:😀": the emoji is two UTF-16 units and four UTF-8 bytes.
        assertEquals(
            "e969e366dc123254c72bd4e20e7e5061a8a106144a1ef0995f477c8d60087714",
            I18nHash.of(rows(mapOf("id" to "Äö"))),
        )
        assertEquals(
            "7b54541e050768b60a17620ea86182b672f8eedf5fb92ec3d799cd3297a43e0e",
            I18nHash.of(rows(mapOf("id" to "😀"))),
        )
    }

    @Test
    fun theOrderOfTheRowsDoesNotCount() {
        val texts = listOf("b" to "Two", "a" to "One", "c" to "Three")
        val forms = listOf("other" to "{n} blends", "one" to "{n} blend")
        assertEquals(
            I18nHash.of(rows(texts.toMap(), mapOf("n" to forms.toMap()))),
            I18nHash.of(rows(texts.reversed().toMap(), mapOf("n" to forms.reversed().toMap()))),
        )
    }

    @Test
    fun everyChangeOfTheCopyChangesTheHash() {
        val base = rows(mapOf("ab" to "c", "d" to "E"), mapOf("n" to mapOf("one" to "x")))
        val changed = listOf(
            rows(mapOf("ab" to "c", "d" to "F"), mapOf("n" to mapOf("one" to "x"))),
            rows(mapOf("a" to "bc", "d" to "E"), mapOf("n" to mapOf("one" to "x"))),
            rows(mapOf("ab" to "c", "d" to "E"), mapOf("n" to mapOf("one" to "y"))),
            rows(mapOf("ab" to "c", "d" to "E"), mapOf("n" to mapOf("few" to "x"))),
            rows(mapOf("ab" to "c", "d" to "E")),
            rows(mapOf("ab" to "c", "d" to "E", "nfone" to "x")),
        )
        val hashes = (listOf(base) + changed).map { I18nHash.of(it) }
        assertEquals(hashes.size, hashes.toSet().size)
    }

    @Test
    fun theEnglishTableCarriesTheHashOfItsOwnCopy() {
        assertEquals(I18nHash.of(StringsEn.rows), StringsEn.I18N_HASH)
        assertTrue(StringsEn.I18N_HASH, Regex("[0-9a-f]{64}").matches(StringsEn.I18N_HASH))
        assertNotEquals(I18nHash.of(rows(emptyMap())), StringsEn.I18N_HASH)
    }
}
