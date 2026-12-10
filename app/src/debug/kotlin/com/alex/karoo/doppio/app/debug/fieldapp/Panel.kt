package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.BoldLook
import com.alex.karoo.doppio.app.core.field.HeaderPlace
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.values.Why

/**
 * One row of the settings panel: its [options], the one [selected] in a state, and the state
 * [apply] makes of a choice. A row is [shown] only where it applies, and [greyed] where another
 * setting overrides it. [note] is a short line under it; [short] the options as the switch
 * shows them, where the names are too long for it.
 */
class PanelRow(
    val group: String,
    val label: String,
    val options: List<String>,
    val selected: (FieldAppState) -> Int,
    val apply: (FieldAppState, Int) -> FieldAppState,
    val shown: (FieldAppState) -> Boolean = { true },
    val greyed: (FieldAppState) -> Boolean = { false },
    val note: String? = null,
    val short: List<String>? = null,
)

/** The panel's two columns: how the board is seen, and Doppio's own settings. */
enum class PanelColumn(val title: String, val note: String) {
    PREVIEW("Preview", "How the board is drawn"),
    DOPPIO("Doppio settings", "Named as in the app"),
}

/** A group of rows, in its column, with its glyph. */
class PanelGroup(val name: String, val column: PanelColumn, val glyph: Glyph)

/**
 * The settings panel: the design's groups and their order on the code's model, with the
 * contract's defaults. It offers only what the code holds: no row without a key in 1.0.0.
 */
object Panel {
    /** The offered rider colours, Karoo first; the reserved ones stay out. */
    val COLOURS: List<ColourId> = ColourTableGen.rows.filter { it.offered }.map { it.id }

    /** The five languages, as the Language row lists them. */
    val LANGUAGES: List<Lang> = listOf(LangIds.EN, LangIds.DE, LangIds.PL, LangIds.UK, LangIds.JA)
    val LANGUAGE_NAMES = listOf("English", "Deutsch", "Polski", "Українська", "日本語")

    /** Secondary size's steps −3 … 3, as the design names them. */
    val SIZE_NAMES = listOf("−3", "−2", "−1", "Default", "+1", "+2", "+3")

    /** Bold main value's and Bold second value's steps, as the design names them. */
    val BOLD_NAMES = listOf("Off", "+1", "+2", "+3")

    /** The widest outlines in px the lab tries, `null` for none, and their names. */
    val BOLD_CAPS: List<Double?> = listOf(null, 2.0, 3.0, 4.0)
    val BOLD_CAP_NAMES = listOf("None", "2 px", "3 px", "4 px")

    /** Every cell key of the table, for the Cell row; first the three rows' own choice. */
    val CELL_KEYS: List<String> = CellTableGen.all.map { it.key }
    const val FROM_ROWS = "From the rows"

    private fun baseline(s: FieldAppState) = s.style.layout == Layout.BASELINE
    private fun header(s: FieldAppState) = s.style.layout == Layout.HEADER
    private fun wrap(s: FieldAppState) = s.style.longNames == LongNames.WRAP

    /** The groups, in the panel's order: the Preview column first. */
    val groups: List<PanelGroup> = listOf(
        PanelGroup("Karoo", PanelColumn.PREVIEW, Glyph.KAROO),
        PanelGroup("Preview", PanelColumn.PREVIEW, Glyph.PREVIEW),
        PanelGroup("States", PanelColumn.PREVIEW, Glyph.STATES),
        PanelGroup("Style", PanelColumn.DOPPIO, Glyph.STYLE),
        PanelGroup("Font", PanelColumn.DOPPIO, Glyph.FONT),
        PanelGroup("Colours", PanelColumn.DOPPIO, Glyph.COLOURS),
        PanelGroup("Zones", PanelColumn.DOPPIO, Glyph.ZONES),
        PanelGroup("Icons", PanelColumn.DOPPIO, Glyph.ICONS),
        PanelGroup("Text", PanelColumn.DOPPIO, Glyph.TEXT),
    )

