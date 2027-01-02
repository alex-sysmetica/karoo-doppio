package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ZoneFields.POWERS
import com.alex.karoo.doppio.app.core.model.averageAsName
import com.alex.karoo.doppio.app.core.model.barOf
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.isThere
import com.alex.karoo.doppio.app.core.model.moved
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.blocks.OptionLook
import com.alex.karoo.doppio.app.shell.blocks.PageButton
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.SETTING_HELP_GAP
import com.alex.karoo.doppio.app.shell.blocks.SETTING_LABEL_GAP
import com.alex.karoo.doppio.app.shell.blocks.STAGE
import com.alex.karoo.doppio.app.shell.blocks.STAGE_H
import com.alex.karoo.doppio.app.shell.blocks.SettingOption
import com.alex.karoo.doppio.app.shell.blocks.buttonLinks
import com.alex.karoo.doppio.app.shell.blocks.clearButton
import com.alex.karoo.doppio.app.shell.blocks.deleteButton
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
import com.alex.karoo.doppio.app.shell.blocks.zoneSettings
import com.alex.karoo.doppio.app.shell.inShort
import com.alex.karoo.doppio.app.shell.reachOf
import com.alex.karoo.doppio.app.shell.styleOf
import com.alex.karoo.doppio.ui.Arrange
import com.alex.karoo.doppio.ui.ElementId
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
 * An empty place asks which field goes there, `k-<kind>` for each kind there is. ● puts a new one
 * there, and the page becomes that field's.
 *
 * A Trio starts with three empty cards (KE-221). Its page has the field on the drafting panel, the
 * row House blend, a row for each card, Style, On tap and the setting Long names, then Average as
 * title with Average colour, and Secondary icon, these while a card shows them, and at its end
 * Clear and Delete side by side. Clear empties the field as a Blend's does: the page stays. Without
 * any value there is no Style row and no Clear. A finger that is held on a card of the preview
 * carries it to another place in the row (KE-242); for the keys each card's page has the row
 * Position. That of Heart rate and of Power (KE-206) has the
 * field in the sizes of a Blend, Style, On tap, Layout ([layoutChoice]), the settings of its zones
 * ([zoneSettings]) and Delete, and Power's, over them, the strip `span`: whether it shows the power
 * of now or its average over 3 or 10 seconds. Delete frees the place and goes back to the list of
 * the places. Opened alone, by a tap on the field, the page's back pill closes Doppio.
 */
object SpecialScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.special) { "The screen special needs a place" }
        val config = ctx.ui.specials[slot.n - 1]
        return when {
            !config.isThere(ctx.catalogue) -> kinds(ctx, slot)
            config.zoneKind == null -> trio(ctx, slot, config)
            else -> zones(ctx, slot, config)
        }
    }

    /** The card of each kind there is, with an example of it ([Specialty.example]). */
    private fun kinds(ctx: BuildCtx, slot: SpecialSlot): ScreenFrame<BuildCtx> {
        val title = ctx.texts.upper(ctx.t.format(StringIds.SPECIALTY_N, slot.n))
        return menuPage(ctx, title, top = LIST_TOP, exit = ctx.root) {
            smallText(this, ctx, "intro", StringIds.SPECIAL_PICK_INTRO, Dims.LIST_GAP)
            for (kind in SpecialIds.OFFERED) {
                val sub =
                    if (kind == SpecialIds.TRIO) StringIds.TRIO_SUB else StringIds.SPECIAL_ZONE_SUB
                fieldCard(
                    this, ctx, cardOf(kind).id,
                    Samples.ofList(ctx, slot, Specialty.example(kind)),
                    Specialty.title(ctx, kind), ctx.t[sub],
                ) { c ->
                    c.editor.special(slot) { Specialty.fresh(kind) }
                    Outcome(focus = firstOf(kind), scroll = 0)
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
            buttonLinks(this, listOf(delete(ctx, slot, alone = true)))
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
        val empty = !config.pours(ctx.catalogue)
        return menuPage(ctx, ctx.texts.upper(name), top = Dims.BAR_H, exit = ctx.root) {
            val shot = Samples.ofSpecial(ctx, slot)
            val said = exampleLabel(ctx, slot)
            // As an empty cup, a Trio without any value has one size.
            sizeStage(
                this, ctx, shot, SpecialSizes, STAGE_H, said, still = empty,
                more = StringIds.TRIO_MOVE_HINT,
            )
            val cards = Trio.SIDES.indices.map { cardRow(ctx, slot, it) }
            // One style for all three cards (KE-209). They have no layout to pick, so the row
            // names the colour alone.
            val style = styleRow(
                ctx, config.hasOwnStyle, ctx.inShort(ctx.styleOf(slot), single = true),
                Route(ScreenId.STYLE, special = slot),
            ).takeUnless { empty }
            val rows = listOf(houseRow(ctx, slot, config)) + cards +
                listOfNotNull(style, tapRow(ctx, Cup.Card(slot, 0)))
            rowList(this, rows, gap = 0)
            y += AFTER_ROWS
            names(this, ctx, slot, config)
            averages(this, ctx, slot, config)
            secondIcon(this, ctx, slot, config)
            // Clear takes the style of its own and On tap with it, as a Blend's. It is there while
            // any card holds something, also what this build does not know.
            val clear = clearButton(
                ctx, ctx.t[StringIds.CLEAR_FIELD],
                next = Outcome(focus = firstOf(SpecialIds.TRIO), scroll = 0),
            ) { c -> c.editor.special(slot) { Trio.EMPTY } }
                .takeIf { config.cards.any { !it.isEmpty } }
            buttonLinks(this, listOfNotNull(clear, delete(ctx, slot, alone = clear == null)))
            start = if (empty) firstOf(SpecialIds.TRIO) else StopId(rowOf(0))
        }.copy(
            onGrey = true,
            arrange = Arrange<BuildCtx>(ElementId(STAGE)) { c, from, to ->
                c.editor.special(slot) { it.moved(from, to) }
                null
            }.takeUnless { empty },
        )
    }

    /** House blend: the name of the one the cards hold, else Pour three ready pairs. */
    private fun houseRow(
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ): PickerItem<BuildCtx> {
        val sub = ctx.t[HouseTrios.of(config.cards)?.name ?: StringIds.TRIO_HOUSE_SUB]
        return openRow(
            ctx, HOUSE, RowSlots.HOUSE_BLEND, StringIds.ROW_HOUSE_TRIO, sub,
            ctx.texts.joinPeriod(ctx.t[StringIds.ROW_HOUSE_TRIO], sub),
            Route(ScreenId.HOUSE_TRIOS, special = slot),
        )
    }

    /** The row of card [i]: its place and its two values, or Empty. It opens the card's page. */
    private fun cardRow(ctx: BuildCtx, slot: SpecialSlot, i: Int): PickerItem<BuildCtx> {
        val side = Trio.SIDES[i]
        val pair = PairShown(ctx, Cup.Card(slot, i))
        val main = pair.main?.let { ctx.valueNames[it.name] } ?: ctx.t[StringIds.EMPTY]
        val second = pair.second?.takeIf { pair.main != null }
        val sub = second?.let {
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
     * no card has such a name. A card with its average as the title has none.
     */
    private fun names(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ) {
        val long = config.cards.indices
            .filter { config.cards[it].pours(ctx.catalogue) && config.barOf(it) == null }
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

    /**
     * Average as title, while a card has heart rate or power with its zone or its average: Off, or
     * the average in the place of the name with the bar of the zones under it or over it. Then
     * Average colour: as the title it stands for, or as a second value. Until the rider picks one
     * it goes by the average's place and Highlight, and a press on the one that is drawn is no
     * pick. Both settings show the first such card.
     */
    private fun averages(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ) {
        val on = config.copy(averageTitle = AverageTitle.BAR_BELOW)
        val card = on.cards.indices.firstOrNull { on.barOf(it) != null } ?: return
        choice(
            col, ctx, slot, "at", StringIds.AVERAGE_TITLE, StringIds.AVERAGE_TITLE_HELP, card,
            listOf(
                config.copy(averageTitle = AverageTitle.OFF) to StringIds.OFF,
                config.copy(averageTitle = AverageTitle.BAR_BELOW) to StringIds.AVERAGE_BAR_BELOW,
                config.copy(averageTitle = AverageTitle.BAR_ABOVE) to StringIds.AVERAGE_BAR_ABOVE,
            ),
            config,
        )
        if (config.averageTitle == AverageTitle.OFF) return
        val drawn = config.averageAsName(ctx.styleOf(slot))
        fun colour(asName: Boolean) = if (asName == drawn) {
            config
        } else {
            config.copy(averageColour = if (asName) AverageColour.NAME else AverageColour.SECOND)
        }
        choice(
            col, ctx, slot, "ac", StringIds.AVERAGE_COLOUR, StringIds.AVERAGE_COLOUR_HELP, card,
            listOf(
                colour(asName = true) to StringIds.AVERAGE_COLOUR_TITLE,
                colour(asName = false) to StringIds.SECONDARY,
            ),
            config,
        )
    }

    /** Secondary icon, while a card has a zone bar as its second value: beside it, or not there. */
    private fun secondIcon(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
    ) {
        if (ctx.styleOf(slot).zoneLook != ZoneLook.BAR) return
        val card = config.shown.indexOfFirst { shown ->
            shown.pours(ctx.catalogue) &&
                shown.second?.let(ctx.catalogue::byId)?.source is SourceDef.ZoneStream
        }
        if (card < 0) return
        choice(
            col, ctx, slot, "si", StringIds.SECONDARY_ICON, StringIds.STYLE_SECONDARY_ICON_HELP,
            card,
            listOf(
                config.copy(secondIcon = true) to StringIds.ON,
                config.copy(secondIcon = false) to StringIds.OFF,
            ),
            config,
        )
    }

    /** A setting of the Trio [config] as the field it makes: [options] of it, shown on [card]. */
    private fun choice(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: SpecialSlot,
        key: String,
        name: StringId,
        help: StringId,
        card: Int,
        options: List<Pair<SpecialConfig, StringId>>,
        config: SpecialConfig,
    ) = settingBlock(
        col, key, name, help,
        options.mapIndexed { k, (made, caption) ->
            SettingOption(
                id = StopId("$key-$k"),
                fields = listOf(Samples.special(ctx, slot, made).copy(card = card)),
                caption = ctx.t[caption],
                selected = made == config,
                pick = { c -> c.editor.special(slot) { made } },
            )
        },
        columns = options.size,
        look = OptionLook.CARD,
    )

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
     * Delete. After it the rider is on the list again, where the place is an empty cup (KE-206):
     * who deletes a field does not mean to pick another. Opened alone the page has no list under
     * it, and the list takes its place.
     */
    private fun delete(ctx: BuildCtx, slot: SpecialSlot, alone: Boolean): PageButton {
        val next = if (ctx.root) Outcome(reset = Route(ScreenId.SPECIALS)) else Outcome(pop = 1)
        return deleteButton(ctx, alone, next) { c -> c.editor.special(slot) { SpecialConfig() } }
    }

    /** The first stop of the page of a new field of [kind]. */
    private fun firstOf(kind: SpecialId): StopId = when (kind) {
        SpecialIds.POWER -> StopId(SPAN)
        SpecialIds.HEART_RATE -> StopId("rStyle")
        else -> StopId(HOUSE)
    }

    /** The row House blend. */
    private const val HOUSE = "rTrio"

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
