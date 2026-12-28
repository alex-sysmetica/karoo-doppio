package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.app.shell.blocks.wideFieldCard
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
 * The screen `specials`, Specialty fields (KE-201): the places for them, one card each, `s0` for
 * the first. A place with a field shows it with its samples, its name, the names of its main values
 * and its tags ([FieldTag], KE-211); an empty one is an empty cup with the number it has on the
 * Karoo, as on Fields. Each opens its page.
 */
object SpecialsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage(
            ctx, ctx.texts.upper(ctx.t[StringIds.SPECIALTY_FIELDS]), top = TOP, exit = ctx.root,
        ) {
            smallText(this, ctx, "intro", StringIds.SPECIALS_INTRO, GAP)
            ctx.ui.specials.indices.forEach { i ->
                val slot = SpecialSlot(i + 1)
                if (ctx.ui.specials[i].pours(ctx.catalogue)) {
                    field(this, ctx, slot)
                } else {
                    empty(this, ctx, slot)
                }
            }
        }.copy(onGrey = true)

    private fun field(col: Column<BuildCtx>, ctx: BuildCtx, slot: SpecialSlot) {
        val config = ctx.ui.specials[slot.n - 1]
        wideFieldCard(
            col, ctx, idOf(slot), Samples.ofSpecial(ctx, slot),
            title = Trio.name(ctx, slot),
            sub = Trio.values(ctx, config),
            tags = FieldTag.ofField(ctx, config.cards, config.hasOwnStyle),
            press = { opened(slot) },
        )
        col.y += GAP
    }

    /** An empty place: the card of an empty Blend. */
    private fun empty(col: Column<BuildCtx>, ctx: BuildCtx, slot: SpecialSlot) {
        val id = ElementId(idOf(slot))
        val title = ctx.t[StringIds.EMPTY_CUP]
        val sub = ctx.t.format(StringIds.SPECIALTY_N, slot.n)
        val titleLines = Lines.split(title, TextStyle.TITLE, FieldCard.LIST_TEXT_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, FieldCard.LIST_TEXT_W, ctx.measure)
        col.add(
            FieldCard(
                id = id,
                rect = Column.listRect(Heights.card(titleLines.size, subLines.size)),
                field = Samples.emptyCup(ctx),
                title = titleLines,
                sub = subLines,
                chevron = true,
                previewW = FieldCard.LIST_PREVIEW_W,
                selected = false,
            ),
            GAP,
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.OPEN,
                spoken = Speak.button(ctx.texts.joinPeriod(sub, title)),
                press = { opened(slot) },
            ),
        )
    }

    private fun opened(slot: SpecialSlot) = Outcome(go = Route(ScreenId.SPECIAL, special = slot))

    private fun idOf(slot: SpecialSlot): String = "s${slot.n - 1}"

    /** The column's top, under the title bar, and the gap between two parts, as on Fields. */
    private const val TOP = 72
    private const val GAP = Dims.LIST_GAP
}
