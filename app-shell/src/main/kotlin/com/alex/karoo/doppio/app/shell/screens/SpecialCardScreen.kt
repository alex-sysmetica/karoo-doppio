package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.firstPoured
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.moved
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.STAGE
import com.alex.karoo.doppio.app.shell.blocks.WIDE_BAND_H
import com.alex.karoo.doppio.app.shell.blocks.buttonLinks
import com.alex.karoo.doppio.app.shell.blocks.clearButton
import com.alex.karoo.doppio.app.shell.blocks.openRow
import com.alex.karoo.doppio.app.shell.blocks.pairRows
import com.alex.karoo.doppio.app.shell.blocks.sizeStage
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.ui.Arrange
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `specialCard`: one card of a Trio (KE-201), the one its route names. The whole field
 * on the drafting panel with the other cards faint, the rows that fill a pair, as on a Blend's
 * page, and Clear while the card has a main value (KE-221). The page of the card that stands alone
 * in a smaller cell says so: the first one with a value, the left one while none has any.
 *
 * While the card has a main value its last row is Position (KE-242), which opens the page that puts
 * it elsewhere in the row. A finger that is held on any card of the preview carries that one there
 * too. The page is about its card, not about a place: when the card moves it goes along. The route
 * says where the card stood when the page was opened, [ViewState.example] where it stands since.
 */
object SpecialCardScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen specialCard needs a place" }
        val opened = requireNotNull(ctx.route.card) { "The screen specialCard needs a card" }
        val card = ctx.view.example?.toIntOrNull()?.takeIf { it in Trio.SIDES.indices } ?: opened
        val side = Trio.SIDES[card]
        val title = ctx.t.format(StringIds.JOIN_DOT, Specialty.name(ctx, slot), ctx.t[side.short])
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.BAR_H, exit = ctx.root) {
            val pair = PairShown(ctx, Cup.Card(slot, card))
            val shot = Samples.ofSpecial(ctx, slot, focus = card)
            sizeStage(this, ctx, shot, SpecialSizes, WIDE_BAND_H, ctx.t[side.title], still = true)
            val filled = !pair.cup.of(ctx.ui).isEmpty
            val rows = pairRows(ctx, pair) + listOfNotNull(placeRow(ctx, pair.cup, card, filled))
            rowList(this, rows, gap = 0)
            if (card == (ctx.ui.specials[slot.n - 1].firstPoured(ctx.catalogue) ?: 0)) {
                y += NOTE_GAP
                smallText(this, ctx, "note", StringIds.TRIO_ALONE_NOTE)
            }
            if (filled) {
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
        }.copy(
            onGrey = true,
            arrange = Arrange(ElementId(STAGE)) { c, from, to ->
                c.editor.special(slot) { it.moved(from, to) }
                Outcome(view = viewAt(Trio.placeAfter(card, from, to)))
            },
        )
    }

    /** The view state of a card's page whose card stands at [place] now. */
    internal fun viewAt(place: Int) = ViewState(example = "$place")

    /** Position: where the card stands in the row. An empty card has none. */
    private fun placeRow(
        ctx: BuildCtx,
        cup: Cup,
        card: Int,
        filled: Boolean,
    ): PickerItem<BuildCtx>? {
        if (!filled) return null
        val side = Trio.SIDES[card]
        val sub = ctx.t[side.short]
        return openRow(
            ctx, "rPlace", side.icon, StringIds.TRIO_POSITION, sub,
            ctx.texts.joinPeriod(ctx.t[StringIds.TRIO_POSITION], sub),
            cup.route(ScreenId.SPECIAL_PLACE),
        )
    }

    /** Over the note. */
    private const val NOTE_GAP = 16

    /** Over Clear, as on a Blend's page. */
    private const val CLEAR_GAP = 24
}
