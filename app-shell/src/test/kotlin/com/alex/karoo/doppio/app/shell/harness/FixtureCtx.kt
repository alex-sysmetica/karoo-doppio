package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.ViewState

/**
 * The context a line's page is built in: the context the recording built it in, with the
 * recorded measurements replayed ([FixtureTextMeasure], [FixtureFieldProbe]). [editor] holds the
 * records, the line's own by default; [route], [view] and [root] are the line's unless given.
 *
 * The records are [editor]'s at the moment of the call, so a context made after a press holds what
 * the press wrote. `ui.style.colour` is the colour the page wears ([RecordCtx.shownColour]); the
 * editor keeps the stored one.
 */
fun ScreenLine.ctx(
    editor: FakeEditor = FakeEditor(ui),
    route: Route = this.route,
    view: ViewState = this.view,
    root: Boolean = true,
): BuildCtx = RecordCtx.build(
    lang = lang,
    editor = editor,
    route = route,
    view = view,
    root = root,
    measure = FixtureTextMeasure(lang),
    probe = { FixtureFieldProbe(lang) },
    notices = ScreenFixtures.notices(lang),
    shown = RecordPlan.state(state).shown,
)
