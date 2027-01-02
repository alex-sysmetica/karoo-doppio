package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.moved
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `specialPlace`, Position (KE-242): where a card of a Trio stands in the row, for the
 * card its route names. Three cards, `p<k>`, one for each place ([FieldCard.choice]). Each shows
 * the row in small as it is with the card there, the others faint and moved up, beside the place,
 * and under them the names of the main values in that order, that of the card itself in the colour
 * the page wears. The place the card has now has the tick, and the page opens with it whole.
 *
 * ● on a place puts the card there and goes back to the card's page, which is about the same card
 * in its new place; ● on the selected one goes back alone.
 */
object SpecialPlaceScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen specialPlace needs a place" }
        val card = requireNotNull(ctx.route.card) { "The screen specialPlace needs a card" }
        val title = ctx.texts.upper(ctx.t[StringIds.TRIO_POSITION])
        return menuPage(ctx, title, top = TOP, exit = ctx.root) {
            for (place in Trio.SIDES.indices) option(this, ctx, slot, card, place)
            start = StopId("p$card")
        }.copy(onGrey = true, wholeStart = true)
    }

    /** The card of [place] for the card that stands at [card], and its stop. */
    private fun option(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        card: Int,
        place: Int,
    ) {
        val id = ElementId("p$place")
        val selected = place == card
        val row = ctx.ui.specials[slot.n - 1].moved(card, place)
        val name = ctx.t[Trio.SIDES[place].short]
        val values = Trio.values(ctx, row)
        val title = Lines.split(name, TextStyle.TITLE, FieldCard.CHOICE_TITLE_W, ctx.measure)
        val sub = Lines.split(values, TextStyle.SUB, FieldCard.CHOICE_SUB_W, ctx.measure)
        col.add(
            FieldCard(
                id = id,
                rect = Column.listRect(FieldCard.choiceHeight(sub.size)),
                field = Samples.ofList(ctx, slot, row, focus = place),
                title = title,
                sub = sub,
                chevron = false,
                previewW = FieldCard.LIST_PREVIEW_W,
                selected = selected,
                accent = Trio.nameIn(ctx, row, place)?.let { Lines.partOn(sub, values, it) }
                    .orEmpty(),
                choice = true,
            ),
            Dims.LIST_GAP,
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx, ctx.texts.joinPeriod(name, values), selected,
                    ctx.texts.positionOption(place + 1, Trio.SIDES.size),
                ),
                press = { c ->
                    if (!selected) c.editor.special(slot) { it.moved(card, place) }
                    Outcome(pop = 1, under = SpecialCardScreen.viewAt(place))
                },
            ),
        )
    }

    /** The column's top, under the title bar, as on every list. */
    private const val TOP = 72
}