    /** The rows, in the panel's order, grouped as [groups]. */
    val rows: List<PanelRow> = listOf(
        // Karoo: the Karoo's own settings that choose the cell and the ground
        PanelRow(
            "Karoo", "Cells", listOf("4 rows", "5 rows"),
            { if (it.view.rows == PageRows.FOUR) 0 else 1 },
            { s, i -> s.copy(view = s.view.copy(rows = PageRows.entries[i])) },
            greyed = { it.view.cell != null },
        ),
        PanelRow(
            "Karoo", "Key button icons", listOf("On", "Off"),
            { if (it.view.keyIcons) 0 else 1 },
            { s, i -> s.copy(view = s.view.copy(keyIcons = i == 0)) },
        ),
        PanelRow(
            "Karoo", "Label size", listOf("Small", "Large"),
            { if (it.view.large) 1 else 0 },
            { s, i -> s.copy(view = s.view.copy(large = i == 1)) },
            shown = { it.view.rows == PageRows.FIVE },
            greyed = { it.view.cell != null },
        ),
        PanelRow(
            "Karoo", "Theme", listOf("Light", "Dark"),
            { if (it.view.theme == Theme.LIGHT) 0 else 1 },
            { s, i -> s.copy(view = s.view.copy(theme = Theme.entries[i])) },
        ),
        PanelRow(
            "Karoo", "Data boundaries", listOf("On", "Off"),
            { if (it.view.boundaries) 0 else 1 },
            { s, i -> s.copy(view = s.view.copy(boundaries = i == 0)) },
            note = "On: the cards on the Karoo's own page grey",
        ),
        // Preview: how this app shows the board
        PanelRow(
            "Preview", "Dark screen", listOf("Off", "On"),
            { if (it.view.darkScreen) 1 else 0 },
            { s, i -> s.copy(view = s.view.copy(darkScreen = i == 1)) },
            note = "On: this page dark, whatever the board's Theme",
        ),
        PanelRow(
            "Preview", "Cell", listOf(FROM_ROWS) + CELL_KEYS,
            { s -> s.view.cell?.let { CELL_KEYS.indexOf(it) + 1 } ?: 0 },
            { s, i -> s.copy(view = s.view.copy(cell = if (i == 0) null else CELL_KEYS[i - 1])) },
            shown = { it.page == Page.FIELDS },
        ),
        PanelRow(
            "Preview", "Zoom", ViewSettings.ZOOMS.map { "$it×" },
            { ViewSettings.ZOOMS.indexOf(it.view.zoom).coerceAtLeast(0) },
            { s, i -> s.copy(view = s.view.copy(zoom = ViewSettings.ZOOMS[i])) },
        ),
        PanelRow(
            "Preview", "Guides", listOf("Off", "On"),
            { if (it.view.guides) 1 else 0 },
            { s, i -> s.copy(view = s.view.copy(guides = i == 1)) },
        ),
        PanelRow(
            "Preview", "Guides show", listOf("All", "Icons"),
            { if (it.view.iconGuides) 1 else 0 },
            { s, i -> s.copy(view = s.view.copy(iconGuides = i == 1)) },
            shown = { it.view.guides },
            note = "Icons: each icon's centre and edges, green on the name's or its value's " +
                "centre, red off, grey where it belongs",
        ),
        PanelRow(
            "Preview", "Guides on board", listOf("Off", "On"),
            { if (it.view.guidesOnBoard) 1 else 0 },
            { s, i -> s.copy(view = s.view.copy(guidesOnBoard = i == 1)) },
            note = "On: a Guides switch beside the board's buttons too, for a picker",
        ),
        PanelRow(
            "Preview", "House blends status", listOf("Off", "On"),
            { if (it.view.blendStatus) 1 else 0 },
            { s, i -> s.copy(view = s.view.copy(blendStatus = i == 1)) },
            note = "On: a stripe on each House blends tile, as the icon guides judge it: green " +
                "aligned, yellow rows under 3 px, red not aligned",
        ),
        // States, of the focused field
        PanelRow(
            "States", "Main", MainState.entries.map { StatePlan.stateName(it) },
            { it.focused.mainState.ordinal },
            { s, i -> s.withFocused { it.copy(mainState = MainState.entries[i]) } },
            note = "Never had a number is the code's answer; the Karoo may never send it for " +
                "some values",
        ),
        PanelRow(
            "States", "Cause", Why.entries.map { it.name },
            { it.focused.cause.ordinal },
            { s, i -> s.withFocused { it.copy(cause = Why.entries[i]) } },
            shown = { it.focused.mainState == MainState.CAUSE },
        ),
        PanelRow(
            "States", "Second", SecondState.entries.map { StatePlan.stateName(it) },
            { it.focused.secondState.ordinal },
            { s, i -> s.withFocused { it.copy(secondState = SecondState.entries[i]) } },
            shown = { it.focused.second != null && it.focused.mainState != MainState.UNSET },
        ),
        // Style
        PanelRow(
            "Style", "Secondary", listOf("Baseline", "Header"),
            { if (baseline(it)) 0 else 1 },
            { s, i ->
                val layout = Layout.entries[i]
                s.copy(style = s.style.copy(layout = layout, secondaryFont = startFont(layout)))
            },
            note = "starts the Secondary font as a preset does: Header the Header font, Baseline " +
                "Value",
        ),
        PanelRow(
            "Style", "Icon order", listOf("Main first", "Secondary first"),
            { if (it.style.iconOrder == IconOrder.MAIN_FIRST) 0 else 1 },
            { s, i -> s.copy(style = s.style.copy(iconOrder = IconOrder.entries[i])) },
            shown = ::baseline,
        ),
        PanelRow(
            "Style", "Second icon (probe)", listOf("Fixed place", "Mark on value"),
            { it.secondIcon.ordinal },
            { s, i -> s.copy(secondIcon = SecondIconProbe.entries[i]) },
            shown = ::header,
            note = "lab only: Fixed, every second icon in one place per cell; Mark, its mark " +
                "alone on the value, the icon's box in grey",
        ),
        // Font
        PanelRow(
            "Font", "Long names", listOf("Shorten", "Karoo (Wrap)"),
            { if (wrap(it)) 1 else 0 },
            { s, i ->
                val names = if (i == 0) LongNames.SHORTEN else LongNames.WRAP
                s.copy(style = s.style.copy(longNames = names))
            },
        ),
        PanelRow(
            "Font", "Main size", listOf("Same for all", "Fit each field"),
            { if (it.style.mainSize == MainSize.SAME) 0 else 1 },
            { s, i ->
                val size = if (i == 0) MainSize.SAME else MainSize.PER_FIELD
                s.copy(style = s.style.copy(mainSize = size))
            },
            // Header is always Per field (KE-105).
            shown = ::baseline,
        ),
        PanelRow(
            "Font", "Secondary size", SIZE_NAMES,
            { it.style.secondarySize.ordinal },
            { s, i -> s.copy(style = s.style.copy(secondarySize = SecondarySize.entries[i])) },
            note = "Default: Header a little above the name's size, Baseline half the main",
        ),
        PanelRow(
            "Font", "Secondary font", listOf("Value", "Header"),
            { it.style.secondaryFont.ordinal },
            { s, i -> s.copy(style = s.style.copy(secondaryFont = SecondaryFont.entries[i])) },
            // Header only (owner, 2026-12-08): Baseline always draws the Value font.
            shown = ::header,
            note = "Value is a stand-in on the tablet: the Karoo's own font shows on the Karoo",
        ),
        PanelRow(
            "Font", "Secondary line", listOf("Below name", "Above name"),
            { if (it.style.secondaryLine == Line.BELOW) 0 else 1 },
            { s, i -> s.copy(style = s.style.copy(secondaryLine = Line.entries[i])) },
            shown = ::header,
            greyed = ::wrap,
        ),
        PanelRow(
            "Font", "Bold main value", BOLD_NAMES,
            { it.mainBold.ordinal },
            { s, i -> s.copy(mainBold = BoldStep.entries[i]) },
        ),
        PanelRow(
            "Font", "Bold second value", BOLD_NAMES,
            { it.secondBold.ordinal },
            { s, i -> s.copy(secondBold = BoldStep.entries[i]) },
            note = "a zone chip, a name and words stay as they are",
        ),
        // The ways of laying bold out still on trial: lab only, they change nothing at Off.
        PanelRow(
            "Font", "Bold marks (probe)", listOf("Thin", "Heavier"),
            { if (it.boldLook.heavyMarks) 1 else 0 },
            { s, i -> s.withLook { copy(heavyMarks = i == 1) } },
            note = "lab only: Heavier, '.', ':' and the compact slash grow with the digits' " +
                "outline",
        ),
        PanelRow(
            "Font", "Bold gap (probe)", listOf("Advance boxes", "Clear ink"),
            { if (it.boldLook.gapKeepsInk) 1 else 0 },
            { s, i -> s.withLook { copy(gapKeepsInk = i == 1) } },
            shown = ::baseline,
            note = "lab only: Clear ink, the room between the values grows by half of each " +
                "outline",
        ),
        PanelRow(
            "Font", "Bold main edge (probe)", listOf("Advance box", "Plain ink"),
            { if (it.boldLook.baselineMainAtInk) 1 else 0 },
            { s, i -> s.withLook { copy(baselineMainAtInk = i == 1) } },
            shown = ::baseline,
            note = "lab only: Plain ink, the main's outlined ink ends where it ends without bold",
        ),
        PanelRow(
            "Font", "Bold cap (probe)", BOLD_CAP_NAMES,
            { BOLD_CAPS.indexOf(it.boldLook.capPx).coerceAtLeast(0) },
            { s, i -> s.withLook { copy(capPx = BOLD_CAPS[i]) } },
            note = "lab only: the widest outline; judge it on the Karoo's own font",
        ),
        PanelRow(
            "Font", "Bold place (probe)", listOf("Preview", "Balance", "Ink edge"),
            { it.boldLook.headerPlace.ordinal },
            { s, i -> s.withLook { copy(headerPlace = HeaderPlace.entries[i]) } },
            shown = ::header,
            note = "lab only: Preview, placed as without bold; Balance, even gaps on the " +
                "outlined ink; Ink edge, the main's outlined ink on the edge too",
        ),
        // Colours
        PanelRow(
            "Colours", "Colour", COLOURS.map { title(it.value) },
            { COLOURS.indexOf(it.style.colour).coerceAtLeast(0) },
            { s, i -> s.copy(style = s.style.copy(colour = COLOURS[i])) },
        ),
        PanelRow(
            "Colours", "Highlight", listOf("Main", "Secondary"),
            { it.style.highlight.ordinal },
            { s, i -> s.copy(style = s.style.copy(highlight = Highlight.entries[i])) },
        ),
        PanelRow(
            "Colours", "Main name and icon", listOf("Muted", "Default"),
            { if (it.style.mainTone == MainTone.MUTED) 0 else 1 },
            { s, i ->
                val tone = if (i == 0) MainTone.MUTED else MainTone.DEFAULT
                s.copy(style = s.style.copy(mainTone = tone))
            },
            shown = { it.style.highlight == Highlight.SECONDARY },
        ),
        // Zones
        PanelRow(
            "Zones", "Zone colours", listOf("Shades", "One colour", "Karoo"),
            { it.style.zoneColours.ordinal },
            { s, i -> s.copy(style = s.style.copy(zoneColours = ZoneColours.entries[i])) },
        ),
        PanelRow(
            "Zones", "Zone tint", listOf("Always colour", "Follow highlight"),
            { if (it.style.zoneTint == ZoneTint.ALWAYS_COLOUR) 0 else 1 },
            { s, i ->
                val tint = if (i == 0) ZoneTint.ALWAYS_COLOUR else ZoneTint.FOLLOW_HIGHLIGHT
                s.copy(style = s.style.copy(zoneTint = tint))
            },
        ),
        PanelRow(
            "Zones", "Zone meter", listOf("On", "Off"),
            { if (it.style.zoneMeter) 0 else 1 },
            { s, i -> s.copy(style = s.style.copy(zoneMeter = i == 0)) },
        ),
        // Icons
        PanelRow(
            "Icons", "Icon marks", listOf("Per category", "Top", "Bottom"),
            { it.style.markPlace.ordinal },
            { s, i -> s.copy(style = s.style.copy(markPlace = MarkPlace.entries[i])) },
        ),
        PanelRow(
            "Icons", "Lap average bar", listOf("Off", "On"),
            { if (it.style.lapAvgBar) 1 else 0 },
            { s, i -> s.copy(style = s.style.copy(lapAvgBar = i == 1)) },
        ),
        // Text
        PanelRow(
            "Text", "Language", LANGUAGE_NAMES,
            { LANGUAGES.indexOf(it.app.language ?: LangIds.EN).coerceAtLeast(0) },
            { s, i -> s.copy(app = s.app.copy(language = LANGUAGES[i])) },
            short = LANGUAGES.map { it.value.uppercase() },
        ),
        PanelRow(
            "Text", "Field names in English", listOf("Off", "On"),
            { if (it.app.fieldNamesEnglish) 1 else 0 },
            { s, i -> s.copy(app = s.app.copy(fieldNamesEnglish = i == 1)) },
        ),
        PanelRow(
            "Text", "Clock", listOf("24 h", "12 h"),
            { if (it.clock24h) 0 else 1 },
            { s, i -> s.copy(clock24h = i == 0) },
            note = "the 12-hour mark shows once its chain is built",
        ),
    )

    /**
     * Reset: the contract's style and app settings, bold Off with the rider's look, and the View
     * defaults; the board stays.
     */
    fun reset(s: FieldAppState): FieldAppState {
        val fresh = FieldAppState()
        return s.copy(
            view = fresh.view,
            style = StyleSettings(),
            app = fresh.app,
            clock24h = fresh.clock24h,
            mainBold = fresh.mainBold,
            secondBold = fresh.secondBold,
            boldLook = fresh.boldLook,
        )
    }

    /** The font a preset of [layout] starts the second value in. */
    private fun startFont(layout: Layout): SecondaryFont =
        if (layout == Layout.HEADER) SecondaryFont.NARROW else SecondaryFont.VALUE

    private fun title(id: String): String =
        id.split('_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
}

/** The state with its bold look changed by [change]. */
private fun FieldAppState.withLook(change: BoldLook.() -> BoldLook): FieldAppState =
    copy(boldLook = boldLook.change())

/** The state with the focused slot changed by [change]. */
fun FieldAppState.withFocused(change: (SlotPick) -> SlotPick): FieldAppState {
    val at = focus.coerceIn(0, slots.size - 1)
    return copy(slots = slots.mapIndexed { i, slot -> if (i == at) change(slot) else slot })
}
