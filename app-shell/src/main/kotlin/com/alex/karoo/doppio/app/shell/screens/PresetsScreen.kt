package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.presetGrid
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screens `setup1` and `presets`: the six preset cards, through [presetGrid]. `setup1` is the
 * setup's Which cup is yours?, whose Next goes on to `setupZones`; `presets` is its Settings twin
 * under a title bar, which closes on a pick.
 *
 * Both start on the card of the preset the style matches, else on the first card: the block
 * sets it.
 */
object PresetsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = when (ctx.route.screen) {
        ScreenId.SETUP1 -> firstRunPage(ctx, SkipKind.SETUP, next(ctx), start = null) {
            heading(ctx.t[StringIds.SETUP1_HEADING])
            fixedText("desc", TextStyle.SMALL, ctx.t[StringIds.SETUP1_DESC], SETUP1_DESC)
            y = SETUP1_GRID_Y
            presetGrid(this, wizard = true)
        }
        else -> menuPage<BuildCtx>(ctx, ctx.t[StringIds.BAR_PRESETS], TEXT_Y.toInt()) {
            fixedText("p", TextStyle.SMALL, ctx.t[StringIds.PRESETS_INTRO], PRESETS_TEXT)
            y = PRESETS_GRID_Y
            presetGrid(this, wizard = false)
        }
    }

    private fun next(ctx: BuildCtx) = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
        Outcome(go = Route(ScreenId.SETUP_ZONES))
    }

    /**
     * On `setup1` the line under the heading takes two lines' room, where the other setup pages
     * start theirs, 2 px higher than the design's; the cards start 4 px higher than the design's.
     * The line grows with its lines and the cards follow it, so the focus ring of a top card
     * stays clear of the line's descenders.
     */
    private val SETUP1_DESC = DESC.copy(h = 50.0)
    private const val SETUP1_GRID_Y = 170.0

    /**
     * On `presets` the text under the title bar, then the cards, 10 px under the text's box where
     * the design has 16: so the page fits one screen with two lines of text at 23 px and a caption
     * of two lines in every row.
     */
    private const val TEXT_Y = 72.0
    private val PRESETS_TEXT = RectPx(Dims.COL_X.toDouble(), TEXT_Y, Dims.COL_W.toDouble(), 60.0)
    private const val PRESETS_GRID_Y = 142.0
}
