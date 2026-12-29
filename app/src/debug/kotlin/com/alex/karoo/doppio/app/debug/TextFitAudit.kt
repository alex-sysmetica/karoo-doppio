package com.alex.karoo.doppio.app.debug

import android.content.Context
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.shell.record.LineWriter
import com.alex.karoo.doppio.app.ui.AppFonts
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.AndroidTextMeasure
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import timber.log.Timber

/**
 * DEBUG BUILDS ONLY: every width the screen recording measured, measured again on this device
 * (KE-37). The app breaks every text from widths alone (`Lines.split` is pure over its
 * measure), so where every width is equal every text breaks as recorded. A width that differs
 * names the elements whose lines hold it: a difference the per-screen check finds there comes
 * from the fonts, not the layout. The check itself does not read this list.
 *
 * It measures with the app's own `AndroidTextMeasure` over its bundled fonts, as the recording
 * did, and writes no record: it may run on a rider's Karoo, unlike the rest of [ScreenOpener].
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell am start -S -W -n $APP/com.alex.karoo.doppio.app.debug.ScreenOpener --es mode textfit \
 *   [--es lang ja[,uk]]
 * adb exec-out run-as $APP cat files/lab/screencheck/textfit-ja.jsonl
 * ```
 *
 * Output in `files/lab/screencheck/`: `textfit-<lang>.jsonl`, whose head is
 * `{lang, device, fonts, fontsAsRecorded, widths, differ}` (`fonts`: the SHA-256 of each font
 * file, `fontsAsRecorded`: whether they are the recording's), then one line per width that
 * differs: `{style, text, recorded, device, delta, elements: [{line, id}]}`, at most
 * [ELEMENTS_SHOWN] elements; `device` and `delta` are `null` for a style the app no longer
 * has. A table without widths fails the run. One log line per language,
 * `textfit lang=ja widths=… differ=…`, then `DONE` or `FAILED`, as the check writes them.
 *
 * Not measured again: the recording's probe answers (chip widths, shown names),
 * which the field engine gives, not the text measure; the field fixtures check those.
 */
internal class TextFitAudit(private val context: Context, private val dir: File) {
    /** Audits [langs]; the summary for `DONE`. */
    fun run(langs: List<Lang>): String {
        val measure = AndroidTextMeasure(AppFonts(FontBook(context)))
        val fonts = RecordLab.fontHashes(context)
        dir.listFiles().orEmpty().filter { it.name.startsWith(FILE) }.forEach { it.delete() }
        val lines = langs.map { lang ->
            val table = ScreenOpener.readText(context, tableAsset(lang))
                ?.let { Json.parseToJsonElement(it) as? JsonObject }
                ?: throw IllegalStateException("no asset ${tableAsset(lang)}")
            check(table["widths"] is JsonObject) { "no widths in ${tableAsset(lang)}" }
            val found = TextFit.differences(table) { style, text -> measure.width(text, style) }
            val rows = if (found.isEmpty()) {
                emptyList()
            } else {
                ScreenOpener.readLines(context, ScreenTargets.linesAsset(lang)) {
                    it.orEmpty().drop(1).toList()
                }
            }
            val shown = found.map { diff ->
                TextFit.line(diff, TextFit.elementsWith(rows.asSequence(), diff, ELEMENTS_SHOWN))
            }
            val recorded = (table["head"] as? JsonObject)?.get("fonts") as? JsonObject
            val asRecorded = recorded == TextFit.fonts(fonts)
            val widths = TextFit.count(table)
            val head = buildJsonObject {
                put("lang", lang.value)
                put("device", RecordLab.device())
                put("fonts", TextFit.fonts(fonts))
                put("fontsAsRecorded", asRecorded)
                put("widths", widths)
                put("differ", found.size)
            }
            File(dir, "$FILE${lang.value}.jsonl")
                .writeText((listOf(head) + shown).joinToString("\n") + "\n")
            val summary = "textfit lang=${lang.value} widths=$widths differ=${found.size}" +
                if (asRecorded) "" else " fonts=other"
            Timber.tag(ScreenOpener.TAG).i(summary)
            summary
        }
        return (listOf("textfit") + lines + RecordLab.device()).joinToString("\n")
    }

