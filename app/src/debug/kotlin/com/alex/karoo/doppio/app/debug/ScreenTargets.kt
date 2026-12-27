package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.app.ui.SavedStack
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * One screen [ScreenOpener] opens: a fixture line's route, picker view and stored records, in one
 * language. [id]: the line's id, `<screen>[-<slot>[-<role>]]__<state>`. [route], [view]: the
 * JSON forms of `MainActivity`'s debug extras; `null` [view]: none. [ui]: the records to write,
 * the language already pinned ([ScreenTargets.pin]).
 */
internal data class OpenTarget(
    val id: String,
    val lang: Lang,
    val route: JsonObject,
    val view: JsonObject?,
    val ui: UiState,
)

/** What a request to open a screen found: a [Target], or what is [Unknown]. */
internal sealed interface Found {
    data class Target(val target: OpenTarget) : Found

    /** [what]: the text after `opener.unknown` in the log line. */
    data class Unknown(val what: String) : Found
}

/**
 * Where [ScreenOpener] finds the screen to open, with no Android class: `states.json` by screen
 * and state, or a line of `screens-<lang>.jsonl` by its id. Both are read as `JsonElement`, and
 * a state's records go through the store's own strict decoder (`StateJson.read`), so a key or a
 * value the store does not know is no target. A route is read by `SavedStack.opened`, as
 * `MainActivity` reads it, so a route it would refuse is no target either.
 */
internal object ScreenTargets {
    /** The languages of the fixtures, English first. */
    val LANGS: List<Lang> = LanguageTableGen.rows.map { it.id }

    /** The debug asset of the recorded states, at the root of the assets. */
    const val STATES = "states.json"

    /** The debug asset of the key walks, unpacked by the build, so read as plain text. */
    const val WALKS = "fixtures/screens/walks.jsonl"

    /** The screens [state] records in `states.json`, whose text is [states]. */
    fun screensOf(states: String, state: String): Set<String> =
        (((parse(states) as? JsonObject)?.get(state) as? JsonObject)?.get("routes") as? JsonObject)
            ?.keys.orEmpty()

    /** The states `states.json` names, whose text is [states]; none when it does not parse. */
    fun stateIds(states: String): Set<String> = (parse(states) as? JsonObject)?.keys.orEmpty()

    /** The debug asset of one language's screen lines, read as plain text; line 1 is the head. */
    fun linesAsset(lang: Lang): String = "fixtures/screens/screens-${lang.value}.jsonl"

    /** The language [value] names, `null` for none of the five. */
    fun lang(value: String?): Lang? = LANGS.firstOrNull { it.value == value }

    /**
     * The languages a comma-separated [value] names, all five for `null`; `null` when one of them
     * is no language.
     */
    fun langs(value: String?): List<Lang>? {
        if (value.isNullOrBlank()) return LANGS
        val named = value.split(',').map { it.trim() }
        return named.map { lang(it) ?: return null }.distinct()
    }

    /**
     * The fixture's language pinned in the stored records, as the app's `keepLanguage` pins the
     * language in effect: `language = stored ?: lang`, and `fieldNamesEnglish` as `LangRule`
     * gives it for a Karoo in the run language (stored, else whether that is English). The
     * recording passes the run language as the Karoo's own language and leaves both unset
     * (`RecordCtx`); the emulator's own language is
     * not the run's, so without the pin a Karoo in English would turn Field names in English on
     * for `de`, `pl`, `uk` and `ja`. With both stored, the screens read the same languages as the
     * recording, whatever the device's language and time zone. The state `english` keeps its
     * stored `en`.
     */
    fun pin(ui: UiState, lang: Lang): UiState = ui.copy(
        app = ui.app.copy(
            language = ui.app.language ?: lang,
            fieldNamesEnglish =
                LangRule.fieldNamesEnglish(ui.app, LangRule.karooEnglish(lang.value)),
        ),
    )

    /** Replaces every stored record by those of [ui]: both kinds of field, style, app, state. */
    fun write(editor: Editor, ui: UiState) {
        ui.fields.forEachIndexed { i, field -> editor.field(Slot(i + 1)) { field } }
        ui.specials.forEachIndexed { i, field -> editor.special(SpecialSlot(i + 1)) { field } }
        editor.style { ui.style }
        editor.app { ui.app }
        editor.state { ui.state }
    }

