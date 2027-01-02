package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.HouseTrio
import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.blocks.smallText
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
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `houseTrios`, House blends of a Trio (KE-221): those of [HouseTrios] for the specialty
 * field its route names, a card `t<k>` each. A card shows the Trio in small in the field's own
 * style, beside its name and the names of its three main values, with the tag
 * [FieldTag.AUTO_SWITCH] when one of its values switches by itself. The card of the one the field
 * holds now is selected, and the page opens on it, about in the middle of the screen, else on the
 * first at the page's top.
 *
 * ● on a card pours its three pairs into the field and goes back; ● on the selected one keeps it
 * and goes back. Either says what it did. Style, On tap and Long names of the field stay.
 */
object HouseTriosScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen houseTrios needs a place" }
        val current = HouseTrios.of(ctx.ui.specials[slot.n - 1].cards)
        return menuPage(ctx, ctx.t[StringIds.BAR_HOUSE_BLENDS], top = TOP, exit = ctx.root) {
            smallText(this, ctx, "intro", StringIds.TRIOS_INTRO, Dims.LIST_GAP)
            HouseTrios.all.forEachIndexed { k, trio ->
                card(this, ctx, slot, trio, k, selected = trio == current)
            }
            start = StopId("t${HouseTrios.all.indexOf(current).coerceAtLeast(0)}")
        }.copy(onGrey = true, centreStart = true)
    }

    /** The card of [trio], the one at [k], and its stop. */
    private fun card(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        trio: HouseTrio,
        k: Int,
        selected: Boolean,
    ) {
        val id = ElementId("t$k")
        val field = trio.pouredInto(ctx.ui.specials[slot.n - 1])
        val name = ctx.t[trio.name]
        val values = Trio.values(ctx, field)
        val title = Lines.split(name, TextStyle.TITLE, FieldCard.LIST_TEXT_W, ctx.measure)
        val sub = Lines.split(values, TextStyle.SUB, FieldCard.LIST_TEXT_W, ctx.measure)
        // Its style is the field's own, whatever is poured: only the values have a tag here.
        val tags = FieldTag.ofField(ctx, field.cards, own = false)
        val label = tags.fold(ctx.texts.joinPeriod(name, values)) { said, tag ->
            tag.spoken(ctx, said)
        }
        col.add(
            FieldCard(
                id = id,
                rect = Column.listRect(Heights.card(title.size, sub.size, tags.size)),
                field = Samples.ofList(ctx, slot, field),
                title = title,
                sub = sub,
                chevron = true,
                previewW = FieldCard.LIST_PREVIEW_W,
                selected = selected,
                tags = tags.map { it.below(ctx) },
            ),
            Dims.LIST_GAP,
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx, label, selected,
                    ctx.texts.positionOption(k + 1, HouseTrios.all.size),
                ),
                press = { c ->
                    if (!selected) c.editor.special(slot, trio::pouredInto)
                    val said =
                        if (selected) StringIds.SAID_TRIOS_KEPT else StringIds.SAID_TRIOS_POURED
                    Outcome(pop = 1, say = Said(said, listOf(Arg.Str(trio.name))))
                },
            ),
        )
    }

    /** The column's top, under the title bar, as on every list. */
    private const val TOP = 72
}
