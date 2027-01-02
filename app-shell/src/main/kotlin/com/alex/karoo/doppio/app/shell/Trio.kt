package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.moved
import com.alex.karoo.doppio.app.core.model.pours

/** What the pages of a Trio, the specialty field of three cards (KE-201), share. */
internal object Trio {
    /** A card's place: its [title], its [short] form in a title bar, and its [icon]. */
    class Side(val title: StringId, val short: StringId, val icon: IconSlot)

    /** The places of the cards, the left one first. */
    val SIDES: List<Side> = listOf(
        Side(StringIds.TRIO_LEFT, StringIds.TRIO_LEFT_SHORT, RowSlots.CARD_LEFT),
        Side(StringIds.TRIO_MIDDLE, StringIds.TRIO_MIDDLE_SHORT, RowSlots.CARD_MIDDLE),
        Side(StringIds.TRIO_RIGHT, StringIds.TRIO_RIGHT_SHORT, RowSlots.CARD_RIGHT),
    )

    /** Where the card at [card] stands once the one at [from] was put at [to] (KE-242). */
    fun placeAfter(card: Int, from: Int, to: Int): Int =
        SIDES.indices.toList().moved(from, to).indexOf(card)

    /** The names of the main values of [config]'s cards, as one text; Empty when none has one. */
    fun values(ctx: BuildCtx, config: SpecialConfig): String {
        val names = config.cards.filter { it.pours(ctx.catalogue) }
            .map { nameOf(ctx, requireNotNull(it.main)) }
        return if (names.isEmpty()) ctx.t[StringIds.EMPTY] else names.joinToString(DOT)
    }

    /** Where the name of the card at [card] stands in [values]; `null` while it has none there. */
    fun nameIn(ctx: BuildCtx, config: SpecialConfig, card: Int): IntRange? {
        if (!config.cards[card].pours(ctx.catalogue)) return null
        val before = config.cards.take(card).filter { it.pours(ctx.catalogue) }
            .sumOf { nameOf(ctx, requireNotNull(it.main)).length + DOT.length }
        return before until before + nameOf(ctx, requireNotNull(config.cards[card].main)).length
    }

    /** Between two names. The space before the dot does not break, so no line starts with one. */
    private const val DOT = "\u00a0· "

    /** A new Trio: three empty cards (KE-221). */
    val EMPTY = SpecialConfig(kind = SpecialIds.TRIO)

    /** What stands for the Trio on the page that offers it: the first house Trio. */
    val EXAMPLE = HouseTrios.all.first().pouredInto(EMPTY)

    private fun nameOf(ctx: BuildCtx, id: ValueId): String =
        ctx.valueNames[requireNotNull(ctx.catalogue.byId(id)) { "No value ${id.value}" }.name]
}
