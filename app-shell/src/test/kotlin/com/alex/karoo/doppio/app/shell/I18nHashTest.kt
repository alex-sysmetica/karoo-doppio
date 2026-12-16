package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen fixtures were recorded with today's copy: every file carries the hash of the string
 * tables it was recorded with. A changed text needs a new recording. The fixtures are not part of
 * this repository, so without them the test skips. Where only some of the files are there, they
 * are broken, and the test fails.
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
        "$where was recorded with another copy than the string tables: record again",
        StringsEn.I18N_HASH,
        Json.parseToJsonElement(json).jsonObject["i18nHash"]?.jsonPrimitive?.contentOrNull,
    )

    private fun read(name: String): String = ScreenFixtures.read(name)

}
