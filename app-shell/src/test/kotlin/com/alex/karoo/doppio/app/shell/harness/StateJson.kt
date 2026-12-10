package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.shell.UiState
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/**
 * The [UiState] JSON of a fixture: the four records with every key written. Read strictly, unlike
 * a stored record: an unknown key, an absent key and an unknown enum text throw.
 */
object StateJson {
    fun read(json: JsonElement, where: String = "ui"): UiState = json.fields(where) {
        UiState(
            fields = list("fields").mapIndexed { i, field ->
                fieldKeys.read(field, FieldConfig(), "$where.fields[${i + 1}]")
            }.also { check(it.size == Blends.COUNT) { "$where holds ${it.size} Blends" } },
            style = styleKeys.read(value("style"), StyleSettings(), "$where.style"),
            app = appKeys.read(value("app"), AppSettings(), "$where.app"),
            state = stateKeys.read(value("state"), AppState(), "$where.state"),
        )
    }

    /** Every key of the four records with its value as a text: `style.layout` to `baseline`. */
    fun keys(ui: UiState): Map<String, String?> = buildMap {
        ui.fields.forEachIndexed { i, field ->
            fieldKeys.forEach { put("fields[${i + 1}].${it.name}", it.text(field)) }
        }
        styleKeys.forEach { put("style.${it.name}", it.text(ui.style)) }
        appKeys.forEach { put("app.${it.name}", it.text(ui.app)) }
        stateKeys.forEach { put("state.${it.name}", it.text(ui.state)) }
    }

    /**
     * Does again, through [editor], what turned [before] into [after]: only the keys that differ
     * between the two are written. So a press recorded on one state can be replayed on another.
     */
    fun replay(editor: Editor, before: UiState, after: UiState) {
        before.fields.indices.filter { before.fields[it] != after.fields[it] }.forEach { i ->
            editor.field(Slot(i + 1)) { fieldKeys.move(it, before.fields[i], after.fields[i]) }
        }
        if (before.style != after.style) {
            editor.style { styleKeys.move(it, before.style, after.style) }
        }
        if (before.app != after.app) editor.app { appKeys.move(it, before.app, after.app) }
        if (before.state != after.state) {
            editor.state { stateKeys.move(it, before.state, after.state) }
        }
    }
}

/** One key of a record [R]: its value as a text, read from JSON, or taken from another record. */
private class StateKey<R>(
    val name: String,
    val text: (R) -> String?,
    val read: (R, JsonElement, String) -> R,
    val take: (R, from: R) -> R,
)

private fun <R> List<StateKey<R>>.read(json: JsonElement, fresh: R, where: String): R =
    json.fields(where) {
        fold(fresh) { record, key ->
            key.read(record, orNull(key.name) ?: JsonNull, "$where.${key.name}")
        }
    }

private fun <R> List<StateKey<R>>.move(record: R, before: R, after: R): R =
    filter { it.text(before) != it.text(after) }.fold(record) { r, key -> key.take(r, after) }

private fun <R, T> key(
    name: String,
    get: (R) -> T,
    parse: (JsonElement, String) -> T,
    text: (T) -> String? = { it?.toString() },
    set: R.(T) -> R,
) = StateKey<R>(
    name = name,
    text = { text(get(it)) },
    read = { record, json, where -> record.set(parse(json, where)) },
    take = { record, from -> record.set(get(from)) },
)

/**
 * A key the app no longer has, which the exported fixtures still write: one of [texts] is read
 * and sets nothing. Its text is always the last of [texts], the one value the app stands for.
 */
private fun <R> retired(name: String, texts: List<String>) = StateKey<R>(
    name = name,
    text = { texts.last() },
    read = { record, json, where ->
        val text = json.asText(where)
        check(text in texts) { "$where is $text, none of $texts" }
        record
    },
    take = { record, _ -> record },
)

private fun <R> flag(name: String, get: (R) -> Boolean, set: R.(Boolean) -> R) =
    key(name, get, { json, where -> json.asFlag(where) }, set = set)

private inline fun <R, reified E : Enum<E>> enum(
    name: String,
    noinline get: (R) -> E,
    noinline set: R.(E) -> R,
) = key(name, get, { json, where -> json.asEnum<E>(where) }, { it.name.lowercase() }, set)

