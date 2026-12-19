package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.blocks.SettingOption
import com.alex.karoo.doppio.app.shell.blocks.settingBlock
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.segWidths
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * The screen `style`: one style for all ten Blends, on one long page under the title bar.
 *
 * The Presets row, then the sections Colours (the Colour row, Highlight), Style (Layout, then
 * Secondary line for Header, or Icon order for Baseline; no Secondary side, KE-99), Font (Long
 * names, Main size, then Secondary size and Secondary font as two segmented strips under one
 * example field, and Bold main value and Bold second value under another), Zones (Zone colours,
 * Zone tint, the zone examples, Zone meter) and Icons (Icon marks, Lap average bar). The focus
 * follows the page.
 *
 * Every other setting is a row of option cards, each drawing the field with that one option and the
 * rider's other settings. ● on a card writes it; the page and the focus stay. A strip is one stop
 * for ▲ ▼ (rule 28, KE-118): ● goes inside it, where ● on an option writes it and comes back out
 * to the strip. A setting that does not apply is left out and is no stop: Zone tint changes the
 * chips only with Shades or One colour and Highlight on the main value.
 *
 * A new Layout also starts the Secondary font, as a preset does: Header at the name's narrow face,
 * Baseline at the main's. The Layout already set keeps the rider's font, and each Layout card draws
 * the font its pick gives.
 */
object StyleScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage(ctx, ctx.t[StringIds.BAR_STYLE], top = Dims.TEXT_TOP, exit = ctx.root) {
            val style = ctx.ui.style
            presets(this, ctx, style)
            heading(this, ctx, "col", StringIds.COLOURS)
            colour(this, ctx, style)
            choose(
                this, ctx, "hl", StringIds.HIGHLIGHT, StringIds.STYLE_HIGHLIGHT_HELP,
                listOf(
                    Highlight.MAIN to StringIds.MAIN,
                    Highlight.SECONDARY to StringIds.SECONDARY,
                ),
                style.highlight,
                { StylePatch(highlight = it) },
            ) { s, v -> s.copy(highlight = v) }
            // Main name and icon: only while the second value is highlighted (KE-100).
            if (style.highlight == Highlight.SECONDARY) {
                choose(
                    this, ctx, "mt", StringIds.MAIN_TONE, StringIds.STYLE_MAIN_TONE_HELP,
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
            heading(this, ctx, "style", StringIds.STYLE)
            choose(
                this, ctx, "sty", StringIds.LAYOUT, StringIds.STYLE_LAYOUT_HELP,
                listOf(Layout.BASELINE to StringIds.BASELINE, Layout.HEADER to StringIds.HEADER),
                style.layout,
                { StylePatch(layout = it, secondaryFont = fontOf(style, it)) },
            ) { s, v -> s.copy(layout = v, secondaryFont = fontOf(s, v) ?: s.secondaryFont) }
            // No Secondary side: Header's second value always stands on the right (KE-99).
            if (style.layout == Layout.HEADER) {
                choose(
                    this, ctx, "sl", StringIds.SECONDARY_LINE, StringIds.STYLE_SECONDARY_LINE_HELP,
                    listOf(Line.BELOW to StringIds.BELOW_NAME, Line.ABOVE to StringIds.ABOVE_NAME),
                    style.secondaryLine,
                    { StylePatch(secondaryLine = it) },
                ) { s, v -> s.copy(secondaryLine = v) }
            } else {
                choose(
                    this, ctx, "io", StringIds.ICON_ORDER, StringIds.STYLE_ICON_ORDER_HELP,
                    listOf(
                        IconOrder.MAIN_FIRST to StringIds.MAIN_FIRST,
                        IconOrder.SECONDARY_FIRST to StringIds.SECONDARY_FIRST,
                    ),
                    style.iconOrder,
                    { StylePatch(iconOrder = it) },
                ) { s, v -> s.copy(iconOrder = v) }
            }
            heading(this, ctx, "font", StringIds.FONT)
            choose(
                this, ctx, "ln", StringIds.LONG_NAMES, StringIds.STYLE_LONG_NAMES_HELP,
                listOf(
                    LongNames.SHORTEN to StringIds.SHORTEN,
                    LongNames.WRAP to StringIds.KAROO_WRAP,
                ),
                style.longNames,
                { StylePatch(longNames = it) },
            ) { s, v -> s.copy(longNames = v) }
            // Main size: Baseline only. Header's main is as large as its cell lets it be, so
            // Same for all would barely change it (KE-105). Per field, the default, comes first
            // (KE-118).
            if (style.layout == Layout.BASELINE) {
                choose(
                    this, ctx, "ms", StringIds.MAIN_SIZE, StringIds.STYLE_MAIN_SIZE_HELP,
                    listOf(
                        MainSize.PER_FIELD to StringIds.PER_FIELD,
                        MainSize.SAME to StringIds.SAME_FOR_ALL,
                    ),
                    style.mainSize,
                    { StylePatch(mainSize = it) },
                    demos = PAIR,
                ) { s, v -> s.copy(mainSize = v) }
            }
            secondary(this, ctx, style)
            bold(this, ctx, style)
            heading(this, ctx, "zones", StringIds.ZONES)
            choose(
                this, ctx, "zc", StringIds.ZONE_COLOURS, StringIds.STYLE_ZONE_COLOURS_HELP,
                listOf(
                    ZoneColours.SHADES to StringIds.SHADES,
                    ZoneColours.ONE to StringIds.ONE_COLOUR,
                    // The Karoo's own zone colours. A stand-in until the option has a key of its
                    // own: the colour's name, which reads Karoo in every language.
                    ZoneColours.KAROO to StringIds.COLOUR_KAROO,
                ),
                style.zoneColours,
                { StylePatch(zoneColours = it) },
            ) { s, v -> s.copy(zoneColours = v) }
            if (style.zoneColours != ZoneColours.KAROO && style.highlight == Highlight.MAIN) {
                choose(
                    this, ctx, "zt", StringIds.ZONE_TINT, StringIds.STYLE_ZONE_TINT_HELP,
                    listOf(
                        ZoneTint.FOLLOW_HIGHLIGHT to StringIds.FOLLOW_HIGHLIGHT,
                        ZoneTint.ALWAYS_COLOUR to StringIds.ALWAYS_COLOUR,
                    ),
                    style.zoneTint,
                    { StylePatch(zoneTint = it) },
                ) { s, v -> s.copy(zoneTint = v) }
            }
            zones(this, ctx, style)
            choose(
                this, ctx, "zm", StringIds.ZONE_METER, StringIds.ZONE_METER_HELP,
                listOf(false to StringIds.OFF, true to StringIds.ON),
                style.zoneMeter,
                { StylePatch(zoneMeter = it) },
            ) { s, v -> s.copy(zoneMeter = v) }
            heading(this, ctx, "icons", StringIds.ICONS)
            // Header has its own legend (KE-141): no Icon marks, and a lap average bar of its own,
            // on by default. Baseline keeps both of its settings.
            if (style.layout == Layout.BASELINE) {
                choose(
                    this, ctx, "mp", StringIds.ICON_MARKS, StringIds.STYLE_ICON_MARKS_HELP,
                    listOf(
                        MarkPlace.PER_CATEGORY to StringIds.PER_CATEGORY,
                        MarkPlace.TOP to StringIds.TOP,
                        MarkPlace.BOTTOM to StringIds.BOTTOM,
                    ),
                    style.markPlace,
                    { StylePatch(markPlace = it) },
                    demos = PAIR,
                    columns = 1,
                ) { s, v -> s.copy(markPlace = v) }
                choose(
                    this, ctx, "lb", StringIds.LAP_AVERAGE_BAR, StringIds.LAP_AVERAGE_BAR_HELP,
                    listOf(false to StringIds.OFF, true to StringIds.ON),
                    style.lapAvgBar,
                    { StylePatch(lapAvgBar = it) },
                ) { s, v -> s.copy(lapAvgBar = v) }
            } else {
                choose(
                    this, ctx, "lb", StringIds.LAP_AVERAGE_BAR, StringIds.LAP_AVERAGE_BAR_HELP,
                    listOf(false to StringIds.OFF, true to StringIds.ON),
                    style.headerLapAvgBar,
                    { StylePatch(headerLapAvgBar = it) },
                ) { s, v -> s.copy(headerLapAvgBar = v) }
            }
        }

    /**
     * The Presets row: its second line names the preset the style still matches, else Your own.
     * A hand change on this page can change the match; no preset is stored.
     */
    private fun presets(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val name = Presets.match(style)?.let(PresetTableGen::byId)?.name
        val sub = ctx.t[name ?: StringIds.YOUR_OWN]
        nav(
            col, ctx, "rPre", RowSlots.PRESETS.ref(), null, StringIds.PRESETS, sub,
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
            col, ctx, "rCol", null, style.colour.ref(), StringIds.COLOUR, name, spoken,
            ScreenId.COLOUR, AFTER_COLOUR,
        )
    }

    /**
     * A row across the screen with [icon] or [swatch] that opens [to]; ● goes there. It grows
     * when its title or its line wraps.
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
        val element = ElementId(id)
        val titleLines = Lines.split(ctx.t[title], TextStyle.TITLE, Dims.ROW_SUB_W, ctx.measure)
        val subLines =
            sub?.let { Lines.split(it, TextStyle.SUB, Dims.ROW_SUB_W, ctx.measure) }.orEmpty()
        val h = Heights.row(titleLines.size, subLines.size)
        val row = Row(
            id = element,
            rect = Column.rect(h, x = 0.0, w = Dims.SCREEN_W.toDouble()),
            kind = RowKind.NAV,
            icon = icon,
            swatch = swatch,
            title = titleLines,
            sub = subLines,
            on = null,
            toggleWord = null,
            count = null,
            open = null,
        )
        val stop = Stop<BuildCtx>(
            id = StopId(id),
            element = element,
            pill = PillWord.OPEN,
            spoken = Speak.button(spoken),
            press = { Outcome(go = Route(to)) },
        )
        rowList(col, listOf(PickerItem(row, stop)), gap)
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
     * more make three, unless [columns] says. [demoRow] names a choice's demo row when the
     * setting has none of its own.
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
        write: (StyleSettings, T) -> StyleSettings,
    ) {
        val options = choices.mapIndexed { k, (value, caption) ->
            val forced = patch(value)
            SettingOption(
                id = StopId("$key-$k"),
                fields = demos.map {
                    Samples.demo(ctx, DemoFieldsGen.of(demoRow(k) + it), forced)
                },
                caption = ctx.t[caption],
                selected = value == current,
                pick = { editor -> editor.style { write(it, value) } },
            )
        }
        settingBlock(col, key, name, help, options, columns)
    }

    /**
     * Secondary size for both layouts, Secondary font for Header only: Secondary size's name and
     * help line, one example field on the drafting paper, its strip, then, in Header, Secondary
     * font's name, help line and strip. Baseline always draws the second value in the main's
     * font, so it has no font to pick; the stored font is kept for Header. The example draws the
     * rider's style, so it shows every pick at once.
     */
    private fun secondary(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val sizes = SecondarySize.entries
        val size = sizes.indexOf(style.secondarySize)
        val sizeWords = sizes.map(::sizeWord)
        val fonts = SecondaryFont.entries
        val header = style.layout == Layout.HEADER
        val font = fonts.indexOf(if (header) style.secondaryFont else SecondaryFont.VALUE)
        val fontWords = fonts.map(::fontWord)
        val sizeName = ctx.t[StringIds.SECONDARY_SIZE]
        nameAndHelp(col, ctx, "ss", sizeName, ctx.t[StringIds.STYLE_SECONDARY_SIZE_HELP])
        example(col, ctx, "ex-sec", Pending.example(sizeWords[size], fontWords[font]))
        strip(col, ctx, "ss", sizeName, sizeWords, size, if (header) AFTER_SIZE else AFTER_FONT) {
                s, k ->
            s.copy(secondarySize = sizes[k])
        }
        if (!header) return
        nameAndHelp(col, ctx, "sf", Pending.SECONDARY_FONT, Pending.SECONDARY_FONT_HELP)
        strip(col, ctx, "sf", Pending.SECONDARY_FONT, fontWords, font, AFTER_FONT) { s, k ->
            s.copy(secondaryFont = fonts[k])
        }
    }

    /**
     * Bold main value and Bold second value, in both layouts: each its name, its help line and its
     * strip, Off to +3, with one example field between the first help line and the first strip.
     * The settings the setup's strips write ([Bold]); the example draws both at once.
     */
    private fun bold(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val words = Bold.entries.map {
            if (it.step == 0) ctx.t[StringIds.OFF] else "+${it.step}"
        }
        val main = style.mainBold.ordinal
        val second = style.secondBold.ordinal
        nameAndHelp(col, ctx, "bm", Pending.BOLD_MAIN, Pending.BOLD_MAIN_HELP)
        example(col, ctx, "ex-bold", Pending.boldExample(words[main], words[second]))
        strip(col, ctx, "bm", Pending.BOLD_MAIN, words, main, AFTER_SIZE) { s, k ->
            s.copy(mainBold = Bold.entries[k])
        }
        nameAndHelp(col, ctx, "bs", Pending.BOLD_SECOND, Pending.BOLD_SECOND_HELP)
        strip(col, ctx, "bs", Pending.BOLD_SECOND, words, second, AFTER_FONT) { s, k ->
            s.copy(secondBold = Bold.entries[k])
        }
    }

    /** A step's caption: `−3` … `−1` with the minus sign, Default, `+1` … `+3`. */
    private fun sizeWord(size: SecondarySize): String = when {
        size.step < 0 -> "$MINUS${-size.step}"
        size.step > 0 -> "+${size.step}"
        else -> Pending.DEFAULT
    }

    private fun fontWord(font: SecondaryFont): String = when (font) {
        SecondaryFont.VALUE -> Pending.VALUE
        SecondaryFont.NARROW -> Pending.HEADER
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

    /** The example [id], SPEED 27.8 with AVG SPEED 21.5 in the rider's style, at 95 %. */
    private fun example(col: Column<BuildCtx>, ctx: BuildCtx, id: String, spoken: String) {
        val panel = RectPx(Dims.COL_X.toDouble(), col.y, Dims.COL_W.toDouble(), EXAMPLE_H)
        val demo = DemoFieldsGen.of(EXAMPLE)
        col.put(
            Panel(
                id = ElementId(id),
                rect = panel,
                inner = centred(id, panel, Samples.demo(ctx, demo)),
                spoken = Speak.image(spoken),
            ),
        )
        col.y = panel.y + panel.h + EXAMPLE_GAP
    }

    /** The field [shot] at [Dims.EXAMPLE_SCALE], centred in the [panel] [id]: its inner element. */
    private fun centred(id: String, panel: RectPx, shot: FieldShot): Field {
        val w = PreviewCell.W * Dims.EXAMPLE_SCALE
        val h = PreviewCell.H * Dims.EXAMPLE_SCALE
        return Field(
            id = ElementId("$id.inner"),
            rect = RectPx(panel.x + (panel.w - w) / 2, panel.y + (panel.h - h) / 2, w, h),
            shot = shot,
            scale = Dims.EXAMPLE_SCALE,
            rotationDeg = 0.0,
        )
    }

    /**
     * A segmented strip `seg-<key>`: one stop `<key>` on it as a whole, and inside it one per
     * option, `<key>-<k>`, on part k. ● on the whole goes inside, to the current option; ● there
     * writes the option through [pick] and comes back out, the current one too. The page stays.
     */
    private fun strip(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: String,
        words: List<String>,
        current: Int,
        gapAfter: Int,
        pick: (StyleSettings, Int) -> StyleSettings,
    ) {
        val box = ElementId("seg-$key")
        val room = Dims.COL_W - 2.0 * Dims.SEG_INSET - Dims.SEG_GAP * (words.size - 1)
        col.add(
            Segmented(
                id = box,
                rect = Column.rect(Dims.SEG_H.toDouble()),
                options = words,
                selected = current,
                widths = segWidths(words, room, ctx.measure),
            ),
            gapAfter,
        )
        val whole = StopId(key)
        col.stop(
            Stop(
                id = whole,
                element = box,
                pill = PillWord.CHANGE,
                spoken = Speak.button(ctx.texts.joinPeriod(name, words[current])),
                press = { Outcome(focus = StopId("$key-$current")) },
            ),
        )
        words.forEachIndexed { k, word ->
            col.stop(
                Stop(
                    id = StopId("$key-$k"),
                    element = box,
                    within = whole,
                    pill = PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        word,
                        k == current,
                        ctx.texts.positionOptionIn(k + 1, words.size, name),
                    ),
                    press = { c ->
                        c.editor.style { pick(it, k) }
                        null
                    },
                ),
            )
        }
    }

    /**
     * The zone examples `zx`: heart-rate zones 1 to 5 and power zones 1 to 7 as the chip draws
     * them, in the colours and meter just picked. A row's label is the kind in the field-names
     * language and the count in the app language. The chips per line and the height follow from
     * the chip's width, which the field answers.
     */
    private fun zones(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val rows = ZONE_ROWS.map { (kind, of) ->
            val w = ctx.fieldProbe.chipWidth(ctx.names.zoneWord, of, ZONE_PX, style.zoneMeter)
            val name = if (kind == ZoneKind.HR) StringIds.HEART_RATE else StringIds.POWER
            ZoneRowSpec(
                label = ctx.t.format(
                    StringIds.JOIN_DOT,
                    ctx.valueNames[name],
                    ctx.t.plural(PluralIds.N_ZONES, of),
                ),
                kind = kind,
                of = of,
                perLine = max(1, floor((Dims.COL_W + CHIP_GAP) / (w + CHIP_GAP)).toInt()),
                chips = (1..of).map { Samples.chip(ctx, kind, it, of, ZONE_PX) },
            )
        }
        val chipH = ZONE_PX * FieldTokensGen.type.number.digitHeight
        val h = rows.sumOf {
            ZoneRows.CHIPS_DOWN + ceil(it.of / it.perLine.toDouble()) * (chipH + CHIP_GAP)
        } + CHIP_GAP * (rows.size - 1)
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

    /**
     * The Secondary font a pick of [layout] starts, as its presets do: Header the name's narrow
     * face, Baseline the main's. `null` for the layout [style] has: it keeps the rider's font.
     */
    private fun fontOf(style: StyleSettings, layout: Layout): SecondaryFont? = when {
        layout == style.layout -> null
        layout == Layout.HEADER -> SecondaryFont.NARROW
        else -> SecondaryFont.VALUE
    }

    /**
     * The texts of Secondary font, of the two bold settings and of the examples over the strips,
     * in English in every language until the app's texts carry their keys; then each becomes
     * `ctx.t` of its key.
     */
    private object Pending {
        const val SECONDARY_FONT = "Secondary font"
        const val SECONDARY_FONT_HELP =
            "The second value in the main’s font, or in the name’s narrow one."
        const val DEFAULT = "Default"
        const val VALUE = "Value"
        /** `SecondaryFont.NARROW`'s title: the second value in the header's narrow face. */
        const val HEADER = "Header"

        const val BOLD_MAIN = "Bold main value"
        const val BOLD_MAIN_HELP = "Give the big number some weight."
        const val BOLD_SECOND = "Bold second value"
        const val BOLD_SECOND_HELP = "Give the smaller number some weight."

        fun example(size: String, font: String): String =
            "Example field: speed 27.8, with average speed 21.5. " +
                "Secondary size $size, Secondary font $font"

        fun boldExample(main: String, second: String): String =
            "Example field: speed 27.8, with average speed 21.5. " +
                "Bold main value $main, Bold second value $second"
    }

    /** The demo rows of a card: one field, or two (`_a`, `_b`). */
    private val ONE = listOf("")
    private val PAIR = listOf("_a", "_b")

    /** The minus sign of a negative step. */
    private const val MINUS = "−"

    /** After the Presets row, after the Colour row. */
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

    /**
     * The example over the strips, and the Bold one below them: Style's own demo row (KE-136),
     * SPEED 27.8 with AVG SPEED 21.5, picked from drawn options. Its panel: 150 high, 12 px over
     * the first strip.
     */
    private const val EXAMPLE = "style_ex-sec"

    /** Main name and icon's cards draw Highlight's Secondary card: SPEED 27.8 over 21.5. */
    private const val HIGHLIGHT_SECONDARY_DEMO = "style_hl-1"
    private const val EXAMPLE_H = 150.0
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
