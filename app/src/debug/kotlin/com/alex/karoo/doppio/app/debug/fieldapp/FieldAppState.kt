package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.SecondIconPlace
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.field.ModifierPlace
import com.alex.karoo.doppio.app.field.OverlapFamily

/** The rows of a Karoo data page the board's cell comes from. */
enum class PageRows { FOUR, FIVE }

/** The field app's pages, in the order of their tabs. */
enum class Page { FIELDS, SIZES, ICONS, SAVE }

/** A state of a slot's main value. [CAUSE] takes one of the nine causes of no data. */
enum class MainState { LIVE, DATA_STOPS, NEVER_HAD_ONE, CAUSE, UNSET }

/** A state of a slot's second value. */
enum class SecondState { LIVE, DATA_STOPS, NEVER_HAD_ONE }

/**
 * One field of the board: a main value and a second value, or none for a single, and the state
 * each is shown in.
 */
data class SlotPick(
    val main: ValueId,
    val second: ValueId?,
    val mainState: MainState = MainState.LIVE,
    val cause: Why = Why.NOT_YET,
    val secondState: SecondState = SecondState.LIVE,
)

/**
 * The Preview column of the panel: what the board and the pages are drawn at. [cell] is a cell
 * key that wins over the three rows that choose one, `null` for none. [zoom] is one of [ZOOMS].
 * [guides] outlines where each element of a field ends, on the screen only: a save never holds
 * them. [iconGuides]: the guides show only where each icon row sits, and where a mark moved it.
 * [guidesOnBoard]: a Guides switch also beside the board's buttons, for use while a picker is
 * open in place of the panel. [darkScreen]: this app's own page dark whatever the board's
 * [theme], for a dark room; Off, the page follows the board. [blendStatus]: a stripe on each
 * House blends tile, whether its icons are in place, whatever [guides] says.
 */
data class ViewSettings(
    val rows: PageRows = PageRows.FOUR,
    val keyIcons: Boolean = true,
    val large: Boolean = false,
    val cell: String? = null,
    val theme: Theme = Theme.LIGHT,
    val boundaries: Boolean = true,
    val zoom: Int = 1,
    val guides: Boolean = false,
    val iconGuides: Boolean = false,
    val guidesOnBoard: Boolean = false,
    val darkScreen: Boolean = false,
    val blendStatus: Boolean = true,
) {
    companion object {
        /** The zooms offered: each Karoo pixel shown as a square this many screen pixels wide. */
        val ZOOMS = listOf(1, 2, 4)
    }
}

/**
 * The sizes of the Icons page: how many cards stand side by side ([columns], in the modifier
 * section as in the families, so every card is as wide), how many tablet px a Karoo px takes in
 * the pixel views ([zoom]), and how wide All on one box is, in dp ([overlay]). [poc]: the Header
 * legend proof of concept's scale ([HeaderLegend]): its cards 2 to a row at 1, else 1; their
 * large drawings up to 5 px a unit times it, their Karoo-size copies times it; the preview's
 * cells at 1:1 and at it plus one.
 */
enum class IconSize(
    val label: String,
    val columns: Int,
    val zoom: Int,
    val overlay: Int,
    val poc: Int,
) {
    MEDIUM("Medium", columns = 5, zoom = 4, overlay = 240, poc = 1),
    LARGE("Large", columns = 3, zoom = 8, overlay = 340, poc = 2),
    HUGE("Huge", columns = 2, zoom = 12, overlay = 520, poc = 3),
}

/**
 * What the Icons page shows, kept with the rest of the field app's selections.
 *
 * - [hidden]: the layers switched off; [layers] is the rest.
 * - [closed]: the families folded; [modifiersClosed] folds the modifier section, [cornersClosed]
 *   its top or bottom part.
 * - [size], [seeThrough] (the icons faint under their guides) and [keyFolded] (the key out of
 *   sight).
 * - [overlaysClosed]: the families whose All on one box is closed; [overlayHidden]: the icons
 *   left out of it.
 *
 * The Header legend proof of concept ([HeaderLegend]): [decided], the icons marked as settled
 * by hand, `null` until one is toggled (then the POC's own start, [HeaderLegend.decided]);
 * [greyDecided] dims the settled cards and preview rows; [legendClosed], the families folded in
 * its section; [previewClosed], the preview's sections folded; [soloClosed], the solo rows
 * folded.
 */
