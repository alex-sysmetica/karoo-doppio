package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.blocks.settingHelp
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `tapAll`, opened by On tap, for all fields in Settings (KE-238): what a tap does on
 * each field whose own page On tap ([OnTapScreen]) stands on Default action. None first, as it
 * ships, and the three that open a page: the others have settings and an icon, which belong to a
 * field. ● stores a choice and goes back. Two lines at the bottom say who follows it and that a tap
 * costs a field the Karoo's long-press during a ride.
 */
object TapAllScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val current = ctx.ui.app.tap
        val title = ctx.t[StringIds.ON_TAP]
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.TEXT_TOP) {
            val items = TapIds.FOR_ALL.mapIndexed { k, tap ->
                val place = ctx.texts.positionOptionIn(k + 1, TapIds.FOR_ALL.size, title)
                OnTapScreen.option(ctx, tap, ctx.t[nameOf(tap)], null, tap == current, place) { c ->
                    c.editor.app { it.copy(tap = tap) }
                    Outcome(pop = 1)
                }
            }
            optionList(this, items, gap = OnTapScreen.OPTION_GAP)
            // The last card leaves an option's gap after it too.
            y += OnTapScreen.HELP_GAP - OnTapScreen.OPTION_GAP
            settingHelp(this, ctx, "help", StringIds.TAP_ALL_HELP, gapAfter = OnTapScreen.HOLD_GAP)
            settingHelp(this, ctx, "helpHold", StringIds.TAP_ALL_LONG_PRESS)
            start = StopId(OnTapScreen.idOf(current))
        }.copy(onGrey = true)
    }

    /** As on a field's page, but there it is this field, and here the one that is tapped. */
    internal fun nameOf(tap: TapId): StringId =
        if (tap == TapIds.OPEN_BLEND) StringIds.TAP_OPEN_TAPPED else OnTapScreen.nameOf(tap)
}
