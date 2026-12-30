package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.isThere
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.blocks.fieldCard
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `specials`, Specialty fields (KE-201): the places for them, one card each, `s0` for
 * the first. A place with a field shows it with its samples beside its name, what it shows and its
 * tags ([FieldTag], KE-211), a Trio in small ([Samples.ofList], KE-221); an empty one is an empty
 * cup with the number it has on the Karoo, as on Fields. Each opens its page.
 */
object SpecialsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage(
            ctx, ctx.texts.upper(ctx.t[StringIds.SPECIALTY_FIELDS]), top = TOP, exit = ctx.root,
        ) {
            smallText(this, ctx, "intro", StringIds.SPECIALS_INTRO, GAP)
            ctx.ui.specials.indices.forEach { i ->
                val slot = SpecialSlot(i + 1)
                if (ctx.ui.specials[i].isThere(ctx.catalogue)) {
                    field(this, ctx, slot)
                } else {
                    empty(this, ctx, slot)
                }
            }
        }.copy(onGrey = true)

    private fun field(col: Column<BuildCtx>, ctx: BuildCtx, slot: SpecialSlot) {
        val config = ctx.ui.specials[slot.n - 1]
        // As on Fields, what is empty has no tag: neither a card nor a Trio without any value.
        val poured = config.shown.filter { it.pours(ctx.catalogue) }
        // Its On tap is kept in the left card, empty or not (KE-221).
        val tap = config.cards.first().tap.takeIf { poured.isNotEmpty() } ?: TapIds.NONE
        val own = config.hasOwnStyle && poured.isNotEmpty()
        val tags = FieldTag.ofField(ctx, poured, own, tap)
        fieldCard(
            col, ctx, idOf(slot), Samples.ofList(ctx, slot, config),
            Specialty.name(ctx, slot), Specialty.line(ctx, config),
            tags, config.style?.colour,
        ) { opened(slot) }
        col.y += GAP
    }

    /** An empty place: the card of an empty Blend, but with a cup of its own. */
    private fun empty(col: Column<BuildCtx>, ctx: BuildCtx, slot: SpecialSlot) {
        val title = ctx.t[StringIds.EMPTY_CUP]
        val sub = ctx.t.format(StringIds.SPECIALTY_N, slot.n)
        val cup = Samples.emptyCup(ctx, words = StringIds.SPECIALTY_CUP)
        fieldCard(
            col, ctx, idOf(slot), cup, title, sub,
            spoken = ctx.texts.joinPeriod(sub, title),
            press = { opened(slot) },
        )
        col.y += GAP
    }

    private fun opened(slot: SpecialSlot) = Outcome(go = Route(ScreenId.SPECIAL, special = slot))

    private fun idOf(slot: SpecialSlot): String = "s${slot.n - 1}"

    /** The column's top, under the title bar, and the gap between two parts, as on Fields. */
    private const val TOP = 72
    private const val GAP = Dims.LIST_GAP
}
