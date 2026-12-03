package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.TextStyle
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assume.assumeTrue

/**
 * The screen fixture files, read once per test run. They are not part of this repository: without
 * them every test that reads one skips. Where only some of them are there, the test fails.
 */
object ScreenFixtures {
    /** The languages of the fixtures, English first. */
    val langs: List<Lang> = LanguageTableGen.rows.map { it.id }

    /** The eleven files, as the folder must hold them. */
    val files: List<String> =
        langs.flatMap { listOf(screenFile(it), textFile(it)) } + WALK_FILE

    /** Every screen × state of one run, in file order. */
    fun lines(lang: Lang): List<ScreenLine> = screens.getOrPut(lang) {
        val name = screenFile(lang)
        records(name, ::readScreenLine).also { lines ->
            check(lines.all { it.lang == lang }) { "$name holds a line of another language" }
            check(lines.map { it.id }.toSet().size == lines.size) { "$name holds an id twice" }
        }
    }

    /** The lines of all five runs, English first. */
    fun lines(): List<ScreenLine> = langs.flatMap(::lines)

    /** The line [id], as `pickValue-1-main__filled`. */
    fun line(lang: Lang, id: String): ScreenLine = lines(lang).firstOrNull { it.id == id }
        ?: throw FixtureMiss("${screenFile(lang)} has no line $id")

    /** The line that opens [route] in the state [state]. */
    fun line(lang: Lang, route: Route, state: String): ScreenLine =
        lines(lang).firstOrNull { it.route == route && it.state == state }
            ?: throw FixtureMiss("${screenFile(lang)} has no line of $route in $state")

    /** The text widths of one run, by style and text. */
    fun widths(lang: Lang): Map<TextStyle, Map<String, Double>> = texts.getOrPut(lang) {
        val name = textFile(lang)
        Json.parseToJsonElement(read(name)).fields(name) {
            text("i18nHash")                               // I18nHashTest compares it
            value("sources")
            check(text("lang") == lang.value) { "$name is of another language" }
            value("widths").fields("$name.widths") {
                TextStyle.entries.associateWith { style ->
                    value(style.name).jsonObject.mapValues { (text, width) ->
                        width.asDouble("$name.${style.name}.$text")
                    }
                }
            }
        }
    }

    /** Every walk, each once per language. */
    val walks: List<Walk> by lazy { records(WALK_FILE, ::readWalk) }

    /**
     * The notices text of one run: the lines the design draws on `licences`. So a text breaker
     * meets only texts the run measured.
     */
    fun notices(lang: Lang): String {
        val pages = lines(lang).filter { it.screen == ScreenId.LICENCES }
            .map { it.element(NOTICES.id).text }.distinct()
        return pages.singleOrNull()?.joinToString("\n")
            ?: throw FixtureMiss("${screenFile(lang)} has ${pages.size} texts of `licences`")
    }

    /** The element of `licences` that shows the notices. */
    internal val NOTICES = ElementId("p")

    fun textFile(lang: Lang): String = "text-${lang.value}.json.gz"

    fun screenFile(lang: Lang): String = "screens-${lang.value}.jsonl.gz"

    const val WALK_FILE = "walks.jsonl.gz"

    /**
     * The records of a `.jsonl` file through [read], which also gets a record's place for its
     * messages. The first line is the file's head: it names the sources and is no record.
     */
    internal fun <T> records(name: String, read: (JsonElement, String) -> T): List<T> {
        val lines = read(name).lineSequence().filter { it.isNotEmpty() }.iterator()
        val head = lines.asSequence().firstOrNull()?.let(Json::parseToJsonElement) as? JsonObject
        check(head?.keys == setOf("sources", "i18nHash")) { "$name does not start with its head" }
        check(lines.hasNext()) { "$name holds no record" }
        return lines.asSequence().mapIndexed { i, line ->
            read(Json.parseToJsonElement(line), "$name, line ${i + 2}")
        }.toList()
    }

    private fun read(name: String): String {
        assumeTrue("fixtures absent (Q30)", files.any { open(it)?.use { true } == true })
        val stream = open(name) ?: throw FixtureMiss("the fixtures are there, but not $name")
        return GZIPInputStream(stream).use { it.readBytes().decodeToString() }
    }

    private fun open(name: String): InputStream? =
        ScreenFixtures::class.java.getResourceAsStream("/fixtures/screens/$name")

    private val screens = ConcurrentHashMap<Lang, List<ScreenLine>>()
    private val texts = ConcurrentHashMap<Lang, Map<TextStyle, Map<String, Double>>>()
}
