package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.ViewState

/**
 * The page of one fixture line as a screen: its elements, its stops with their recorded outcomes,
 * its touch targets. So the engine runs without a real screen.
 *
 * Two things follow the context and not the line: a chip sits where the context's strip scroll
 * puts it, and a press writes only the record keys the recorded press changed
 * ([StateJson.replay]), into the context's editor.
 */
class FixtureScreen(val line: ScreenLine) : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = ScreenFrame(
        id = line.screen.id,
        elements = line.toElements(ctx),
        stops = line.stops.map { stop ->
            Stop(
                stop.id, stop.element, stop.up, stop.down, stop.inStrip, stop.isNext,
                within = stop.within, pill = stop.pill, spoken = stop.spoken,
            ) { press(stop.outcome, it) }
        },
        start = line.start,
        contentHeight = line.contentHeight,
        topInset = line.topInset,
        hasBar = line.hasBar,
        onBack = line.onBack?.takeUnless { it.isRule10 }?.let { back ->
            { ctx -> press(back, ctx) ?: Outcome() }
        },
        touch = line.touch.map { target ->
            TouchTarget(target.element) { press(target.outcome, it) }
        },
        centreStart = line.centreStart,
        showsRing = line.showsRing,
    )

    /** `null`, as a press that only writes a record returns it, when nothing else is recorded. */
    private fun press(o: OutcomeLine, ctx: BuildCtx): Outcome? {
        o.ui?.let { StateJson.replay(ctx.editor, line.ui, it) }
        return Outcome(
            go = o.go,
            pop = o.pop,
            reset = o.reset,
            leave = o.leave,
            focus = o.focus,
            scroll = o.scroll,
            view = o.view?.let { viewAfter(it, ctx.view) },
            drop = o.drop?.let { dropped ->
                { route: Destination -> (route as Route).screen in dropped }
            },
            say = o.say,
        ).takeUnless { it == Outcome() }
    }

    /**
     * A fold keeps the strip where it is. A chip also moves the strip so that it is whole, and
     * the line holds that only from its own strip scroll.
     */
    private fun viewAfter(recorded: ViewState, now: ViewState): ViewState {
        if (now.stripScroll == line.view.stripScroll) return recorded
        if (recorded.filter == line.view.filter) {
            return recorded.copy(stripScroll = now.stripScroll)
        }
        throw FixtureMiss(
            "${line.where} holds a chip's press from strip scroll ${line.view.stripScroll} only, " +
                "not from ${now.stripScroll}",
        )
    }
}

/**
 * Whether ◀ does only what the engine does without an `onBack`: every line is a one-entry stack,
 * and there it leaves the app.
 */
internal val OutcomeLine.isRule10: Boolean
    get() = this == OutcomeLine(
        go = null, pop = 0, reset = null, leave = true, focus = null,
        scroll = null, view = null, drop = null, say = null, ui = null,
    )
