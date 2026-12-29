package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ZoneFields.POWERS
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.OptionLook
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.SETTING_HELP_GAP
import com.alex.karoo.doppio.app.shell.blocks.SETTING_LABEL_GAP
import com.alex.karoo.doppio.app.shell.blocks.STAGE_H
import com.alex.karoo.doppio.app.shell.blocks.SettingOption
import com.alex.karoo.doppio.app.shell.blocks.clearPill
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.fieldCard
import com.alex.karoo.doppio.app.shell.blocks.greyStrip
import com.alex.karoo.doppio.app.shell.blocks.layoutChoice
import com.alex.karoo.doppio.app.shell.blocks.openRow
import com.alex.karoo.doppio.app.shell.blocks.settingBlock
import com.alex.karoo.doppio.app.shell.blocks.settingHelp
import com.alex.karoo.doppio.app.shell.blocks.settingLabel
import com.alex.karoo.doppio.app.shell.blocks.sizeStage
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.app.shell.blocks.styleRow
import com.alex.karoo.doppio.app.shell.blocks.tapRow
import com.alex.karoo.doppio.app.shell.blocks.wideFieldCard
import com.alex.karoo.doppio.app.shell.blocks.zoneSettings
import com.alex.karoo.doppio.app.shell.inShort
import com.alex.karoo.doppio.app.shell.reachOf
import com.alex.karoo.doppio.app.shell.styleOf
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `special`: one place for a specialty field, the one its route names (KE-201).
 *
 * An empty place asks which field goes there, `k-<kind>` for each kind there is. ● fills the place
 * with a field that is ready to ride with, and the page becomes that field's.
 *
 * A Trio's page has its field on the drafting panel, a row for each card, Style, On tap, the
 * setting Long names, and Clear, which goes back to the list of the places. That of Heart rate and
 * of Power (KE-206) has the field in the sizes of a Blend, Style, On tap, Layout ([layoutChoice]),
 * the settings of its zones ([zoneSettings]) and Clear, and Power's, over them, the strip `span`:
 * whether it shows the power of now or its average over 3 or 10 seconds. Opened alone, by a tap on
 * the field, the page's back pill closes Doppio.
 */
object SpecialScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen special needs a place" }
        val config = ctx.ui.specials[slot.n - 1]
        return when {
            !config.pours(ctx.catalogue) -> kinds(ctx, slot)
            config.zoneKind == null -> trio(ctx, slot, config)
            else -> zones(ctx, slot, config)
        }
    }

    /** The card of each kind there is: a Trio's as wide as the list, the others' as a Blend's. */
    private fun kinds(ctx: BuildCtx, slot: SpecialSlot): ScreenFrame<BuildCtx> {
        val title = ctx.texts.upper(ctx.t.format(StringIds.SPECIALTY_N, slot.n))
        return menuPage(ctx, title, top = LIST_TOP, exit = ctx.root) {
            smallText(this, ctx, "intro", StringIds.SPECIAL_PICK_INTRO, Dims.LIST_GAP)
            for (kind in SpecialIds.OFFERED) {
                val fresh = Specialty.fresh(ctx, kind)
                val shot = Samples.special(ctx, slot, fresh)
                val name = Specialty.title(ctx, kind)
                val press = { c: BuildCtx ->
                    c.editor.special(slot) { fresh }
                    Outcome(focus = firstOf(kind), scroll = 0)
                }
                if (fresh.zoneKind == null) {
                    wideFieldCard(
                        this, ctx, cardOf(kind).id, shot, name, ctx.t[StringIds.TRIO_SUB],
                        press = press,
                    )
                } else {
                    fieldCard(
                        this, ctx, cardOf(kind).id, shot, name, ctx.t[StringIds.SPECIAL_ZONE_SUB],
                        press = press,
                    )
                }
                y += Dims.LIST_GAP
            }
        }.copy(onGrey = true)
    }

    /** The page of a field of one value, its average and its zones (KE-206). */
    private fun zones(
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ): ScreenFrame<BuildCtx> {
        val kind = requireNotNull(config.kind)
        val name = ctx.texts.upper(Specialty.name(ctx, slot))
        return menuPage(ctx, name, top = Dims.BAR_H, exit = ctx.root) {
            val shot = Samples.ofSpecial(ctx, slot)
            val said = exampleLabel(ctx, slot)
            val ride = Samples.ride(ctx, slot)
            sizeStage(this, ctx, shot, FieldSizes, STAGE_H, said, loop = ride)
            if (kind == SpecialIds.POWER) span(this, ctx, slot, config)
            val style = styleRow(
                ctx, config.hasOwnStyle, ctx.inShort(ctx.styleOf(slot)),
                Route(ScreenId.STYLE, special = slot),
            )
            rowList(this, listOf(style, tapRow(ctx, Cup.Card(slot, 0))), gap = 0)
            y += AFTER_ROWS
            layoutChoice(this, ctx)
            zoneSettings(this, ctx, ctx.reachOf(slot))
            clearPill(this, ctx, toList(ctx)) { c ->
                c.editor.special(slot) { SpecialConfig() }
            }
            start = firstOf(kind)
        }.copy(onGrey = true)
    }

    /**
     * Which power a Power field shows, now or its average over 3 or 10 seconds, as a strip under
     * its name and its help line. The field's name, its number and its zones follow.
     */
    private fun span(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ) {
        val name = ctx.t[StringIds.POWER]
        col.y += OVER_SPAN
        settingLabel(col, ctx, "l-$SPAN", name, SETTING_HELP_GAP)
        settingHelp(col, ctx, "d-$SPAN", StringIds.SPECIAL_POWER_HELP, SETTING_LABEL_GAP)
        greyStrip(
            col, ctx, SPAN, name, Specialty.powerWords(ctx), Specialty.powerOf(config), AFTER_SPAN,
        ) { c, k ->
            c.editor.special(slot) { it.withCard(0) { pair -> pair.copy(main = POWERS[k]) } }
        }
    }

    private fun trio(
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ): ScreenFrame<BuildCtx> {
        val name = Specialty.name(ctx, slot)
        return menuPage(ctx, ctx.texts.upper(name), top = Dims.BAR_H, exit = ctx.root) {
            val shot = Samples.ofSpecial(ctx, slot)
            sizeStage(this, ctx, shot, SpecialSizes, STAGE_H, exampleLabel(ctx, slot))
            val cards = Trio.SIDES.indices.map { cardRow(ctx, slot, it) }
            // One style for all three cards (KE-209). They have no layout to pick, so the row
            // names the colour alone.
            val style = styleRow(
                ctx, config.hasOwnStyle, ctx.inShort(ctx.styleOf(slot), single = true),
                Route(ScreenId.STYLE, special = slot),
            )
            rowList(this, cards + style + tapRow(ctx, Cup.Card(slot, 0)), gap = 0)
            y += AFTER_ROWS
            names(this, ctx, slot, config)
            clearPill(this, ctx, toList(ctx)) { c ->
                c.editor.special(slot) { SpecialConfig() }
            }
            start = firstOf(SpecialIds.TRIO)
        }.copy(onGrey = true)
    }

    /** The row of card [i]: its place and its two values. It opens the card's page. */
    private fun cardRow(ctx: BuildCtx, slot: SpecialSlot, i: Int): PickerItem<BuildCtx> {
        val side = Trio.SIDES[i]
        val pair = PairShown(ctx, Cup.Card(slot, i))
        val main = ctx.valueNames[requireNotNull(pair.main).name]
        val sub = pair.second?.let {
            ctx.t.format(StringIds.PAIR_TITLE, main, ctx.valueNames[it.name])
        } ?: main
        return openRow(
            ctx, rowOf(i), side.icon, side.title, sub,
            ctx.texts.joinPeriod(ctx.t[side.title], sub),
            pair.cup.route(ScreenId.SPECIAL_CARD),
        )
    }

    /**
     * Long names: what a name becomes that is too long for its card. Both options show one card of
     * the field, the one with the longest name that has a short one, or an example of its own while
     * no card has such a name.
     */
    private fun names(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ) {
        val long = config.cards.indices
            .associateWith { ctx.names.card(fieldName(ctx, config.cards[it])) }
            .filterValues { it.shorts.isNotEmpty() }
            .maxByOrNull { it.value.full.length }?.key
        val shown = if (long == null) config.withCard(0) { LONG_NAME } else config
        settingBlock(
            col, "names", StringIds.LONG_NAMES, StringIds.TRIO_NAMES_HELP,
            CardNames.entries.map { names ->
                val shot = Samples.special(ctx, slot, shown.copy(names = names))
                SettingOption(
                    id = StopId("names-${names.ordinal}"),
                    fields = listOf(shot.copy(card = long ?: 0)),
                    caption = ctx.t[wordOf(names)],
                    selected = names == config.names,
                    pick = { c -> c.editor.special(slot) { it.copy(names = names) } },
                )
            },
            columns = 2,
            look = OptionLook.CARD,
        )
    }

    private fun fieldName(ctx: BuildCtx, card: FieldConfig) =
        requireNotNull(card.main?.let(ctx.catalogue::byId)).fieldName

    private fun wordOf(names: CardNames): StringId = when (names) {
        CardNames.SHORT -> StringIds.TRIO_NAMES_SHORT
        CardNames.SMALLER -> StringIds.TRIO_NAMES_SMALLER
    }

    /** The row's id for card [i]. */
    private fun rowOf(i: Int): String = "rCard$i"

    /** The card of [kind] on the page that asks. */
    private fun cardOf(kind: SpecialId) = StopId("k-${kind.value}")

    /**
     * After Clear the rider is on the list again, where the place is an empty cup (KE-206): who
     * clears a field does not mean to pick another. Opened alone the page has no list under it, and
     * the list takes its place.
     */
    private fun toList(ctx: BuildCtx): Outcome =
        if (ctx.root) Outcome(reset = Route(ScreenId.SPECIALS)) else Outcome(pop = 1)

    /** The first stop of the page of a field of [kind]. */
    private fun firstOf(kind: SpecialId): StopId = when (kind) {
        SpecialIds.POWER -> StopId(SPAN)
        SpecialIds.HEART_RATE -> StopId("rStyle")
        else -> StopId(rowOf(0))
    }

    /** The strip of Power: its name `l-span`, its help `d-span`, its box `seg-span`. */
    private const val SPAN = "span"

    /** The card that shows Long names while no card of the field has a long one. */
    private val LONG_NAME = FieldConfig(ValueIds.ELEVATION_REMAINING, ValueIds.ELEVATION_GAIN)

    /** The column's top on the page that asks, as on every list. */
    private const val LIST_TOP = 72

    /** Under On tap, over Long names or Layout. */
    private const val AFTER_ROWS = 24

    /** Over the name of Power's strip, and under the strip. */
    private const val OVER_SPAN = 10
    private const val AFTER_SPAN = 14
}
