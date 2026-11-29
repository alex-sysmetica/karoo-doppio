// STUB: owned by X1
package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.gen.ProtoDims
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame

/** The screens `done` and `howto`. The stub draws an empty frame: no element, no stop. */
object HowToScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = ScreenFrame(
        id = ctx.route.screen.id,
        elements = emptyList(),
        stops = emptyList(),
        start = null,
        contentHeight = ProtoDims.H,
        topInset = null,
        hasBar = false,
        onBack = null,
    )
}
