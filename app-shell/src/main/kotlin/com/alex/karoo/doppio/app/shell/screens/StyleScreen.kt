// STUB: owned by X5
package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.blocks.textPage

/**
 * The screen `style`. The stub is a safe page until the real one replaces this file: the title
 * bar and the back pill over an empty body, no stop. ◀ and the back pill go back.
 */
object StyleScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        textPage(ctx, ctx.t[StringIds.BAR_STYLE]) {}
}
