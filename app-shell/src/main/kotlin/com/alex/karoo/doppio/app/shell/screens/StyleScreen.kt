package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.values.StyleReach
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_FIELD
import com.alex.karoo.doppio.app.shell.blocks.OptionLook
import com.alex.karoo.doppio.app.shell.blocks.OwnExample
import com.alex.karoo.doppio.app.shell.blocks.SettingOption
import com.alex.karoo.doppio.app.shell.blocks.boldWords
import com.alex.karoo.doppio.app.shell.blocks.exampleBand
import com.alex.karoo.doppio.app.shell.blocks.greyStrip
import com.alex.karoo.doppio.app.shell.blocks.navItem
import com.alex.karoo.doppio.app.shell.blocks.ownExample
import com.alex.karoo.doppio.app.shell.blocks.settingBlock
import com.alex.karoo.doppio.app.shell.cardsReach
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.reachOf
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.app.shell.restyle
import com.alex.karoo.doppio.app.shell.restyled
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.app.shell.styleTitle
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * The screen `style`: one style for all Blends, on one long page under the title bar. With a
 * Blend in its route it is that Blend's own (KE-199): the Blend's field stands on top and on every
 * card, only the settings that change it are there ([StyleReach]), Main size never: Same for all
 * is a choice for all Blends, and this one keeps to it too (`FieldStyle.ofAll`). What the rider
 * changes is this Blend's alone while the rest follows the style of all Blends. The way back
 * ([shareAgain]) is then the first row, right under the example.
 *
 * With a Trio in its route it is that field's own (KE-209), one style for all its cards. Each
 * option draws one of them, the first that shows the setting ([cardOf]). Presets, Layout and Icon
 * order are not there: the cards are always laid out as Header, and in a field so high that they
 * are rows the layout is that of all Blends. The page of Heart rate and of Power is as a Blend's
 * (KE-206).
 *
 * The Presets row, then the sections Colours (the Colour row, Highlight), Style (Layout, then
 * Secondary line for Header, or Icon order for Baseline; no Secondary side, KE-99), Font (Long
 * names and Main size for Baseline, then Secondary size and Secondary font as two segmented strips
 * under one example field, and Bold main value and Bold second value under another), Zones
 * ([zoneSettings]) and Icons (Lap average bar). The focus follows the page.
 *
 * Every other setting is a row of option cards, each drawing the field with that one option and the
 * rider's other settings. A row of cards and a strip are one stop each for ▲ ▼ (rule 28, KE-118,
 * KE-147): ● goes inside, where ● on an option writes it and comes back out. The page stays. A
 * setting that does not apply is left out and is no stop: Zone tint changes the
 * chips only with Shades or One colour and Highlight on the main value.
 *
 * A new Layout also starts the Secondary font, as a preset does: Header at the name's narrow face,
 * Baseline at the main's. The Layout already set keeps the rider's font, and each Layout card draws
 * the font its pick gives.
 */
object StyleScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val own = ownExample(ctx)
        val reach = shownBy(ctx)
        return if (own != null && reach != null) {
            ofOne(ctx, own, reach)
        } else {
            menuPage(ctx, ctx.t[StringIds.BAR_STYLE], top = Dims.TEXT_TOP, exit = ctx.root) {
                settings(this, ctx, reach = null)
            }.copy(onGrey = true)
        }
    }

    /** The page of one field, which its [own] example draws. */
    private fun ofOne(ctx: BuildCtx, own: OwnExample, reach: StyleReach): ScreenFrame<BuildCtx> =
        menuPage(ctx, ctx.styleTitle(StringIds.BAR_STYLE), top = Dims.BAR_H, exit = ctx.root) {
            exampleBand(this, "ex", own.shot, own.spoken, AFTER_FIELD)
            if (hasOwnStyle(ctx)) shareAgain(this, ctx, reach)
            settings(this, ctx, reach)
            start = StopId(firstRow(reach))
        }.copy(onGrey = true)

    /** What the field in the route can show; `null` on the page of all Blends. */
    private fun shownBy(ctx: BuildCtx): StyleReach? =
        ctx.route.special?.let { ctx.reachOf(it) } ?: ctx.route.slot?.let { ctx.reachOf(it) }

    private fun hasOwnStyle(ctx: BuildCtx): Boolean =
        ctx.route.special?.let { ctx.ui.specials[it.n - 1].hasOwnStyle }
            ?: ctx.route.slot?.let { ctx.ui.fields[it.n - 1].hasOwnStyle } ?: false

    /** A field with no layout to pick has no preset to pick either, so it starts on Colour. */
    private fun firstRow(reach: StyleReach) = if (reach.layout) PRESETS_ROW else COLOUR_ROW

    /**
     * The settings, in the order of the page: all of them for all Blends, with [reach] those that
     * change the one field it is of.
     */
    private fun settings(col: Column<BuildCtx>, ctx: BuildCtx, reach: StyleReach?) = with(col) {
        val style = ctx.style
        val pair = reach?.second ?: true
        val layouts = reach?.layout ?: true
        if (layouts) presets(this, ctx, style)
        heading(this, ctx, "col", StringIds.COLOURS)
        colour(this, ctx, style)
        if (pair) highlight(this, ctx, style)
        if (pair) layout(this, ctx, style, pick = layouts)
        heading(this, ctx, "font", StringIds.FONT)
        // Long names and Main size: Baseline only. Header always shortens a long name, as a
        // wrapped one leaves Above name without effect (KE-163). Its main is as large as its
        // cell lets it be, so Same for all would barely change it (KE-105).
        if (style.layout == Layout.BASELINE) {
            if (reach?.longNames ?: true) longNames(this, ctx, style)
            if (reach == null) mainSize(this, ctx, style)
        }
        // A zone chip has a font and a weight of its own.
        val number = reach?.text ?: true
        if (pair) secondary(this, ctx, style, font = number)
        bold(this, ctx, style, second = number)
        if (reach == null || reach.zones.isNotEmpty()) zoneSettings(this, ctx, style, reach)
        if (reach?.lapAvgBar ?: true) lapAverageBar(this, ctx, style)
    }

    /** Highlight, and Main name and icon while the second value is highlighted (KE-100). */
    private fun highlight(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        choose(
            col, ctx, "hl", StringIds.HIGHLIGHT, StringIds.STYLE_HIGHLIGHT_HELP,
            listOf(
                Highlight.MAIN to StringIds.MAIN,
                Highlight.SECONDARY to StringIds.SECONDARY,
            ),
            style.highlight,
            { StylePatch(highlight = it) },
        ) { s, v -> s.copy(highlight = v) }
        if (style.highlight == Highlight.SECONDARY) {
            choose(
                col, ctx, "mt", StringIds.MAIN_TONE, StringIds.STYLE_MAIN_TONE_HELP,
                listOf(
                    // Muted first: the default (KE-105).
                    MainTone.MUTED to StringIds.TONE_MUTED,
                    MainTone.DEFAULT to StringIds.TONE_DEFAULT,
                ),
                style.mainTone,
                { StylePatch(mainTone = it) },
                demoRow = { HIGHLIGHT_SECONDARY_DEMO },
            ) { s, v -> s.copy(mainTone = v) }
        }
    }

    /**
     * Layout, then Header's Secondary line or Baseline's Icon order. Without a layout to [pick]
     * the field is laid out as Header.
     */
    private fun layout(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        style: StyleSettings,
        pick: Boolean,
    ) {
        heading(col, ctx, "style", StringIds.STYLE)
        if (pick) {
            choose(
                col, ctx, "sty", StringIds.LAYOUT, StringIds.STYLE_LAYOUT_HELP,
                listOf(Layout.BASELINE to StringIds.BASELINE, Layout.HEADER to StringIds.HEADER),
                style.layout,
                { StylePatch(layout = it, secondaryFont = fontOf(style, it)) },
            ) { s, v -> s.copy(layout = v, secondaryFont = fontOf(s, v) ?: s.secondaryFont) }
        }
        // No Secondary side: Header's second value always stands on the right (KE-99).
        if (style.layout == Layout.HEADER) {
            choose(
                col, ctx, "sl", StringIds.SECONDARY_LINE, StringIds.STYLE_SECONDARY_LINE_HELP,
                listOf(Line.BELOW to StringIds.BELOW_NAME, Line.ABOVE to StringIds.ABOVE_NAME),
                style.secondaryLine,
                { StylePatch(secondaryLine = it) },
            ) { s, v -> s.copy(secondaryLine = v) }
        } else {
            choose(
                col, ctx, "io", StringIds.ICON_ORDER, StringIds.STYLE_ICON_ORDER_HELP,
                listOf(
                    IconOrder.MAIN_FIRST to StringIds.MAIN_FIRST,
                    IconOrder.SECONDARY_FIRST to StringIds.SECONDARY_FIRST,
                ),
                style.iconOrder,
                { StylePatch(iconOrder = it) },
            ) { s, v -> s.copy(iconOrder = v) }
        }
    }

    private fun longNames(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) =
        choose(
            col, ctx, "ln", StringIds.LONG_NAMES, StringIds.STYLE_LONG_NAMES_HELP,
            listOf(
                LongNames.SHORTEN to StringIds.SHORTEN,
                LongNames.WRAP to StringIds.KAROO_WRAP,
            ),
            style.longNames,
            { StylePatch(longNames = it) },
        ) { s, v -> s.copy(longNames = v) }

    /** Main size. Per field, the default, comes first (KE-118). */
    private fun mainSize(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) =
        choose(
            col, ctx, "ms", StringIds.MAIN_SIZE, StringIds.STYLE_MAIN_SIZE_HELP,
            listOf(
                MainSize.PER_FIELD to StringIds.PER_FIELD,
                MainSize.SAME to StringIds.SAME_FOR_ALL,
            ),
            style.mainSize,
            { StylePatch(mainSize = it) },
            demos = PAIR,
            // One under the other: two fields side by side need the whole width.
            columns = 1,
        ) { s, v -> s.copy(mainSize = v) }

    /**
     * The section Zones: Zone look, Zone number, Average bar (KE-206), Zone colours, Zone tint, and
     * the zone examples, of the kinds in [reach] or of both.
     *
     * The page of all Blends has them all, whatever the look: Heart rate and Power are a bar under
     * each, so Zone number and Average bar always change something there. The page of one field has
     * what changes that field: Zone number while its zone is a bar, Average bar for a bar with an
     * average, and no Zone look for a field that is a bar in any case ([StyleReach.bar]).
     */
    private fun zoneSettings(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        style: StyleSettings,
        reach: StyleReach?,
    ) {
        val bar = style.zoneLook == ZoneLook.BAR
        heading(col, ctx, "zones", StringIds.ZONES)
        if (reach == null || !reach.bar) zoneLook(col, ctx, style)
        if (reach == null || bar) zoneNumber(col, ctx, style, reach)
        if (reach == null || reach.bar) averageBar(col, ctx, style)
        choose(
            col, ctx, "zc", StringIds.ZONE_COLOURS, StringIds.STYLE_ZONE_COLOURS_HELP,
            listOf(
                ZoneColours.SHADES to StringIds.SHADES,
                ZoneColours.ONE to StringIds.ONE_COLOUR,
                // The Karoo's own zone colours. A stand-in until the option has a key of its
                // own: the colour's name, which reads Karoo in every language.
                ZoneColours.KAROO to StringIds.COLOUR_KAROO,
            ),
            style.zoneColours,
            { StylePatch(zoneColours = it) },
            on = { it.zones.isNotEmpty() },
        ) { s, v -> s.copy(zoneColours = v) }
        if (style.zoneColours != ZoneColours.KAROO && style.highlight == Highlight.MAIN) {
            choose(
                col, ctx, "zt", StringIds.ZONE_TINT, StringIds.STYLE_ZONE_TINT_HELP,
                listOf(
                    ZoneTint.FOLLOW_HIGHLIGHT to StringIds.FOLLOW_HIGHLIGHT,
                    ZoneTint.ALWAYS_COLOUR to StringIds.ALWAYS_COLOUR,
                ),
                style.zoneTint,
                { StylePatch(zoneTint = it) },
                // Beside the average, whose grey the zones take under Follow highlight.
                example = if (bar) zoneField(ctx) else null,
                on = { it.zones.isNotEmpty() },
            ) { s, v -> s.copy(zoneTint = v) }
        }
        zones(col, ctx, reach?.zones, bar)
    }

    /** Zone look: a zone as its number, with its tenth, or as a bar with a part per zone. */
    private fun zoneLook(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = choose(
        col, ctx, "zl", StringIds.ZONE_LOOK, StringIds.STYLE_ZONE_LOOK_HELP,
        listOf(
            ZoneLook.TEXT to StringIds.ZONE_LOOK_TEXT,
            ZoneLook.TENTHS to StringIds.ZONE_LOOK_TENTHS,
            ZoneLook.BAR to StringIds.ZONE_LOOK_BAR,
        ),
        style.zoneLook,
        { StylePatch(zoneLook = it) },
        on = { it.zones.isNotEmpty() },
    ) { s, v -> s.copy(zoneLook = v) }

    /**
     * Zone number, in every bar. In Baseline the bar of power zones is too narrow for it in the
     * cell of the previews, so a field with one draws both options in the full-width cell.
     */
    private fun zoneNumber(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        style: StyleSettings,
        reach: StyleReach?,
    ) {
        val narrow = style.layout == Layout.BASELINE && reach != null &&
            ZoneKind.POWER in reach.zones
        choose(
            col, ctx, "zn", StringIds.ZONE_NUMBER, StringIds.STYLE_ZONE_NUMBER_HELP,
            listOf(false to StringIds.OFF, true to StringIds.ON),
            style.zoneNumber,
            { StylePatch(zoneNumber = it) },
            // A Blend with a zone, or while that is a text a field that is a bar all the same.
            example = if (style.zoneLook == ZoneLook.BAR) null else zoneField(ctx),
            wide = narrow,
            on = { it.zones.isNotEmpty() },
        ) { s, v -> s.copy(zoneNumber = v) }
    }

    /** Average bar, under the zones of Heart rate and Power: no Blend has a bar and an average. */
    private fun averageBar(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = choose(
        col, ctx, "ab", StringIds.AVERAGE_BAR, StringIds.STYLE_AVERAGE_BAR_HELP,
        listOf(false to StringIds.OFF, true to StringIds.ON),
        style.averageBar,
        { StylePatch(averageBar = it) },
        example = zoneField(ctx),
        on = { it.bar },
    ) { s, v -> s.copy(averageBar = v) }

    /** The example of an option on a field with a bar and an average ([Samples.zoneField]). */
    private fun zoneField(ctx: BuildCtx): (StylePatch) -> FieldShot =
        { Samples.zoneField(ctx, it) }

    /** Lap average bar. Each layout has one of its own, Header's on by default (KE-141). */
    private fun lapAverageBar(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        heading(col, ctx, "icons", StringIds.ICONS)
        val header = style.layout == Layout.HEADER
        choose(
            col, ctx, "lb", StringIds.LAP_AVERAGE_BAR, StringIds.LAP_AVERAGE_BAR_HELP,
            listOf(false to StringIds.OFF, true to StringIds.ON),
            if (header) style.headerLapAvgBar else style.lapAvgBar,
            { if (header) StylePatch(headerLapAvgBar = it) else StylePatch(lapAvgBar = it) },
            on = { it.lapAvgBar },
        ) { s, v -> if (header) s.copy(headerLapAvgBar = v) else s.copy(lapAvgBar = v) }
    }

    /**
     * Use the style of all fields: nothing of the style is the field's own any more. It is a row on
     * top, where a rider who opens the page sees it, and it goes with the field's own style: the
     * focus is then on the first row, under the field in its new look. The page does not start on
     * it, so that a ● too many takes no style away.
     */
    private fun shareAgain(col: Column<BuildCtx>, ctx: BuildCtx, reach: StyleReach) {
        val words = ctx.t[StringIds.USE_SHARED_STYLE]
        val icon = RowSlots.FIELDS.ref()
        val row = navItem(ctx, "shared", words, null, words, icon, action = true) { c ->
            c.route.special?.let { place -> c.editor.special(place) { it.copy(style = null) } }
                ?: c.route.slot?.let { slot -> c.editor.field(slot) { it.copy(style = null) } }
            val said = Said(StringIds.SAID_SHARED_STYLE)
            Outcome(focus = StopId(firstRow(reach)), scroll = 0, say = said)
        }
        // The Presets row, where there is one, is the next of the same list.
        rowList(col, listOf(row), if (reach.layout) 0 else AFTER_PRESETS)
    }

    /**
     * The Presets row: its second line names the preset the style still matches, else Your own.
     * A hand change on this page can change the match; no preset is stored.
     */
    private fun presets(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val name = Presets.match(style)?.let(PresetTableGen::byId)?.name
        val sub = ctx.t[name ?: StringIds.YOUR_OWN]
        nav(
            col, ctx, PRESETS_ROW, RowSlots.PRESETS.ref(), null, StringIds.PRESETS, sub,
            ctx.t.format(StringIds.STYLE_PRESETS_LABEL, sub), ScreenId.PRESETS, AFTER_PRESETS,
        )
    }

    /**
     * The Colour row: the colour's swatch and its name. A colour only a later build offers has no
     * name here: the row keeps its swatch and leaves the line out.
     */
    private fun colour(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val name = ColourTableGen.byId(style.colour)?.name?.let { ctx.t[it] }
        val spoken = name?.let { ctx.t.format(StringIds.STYLE_COLOUR_LABEL, it) }
            ?: ctx.t[StringIds.COLOUR]
        nav(
            col, ctx, COLOUR_ROW, null, style.colour.ref(), StringIds.COLOUR, name, spoken,
            ScreenId.COLOUR, AFTER_COLOUR,
        )
    }

    /**
     * A row across the screen with [icon] or [swatch] that opens [to], for the same field as this
     * page; ● goes there. It grows when its title or its line wraps.
     */
    private fun nav(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        id: String,
        icon: IconRef?,
        swatch: ColourRef?,
        title: StringId,
        sub: String?,
        spoken: String,
        to: ScreenId,
        gap: Int,
    ) {
        val row = navItem(ctx, id, ctx.t[title], sub, spoken, icon, swatch) {
            Outcome(go = Route(to, slot = ctx.route.slot, special = ctx.route.special))
        }
        rowList(col, listOf(row), gap)
    }

    /** A section's heading `h-<key>`: no stop, spoken as a heading. */
    private fun heading(col: Column<BuildCtx>, ctx: BuildCtx, key: String, text: StringId) {
        val words = ctx.t[text]
        col.add(
            Text(
                id = ElementId("h-$key"),
                rect = Column.rect(HEADING_H),
                style = TextStyle.H2,
                lines = Lines.split(words, TextStyle.H2, Dims.COL_W.toDouble(), ctx.measure),
                spoken = Speak.heading(words),
            ),
            AFTER_HEADING,
        )
    }

    /**
     * One setting as option cards ([settingBlock]): the [choices] with their captions, [current]
     * picked. A card draws the demo rows `style_<key>-<k>` followed by each of [demos], with the
     * [patch] of its choice; ● writes its choice through [write]. Two choices make two columns,
     * more make three, unless [columns] says otherwise. [demoRow] names a choice's demo row when
     * the setting has none of its own, and [example] draws another field in place of the rows. On
     * the page of one field every option draws that field, as [write] would leave it: of a Trio the
     * first card [on] which the setting shows. [wide]: in the full-width cell.
     */
    private fun <T> choose(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: StringId,
        help: StringId,
        choices: List<Pair<T, StringId>>,
        current: T,
        patch: (T) -> StylePatch,
        demos: List<String> = ONE,
        columns: Int = if (choices.size == 2) 2 else 3,
        demoRow: (Int) -> String = { k -> "style_$key-$k" },
        example: ((StylePatch) -> FieldShot)? = null,
        wide: Boolean = false,
        on: (StyleReach) -> Boolean = { it.second },
        write: (StyleSettings, T) -> StyleSettings,
    ) {
        val options = choices.mapIndexed { k, (value, caption) ->
            val one = ofField(ctx, on) { s -> write(s, value) } ?: example?.invoke(patch(value))
            val fields = one?.let(::listOf) ?: demos.map {
                Samples.demo(ctx, DemoFieldsGen.of(demoRow(k) + it), patch(value))
            }
            SettingOption(
                id = StopId("$key-$k"),
                fields = if (wide) fields.map { it.copy(cellKey = SpecialCell.KEY) } else fields,
                caption = ctx.t[caption],
                selected = value == current,
                pick = { c -> c.restyle { write(it, value) } },
            )
        }
        val look = when {
            wide -> OptionLook.WIDE
            options.first().fields.first().card != null -> OptionLook.CARD
            else -> OptionLook.PREVIEW
        }
        settingBlock(col, key, name, help, options, columns, look)
    }

    /** The field in the route as [change] would leave it; `null` on the page of all Blends. */
    private fun ofField(
        ctx: BuildCtx,
        on: (StyleReach) -> Boolean,
        change: (StyleSettings) -> StyleSettings,
    ): FieldShot? {
        ctx.route.special?.let {
            val shot = Samples.ofSpecial(ctx, it, style = ctx.restyled(change))
            val cards = shot.content is FieldContent.Cards
            return if (cards) shot.copy(card = cardOf(ctx, it, on)) else shot
        }
        return ctx.route.slot?.let { Samples.ofSlot(ctx, it, ctx.restyled(change)) }
    }

    /** The first card of the Trio in [slot] a setting shows [on]. */
    private fun cardOf(ctx: BuildCtx, slot: SpecialSlot, on: (StyleReach) -> Boolean): Int =
        max(0, ctx.cardsReach(slot).indexOfFirst(on))

    /**
     * Secondary size for both layouts, Secondary font for Header only: Secondary size's name and
     * help line, one example field on the drafting paper, its strip, then, in Header, Secondary
     * font's name, help line and strip. Baseline always draws the second value in the main's
     * font, so it has no font to pick; the stored font is kept for Header. Nor has a zone:
     * [font] is `false` where no second value is a number. The example draws the page's style, so
     * it shows every pick at once.
     */
    private fun secondary(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        style: StyleSettings,
        font: Boolean,
    ) {
        val sizes = SecondarySize.entries
        val size = sizes.indexOf(style.secondarySize)
        val sizeWords = sizes.map { sizeWord(ctx, it) }
        val fonts = SecondaryFont.entries
        val header = style.layout == Layout.HEADER
        val pick = header && font
        val face = fonts.indexOf(if (header) style.secondaryFont else SecondaryFont.VALUE)
        val fontWords = fonts.map { fontWord(ctx, it) }
        val sizeName = ctx.t[StringIds.SECONDARY_SIZE]
        nameAndHelp(col, ctx, "ss", sizeName, ctx.t[StringIds.STYLE_SECONDARY_SIZE_HELP])
        val drawn = StringIds.STYLE_SECONDARY_EXAMPLE_LABEL
        example(col, ctx, "ex-sec", ctx.t.format(drawn, sizeWords[size], fontWords[face]))
        strip(col, ctx, "ss", sizeName, sizeWords, size, if (pick) AFTER_SIZE else AFTER_FONT) {
                s, k ->
            s.copy(secondarySize = sizes[k])
        }
        if (!pick) return
        val fontName = ctx.t[StringIds.SECONDARY_FONT]
        nameAndHelp(col, ctx, "sf", fontName, ctx.t[StringIds.SECONDARY_FONT_HELP])
        strip(col, ctx, "sf", fontName, fontWords, face, AFTER_FONT) { s, k ->
            s.copy(secondaryFont = fonts[k])
        }
    }

    /**
     * Bold main value and Bold second value, in both layouts: each its name, its help line and its
     * strip, Off to +3, with one example field between the first help line and the first strip.
     * The settings the setup's strips write ([Bold]); the example draws both at once. Without
     * [second] the main value's alone: where no second value is a number.
     */
    private fun bold(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        style: StyleSettings,
        second: Boolean,
    ) {
        val words = boldWords(ctx)
        val mainName = ctx.t[StringIds.BOLD_MAIN]
        val secondName = ctx.t[StringIds.BOLD_SECOND]
        val main = style.mainBold.ordinal
        val other = style.secondBold.ordinal
        nameAndHelp(col, ctx, "bm", mainName, ctx.t[StringIds.BOLD_MAIN_HELP])
        val drawn = StringIds.STYLE_BOLD_EXAMPLE_LABEL
        example(col, ctx, "ex-bold", ctx.t.format(drawn, words[main], words[other]))
        val after = if (second) AFTER_SIZE else AFTER_FONT
        strip(col, ctx, "bm", mainName, words, main, after) { s, k ->
            s.copy(mainBold = Bold.entries[k])
        }
        if (!second) return
        nameAndHelp(col, ctx, "bs", secondName, ctx.t[StringIds.BOLD_SECOND_HELP])
        strip(col, ctx, "bs", secondName, words, other, AFTER_FONT) { s, k ->
            s.copy(secondBold = Bold.entries[k])
        }
    }

    /** A step's caption: `−3` … `−1` with the minus sign, Default, `+1` … `+3`. */
    private fun sizeWord(ctx: BuildCtx, size: SecondarySize): String = when {
        size.step < 0 -> "$MINUS${-size.step}"
        size.step > 0 -> "+${size.step}"
        else -> ctx.t[StringIds.SIZE_DEFAULT]
    }

    /**
     * A font's word. Narrow is the face of the header line, not the layout Header: the layout's
     * word is another one in some languages.
     */
    private fun fontWord(ctx: BuildCtx, font: SecondaryFont): String = when (font) {
        SecondaryFont.VALUE -> ctx.t[StringIds.FONT_VALUE]
        SecondaryFont.NARROW -> ctx.t[StringIds.FONT_HEADER]
    }

    /** A strip's name `l-<key>`, and its help line `d-<key>` 2 px under it. */
    private fun nameAndHelp(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: String,
        help: String,
    ) {
        val label = Lines.split(name, TextStyle.LABEL, Dims.COL_W.toDouble(), ctx.measure)
        col.add(
            Text(
                id = ElementId("l-$key"),
                rect = Column.rect(Heights.text(TextStyle.LABEL, label.size)),
                style = TextStyle.LABEL,
                lines = label,
            ),
            LABEL_GAP,
        )
        val lines = Lines.split(help, TextStyle.SUB, Dims.COL_W.toDouble(), ctx.measure)
        col.add(
            Text(
                id = ElementId("d-$key"),
                rect = Column.rect(ceil(SUB_PITCH * lines.size) + 1),
                style = TextStyle.SUB,
                lines = lines,
            ),
            HELP_GAP,
        )
    }

    /**
     * The example [id], SPEED 27.8 with AVG SPEED 21.5 in the rider's style, on a band of drafting
     * paper across the screen ([exampleBand]); [spoken] is what it says. On the page of one field
     * it is that field, with its own names in the spoken text.
     */
    private fun example(col: Column<BuildCtx>, ctx: BuildCtx, id: String, spoken: String) {
        val own = ownExample(ctx)
        val shot = own?.shot ?: Samples.demo(ctx, DemoFieldsGen.of(EXAMPLE_FIELD))
        exampleBand(col, id, shot, own?.spoken ?: spoken, EXAMPLE_GAP)
    }

    /** A strip of this page ([greyStrip]): ● on an option writes it into the page's style. */
    private fun strip(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: String,
        words: List<String>,
        current: Int,
        gapAfter: Int,
        pick: (StyleSettings, Int) -> StyleSettings,
    ) = greyStrip(col, ctx, key, name, words, current, gapAfter) { c, k ->
        c.restyle { pick(it, k) }
    }

    /**
     * The zone examples `zx`: heart-rate zones 1 to 5 and power zones 1 to 7, or those of [only],
     * in the colours just picked. As a [bar] a kind is one bar over the page's width with every
     * zone filled (KE-206), else a chip per zone, with the number alone. A row's label is the kind
     * in the field-names language and the count in the app language. The chips per line and the
     * height follow from the chip's width, which the field answers.
     */
    private fun zones(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        only: Set<ZoneKind>?,
        bar: Boolean,
    ) {
        val rows = ZONE_ROWS.filter { only == null || it.first in only }.map { (kind, of) ->
            val name = if (kind == ZoneKind.HR) StringIds.HEART_RATE else StringIds.POWER
            val label = ctx.t.format(
                StringIds.JOIN_DOT, ctx.valueNames[name], ctx.t.plural(PluralIds.N_ZONES, of),
            )
            if (bar) barRow(ctx, label, kind, of) else chipRow(ctx, label, kind, of)
        }
        val chipH = ZONE_PX * FieldTokensGen.type.number.digitHeight
        val h = if (bar) {
            rows.size * (ZoneRows.BAR_DOWN + ZoneRows.BAR_H) + (rows.size - 1) * ZoneRows.AFTER_BAR
        } else {
            rows.sumOf {
                ZoneRows.CHIPS_DOWN + ceil(it.of / it.perLine.toDouble()) * (chipH + CHIP_GAP)
            } + CHIP_GAP * (rows.size - 1)
        }
        col.add(
            ZoneRows(
                id = ElementId("zx"),
                rect = Column.rect(ceil(h)),
                rows = rows,
                sizePx = ZONE_PX,
                spoken = Speak.image(
                    ctx.t.format(
                        StringIds.STYLE_ZONE_EXAMPLES_LABEL,
                        rows.joinToString(ROW_JOIN) { it.label },
                    ),
                ),
            ),
            AFTER_ZONES,
        )
    }

    private fun chipRow(ctx: BuildCtx, label: String, kind: ZoneKind, of: Int): ZoneRowSpec {
        val w = ctx.fieldProbe.chipWidth(ctx.names.zoneWord, of, ZONE_PX)
        return ZoneRowSpec(
            label = label,
            kind = kind,
            of = of,
            perLine = max(1, floor((Dims.COL_W + CHIP_GAP) / (w + CHIP_GAP)).toInt()),
            chips = (1..of).map { Samples.chip(ctx, kind, it, of, ZONE_PX) },
        )
    }

    private fun barRow(ctx: BuildCtx, label: String, kind: ZoneKind, of: Int) = ZoneRowSpec(
        label = label,
        kind = kind,
        of = of,
        perLine = 1,
        chips = emptyList(),
        bar = Samples.bar(ctx, kind, of, Dims.COL_W, ZoneRows.BAR_H),
    )

    /**
     * The Secondary font a pick of [layout] starts, as its presets do: Header the name's narrow
     * face, Baseline the main's. `null` for the layout [style] has: it keeps the rider's font.
     */
    private fun fontOf(style: StyleSettings, layout: Layout): SecondaryFont? = when {
        layout == style.layout -> null
        layout == Layout.HEADER -> SecondaryFont.NARROW
        else -> SecondaryFont.VALUE
    }

    /** The two rows on top. */
    private const val PRESETS_ROW = "rPre"
    private const val COLOUR_ROW = "rCol"

    /** The demo rows of a card: one field, or two (`_a`, `_b`). */
    private val ONE = listOf("")
    private val PAIR = listOf("_a", "_b")

    /** The minus sign of a negative step. */
    private const val MINUS = "−"

    /** After the field on top of its own page, the Presets row and the Colour row. */
    private const val AFTER_FIELD = 20
    private const val AFTER_PRESETS = 24
    private const val AFTER_COLOUR = 20

    /** A heading: 40 high, 14 px over its first setting. */
    private const val HEADING_H = 40.0
    private const val AFTER_HEADING = 14

    /** A strip's name, as high as its lines and 2 px over its help line; 10 px under the help. */
    private const val LABEL_GAP = 2
    private const val HELP_GAP = 10

    /** The help line's pitch: a Home row's second line. */
    private val SUB_PITCH = TextStyle.SUB.sizePx * TextStyle.SUB.pitch

    /** Main name and icon's cards draw Highlight's Secondary card: SPEED 27.8 over 21.5. */
    private const val HIGHLIGHT_SECONDARY_DEMO = "style_hl-1"

    /** Under an example ([exampleBand]), over its first strip. */
    private const val EXAMPLE_GAP = 12

    /** Under a strip with another of its block to come, under the last one. */
    private const val AFTER_SIZE = 20
    private const val AFTER_FONT = 28

    /** The two rows of zone examples: heart rate in 5 zones, power in 7. */
    private val ZONE_ROWS = listOf(ZoneKind.HR to 5, ZoneKind.POWER to 7)

    /**
     * The zone examples: chips at the size where all five heart-rate zones share one line, 8 px
     * apart, each row's under its label ([ZoneRows.CHIPS_DOWN]); 24 px after the element.
     */
    private const val ZONE_PX = 25
    private const val CHIP_GAP = 8.0
    private const val AFTER_ZONES = 24

    /** The row labels in the spoken text of the zone examples, joined as the design joins them. */
    private const val ROW_JOIN = ", "
}
