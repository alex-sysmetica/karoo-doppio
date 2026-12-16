package com.alex.karoo.doppio.app.shell.record

import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * What changed between two screen recordings, as Markdown for a pull request: per screen, the
 * lines added, removed and changed, and what changed in them (element rects, element texts,
 * other parts of elements, stops and their outcomes, the page's own numbers); then the walks
 * whose steps changed, the widths and field answers, and the states. No fixture content is
 * printed, only ids and counts.
 *
 * `./gradlew fixtureDiff -Pold=<folder> -Pnew=<folder>`
 */
object FixtureDiff {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 2 && args.all { it.isNotBlank() }) {
            "fixtureDiff: -Pold=<folder> -Pnew=<folder>"
        }
        val folders = args.map(::File)
        folders.forEach { folder ->
            val missing = RecordPlan.LANGS.map(FixtureFormat::screenFile)
                .filterNot { File(folder, it).isFile }
            require(missing.isEmpty()) { "fixtureDiff: $folder holds no $missing" }
        }
        println(report(folders[0], folders[1]))
    }

    fun report(old: File, new: File): String = buildString {
        appendLine("Recorded screen fixtures: ${old.name} → ${new.name}")
        appendLine()
        appendLine(
            "| Screen | Lines | Added | Removed | Changed | Rects | Texts | Elements | Stops " +
                "| Page |",
        )
        appendLine("|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|")
        val rows = sortedMapOf<String, Row>()
        RecordPlan.LANGS.forEach { lang ->
            val before = lines(File(old, FixtureFormat.screenFile(lang)))
            val after = lines(File(new, FixtureFormat.screenFile(lang)))
            (before.keys + after.keys).forEach { id ->
                val row = rows.getOrPut(id.substringBefore("__").substringBefore('-')) { Row() }
                val a = before[id]
                val b = after[id]
                row.lines++
                when {
                    a == null -> row.added++
                    b == null -> row.removed++
                    a != b -> {
                        row.changed++
                        compare(a, b, row)
                    }
                }
            }
        }
        rows.forEach { (screen, r) ->
            if (r.added + r.removed + r.changed > 0) {
                appendLine(
                    "| `$screen` | ${r.lines} | ${r.added} | ${r.removed} | ${r.changed} | " +
                        "${r.rects} | ${r.texts} | ${r.elements} | ${r.stops} | ${r.page} |",
                )
            }
        }
        val same = rows.count { it.value.added + it.value.removed + it.value.changed == 0 }
        val all = rows.values.sumOf { it.lines }
        appendLine("| $same screens unchanged | $all lines | | | | | | | | |")
        appendLine()
        val walksBefore = walks(File(old, FixtureFormat.WALK_FILE))
        val walksAfter = walks(File(new, FixtureFormat.WALK_FILE))
        val walkChanges = (walksBefore.keys + walksAfter.keys).sorted().mapNotNull { key ->
            val a = walksBefore[key]
            val b = walksAfter[key]
            when {
                a == null -> "$key: new"
                b == null -> "$key: gone"
                a == b -> null
                else -> "$key: ${steps(a, b)} step(s) changed"
            }
        }
        appendLine("Walks: ${walksAfter.size}, ${walkChanges.size} changed")
        walkChanges.forEach { appendLine("- $it") }
        appendLine()
        RecordPlan.LANGS.forEach { lang ->
            val a = table(File(old, FixtureFormat.textFile(lang)))
            val b = table(File(new, FixtureFormat.textFile(lang)))
            val widths = changes(a["widths"], b["widths"])
            val probe = changes(a["probe"], b["probe"])
            appendLine("Text `${lang.value}`: $widths widths, $probe field answers changed")
        }
        val states = changes(states(old), states(new))
        appendLine("States: $states changed")
    }

    private class Row(
        var lines: Int = 0,
        var added: Int = 0,
        var removed: Int = 0,
        var changed: Int = 0,
        var rects: Int = 0,
        var texts: Int = 0,
        var elements: Int = 0,
        var stops: Int = 0,
        var page: Int = 0,
    )

    private fun compare(a: JsonObject, b: JsonObject, row: Row) {
        val ea = byId(a["elements"])
        val eb = byId(b["elements"])
        (ea.keys + eb.keys).forEach { id ->
            val x = ea[id]
            val y = eb[id]
            when {
                x == null || y == null -> row.elements++
                x == y -> Unit
                else -> {
                    if (RECT.any { x[it] != y[it] }) row.rects++
                    if (x["text"] != y["text"]) row.texts++
                    if ((x.keys + y.keys).any { it !in RECT && it != "text" && x[it] != y[it] }) {
                        row.elements++
                    }
                }
            }
        }
        val sa = byId(a["stops"])
        val sb = byId(b["stops"])
        row.stops += (sa.keys + sb.keys).count { sa[it] != sb[it] }
        row.page += (a.keys + b.keys).count { it !in LISTS && a[it] != b[it] }
    }

    private fun byId(json: JsonElement?): Map<String, JsonObject> =
        (json as? JsonArray).orEmpty().associate {
            val o = it.jsonObject
            ((o["id"] ?: o["element"]) as JsonPrimitive).content to o
        }

    private fun steps(a: JsonObject, b: JsonObject): Int {
        val x = (a["steps"] as? JsonArray).orEmpty()
        val y = (b["steps"] as? JsonArray).orEmpty()
        return (0 until maxOf(x.size, y.size)).count { x.getOrNull(it) != y.getOrNull(it) }
    }

    /** How many entries of two objects of objects or of lists differ, one level down. */
    private fun changes(a: JsonElement?, b: JsonElement?): Int {
        val x = a as? JsonObject ?: JsonObject(emptyMap())
        val y = b as? JsonObject ?: JsonObject(emptyMap())
        return (x.keys + y.keys).sumOf { key ->
            val p = x[key]
            val q = y[key]
            when {
                p is JsonObject && q is JsonObject ->
                    (p.keys + q.keys).count { p[it] != q[it] }
                p is JsonArray && q is JsonArray -> (p.toSet() - q.toSet()).size +
                    (q.toSet() - p.toSet()).size
                p != q -> 1
                else -> 0
            }
        }
    }

    private fun lines(file: File): Map<String, JsonObject> = jsonl(file).associate {
        (it["id"] as JsonPrimitive).content to JsonObject(it - "i18nHash")
    }

    private fun walks(file: File): Map<String, JsonObject> = jsonl(file).associate {
        "${(it["walk"] as JsonPrimitive).content} (${(it["lang"] as JsonPrimitive).content})" to
            JsonObject(it - "i18nHash")
    }

    private fun jsonl(file: File): List<JsonObject> {
        if (!file.isFile) return emptyList()
        return gunzip(file).lineSequence().filter { it.isNotBlank() }.drop(1)
            .map { Json.parseToJsonElement(it).jsonObject }.toList()
    }

    private fun table(file: File): JsonObject = if (file.isFile) {
        Json.parseToJsonElement(gunzip(file)).jsonObject
    } else {
        JsonObject(emptyMap())
    }

    private fun states(dir: File): JsonObject {
        val file = File(dir, FixtureFormat.STATES_FILE)
        return if (file.isFile) {
            Json.parseToJsonElement(file.readText()).jsonObject
        } else {
            JsonObject(emptyMap())
        }
    }

    private fun gunzip(file: File): String =
        GZIPInputStream(file.inputStream()).use { it.readBytes().decodeToString() }

    private val RECT = setOf("x", "y", "w", "h")
    private val LISTS = setOf("elements", "stops", "touch", "i18nHash")
}
