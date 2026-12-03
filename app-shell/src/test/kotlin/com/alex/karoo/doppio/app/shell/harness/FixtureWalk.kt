package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.ViewState

/**
 * One walk, ready to be replayed: the stack and the records it starts with, the context of an
 * entry, and, as a [ScreenRegistry], the pages it passes as [FixtureScreen]s.
 *
 * ```
 * val walk = FixtureWalk(recorded)
 * var state = walk.start
 * recorded.steps.forEachIndexed { i, step ->
 *     walk.step = i
 *     val reduced = engine.reduce(state, step.event, walk::ctx)
 *     assertEquals(step.frame, walk.frameOf(reduced))
 *     state = reduced.state
 * }
 * ```
 *
 * A test of real screens passes its own registry to the engine and keeps [ctx].
 *
 * How the line of an entry is found ([lineOf]): during step [step] only two pages can show, the
 * one before the event and the one after it. Each is the line the walk names for it, and the one
 * with the entry's route and picker view is taken. Where both have them (a switch was flipped),
 * the records decide: the line that holds what the editor holds in every key the two differ in.
 * Where the walk names no line, it is the line of the walk's start state for that route; so
 * `welcome` opened from Settings is `welcome` without its back pill.
 */
class FixtureWalk(val walk: Walk) : ScreenRegistry<BuildCtx> {
    private val startLine = ScreenFixtures.line(walk.lang, walk.route, walk.state)

    /** The stored records, changed by the presses of the walk. */
    val editor = FakeEditor(startLine.ui)

    /** One entry, the ring hidden, ▲ ▼ not pressed yet. */
    val start = ShellState(listOf(Entry(walk.route, view = startLine.view)))

    /** The step being replayed, from 0. Set it before each event. */
    var step: Int = 0

    /** The context of [entry] now, as the engine asks for it. */
    fun ctx(entry: Entry, root: Boolean): BuildCtx {
        val route = entry.route as Route
        return lineOf(route, entry.view).ctx(editor, route, entry.view, root)
    }

    override fun screen(route: Destination): Screen<BuildCtx> =
        Screen { ctx -> FixtureScreen(lineOf(ctx.route, ctx.view)).build(ctx) }

    /** The line that shows the page of an entry during the step [step]. */
    fun lineOf(route: Route, view: ViewState): ScreenLine {
        val shown = listOfNotNull(lineAfter(step - 1), lineAfter(step)).distinct()
        val fits = shown.filter {
            it.route == route && it.view.filter == view.filter && it.view.folded == view.folded
        }
        return when (fits.size) {
            1 -> fits.single()
            2 -> fits.singleOrNull { agrees(it, fits.first { other -> other !== it }) }
                ?: miss(route, view, "the records fit neither of ${fits.map { it.id }}")
            else -> miss(route, view, "the walk passes ${shown.map { it.id }} here")
        }
    }

    /**
     * The moment after an event, in the form of a walk's step. `null`: the event left the app.
     */
    fun frameOf(reduced: Reduced<BuildCtx>): WalkFrame? {
        if (Effect.Leave in reduced.effects) return null
        val top = reduced.state.stack.last().route as Route
        val frame = reduced.frame
        return WalkFrame(
            screen = ScreenId.entries.first { it.id == frame.screen.id },
            slot = top.slot,
            role = top.role,
            focus = frame.focus,
            ring = frame.ring,
            scroll = frame.scroll,
            stripScroll = frame.stripScroll,
            pill = frame.pill?.word,
            tabs = frame.tabs,
            said = reduced.effects.filterIsInstance<Effect.Say>().singleOrNull()?.said as Said?,
        )
    }

    /** The page after step [i]; step -1 is the start. `null`: the step left the app. */
    private fun lineAfter(i: Int): ScreenLine? {
        if (i < 0) return startLine
        val step = walk.steps[i]
        val frame = step.frame ?: return null
        return step.line?.let { ScreenFixtures.line(walk.lang, it) }
            ?: ScreenFixtures.line(
                walk.lang,
                Route(frame.screen, frame.slot, frame.role),
                walk.state,
            )
    }

    /** Whether the records hold what [line] holds in every key where [other] holds another. */
    private fun agrees(line: ScreenLine, other: ScreenLine): Boolean {
        val mine = StateJson.keys(line.ui)
        val theirs = StateJson.keys(other.ui)
        val now = StateJson.keys(editor.ui)
        val differ = mine.keys.filter { mine[it] != theirs[it] }
        return differ.isNotEmpty() && differ.all { now[it] == mine[it] }
    }

    private fun miss(route: Route, view: ViewState, why: String): Nothing = throw FixtureMiss(
        "${walk.where}, step ${step + 1}: no line shows $route with $view: $why",
    )
}
