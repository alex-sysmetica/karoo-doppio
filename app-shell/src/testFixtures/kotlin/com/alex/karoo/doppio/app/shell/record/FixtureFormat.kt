package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.TextStyle
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The files of a screen recording (format 2) and how they are written:
 *
 * - `screens-<lang>.jsonl.gz`: the head, then one line per screen × state × route.
 * - `text-<lang>.json.gz`: the widths and the field's answers the language run asked for.
 * - `walks.jsonl.gz`: the head, then one line per walk × language.
 * - `states.json`: each state's records and the route and view of each of its screens.
 *
 * The head names the format, the copy (`i18nHash`), the device the measurements came from and
 * the notices text the recording read. Gzip carries no time and no name, so two recordings of the
 * same code on the same device are the same bytes.
 */
object FixtureFormat {
    const val FORMAT = 2

    const val WALK_FILE = "walks.jsonl.gz"
    const val STATES_FILE = "states.json"

    fun screenFile(lang: Lang): String = "screens-${lang.value}.jsonl.gz"

    fun textFile(lang: Lang): String = "text-${lang.value}.json.gz"

    /**
     * The head of every file. [device]: what the measurements came from, as `model · Android
     * release (API n)` or the stand-in's name. [fonts]: the font files and their SHA-256.
     */
    fun head(device: String, fonts: Map<String, String>, notices: String): JsonObject =
        buildJsonObject {
            put("format", FORMAT)
            put("i18nHash", StringsEn.I18N_HASH)
            put("device", device)
            put(
                "fonts",
                buildJsonObject { fonts.toSortedMap().forEach { (name, sha) -> put(name, sha) } },
            )
            put("notices", notices)
        }

    /** The look of each text style the widths were measured in. */
    fun styles(): JsonObject = buildJsonObject {
        TextStyle.entries.forEach { s ->
            put(
                s.name,
                buildJsonObject {
                    put("family", s.family.written)
                    put("weight", s.weight)
                    put("sizePx", s.sizePx)
                    put("trackingEm", s.trackingEm)
                },
            )
        }
    }

    fun probe(answers: List<ProbeAnswer>): JsonObject = buildJsonObject {
        put(
            "chipWidth",
            buildJsonArray {
                answers.filterIsInstance<ProbeAnswer.ChipWidth>().forEach {
                    add(
                        buildJsonObject {
                            put("word", it.word)
                            put("of", it.of)
                            put("sizePx", it.sizePx)
                            put("meter", it.meter)
                            put("width", it.width)
                        },
                    )
                }
            },
        )
        put(
            "shownName",
            buildJsonArray {
                answers.filterIsInstance<ProbeAnswer.ShownName>().forEach {
                    add(
                        buildJsonObject {
                            put("name", name(it.name))
                            put("icons", it.icons)
                            put("longNames", it.longNames.written)
                            put("cellKey", it.cellKey)
                            put("lines", JsonArray(it.lines.map(::JsonPrimitive)))
                        },
                    )
                }
            },
        )
        put(
            "longNamesShow",
            buildJsonArray {
                answers.filterIsInstance<ProbeAnswer.LongNamesShow>().forEach {
                    add(
                        buildJsonObject {
                            put("name", name(it.name))
                            put("icons", it.icons)
                            put("show", it.show)
                        },
                    )
                }
            },
        )
    }

    private fun name(n: FieldName) = buildJsonObject {
        put("full", n.full)
        put("shorts", JsonArray(n.shorts.map(::JsonPrimitive)))
    }

    /** What a language run came to: its lines and its walks. */
    class Count(val lang: Lang, val lines: Int, val walks: Int)

    /**
     * Writes a whole recording into [dir], which it empties of fixture files first. Each run is
     * written before the next one is taken from [runs], and only its walks and its routes are
     * kept: the screens of all languages together do not fit in the memory an app has.
     */
    fun write(dir: File, head: JsonObject, runs: Sequence<ScreenRecorder.Run>): List<Count> {
        dir.mkdirs()
        dir.listFiles()?.filter { it.name.endsWith(".gz") || it.name == STATES_FILE }
            ?.forEach { it.delete() }
        val walks = mutableListOf<JsonObject>()
        val places = mutableMapOf<Pair<JsonElement, JsonElement>, JsonObject>()
        val counts = runs.map { run ->
            gz(File(dir, screenFile(run.lang)), listOf(head) + run.lines)
            gz(File(dir, textFile(run.lang)), listOf(run.text))
            walks += run.walks
            run.lines.forEach { line ->
                places.getOrPut(line.getValue("state") to line.getValue("screen")) {
                    buildJsonObject {
                        put("route", line.getValue("route"))
                        put("view", line.getValue("view"))
                    }
                }
            }
            Count(run.lang, run.lines.size, run.walks.size)
        }.toList()
        gz(File(dir, WALK_FILE), listOf(head) + walks)
        File(dir, STATES_FILE).writeText(states(places).toString() + "\n")
        return counts
    }

    /**
     * `states.json`: each state once, with its records and the route and view of its screens.
     * [places] holds these by state and screen, from the first line that shows them.
     */
    private fun states(places: Map<Pair<JsonElement, JsonElement>, JsonObject>): JsonObject =
        buildJsonObject {
            RecordPlan.STATES.forEach { state ->
                put(
                    state.id,
                    buildJsonObject {
                        put("ui", LineWriter.ui(state.ui))
                        put(
                            "routes",
                            buildJsonObject {
                                ScreenId.entries.forEach { screen ->
                                    places[JsonPrimitive(state.id) to JsonPrimitive(screen.id)]
                                        ?.let { put(screen.id, it) }
                                }
                            },
                        )
                    },
                )
            }
        }

    /**
     * A line for each of [lines], gzip without a time or a name in its header. One line after the
     * other: a language's screens as one text do not fit in the memory an app has on the Karoo.
     */
    private fun gz(file: File, lines: List<JsonElement>) {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).bufferedWriter(Charsets.UTF_8).use { out ->
            for (line in lines) out.append(line.toString()).append('\n')
        }
        file.writeBytes(bytes.toByteArray())
    }
}
