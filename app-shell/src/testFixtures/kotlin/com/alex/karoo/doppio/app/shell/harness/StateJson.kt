package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.core.store.Snapshot
import com.alex.karoo.doppio.app.shell.UiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject

/**
 * The [UiState] JSON of a fixture, written and read by the store's own codec ([SettingsCodec]):
 * `{fields: [one record per Blend], specials: [one per specialty field], style, app, state}`, each
 * record holding only the keys whose value differs from a new rider's, as the store would write
 * them over an empty file. So a fixture knows every key the store knows, and no other.
 *
 * Read strictly, unlike a stored record: a key the codec does not know, a value it cannot read,
 * and a missing record throw.
 */
object StateJson {
    private val codec = SettingsCodec(ColourTableGen)

    /** A new rider's records. */
    val FRESH: UiState = UiState(
        fields = List(Blends.COUNT) { FieldConfig() },
        style = StyleSettings(),
        app = AppSettings(),
        state = AppState(),
    )

    private val freshSnapshot = snapshot(FRESH)

    /** The records of [ui], each with only the keys that differ from [FRESH]. */
    fun write(ui: UiState): JsonObject {
        val raw = codec.merge(freshSnapshot, snapshot(ui)).snapshot.raw
        fun record(key: String) = raw[key] ?: JsonObject(emptyMap())
        return buildJsonObject {
            val fields = (1..Blends.COUNT).map { record(SettingsCodec.fieldKey(Slot(it))) }
            put(FIELDS, JsonArray(fields))
            val specials = (1..Specials.COUNT).map { SettingsCodec.specialKey(SpecialSlot(it)) }
            put(SPECIALS, JsonArray(specials.map(::record)))
            put(STYLE, record(SettingsCodec.STYLE_KEY))
            put(APP, record(SettingsCodec.APP_KEY))
            put(STATE, record(SettingsCodec.STATE_KEY))
        }
    }

    fun read(json: JsonElement, where: String = "ui"): UiState {
        val o = json as? JsonObject ?: error("$where is no object")
        check(o.keys == setOf(FIELDS, SPECIALS, STYLE, APP, STATE)) {
            "$where holds the keys ${o.keys}"
        }
        fun <R> record(key: String, at: String, read: (String) -> R?): R {
            val text = (o.getValue(key) as? JsonObject ?: error("$at is no object")).toString()
            return read(text) ?: error("$at cannot be read: $text")
        }
        fun <R> records(key: String, count: Int, read: (String) -> R?): List<R> {
            val list = o.getValue(key) as? JsonArray ?: error("$where.$key is no list")
            check(list.size == count) { "$where holds ${list.size} $key, not $count" }
            return list.mapIndexed { i, field ->
                val at = "$where.$key[${i + 1}]"
                read((field as? JsonObject ?: error("$at is no object")).toString())
                    ?: error("$at cannot be read")
            }
        }
        val ui = UiState(
            fields = records(FIELDS, Blends.COUNT, codec::field),
            specials = records(SPECIALS, Specials.COUNT, codec::special),
            style = record(STYLE, "$where.style", codec::style),
            app = record(APP, "$where.app", codec::app),
            state = record(STATE, "$where.state", codec::state),
        )
        val again = write(ui)
        check(again == o) { "$where holds a key or a value the store does not know: $o" }
        return ui
    }

    /**
     * Every key of the records that differs from [FRESH], with its stored value as a text:
     * `style.layout` to `"header"`. A key that is not there holds a new rider's value.
     */
    fun keys(ui: UiState): Map<String, String?> = buildMap {
        val json = write(ui)
        listOf(FIELDS, SPECIALS).forEach { list ->
            (json.getValue(list) as JsonArray).forEachIndexed { i, field ->
                (field as JsonObject).forEach { (k, v) -> put("$list[${i + 1}].$k", v.toString()) }
            }
        }
        listOf(STYLE, APP, STATE).forEach { record ->
            (json.getValue(record) as JsonObject).forEach { (k, v) ->
                put("$record.$k", v.toString())
            }
        }
    }

    /**
     * The keys whose value differs between [a] and [b]: every key either holds, the other one's
     * value or a new rider's.
     */
    fun differing(a: UiState, b: UiState): Set<String> {
        val ka = keys(a)
        val kb = keys(b)
        return (ka.keys + kb.keys).filterTo(LinkedHashSet()) { ka[it] != kb[it] }
    }

    /**
     * Does again, through [editor], what turned [before] into [after]: only the keys that differ
     * between the two are written. So a press recorded on one state can be replayed on another.
     */
    fun replay(editor: Editor, before: UiState, after: UiState) {
        before.fields.indices.filter { before.fields[it] != after.fields[it] }.forEach { i ->
            editor.field(Slot(i + 1)) {
                moved(it, before.fields[i], after.fields[i], ::fieldJson, codec::field)
            }
        }
        before.specials.indices.filter { before.specials[it] != after.specials[it] }.forEach { i ->
            editor.special(SpecialSlot(i + 1)) {
                moved(it, before.specials[i], after.specials[i], ::specialJson, codec::special)
            }
        }
        if (before.style != after.style) {
            editor.style { moved(it, before.style, after.style, ::styleJson, codec::style) }
        }
        if (before.app != after.app) {
            editor.app { moved(it, before.app, after.app, ::appJson, codec::app) }
        }
        if (before.state != after.state) {
            editor.state { moved(it, before.state, after.state, ::stateJson, codec::state) }
        }
    }

    /** [now] with every key that differs between [before] and [after] set as [after] has it. */
    private fun <R> moved(
        now: R,
        before: R,
        after: R,
        json: (R) -> JsonObject,
        read: (String) -> R?,
    ): R {
        val b = json(before)
        val a = json(after)
        val changed = (b.keys + a.keys).filter { b[it] != a[it] }
        val merged = LinkedHashMap(json(now))
        changed.forEach { key -> a[key]?.let { merged[key] = it } ?: merged.remove(key) }
        return requireNotNull(read(JsonObject(merged).toString())) { "cannot replay $changed" }
    }

    private fun fieldJson(r: FieldConfig) =
        write(FRESH.copy(fields = listOf(r) + FRESH.fields.drop(1)))
            .getValue(FIELDS).let { (it as JsonArray).first() as JsonObject }

    private fun specialJson(r: SpecialConfig) =
        write(FRESH.copy(specials = listOf(r) + FRESH.specials.drop(1)))
            .getValue(SPECIALS).let { (it as JsonArray).first() as JsonObject }

    private fun styleJson(r: StyleSettings) =
        write(FRESH.copy(style = r)).getValue(STYLE) as JsonObject
    private fun appJson(r: AppSettings) = write(FRESH.copy(app = r)).getValue(APP) as JsonObject
    private fun stateJson(r: AppState) =
        write(FRESH.copy(state = r)).getValue(STATE) as JsonObject

    private fun snapshot(ui: UiState) =
        Snapshot(ui.fields, ui.style, ui.app, ui.state, emptyMap(), ui.specials)

    private const val FIELDS = "fields"
    private const val SPECIALS = "specials"
    private const val STYLE = "style"
    private const val APP = "app"
    private const val STATE = "state"
}
