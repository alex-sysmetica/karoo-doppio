package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.OptionLook
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.STAGE_H
import com.alex.karoo.doppio.app.shell.blocks.SettingOption
import com.alex.karoo.doppio.app.shell.blocks.clearPill
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.openRow
import com.alex.karoo.doppio.app.shell.blocks.settingBlock
import com.alex.karoo.doppio.app.shell.blocks.sizeStage
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.app.shell.blocks.styleRow
import com.alex.karoo.doppio.app.shell.blocks.tapRow
import com.alex.karoo.doppio.app.shell.blocks.wideFieldCard
import com.alex.karoo.doppio.app.shell.inShort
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
 * setting Long names, and Clear, after which the page asks again. Opened alone, by a tap on the
 * field, its back pill closes Doppio.
 */
object SpecialScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen special needs a place" }
        val config = ctx.ui.specials[slot.n - 1]
        return if (config.pours(ctx.catalogue)) trio(ctx, slot, config) else kinds(ctx, slot)
    }

    private fun kinds(ctx: BuildCtx, slot: SpecialSlot): ScreenFrame<BuildCtx> {
        val title = ctx.texts.upper(ctx.t.format(StringIds.SPECIALTY_N, slot.n))
        return menuPage(ctx, title, top = LIST_TOP, exit = ctx.root) {
            smallText(this, ctx, "intro", StringIds.SPECIAL_PICK_INTRO, Dims.LIST_GAP)
            val fresh = Trio.fresh(ctx)
            wideFieldCard(
                this, ctx, TRIO.id, Samples.special(ctx, slot, fresh),
                ctx.t[StringIds.TRIO], ctx.t[StringIds.TRIO_SUB],
                press = { c ->
                    c.editor.special(slot) { fresh }
                    Outcome(focus = StopId(rowOf(0)), scroll = 0)
                },
            )
        }.copy(onGrey = true)
    }

    private fun trio(
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ): ScreenFrame<BuildCtx> {
        val name = Trio.name(ctx, slot)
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
            clearPill(this, ctx, Outcome(focus = TRIO, scroll = 0)) { c ->
                c.editor.special(slot) { SpecialConfig() }
            }
            start = StopId(rowOf(0))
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

    private val TRIO = StopId("k-trio")

    /** The card that shows Long names while no card of the field has a long one. */
    private val LONG_NAME = FieldConfig(ValueIds.ELEVATION_REMAINING, ValueIds.ELEVATION_GAIN)

    /** The column's top on the page that asks, as on every list. */
    private const val LIST_TOP = 72

    /** Under On tap, over Long names. */
    private const val AFTER_ROWS = 24
}
