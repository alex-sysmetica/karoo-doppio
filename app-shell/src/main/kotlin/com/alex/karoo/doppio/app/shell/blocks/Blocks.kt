package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.kit.Column

// What Doppio's blocks share.

/** The context the page is built in: a column of Doppio's is always made with a [BuildCtx]. */
internal val Column<BuildCtx>.ctx: BuildCtx get() = ui as BuildCtx

/** The static Next pill's stop: a setup choice moves the focus there. */
internal val NEXT = StopId("next")
