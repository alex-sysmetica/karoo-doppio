package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The string tables and the screen fixtures are made from the same copy: both carry its hash.
 * The fixtures are not part of this repository, so without them the test skips. Where only some
 * of the files are there, they are broken, and the test fails.
 */
class I18nHashTest {
    private val langs = LanguageTableGen.rows.map { it.id.value }

    @Test
    fun everyScreenLineHasTheHashOfTheStringTables() =
        langs.forEach { lang -> checkLines("screens-$lang.jsonl.gz") }

    @Test
    fun everyTextWidthTableHasTheHashOfTheStringTables() =
        langs.forEach { lang -> assertHash("text-$lang.json.gz", read("text-$lang.json.gz")) }

    @Test
    fun everyWalkHasTheHashOfTheStringTables() = checkLines("walks.jsonl.gz")

    private fun checkLines(name: String) {
        val lines = read(name).lines().filter { it.isNotEmpty() }
        assertTrue("$name holds ${lines.size} line(s)", lines.size > 1)
        lines.forEachIndexed { i, line -> assertHash("$name, line ${i + 1}", line) }
    }

    private fun assertHash(where: String, json: String) = assertEquals(
        "$where is made from another copy than the string tables: run both parts again",
        StringsEn.I18N_HASH,
        Json.parseToJsonElement(json).jsonObject["i18nHash"]?.jsonPrimitive?.contentOrNull,
    )

    private fun read(name: String): String {
        val files = langs.flatMap { listOf("screens-$it.jsonl.gz", "text-$it.json.gz") } +
            "walks.jsonl.gz"
        assumeTrue("fixtures absent (Q30)", files.any { stream(it)?.use { true } == true })
        val stream = checkNotNull(stream(name)) { "the fixtures are there, but not $name" }
        return GZIPInputStream(stream).use { it.readBytes().decodeToString() }
    }

    private fun stream(name: String): InputStream? =
        javaClass.getResourceAsStream("/fixtures/screens/$name")
}
