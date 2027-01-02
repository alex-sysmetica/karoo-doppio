package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.firstPoured
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.WIDE_BAND_H
import com.alex.karoo.doppio.app.shell.blocks.buttonLinks
import com.alex.karoo.doppio.app.shell.blocks.clearButton
import com.alex.karoo.doppio.app.shell.blocks.pairRows
import com.alex.karoo.doppio.app.shell.blocks.sizeStage
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `specialCard`: one card of a Trio (KE-201), the one its route names. The whole field
 * on the drafting panel with the other cards faint, the rows that fill a pair, as on a Blend's
 * page, and Clear while the card has a main value (KE-221). The page of the card that stands alone
 * in a smaller cell says so: the first one with a value, the left one while none has any.
 */
object SpecialCardScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen specialCard needs a place" }
        val card = requireNotNull(ctx.route.card) { "The screen specialCard needs a card" }
        val side = Trio.SIDES[card]
        val title = ctx.t.format(StringIds.JOIN_DOT, Specialty.name(ctx, slot), ctx.t[side.short])
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.BAR_H, exit = ctx.root) {
            val pair = PairShown(ctx, Cup.Card(slot, card))
            val shot = Samples.ofSpecial(ctx, slot, focus = card)
            sizeStage(this, ctx, shot, SpecialSizes, WIDE_BAND_H, ctx.t[side.title], still = true)
            rowList(this, pairRows(ctx, pair), gap = 0)
            if (card == (ctx.ui.specials[slot.n - 1].firstPoured(ctx.catalogue) ?: 0)) {
                y += NOTE_GAP
                smallText(this, ctx, "note", StringIds.TRIO_ALONE_NOTE)
            }
            if (!pair.cup.of(ctx.ui).isEmpty) {
                y += CLEAR_GAP
                // The left card keeps what a tap on the whole field does.
                val clear = clearButton(
                    ctx, ctx.t[StringIds.CLEAR_THIS_CARD],
                    next = Outcome(focus = StopId("rBlend"), scroll = 0),
                ) { c -> pair.cup.edit(c.editor) {
                    it.copy(main = null, second = null, trimPeaks = false)
                } }
                buttonLinks(this, listOf(clear))
            }
            start = StopId(if (pair.main == null) "rBlend" else "rMain")
        }.copy(onGrey = true)
    }

    /** Over the note. */
    private const val NOTE_GAP = 16

    /** Over Clear, as on a Blend's page. */
    private const val CLEAR_GAP = 24
}
