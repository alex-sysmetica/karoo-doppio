package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.model.isThere

/** What the pages of every kind of specialty field share: what it is called and starts with. */
internal object Specialty {
    /** What [kind] is called. Heart rate and Power are, as the categories of their values. */
    fun title(ctx: BuildCtx, kind: SpecialId): String = ctx.t[
        when (kind) {
            SpecialIds.HEART_RATE -> StringIds.HEART_RATE
            SpecialIds.POWER -> StringIds.POWER
            else -> StringIds.TRIO
        },
    ]

    /**
     * The name of the field in [slot]: its kind's, and while there are several of that kind a
     * number too, by its place among them. A place that has none any more, on a page that was
     * saved before, has the name it has on the Karoo.
     */
    fun name(ctx: BuildCtx, slot: SpecialSlot): String {
        val config = ctx.ui.specials[slot.n - 1]
        val kind = config.kind?.takeIf { config.isThere(ctx.catalogue) }
            ?: return ctx.t.format(StringIds.SPECIALTY_N, slot.n)
        val alike = ctx.ui.specials.withIndex()
            .filter { (_, it) -> it.kind == kind && it.isThere(ctx.catalogue) }.map { it.index }
        val title = title(ctx, kind)
        if (alike.size < 2) return title
        return ctx.t.format(StringIds.SPECIAL_NAME_N, title, alike.indexOf(slot.n - 1) + 1)
    }

    /** What the field [config] shows, on one line of its card: a Trio's main values. */
    fun line(ctx: BuildCtx, config: SpecialConfig): String = when (config.kind) {
        SpecialIds.HEART_RATE -> ctx.t[StringIds.SPECIAL_ZONE_VALUES]
        SpecialIds.POWER ->
            ctx.t.format(StringIds.SPECIAL_POWER_VALUES, powerWords(ctx)[powerOf(config)])
        else -> Trio.values(ctx, config)
    }

    /**
     * A new field of [kind]. Heart rate and Power are ready to ride with, Power with its average of
     * 3 seconds; a Trio starts empty.
     */
    fun fresh(kind: SpecialId): SpecialConfig = when (kind) {
        SpecialIds.HEART_RATE ->
            ofOne(kind, FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR))
        SpecialIds.POWER ->
            ofOne(kind, FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER))
        else -> Trio.EMPTY
    }

    /** [kind] as the page that offers it shows it: a new one, but a Trio with values. */
    fun example(kind: SpecialId): SpecialConfig =
        if (kind == SpecialIds.TRIO) Trio.EXAMPLE else fresh(kind)

    /** The words of Power's switch, one for each of [ZoneFields.POWERS]. */
    fun powerWords(ctx: BuildCtx): List<String> = listOf(
        ctx.t[StringIds.SPECIAL_POWER_NOW],
        ctx.t.plural(PluralIds.N_SECONDS, 3),
        ctx.t.plural(PluralIds.N_SECONDS, 10),
    )

    /** Which of [ZoneFields.POWERS] the Power field [config] shows. */
    fun powerOf(config: SpecialConfig): Int = ZoneFields.POWERS.indexOf(config.cards.first().main)

    private fun ofOne(kind: SpecialId, pair: FieldConfig) = SpecialConfig(
        kind = kind,
        cards = List(Specials.CARDS) { if (it == 0) pair else FieldConfig() },
    )
}
