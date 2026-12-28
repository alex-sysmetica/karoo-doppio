package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tabs
import kotlinx.serialization.json.JsonElement

/**
 * One line of `walks.jsonl.gz`: a run of events in one language. It starts on a one-entry stack at
 * [route], in the records of the state [state], with the ring hidden. [keysOnly]: key presses only.
 */
class Walk(
    val name: String,
    val lang: Lang,
    val keysOnly: Boolean,
    val state: String,
    val route: Route,
    val steps: List<WalkStep>,
) {
    /** How a message names this walk: `first_run (de)`. */
    val where: String = "$name (${lang.value})"
}

/**
 * One event and what shows after it. [frame] `null`: the event left the app, and the walk ends.
 * [line]: the id of the fixture line that shows the same page, `null` when none does.
 */
class WalkStep(val event: ShellEvent, val frame: WalkFrame?, val line: String?)

/**
 * One moment of a walk, as `MainActivity.dump` prints it. [pill]: the word of the contextual pill
 * as it shows. [said]: what the event announced.
 */
data class WalkFrame(
    val screen: ScreenId,
    val slot: Slot?,
    val role: PickRole?,
    val special: SpecialSlot?,
    val card: Int?,
    val focus: StopId?,
    val ring: Boolean,
    val scroll: Int,
    val stripScroll: Int,
    val pill: PillWord?,
    val tabs: Tabs?,
    val said: Said?,
)

internal fun readWalk(json: JsonElement, where: String): Walk = json.fields(where) {
    text("i18nHash")                                       // I18nHashTest compares it
    val name = text("walk")
    val (state, route) = value("start").fields("$where.start") {
        text("state") to readRoute(value("route"), "$where.start.route")
    }
    Walk(
        name = name,
        lang = Lang(text("lang")),
        keysOnly = flag("keys"),
        state = state,
        route = route,
        steps = list("steps").mapIndexed { i, step ->
            val at = "$where, $name, step ${i + 1}"
            step.fields(at) {
                WalkStep(
                    readEvent(value("event"), "$at.event"),
                    orNull("frame")?.let { readFrame(it, "$at.frame") },
                    textOrNull("line"),
                )
            }
        },
    )
}

private fun readEvent(json: JsonElement, at: String): ShellEvent = json.fields(at) {
    when (val type = text("type")) {
        "Press" -> ShellEvent.Press(enum<Key>("key"))
        "Tap" -> ShellEvent.Tap(StopId(text("stop")))
        "TapTarget" -> ShellEvent.TapTarget(ElementId(text("element")))
        "TapPill" -> ShellEvent.TapPill
        "TapBack" -> ShellEvent.TapBack
        "StripDrag" -> ShellEvent.StripDrag(int("start"), int("dx"))
        else -> error("$at is an unknown event: $type")
    }
}

private fun readFrame(json: JsonElement, at: String): WalkFrame = json.fields(at) {
    WalkFrame(
        screen = readScreenId(text("screen"), "$at.screen"),
        slot = intOrNull("slot")?.let(::Slot),
        role = enumOrNull("role"),
        // Written only on a page about a specialty field.
        special = if (has("special")) SpecialSlot(int("special")) else null,
        card = if (has("card")) int("card") else null,
        focus = textOrNull("focus")?.let(::StopId),
        ring = flag("ring"),
        scroll = int("scroll"),
        stripScroll = int("stripScroll"),
        pill = enumOrNull("pill"),
        tabs = orNull("tabs")?.let { readTabs(it, "$at.tabs") },
        said = orNull("said")?.let { readSaid(it, "$at.said") },
    )
}
