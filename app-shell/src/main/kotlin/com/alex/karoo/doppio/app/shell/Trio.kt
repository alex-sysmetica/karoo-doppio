package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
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

    /**
     * The name of the Trio in [slot]: with a number, by its place, while there are several. A place
     * that shows none any more, on a page that was saved before, has the name alone.
     */
    fun name(ctx: BuildCtx, slot: SpecialSlot): String {
        val shown = ctx.ui.specials.withIndex().filter { it.value.pours(ctx.catalogue) }
        val at = shown.indexOfFirst { it.index == slot.n - 1 }
        if (shown.size < 2 || at < 0) return ctx.t[StringIds.TRIO]
        return ctx.t.format(StringIds.TRIO_N, at + 1)
    }

    /** The names of the main values of [config]'s cards, all known, as one text. */
    fun values(ctx: BuildCtx, config: SpecialConfig): String {
        val (left, middle, right) = config.cards.map { nameOf(ctx, requireNotNull(it.main)) }
        return ctx.t.format(StringIds.TRIO_VALUES, left, middle, right)
    }

    /**
     * What a new Trio shows, so that it is ready to ride with at once: a set of its own for each of
     * the first three, by how many there are already.
     */
    fun fresh(ctx: BuildCtx): SpecialConfig {
        val there = ctx.ui.specials.count { it.pours(ctx.catalogue) }
        return SpecialConfig(kind = SpecialIds.TRIO, cards = STARTS[there % STARTS.size])
    }

    private fun nameOf(ctx: BuildCtx, id: ValueId): String =
        ctx.valueNames[requireNotNull(ctx.catalogue.byId(id)) { "No value ${id.value}" }.name]

    private val POWER = FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)
    private val HEART_RATE = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)

    private val STARTS: List<List<FieldConfig>> = listOf(
        listOf(FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED), POWER, HEART_RATE),
        listOf(
            FieldConfig(ValueIds.DISTANCE, ValueIds.DISTANCE_TO_DESTINATION),
            FieldConfig(ValueIds.RIDE_TIME, ValueIds.CLOCK_TIME),
            FieldConfig(ValueIds.ELEVATION_GAIN, ValueIds.ELEVATION_REMAINING),
        ),
        listOf(FieldConfig(ValueIds.CADENCE, ValueIds.AVERAGE_CADENCE), POWER, HEART_RATE),
    )
}
