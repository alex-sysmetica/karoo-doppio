package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.blocks.swatchGrid
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screens `tint` and `colour`: the example and the twelve colours, through [swatchGrid].
 * `tint` is the setup's Match your kit, with a Baseline and a Header field side by side; its Next
 * goes on to `setup1`. `colour` is its Settings twin under a title bar, with one field in the
 * rider's own style on the drafting paper.
 *
 * Both start on the swatch of the stored colour. A colour this build draws but does not offer
 * has no swatch: the page starts on the first one. The block sets it.
 */
object ColourScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = when (ctx.route.screen) {
        ScreenId.TINT -> firstRunPage(ctx, SkipKind.SETUP, next(ctx), start = null) {
            setupHeading(ctx.t[StringIds.TINT_HEADING], ctx.t[StringIds.TINT_HEADING_LABEL])
            fixedText("desc", SETUP_DESC, TextStyle.SMALL, ctx.t[StringIds.TINT_DESC])
            y = Dims.SETUP_CONTENT_Y.toDouble()
            swatchGrid(this, wizard = true)
        }
        else -> menuPage<BuildCtx>(ctx, ctx.t[StringIds.BAR_COLOUR], COLOUR_DESC_Y.toInt()) {
            fixedText(
                "desc",
                SETUP_DESC.copy(y = COLOUR_DESC_Y),
                TextStyle.SMALL,
                ctx.t[StringIds.COLOUR_DESC],
            )
            y = COLOUR_GRID_Y
            swatchGrid(this, wizard = false)
        }.copy(onGrey = true)
    }

    private fun next(ctx: BuildCtx) = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
        Outcome(go = Route(ScreenId.SETUP1))
    }

    /** Under the title bar: the line, then the example on its panel. */
    private const val COLOUR_DESC_Y = 72.0
    private const val COLOUR_GRID_Y = 108.0
}
