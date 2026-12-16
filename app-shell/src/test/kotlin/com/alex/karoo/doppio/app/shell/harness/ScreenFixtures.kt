package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.record.FixtureFormat
import com.alex.karoo.doppio.ui.TextStyle
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assume.assumeTrue

/**
 * The screen fixture files, read once per test run: recorded from the code on the emulator
 * (format 2, `record.FixtureFormat`). They are not part of this repository: without them every
 * test that reads one skips. Where only some of them are there, the test fails.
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
    fun widths(lang: Lang): Map<TextStyle, Map<String, Double>> = text(lang).widths

    /** Every answer of the field one run asked for. */
    fun probe(lang: Lang): ProbeLine = text(lang).probe

    /**
     * The text table of one run. A table measured in other text styles than the code's throws:
     * its widths are of other fonts or sizes, and the fixtures must be recorded again.
     */
    private fun text(lang: Lang): TextTable = texts.getOrPut(lang) {
        val name = textFile(lang)
        Json.parseToJsonElement(read(name)).fields(name) {
            text("i18nHash")                               // I18nHashTest compares it
            value("head")
            check(text("lang") == lang.value) { "$name is of another language" }
            val styles = value("styles")
            if (styles != FixtureFormat.styles()) {
                throw FixtureMiss("$name was measured in other text styles: record it again")
            }
            TextTable(
                widths = value("widths").fields("$name.widths") {
                    TextStyle.entries.associateWith { style ->
                        value(style.name).jsonObject.mapValues { (text, width) ->
                            width.asDouble("$name.${style.name}.$text")
                        }
                    }
                },
                probe = readProbe(value("probe"), "$name.probe"),
            )
        }
    }

    private class TextTable(val widths: Map<TextStyle, Map<String, Double>>, val probe: ProbeLine)

    /** Every walk, each once per language. */
    val walks: List<Walk> by lazy { records(WALK_FILE, ::readWalk) }

    /** The notices text the recording read, as its head holds it. */
    fun notices(lang: Lang): String = heads.getOrPut(screenFile(lang)) {
        lines(lang)
        heads.getValue(screenFile(lang))
    }.getValue("notices").asText("${screenFile(lang)}.notices")

    /** The head of the walks file, read with the walks. */
    val walkHead: JsonObject by lazy {
        walks
        heads.getValue(WALK_FILE)
    }

    fun textFile(lang: Lang): String = FixtureFormat.textFile(lang)

    fun screenFile(lang: Lang): String = FixtureFormat.screenFile(lang)

    const val WALK_FILE = FixtureFormat.WALK_FILE

    /**
     * The records of a `.jsonl` file through [read], which also gets a record's place for its
     * messages. The first line is the file's head: the format, the copy, the device, the fonts and
     * the notices of the recording. It is no record.
     */
    internal fun <T> records(name: String, read: (JsonElement, String) -> T): List<T> {
        val lines = read(name).lineSequence().filter { it.isNotEmpty() }.iterator()
        val head = lines.asSequence().firstOrNull()?.let(Json::parseToJsonElement) as? JsonObject
        check(head?.keys == HEAD_KEYS) { "$name does not start with its head" }
        if (head.getValue("format").asInt("$name.format") != FixtureFormat.FORMAT) {
            throw FixtureMiss("$name is of another format: record it again")
        }
        heads[name] = head
        check(lines.hasNext()) { "$name holds no record" }
        return lines.asSequence().mapIndexed { i, line ->
            read(Json.parseToJsonElement(line), "$name, line ${i + 2}")
        }.toList()
    }

    /** One fixture file as text, unpacked. Skips the test without the fixtures. */
    fun read(name: String): String {
        assumeTrue("fixtures absent (Q30)", files.any { open(it)?.use { true } == true })
        val stream = open(name) ?: throw FixtureMiss("the fixtures are there, but not $name")
        return GZIPInputStream(stream).use { it.readBytes().decodeToString() }
    }

    /**
     * A fixture file: from the test resources, or from the folder the system property
     * `doppio.fixtures.screens` names (`-Pdoppio.fixturesFrom=<folder>`), to try a recording
     * before it is synced.
     */
    private fun open(name: String): InputStream? {
        val folder = System.getProperty("doppio.fixtures.screens")?.takeIf { it.isNotBlank() }
        if (folder != null) return File(folder, name).takeIf { it.isFile }?.inputStream()
        return ScreenFixtures::class.java.getResourceAsStream("/fixtures/screens/$name")
    }

    private val HEAD_KEYS = setOf("format", "i18nHash", "device", "fonts", "notices")
    private val heads = ConcurrentHashMap<String, JsonObject>()
    private val screens = ConcurrentHashMap<Lang, List<ScreenLine>>()
    private val texts = ConcurrentHashMap<Lang, TextTable>()
}