data class IconsView(
    val hidden: Set<SheetLayer> = HIDDEN,
    val closed: Set<IconFamily> = emptySet(),
    val size: IconSize = IconSize.LARGE,
    val seeThrough: Boolean = false,
    val keyFolded: Boolean = false,
    val overlaysClosed: Set<OverlapFamily> = emptySet(),
    val overlayHidden: Set<IconId> = emptySet(),
    val modifiersClosed: Boolean = false,
    val cornersClosed: Set<ModifierPlace> = emptySet(),
    val decided: Set<IconId>? = null,
    val greyDecided: Boolean = false,
    val legendClosed: Set<IconFamily> = emptySet(),
    val previewClosed: Set<String> = emptySet(),
    val soloClosed: Set<String> = emptySet(),
) {
    /** The layers that are on. */
    val layers: SheetLayers get() = SheetLayers.of(SheetLayer.entries.filterNot { it in hidden })

    /** True while every family and the modifier section are folded: the page offers to open. */
    val allClosed: Boolean
        get() = modifiersClosed && IconFamily.entries.all { it in closed }

    /** This view with [layers] on and every other layer off. */
    fun withLayers(layers: SheetLayers): IconsView =
        copy(hidden = SheetLayer.entries.filterNotTo(LinkedHashSet()) { it in layers })

    /**
     * This view with every family and the modifier section folded, or all of them open, the
     * modifier section's top and bottom too.
     */
    fun withAll(closed: Boolean): IconsView = if (closed) {
        copy(closed = IconFamily.entries.toSet(), modifiersClosed = true)
    } else {
        copy(closed = emptySet(), modifiersClosed = false, cornersClosed = emptySet())
    }

    companion object {
        /** The layers off until switched on: the unit grid and the plain icon. */
        val HIDDEN: Set<SheetLayer> = SheetLayer.entries.filterNotTo(LinkedHashSet()) { it.shown }

        /**
         * The entries of [all] that [saved] names, as a save holds a set of them; a name no entry
         * has is left out. `null`, a set never saved, gives [default].
         */
        fun <E : Enum<E>> named(saved: List<String>?, all: List<E>, default: Set<E>): Set<E> =
            saved?.let { names -> all.filterTo(LinkedHashSet()) { it.name in names } } ?: default

        /** The icons that [saved] names and the page shows; any other name is left out. */
        fun icons(saved: List<String>?): Set<IconId> =
            saved.orEmpty().map(::IconId).filterTo(LinkedHashSet()) { IconFamilies.of(it) != null }
    }
}

/**
 * Everything the field app shows, held in memory and in its own prefs file. The style is the
 * code's model with the contract's defaults ([StyleSettings]). [fill] is the value of the fill
 * "One value, every state", `null` for the focused slot's main. The lab-only probes of Header:
 * [secondIcon], where the second icon stands or a mark alone in its place; [avgBar], the average
 * bar above the shape or standing at its right ([HeaderLegend], a proof of concept). Bold main
 * value and Bold second value are the style's ([StyleSettings.mainBold],
 * [StyleSettings.secondBold]).
 * [icons]: what the Icons page shows.
 */
data class FieldAppState(
    val view: ViewSettings = ViewSettings(),
    val style: StyleSettings = StyleSettings(),
    // The panel's switch is the field app's own: Off until flipped, whatever the device says.
    val app: AppSettings = AppSettings(language = null, fieldNamesEnglish = false),
    val clock24h: Boolean = true,
    val slots: List<SlotPick> = listOf(FIRST_SLOT),
    val focus: Int = 0,
    val page: Page = Page.FIELDS,
    val fill: ValueId? = null,
    val secondIcon: SecondIconProbe = SecondIconProbe.FIXED,
    val avgBar: AvgBarProbe = AvgBarProbe.ABOVE,
    val icons: IconsView = IconsView(),
) {
    val focused: SlotPick get() = slots[focus.coerceIn(0, slots.size - 1)]

    /** The board's cell key. */
    val boardCell: String get() = CellChoice.key(view)

    /**
     * The field style the engine gets, with the probe's rules. Header's second value always
     * stands on the right: the engine has no other side, as left alignment is dropped and will
     * not be supported (KE-114).
     */
    fun fieldStyle(): FieldStyle = FieldAssembler.style(style, app).copy(
        secondaryRules = ProbeRules.of(secondIcon),
    )

    fun palette(): PaletteSpec = FieldAssembler.palette(style, view.theme)

    fun palette(theme: Theme): PaletteSpec = FieldAssembler.palette(style, theme)

    /** Data boundaries Off: no cards, nothing between two fields. */
    fun env(): FieldEnv = FieldEnv(cardsOff = !view.boundaries)

    companion object {
        /** The design's first field: heart rate with the average heart rate. */
        val FIRST_SLOT = SlotPick(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)

        /** As many fields as the Karoo has Blends. */
        const val MAX_SLOTS = 10
    }
}

/** Which cell the board shows: the View rows, or a cell key picked by hand. */
object CellChoice {
    /** Cells × Key button icons × Label size, the six keys the three rows give. */
    fun key(view: ViewSettings): String = view.cell ?: rowsKey(view)

    fun rowsKey(view: ViewSettings): String {
        val five = view.rows == PageRows.FIVE
        val base = when {
            view.keyIcons && five -> "238x126"
            view.keyIcons -> "238x148"
            five -> "238x142"
            else -> "238x168"
        }
        return if (five && view.large) base + "L" else base
    }
}

/**
 * The rider's rules with the field app's probe of Header's second icon: [SecondIconProbe.FIXED],
 * one place per cell (the rider's rules today); [SecondIconProbe.MODIFIER], on the value, for a
 * mark drawn alone. One rules object each, so the engine's caches keep working.
 */
object ProbeRules {
    private val onValue: SecondaryRules = object : SecondaryRules by SecondaryRules.CURRENT {
        override val secondIconPlace: SecondIconPlace = SecondIconPlace.ON_VALUE
    }

    fun of(probe: SecondIconProbe): SecondaryRules = when (probe) {
        SecondIconProbe.FIXED -> SecondaryRules.CURRENT
        SecondIconProbe.MODIFIER -> onValue
    }
}