    private fun tableAsset(lang: Lang) = "fixtures/screens/text-${lang.value}.json"

    private companion object {
        const val FILE = "textfit-"
        const val ELEMENTS_SHOWN = 20
    }
}

/** The pure part of [TextFitAudit]: no Android class, so the JVM tests reach it. */
internal object TextFit {
    /** One recorded width the device measures otherwise. */
    data class Difference(
        val style: String,
        val text: String,
        val recorded: Double,
        val device: Double,
    )

    /**
     * The widths of the text table [table] (`widths: {STYLE: {text: px}}`) that [measure] gives
     * otherwise. A style the app no longer has is one difference with the device width `NaN`.
     */
    fun differences(
        table: JsonObject,
        measure: (TextStyle, String) -> Double,
    ): List<Difference> {
        val widths = table["widths"] as? JsonObject ?: return emptyList()
        return widths.flatMap { (name, texts) ->
            val style = TextStyle.entries.firstOrNull { it.name == name }
            (texts as? JsonObject).orEmpty().mapNotNull { (text, px) ->
                val recorded = (px as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
                val device = style?.let { measure(it, text) } ?: Double.NaN
                Difference(name, text, recorded, device).takeUnless { device == recorded }
            }
        }
    }

    /** How many widths [table] records. */
    fun count(table: JsonObject): Int =
        (table["widths"] as? JsonObject)?.values?.sumOf { (it as? JsonObject)?.size ?: 0 } ?: 0

    /**
     * The first [max] elements of the screen lines [rows] (one JSON line each) whose lines hold
     * [diff]'s text, as `{line, id}`. An element's lines are joined again (with a space, and as
     * Japanese breaks, without one), so a width the breaking measured for a line and the word
     * after it names the element too. A plain text element of another style is left out.
     */
    fun elementsWith(rows: Sequence<String>, diff: Difference, max: Int): JsonArray =
        buildJsonArray {
            var n = 0
            val text = diff.text
            val type =
                LineWriter.TEXT_TYPES.entries.firstOrNull { it.key.name == diff.style }?.value
            val plain = LineWriter.TEXT_TYPES.values.toSet()
            for (row in rows) {
                if (n >= max) break
                if (row.isBlank()) continue
                val line = Json.parseToJsonElement(row) as? JsonObject ?: continue
                val id = (line["id"] as? JsonPrimitive)?.content ?: continue
                val elements = line["elements"] as? JsonArray ?: continue
                for (e in elements) {
                    if (n >= max) break
                    val element = e as? JsonObject ?: continue
                    val kind = (element["type"] as? JsonPrimitive)?.content
                    if (kind in plain && kind != type) continue
                    if (lines(element).any { it.contains(text) }) {
                        add(
                            buildJsonObject {
                                put("line", id)
                                put("id", (element["id"] as? JsonPrimitive)?.content)
                            },
                        )
                        n++
                    }
                }
            }
        }

    /** The report line of [diff], with the elements that hold its text. */
    fun line(diff: Difference, elements: JsonArray): JsonObject = buildJsonObject {
        put("style", diff.style)
        put("text", diff.text)
        put("recorded", diff.recorded)
        put("device", diff.device.takeUnless { it.isNaN() })
        put("delta", (diff.device - diff.recorded).takeUnless { it.isNaN() })
        put("elements", elements)
    }

    /** The font hashes as the recording's head writes them. */
    fun fonts(hashes: Map<String, String>): JsonObject = buildJsonObject {
        hashes.toSortedMap().forEach { (name, sha) -> put(name, sha) }
    }

    /**
     * The element's lines as the app broke them, each run of them joined again: its `text`, and
     * each part of its `parts` (a row's title, sub; an option's lines).
     */
    private fun lines(element: JsonObject): List<String> {
        val runs = mutableListOf<List<String>>()
        strings(element["text"])?.let(runs::add)
        (element["parts"] as? JsonObject)?.values?.forEach { part -> strings(part)?.let(runs::add) }
        return runs.flatMap { run -> listOf(run.joinToString(" "), run.joinToString("")) }
    }

    private fun strings(e: JsonElement?): List<String>? = when (e) {
        is JsonArray -> e.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        is JsonPrimitive -> if (e.isString) listOf(e.content) else null
        else -> null
    }
}
