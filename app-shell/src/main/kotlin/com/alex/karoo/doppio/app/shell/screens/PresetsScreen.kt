package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.asksLongNames
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.presetGrid
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import kotlin.math.ceil
import kotlin.math.max

/**
 * The screens `setup1` and `presets`: the six preset cards, through [presetGrid]. `setup1` is the
 * setup's Which cup is yours?, whose Next goes on to `setup2` for a Baseline style and to
 * `setupZones` for a Header one ([asksLongNames]); `presets` is its Settings twin under a title
 * bar, which closes on a pick.
 *
 * Both start on the card of the preset the style matches, else on the first card: the block
 * sets it.
 */
object PresetsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = when (ctx.route.screen) {
        ScreenId.SETUP1 -> firstRunPage(ctx, SkipKind.SETUP, next(ctx), start = null) {
            heading(ctx.t[StringIds.SETUP1_HEADING])
            y = grownText("desc", ctx.t[StringIds.SETUP1_DESC], SETUP1_DESC) + SETUP1_GRID_GAP
            presetGrid(this, wizard = true)
        }
        else -> menuPage<BuildCtx>(ctx, ctx.t[StringIds.BAR_PRESETS], TEXT_Y.toInt()) {
            y = grownText("p", ctx.t[StringIds.PRESETS_INTRO], PRESETS_TEXT) + PRESETS_GRID_GAP
            presetGrid(this, wizard = false)
        }
    }

    private fun next(ctx: BuildCtx) = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
        val longNames = asksLongNames(c.ui.style)
        Outcome(go = Route(if (longNames) ScreenId.SETUP2 else ScreenId.SETUP_ZONES))
    }

    /**
     * A small text in [rect], as high as its lines are at once, so that the cards under it know
     * their room ([presetGrid]) and `Column.growBody` moves nothing. Returns its bottom.
     */
    private fun Column<BuildCtx>.grownText(id: String, text: String, rect: RectPx): Double {
        val lines = Lines.split(text, TextStyle.SMALL, rect.w, ui.measure)
        val h = max(rect.h, ceil(TextStyle.SMALL.pitchPx * lines.size))
        put(Text(ElementId(id), rect.copy(h = h), style = TextStyle.SMALL, lines = lines))
        return rect.y + h
    }

    /**
     * On `setup1` the line under the heading takes two lines' room at least, where the other
     * setup pages start theirs; the column names over the cards ([presetGrid]) start 6 px under
     * its lines.
     */
    private val SETUP1_DESC = DESC.copy(h = 50.0)
    private const val SETUP1_GRID_GAP = 6.0

    /**
     * On `presets` the text under the title bar, then the column names and the cards, 10 px under
     * the text's box where the design has 16.
     */
    private const val TEXT_Y = 72.0
    private val PRESETS_TEXT = RectPx(Dims.COL_X.toDouble(), TEXT_Y, Dims.COL_W.toDouble(), 60.0)
    private const val PRESETS_GRID_GAP = 10.0
}
