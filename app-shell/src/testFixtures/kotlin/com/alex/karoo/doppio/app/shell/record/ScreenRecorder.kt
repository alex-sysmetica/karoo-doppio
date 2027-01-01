package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.screens.Screens
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.ViewState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Records the screen fixtures from the code: every state of [RecordPlan] on its screens, each
 * stop pressed, and every walk, in each language, through the app's own [Screens] and
 * [ShellEngine]. The measurements are the device's: [measure] gives the text measure of a
 * language, [probe] the field's answers for a table of field names; both are kept as they are
 * asked, so a replay meets only questions the recording answered.
 *
 * Plain Kotlin: the debug app runs it on the emulator with the Android measurers; a JVM test can
 * run it with stand-ins.
 */
class ScreenRecorder(
    private val measure: (Lang) -> TextMeasure,
    private val probe: (FieldNames) -> FieldProbe,
    private val notices: String,
    private val head: JsonObject,
) {
    private val engine = ShellEngine(Screens)

    /** One language run: its lines, its walks, its text table. */
    class Run(
        val lang: Lang,
        val lines: List<JsonObject>,
        val walks: List<JsonObject>,
        val text: JsonObject,
    )

    /**
     * The whole recording, every language of [RecordPlan.LANGS] in order. A language is recorded
     * when it is asked for, so that one can be written and let go before the next.
     */
    fun record(): Sequence<Run> = RecordPlan.LANGS.asSequence().map(::record)

    fun record(lang: Lang): Run {
        val widths = RecordingTextMeasure(measure(lang))
        val answers = ProbeAnswers()
        val fieldProbe = { names: FieldNames -> answers.probe(probe(names)) }
        fun ctx(
            editor: FakeEditor,
            route: Route,
            view: ViewState,
            root: Boolean,
            shown: RecordPlan.Shown = RecordPlan.Shown(),
        ): BuildCtx =
            RecordCtx.build(lang, editor, route, view, root, widths, fieldProbe, notices, shown)

        val lines = mutableListOf<LineKey>()
        val withFields = mutableSetOf<ScreenId>()
        RecordPlan.STATES.filter { it.langs == null || lang in it.langs }.forEach { state ->
            val screens = when (val s = state.screens) {
                RecordPlan.Screens.All -> ScreenId.entries
                RecordPlan.Screens.WithFields -> ScreenId.entries.filter { it in withFields }
                is RecordPlan.Screens.Only -> s.ids
            }
            screens.flatMap { RecordPlan.routes(state.id, it) }.forEach { route ->
                val id = RecordPlan.lineId(state.id, route)
                val press = { editor: FakeEditor ->
                    ctx(editor, route, state.view, root = true, state.shown)
                }
                val frame = Screens.screen(route).build(press(FakeEditor(state.ui)))
                if (state.id == "fresh" && frame.elements.any(::drawsAField)) {
                    withFields += route.screen
                }
                lines += LineKey(id, state, route, line(lang, id, state, route, frame, press))
            }
        }
        val walks = RecordPlan.WALKS.map { walk(lang, it, lines) { e, r, v, root -> ctx(e, r, v, root) } }
        return Run(lang, lines.map { it.json }, walks, text(lang, widths, answers))
    }

    /** The records and pages a state's lines were recorded with, to name a walk step's line. */
    private class LineKey(
        val id: String,
        val state: RecordPlan.State,
        val route: Route,
        val json: JsonObject,
    )

    private fun line(
        lang: Lang,
        id: String,
        state: RecordPlan.State,
        route: Route,
        frame: ScreenFrame<BuildCtx>,
        press: (FakeEditor) -> BuildCtx,
    ): JsonObject {
        val ctx = press(FakeEditor(state.ui))
        val env = ctx.env
        return buildJsonObject {
            put("id", id)
            put("screen", route.screen.id)
            put("state", state.id)
            put("lang", lang.value)
            put("route", LineWriter.route(route))
            put("view", LineWriter.view(state.view))
            put("ui", LineWriter.ui(state.ui))
            put(
                "env",
                buildJsonObject {
                    put("versionName", env.versionName)
                    put("systemLang", env.systemLang?.value)
                    put("karooEnglish", env.karooEnglish)
                    put("animate", env.animate)
                    put("animateHome", env.animateHome)
                    put("clock24h", env.clock24h)
                },
            )
            put("shownColour", ctx.ui.style.colour.value)
            put("contentHeight", frame.contentHeight)
            put("start", frame.start?.id)
            put("topInset", LineWriter.number(frame.topInset))
            put("hasBar", frame.hasBar)
            put("centreStart", frame.centreStart)
            put("showsRing", frame.showsRing)
            put("tabs", tabs(route, state, frame, press) ?: JsonNull)
            put(
                "onBack",
                frame.onBack?.let { back -> LineWriter.outcome(state.ui, press) { back(it) } }
                    ?: JsonNull,
            )
            put("elements", LineWriter.elements(frame))
            put("stops", LineWriter.stops(frame, state.ui, press))
            put("touch", LineWriter.touch(frame, state.ui, press))
            put("i18nHash", StringsEn.I18N_HASH)
        }
    }

    /** The tab marks while the ring is on the start stop, as the engine shows them. */
    private fun tabs(
        route: Route,
        state: RecordPlan.State,
        frame: ScreenFrame<BuildCtx>,
        press: (FakeEditor) -> BuildCtx,
    ): JsonObject? {
        val start = frame.start ?: return null
        if (!frame.showsRing) return null
        val shell = ShellState(listOf(Entry(route, focus = start, view = state.view)), ring = true)
        val editor = FakeEditor(state.ui)
        val reduced = engine.reduce(shell, ShellEvent.Refresh, { _, _ -> press(editor) })
        return reduced.frame.tabs?.let(LineWriter::tabs)
    }

    private fun walk(
        lang: Lang,
        walk: RecordPlan.Walk,
        lines: List<LineKey>,
        ctx: (FakeEditor, Route, ViewState, Boolean) -> BuildCtx,
    ): JsonObject {
        val state = RecordPlan.state(walk.state)
        val editor = FakeEditor(state.ui)
        var shell = ShellState(listOf(Entry(walk.route, view = state.view)))
        var last: ScreenId? = walk.route.screen
        val trail = mutableListOf<String>()
        val steps = buildJsonArray {
            walk.eventsIn(lang).forEachIndexed { i, event ->
                checkNotNull(last) { "${walk.id} (${lang.value}): step ${i + 1} after Doppio left" }
                val reduced = engine.reduce(shell, event, { entry, root ->
                    ctx(editor, entry.route as Route, entry.view, root)
                })
                shell = reduced.state
                val left = Effect.Leave in reduced.effects
                val top = reduced.state.stack.lastOrNull()?.let { it.route as Route }
                last = if (left) null else top?.screen
                trail += "${i + 1} ${LineWriter.event(event)["key"] ?: LineWriter.event(event)}: " +
                    if (left) "left" else "${reduced.frame.screen.id} ${reduced.frame.focus?.id}"
                add(
                    buildJsonObject {
                        put("event", LineWriter.event(event))
                        if (left || top == null) {
                            put("frame", JsonNull)
                            put("line", JsonNull)
                        } else {
                            val frame = reduced.frame
                            val said = reduced.effects.filterIsInstance<Effect.Say>()
                                .singleOrNull()?.said as Said?
                            put(
                                "frame",
                                buildJsonObject {
                                    put("screen", frame.screen.id)
                                    put("slot", top.slot?.n)
                                    put("role", top.role?.written)
                                    top.special?.let { put("special", it.n) }
                                    top.card?.let { put("card", it) }
                                    put("focus", frame.focus?.id)
                                    put("ring", frame.ring)
                                    put("scroll", frame.scroll)
                                    put("stripScroll", frame.stripScroll)
                                    put("pill", frame.pill?.word?.written)
                                    put("tabs", frame.tabs?.let(LineWriter::tabs) ?: JsonNull)
                                    put("said", said?.let(LineWriter::said) ?: JsonNull)
                                },
                            )
                            val view = reduced.state.stack.last().view
                            val line = lineOf(lines, walk.state, top, view, editor)
                            put("line", line?.let(::JsonPrimitive) ?: JsonNull)
                        }
                    },
                )
            }
        }
        check(last == walk.endsOn) {
            "${walk.id} (${lang.value}) ends on ${last?.id ?: "no screen"}, not on " +
                "${walk.endsOn?.id ?: "no screen"}: its events have gone stale\n" +
                trail.joinToString("\n")
        }
        return buildJsonObject {
            put("walk", walk.id)
            put("lang", lang.value)
            put("keys", walk.keys)
            put(
                "start",
                buildJsonObject {
                    put("state", walk.state)
                    put("route", LineWriter.route(walk.route))
                },
            )
            put("steps", steps)
            put("i18nHash", StringsEn.I18N_HASH)
        }
    }

    /**
     * The line that shows the page of a walk step: one of the route and the picker view whose
     * records are the editor's, the walk's own state first; none when no recorded state holds
     * these records (a press changed a setting that no state sets alone).
     */
    private fun lineOf(
        lines: List<LineKey>,
        state: String,
        route: Route,
        view: ViewState,
        editor: FakeEditor,
    ): String? {
        val here = lines.filter {
            it.route == route && it.state.view.filter == view.filter &&
                it.state.view.folded == view.folded
        }
        val same = here.filter { it.state.ui == editor.ui }
        return (same.firstOrNull { it.state.id == state } ?: same.firstOrNull())?.id
    }

    private fun text(lang: Lang, widths: RecordingTextMeasure, answers: ProbeAnswers) =
        buildJsonObject {
            put("lang", lang.value)
            put("i18nHash", StringsEn.I18N_HASH)
            put("head", head)
            put("styles", FixtureFormat.styles())
            put(
                "widths",
                buildJsonObject {
                    widths.widths().forEach { (style, texts) ->
                        put(
                            style.name,
                            buildJsonObject { texts.forEach { (text, w) -> put(text, w) } },
                        )
                    }
                },
            )
            put("probe", FixtureFormat.probe(answers.answers))
        }

    private fun drawsAField(e: com.alex.karoo.doppio.ui.Element): Boolean =
        LineWriter.element(e)["f"].let { it is JsonArray && it.isNotEmpty() }
}