    /**
     * The screen [screen] of the state [state] in `states.json`, whose text is [states] (`null`:
     * the asset is missing), in [lang].
     */
    fun fromStates(states: String?, screen: String, state: String, lang: Lang): Found {
        if (ScreenId.entries.none { it.id == screen }) return Found.Unknown("screen $screen")
        val all = states?.let(::parse) as? JsonObject ?: return Found.Unknown("asset $STATES")
        val entry = all[state] as? JsonObject ?: return Found.Unknown("state $state")
        val at = (entry["routes"] as? JsonObject)?.get(screen) as? JsonObject
            ?: return Found.Unknown("pair $screen in state $state")
        val route = at["route"] as? JsonObject
            ?: return Found.Unknown("route of $screen in state $state")
        return target(lineId(route, state), lang, route, at["view"] as? JsonObject, entry["ui"])
    }

    /**
     * The line [id] of [lines], the text lines of `screens-<lang>.jsonl` (`null`: the asset is
     * missing), in [lang]. The first line is the head.
     */
    fun fromLines(lines: Sequence<String>?, id: String, lang: Lang): Found {
        lines ?: return Found.Unknown("asset ${linesAsset(lang)}")
        val quoted = JsonPrimitive(id).toString()
        val line = lines.drop(1)
            .filter { quoted in it }
            .mapNotNull { parse(it) as? JsonObject }
            .firstOrNull { it.text("id") == id }
            ?: return Found.Unknown("line $id in ${lang.value}")
        return fromLine(line, lang)
    }

    /** The screen of the fixture line [line], in [lang]. */
    fun fromLine(line: JsonObject, lang: Lang): Found {
        val id = line.text("id") ?: return Found.Unknown("line without an id")
        val route = line["route"] as? JsonObject ?: return Found.Unknown("route of line $id")
        return target(id, lang, route, line["view"] as? JsonObject, line["ui"])
    }

    /**
     * The start of the walk [walk] in [lang]: the records of its state in `states.json` ([states],
     * `null`: the asset is missing), its route, and the picker view the state opens that screen
     * with when the state holds the same route.
     */
    fun fromWalk(states: String?, walk: Walk, lang: Lang): Found {
        val all = states?.let(::parse) as? JsonObject ?: return Found.Unknown("asset $STATES")
        val entry = all[walk.state] as? JsonObject
            ?: return Found.Unknown("state ${walk.state} of walk ${walk.id}")
        // The recording starts a walk on its state's view whatever its route; every route of a
        // state holds that view.
        val routes = entry["routes"] as? JsonObject
        val at = walk.route.text("screen")?.let { routes?.get(it) }
            ?: routes?.values?.firstOrNull()
        val view = (at as? JsonObject)?.get("view") as? JsonObject
        return target(lineId(walk.route, walk.state), lang, walk.route, view, entry["ui"])
    }

    /** `home__fresh`, `field-2__filled`, `pickValue-1-second__filled`, as the recording names. */
    fun lineId(route: JsonObject, state: String): String =
        listOfNotNull(
            route.text("screen"), (route.number("slot") ?: route.number("special"))?.toString(),
            route.number("card")?.toString(), route.text("role"),
        ).joinToString("-") + "__" + state

    private fun target(
        id: String,
        lang: Lang,
        route: JsonObject,
        view: JsonObject?,
        ui: JsonElement?,
    ): Found {
        val records = try {
            StateJson.read(ui ?: JsonNull, "ui of $id")
        } catch (e: IllegalStateException) {
            return Found.Unknown("ui of $id: ${e.message}")
        }
        try {
            SavedStack.opened(route.toString(), view?.toString())
        } catch (e: IllegalArgumentException) {
            return Found.Unknown("route of $id: ${e.message}")
        } catch (e: IllegalStateException) {
            return Found.Unknown("route of $id: ${e.message}")
        }
        return Found.Target(OpenTarget(id, lang, route, view, pin(records, lang)))
    }

    private fun parse(text: String): JsonElement? = try {
        Json.parseToJsonElement(text)
    } catch (e: SerializationException) {
        null
    }

    private fun JsonObject.text(key: String): String? =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.number(key: String): Int? = (get(key) as? JsonPrimitive)?.intOrNull
}
