package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.BoldLook
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.SecondIconPlace
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.Why

/** The rows of a Karoo data page the board's cell comes from. */
enum class PageRows { FOUR, FIVE }

/** The field app's pages. */
enum class Page { FIELDS, SIZES, SAVE }

/** A state of a slot's main value. [CAUSE] takes one of the nine causes of no data. */
enum class MainState { LIVE, DATA_STOPS, NEVER_HAD_ONE, CAUSE, UNSET }

/** A state of a slot's second value. */
enum class SecondState { LIVE, DATA_STOPS, NEVER_HAD_ONE }

/** A step of Bold main value or Bold second value: Off, +1, +2, +3. */
enum class BoldStep(val step: Int) { OFF(0), PLUS_1(1), PLUS_2(2), PLUS_3(3) }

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
 * Everything the field app shows, held in memory and in its own prefs file. The style is the
 * code's model with the contract's defaults ([StyleSettings]). [fill] is the value of the fill
 * "One value, every state", `null` for the focused slot's main. The lab-only probes of Header:
 * [secondIcon], where the second icon stands or a mark alone in its place.
 *
 * [mainBold] and [secondBold] are Bold main value and Bold second value. They are the field
 * app's own until the style holds them. [boldLook] is the lab's choice of how bold is laid out
 * where more than one way is still on trial; it starts as the rider's rules lay it out.
 */
data class FieldAppState(
    val view: ViewSettings = ViewSettings(),
    val style: StyleSettings = StyleSettings(),
    val app: AppSettings = AppSettings(language = null),
    val clock24h: Boolean = true,
    val slots: List<SlotPick> = listOf(FIRST_SLOT),
    val focus: Int = 0,
    val page: Page = Page.FIELDS,
    val fill: ValueId? = null,
    val secondIcon: SecondIconProbe = SecondIconProbe.FIXED,
    val mainBold: BoldStep = BoldStep.OFF,
    val secondBold: BoldStep = BoldStep.OFF,
    val boldLook: BoldLook = SecondaryRules.CURRENT.boldLook,
) {
    val focused: SlotPick get() = slots[focus.coerceIn(0, slots.size - 1)]

    /** The board's cell key. */
    val boardCell: String get() = CellChoice.key(view)

    /**
     * The field style the engine gets, with the bold steps and the probes' rules. Header's second
     * value always stands on the right: the Left side is dropped (owner, 2026-12-07: "let's drop
     * left alignment of title, we won't support it").
     */
    fun fieldStyle(): FieldStyle = FieldAssembler.style(style, app).copy(
        side = Side.RIGHT,
        secondaryRules = ProbeRules.of(secondIcon, boldLook),
        mainBold = mainBold.step,
        secondBold = secondBold.step,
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
 * mark drawn alone. A [BoldLook] other than the rider's rules' own is laid over either.
 *
 * One rules object for each probe and look, kept once made, so the engine's caches keep
 * working: the fits and Baseline's Same for all are keyed on the rules object. With the rider's
 * look and the Fixed place, the rules are the rider's own.
 */
object ProbeRules {
    private val onValue: SecondaryRules = object : SecondaryRules by SecondaryRules.CURRENT {
        override val secondIconPlace: SecondIconPlace = SecondIconPlace.ON_VALUE
    }

    private val looks = HashMap<Pair<SecondIconProbe, BoldLook>, SecondaryRules>()

    fun of(
        probe: SecondIconProbe,
        look: BoldLook = SecondaryRules.CURRENT.boldLook,
    ): SecondaryRules {
        val icon = when (probe) {
            SecondIconProbe.FIXED -> SecondaryRules.CURRENT
            SecondIconProbe.MODIFIER -> onValue
        }
        if (look == icon.boldLook) return icon
        return synchronized(looks) {
            looks.getOrPut(probe to look) {
                object : SecondaryRules by icon {
                    override val boldLook: BoldLook = look
                }
            }
        }
    }
}