private fun <R, T : Any> idOrNull(
    name: String,
    get: (R) -> T?,
    parse: (String) -> T,
    text: (T) -> String,
    set: R.(T?) -> R,
) = key(
    name,
    get,
    { json, where -> if (json is JsonNull) null else parse(json.asText(where)) },
    { it?.let(text) },
    set,
)

private val fieldKeys: List<StateKey<FieldConfig>> = listOf(
    idOrNull("main", FieldConfig::main, ::ValueId, { it.value }) { copy(main = it) },
    idOrNull("second", FieldConfig::second, ::ValueId, { it.value }) { copy(second = it) },
    key("tap", FieldConfig::tap, { json, where -> TapId(json.asText(where)) }, { it.value }) {
        copy(tap = it)
    },
    key("style", FieldConfig::style, { json, where ->
        check(json is JsonNull) { "$where is set, and this build writes no style per field" }
        null
    }) { copy(style = it) },
)

private val styleKeys: List<StateKey<StyleSettings>> = listOf(
    enum("layout", StyleSettings::layout) { copy(layout = it) },
    enum("iconOrder", StyleSettings::iconOrder) { copy(iconOrder = it) },
    // The mock records the earlier sizes 1 … 6: each is read as the step of its nearest look.
    key("secondarySize", StyleSettings::secondarySize, { json, where -> json.asSize(where) }) {
        copy(secondarySize = it)
    },
    // Header has no side since KE-114; the exported fixtures still write one, mostly the old left.
    retired("secondarySide", listOf("left", "right")),
    enum("secondaryLine", StyleSettings::secondaryLine) { copy(secondaryLine = it) },
    enum("longNames", StyleSettings::longNames) { copy(longNames = it) },
    enum("mainSize", StyleSettings::mainSize) { copy(mainSize = it) },
    key("colour", StyleSettings::colour, { json, where -> ColourId(json.asText(where)) }, {
        it.value
    }) { copy(colour = it) },
    enum("highlight", StyleSettings::highlight) { copy(highlight = it) },
    enum("zoneColours", StyleSettings::zoneColours) { copy(zoneColours = it) },
    enum("zoneTint", StyleSettings::zoneTint) { copy(zoneTint = it) },
    flag("zoneMeter", StyleSettings::zoneMeter) { copy(zoneMeter = it) },
    enum("markPlace", StyleSettings::markPlace) { copy(markPlace = it) },
    flag("lapAvgBar", StyleSettings::lapAvgBar) { copy(lapAvgBar = it) },
)

private val appKeys: List<StateKey<AppSettings>> = listOf(
    idOrNull("language", AppSettings::language, ::Lang, { it.value }) { copy(language = it) },
    // The prototype always stores the switch; absent (follow the Karoo, KE-112) is the app's own.
    flag("fieldNamesEnglish", { it.fieldNamesEnglish == true }) { copy(fieldNamesEnglish = it) },
    flag("updateNotices", AppSettings::updateNotices) { copy(updateNotices = it) },
    flag("dataIcons", AppSettings::dataIcons) { copy(dataIcons = it) },
    flag("animateExamples", AppSettings::animateExamples) { copy(animateExamples = it) },
    flag("topButtonArrows", AppSettings::topButtonArrows) { copy(topButtonArrows = it) },
    flag("buttonText", AppSettings::buttonText) { copy(buttonText = it) },
)

private val stateKeys: List<StateKey<AppState>> = listOf(
    flag("introDone", AppState::introDone) { copy(introDone = it) },
    flag("seenOnRide", AppState::seenOnRide) { copy(seenOnRide = it) },
    idOrNull("whatsNewSeen", AppState::whatsNewSeen, { it }, { it }) { copy(whatsNewSeen = it) },
    flag("kitSeen", AppState::kitSeen) { copy(kitSeen = it) },
)

/** A recorded Secondary size 1 … 6 as the step of its nearest look. */
private fun JsonElement.asSize(where: String): SecondarySize {
    val old = asInt(where)
    return requireNotNull(SecondarySize.nearest(old)) { "$where: no Secondary size $old" }
}
