package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.pairRows
import com.alex.karoo.doppio.app.shell.blocks.sizeStage
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `specialCard`: one card of a Trio (KE-201), the one its route names. The whole field
 * on the drafting panel with the other cards faint, and the rows that fill a pair, as on a Blend's
 * page. The left card's page says that this card stands alone in a smaller cell.
 */
object SpecialCardScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen specialCard needs a place" }
        val card = requireNotNull(ctx.route.card) { "The screen specialCard needs a card" }
        val side = Trio.SIDES[card]
        val title = ctx.t.format(StringIds.JOIN_DOT, Trio.name(ctx, slot), ctx.t[side.short])
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.BAR_H, exit = ctx.root) {
            val pair = PairShown(ctx, Cup.Card(slot, card))
            val shot = Samples.ofSpecial(ctx, slot, focus = card)
            sizeStage(this, ctx, shot, SpecialSizes, PANEL_H, ctx.t[side.title], still = true)
            rowList(this, pairRows(ctx, pair), gap = 0)
            if (card == 0) {
                y += NOTE_GAP
                smallText(this, ctx, "note", StringIds.TRIO_ALONE_NOTE)
            }
            start = StopId("rMain")
        }.copy(onGrey = true)
    }

    /** The field, 421 × 130, with as much paper over and under it as beside it. */
    private const val PANEL_H = 188.0

    /** Over the note. */
    private const val NOTE_GAP = 16
}
