package com.alex.karoo.doppio.ui

// The ids of the UI kit. The app chooses every id string; the kit only compares them.

/** The id of one key stop. Unique inside one frame. */
@JvmInline value class StopId(val id: String)

/**
 * The id of one [Element]. Unique inside one frame: the host reuses views by id and type.
 * [Stop.element] names the element a stop sits on.
 */
@JvmInline value class ElementId(val id: String)

/** A small mark, such as the icon of a pill. Drawn from the app's resource `mark_<id>`. */
@JvmInline value class MarkId(val id: String)

/** An icon of the UI by its resource name `ic_<name>`. A missing one draws a neutral stand-in. */
@JvmInline value class IconRef(val name: String)

/**
 * A picture place by its resource name: `pic_<name>`, or first `pic_<name>_<tint>` when [tint]
 * is set. `null` [tint]: an untinted picture. [version]: which one of a picture that comes in
 * several, such as who is on it; `null` for every other. Only a picture the app draws or puts
 * together itself has versions. A data class, because a value class holds one property.
 */
data class PictureRef(
    val name: String,
    val tint: ColourRef? = null,
    val version: String? = null,
)

/** A named colour of a swatch, resolved by the app's `UiPalette.swatch`. */
@JvmInline value class ColourRef(val name: String)

/**
 * Every [MarkId] the kit uses, drawn from the resources `mark_<id>`. The constants are `val`,
 * not `const val`: a value class cannot be `const`.
 */
object MarkIds {
    /** ← the back pill. */
    val BACK = MarkId("back")

    /** → Next and the pills that move on. */
    val NEXT = MarkId("next")

    /** ✓ Select, Got it, the selected tick: only what confirms a choice. */
    val TICK = MarkId("tick")

    /** ✕ the ✕ chip. On no pill. */
    val CLOSE = MarkId("close")

    /** ▽ Filter, on a category chip. */
    val FILTER = MarkId("filter")

    /** ⚙ Setup, on the introduction's Skip: an arrow to two sliders. */
    val SETUP = MarkId("setup")

    /** △ Show all: the filter crossed out. */
    val FILTER_OFF = MarkId("filter_off")

    /** ◑ Turn on: the switch as it will be. */
    val SWITCH_ON = MarkId("switch_on")

    /** ◐ Turn off: the switch as it will be. */
    val SWITCH_OFF = MarkId("switch_off")

    /** 🧹 Clear: a broom sweeps the values out, the field stays. */
    val CLEAR = MarkId("clear")

    /** ⌫ Delete. */
    val BIN = MarkId("bin")

    /** ⌂ Home. */
    val HOME = MarkId("home")

    /**
     * ⇥ the back pill on a root page, where it closes the app and goes back to the Karoo's
     * Extensions: an arrow leaving a door frame.
     */
    val EXIT = MarkId("exit")

    /** A plug out of its socket: the back pill where it ends a connection (KE-238). */
    val UNPLUG = MarkId("unplug")
    val SHARE = MarkId("share")

    /** ⇄ Something that switches by itself: the mark of a [Tag]. */
    val AUTO_SWITCH = MarkId("auto_switch")

    /** A flask: something nobody could try yet, the mark of a [Tag]. */
    val UNTESTED = MarkId("untested")

    /** A peak with its top cut off: numbers that leave something out, the mark of a [Tag]. */
    val TRIMMED = MarkId("trimmed")

    /** A paint roller: something with a look of its own, the mark of a [Tag]. */
    val PAINT = MarkId("paint")

    /** A triangle with an exclamation mark: something needs the rider, the mark of a [Tag]. */
    val WARNING = MarkId("warning")

    /** ‹•› Change: go inside a row of options, where ▲ ▼ move sideways. */
    val CHANGE = MarkId("change")

    /** › Open, the row and card chevron. */
    val CHEVRON = MarkId("chevron")

    /** ▴ Collapse. */
    val COLLAPSE = MarkId("collapse")

    /** ▾ Expand. */
    val EXPAND = MarkId("expand")

    /** ▼ an open section header. */
    val FOLD_OPEN = MarkId("fold_open")

    /** ◀ a folded section header. */
    val FOLD_CLOSED = MarkId("fold_closed")

    /** ▲ the up tab. */
    val TAB_UP = MarkId("tab_up")

    /** ▼ the down tab. */
    val TAB_DOWN = MarkId("tab_down")

    /** ◀ a tab that moves left in a strip. */
    val TAB_LEFT = MarkId("tab_left")

    /** ▶ a tab that moves right in a strip. */
    val TAB_RIGHT = MarkId("tab_right")

    /** • a tab whose key does nothing here. */
    val TAB_IDLE = MarkId("tab_idle")
}
