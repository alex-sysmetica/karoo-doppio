package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.withSharedStyle
import com.alex.karoo.doppio.app.core.values.StyleReach
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_FIELD
import com.alex.karoo.doppio.app.shell.blocks.OwnExample
import com.alex.karoo.doppio.app.shell.blocks.boldWords
import com.alex.karoo.doppio.app.shell.blocks.exampleBand
import com.alex.karoo.doppio.app.shell.blocks.greyStrip
import com.alex.karoo.doppio.app.shell.blocks.navItem
import com.alex.karoo.doppio.app.shell.blocks.ownExample
import com.alex.karoo.doppio.app.shell.blocks.sectionHeading
import com.alex.karoo.doppio.app.shell.blocks.styleChoice
import com.alex.karoo.doppio.app.shell.blocks.zoneSettings
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.reachOf
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.app.shell.restyle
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
import kotlin.math.ceil

/**
 * The screen `style`: one style for all Blends, on one long page under the title bar. With a
 * Blend in its route it is that Blend's own (KE-199): the Blend's field stands on top and on every
 * card, only the settings that change it are there ([StyleReach]), Main size never: Same for all
 * is a choice for all Blends, and this one keeps to it too (`FieldStyle.ofAll`). What the rider
 * changes is this Blend's alone while the rest follows the style of all Blends. The way back
 * ([shareAgain]) is then the first row, right under the example.
 *
 * With a Trio in its route it is that field's own (KE-209), one style for all its cards. Each
 * option draws one of them, the first that shows the setting ([styleChoice]). Presets, Layout and
 * Icon order are not there: the cards are always laid out as Header, and in a field so high that
 * they are rows the layout is that of all Blends. The page of Heart rate and of Power is as a
 * Blend's without the section Zones, which is on the page of the field itself (KE-206): the way
 * back leaves those settings as they are.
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
        sectionHeading(this, ctx, "col", StringIds.COLOURS)
        colour(this, ctx, style)
        if (pair) highlight(this, ctx, style)
        if (pair) layout(this, ctx, style, pick = layouts)
        sectionHeading(this, ctx, "font", StringIds.FONT)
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
        // Those of Heart rate and of Power are on the field's own page.
        if (reach == null || reach.zones.isNotEmpty() && !reach.bar) {
            zoneSettings(this, ctx, reach)
        }
        if (reach?.lapAvgBar ?: true) lapAverageBar(this, ctx, style)
    }

    /** Highlight, and Main name and icon while the second value is highlighted (KE-100). */
    private fun highlight(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        styleChoice(
            col, ctx, "hl", StringIds.HIGHLIGHT, StringIds.STYLE_HIGHLIGHT_HELP,
            listOf(
                Highlight.MAIN to StringIds.MAIN,
                Highlight.SECONDARY to StringIds.SECONDARY,
            ),
            style.highlight,
            { StylePatch(highlight = it) },
        ) { s, v -> s.copy(highlight = v) }
        if (style.highlight == Highlight.SECONDARY) {
            styleChoice(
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
        sectionHeading(col, ctx, "style", StringIds.STYLE)
        if (pick) {
            styleChoice(
                col, ctx, "sty", StringIds.LAYOUT, StringIds.STYLE_LAYOUT_HELP,
                listOf(Layout.BASELINE to StringIds.BASELINE, Layout.HEADER to StringIds.HEADER),
                style.layout,
                { StylePatch(layout = it, secondaryFont = fontOf(style, it)) },
            ) { s, v -> s.copy(layout = v, secondaryFont = fontOf(s, v) ?: s.secondaryFont) }
        }
        // No Secondary side: Header's second value always stands on the right (KE-99).
        if (style.layout == Layout.HEADER) {
            styleChoice(
                col, ctx, "sl", StringIds.SECONDARY_LINE, StringIds.STYLE_SECONDARY_LINE_HELP,
                listOf(Line.BELOW to StringIds.BELOW_NAME, Line.ABOVE to StringIds.ABOVE_NAME),
                style.secondaryLine,
                { StylePatch(secondaryLine = it) },
            ) { s, v -> s.copy(secondaryLine = v) }
        } else {
            styleChoice(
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
        styleChoice(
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
        styleChoice(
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

    /** Lap average bar. Each layout has one of its own, Header's on by default (KE-141). */
    private fun lapAverageBar(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        sectionHeading(col, ctx, "icons", StringIds.ICONS)
        val header = style.layout == Layout.HEADER
        styleChoice(
            col, ctx, "lb", StringIds.LAP_AVERAGE_BAR, StringIds.LAP_AVERAGE_BAR_HELP,
            listOf(false to StringIds.OFF, true to StringIds.ON),
            if (header) style.headerLapAvgBar else style.lapAvgBar,
            { if (header) StylePatch(headerLapAvgBar = it) else StylePatch(lapAvgBar = it) },
            on = { it.lapAvgBar },
        ) { s, v -> if (header) s.copy(headerLapAvgBar = v) else s.copy(lapAvgBar = v) }
    }

    /**
     * Use the style of all fields: nothing this page has is the field's own any more. It is a row
     * on top, where a rider who opens the page sees it, and it goes with the field's own style: the
     * focus is then on the first row, under the field in its new look. The page does not start on
     * it, so that a ● too many takes no style away.
     */
    private fun shareAgain(col: Column<BuildCtx>, ctx: BuildCtx, reach: StyleReach) {
        val words = ctx.t[StringIds.USE_SHARED_STYLE]
        val icon = RowSlots.FIELDS.ref()
        val row = navItem(ctx, "shared", words, null, words, icon, action = true) { c ->
            c.route.special?.let { place -> c.editor.special(place) { it.withSharedStyle() } }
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

    /** The demo rows of Main size: two fields, `_a` and `_b`. */
    private val PAIR = listOf("_a", "_b")

    /** The minus sign of a negative step. */
    private const val MINUS = "−"

    /** After the field on top of its own page, the Presets row and the Colour row. */
    private const val AFTER_FIELD = 20
    private const val AFTER_PRESETS = 24
    private const val AFTER_COLOUR = 20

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
}
