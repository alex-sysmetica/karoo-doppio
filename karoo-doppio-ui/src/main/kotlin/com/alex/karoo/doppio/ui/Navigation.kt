package com.alex.karoo.doppio.ui

// The navigator's model: the stack, its entries, the events the engine takes and the outcome of
// a press. Changed only by ShellEngine.reduce.

/**
 * An app's route. The kit keeps it in [Entry.route] and hands it to [ScreenRegistry.screen]; it
 * never reads it. The app casts back where it reads its own routes.
 */
interface Destination

/** An app's announcement as data. The kit carries it from [Outcome.say] to [Effect.Say]. */
interface Announcement

/**
 * The view state of a category picker: the picked category, the folded sections, the sideways
 * scroll of the chip strip in px. [filter] and [folded] hold the app's category ids as strings.
 * A fresh entry starts with no filter, every section open and the strip at 0. [example]: what
 * the page's example shows, on a page where the rider changes it, in the app's own words; `null`
 * as the page opens it. [before]: what the rider had before the first pick on a page that offers
 * it back after a pick (KE-205), in the app's own words; `null` until then. [picked]: the ids of
 * what the rider has marked on a page where several things can be marked and then handled together
 * (KE-238); `null`: the page is as it opens, and a tap opens a thing instead of marking it.
 */
data class ViewState(
    val filter: String? = null,
    val folded: Set<String> = emptySet(),
    val stripScroll: Int = 0,
    val example: String? = null,
    val before: String? = null,
    val picked: Set<String>? = null,
)

/**
 * One entry of the stack: the route, the focused stop, the page scroll in px, the picker's view
 * state, and whether ▲ or ▼ was pressed on it. [focus] `null`: the frame's start stop.
 *
 * [moved]: ▲ or ▼ was pressed on this entry since it was opened and since the last tap on any
 * entry. The contextual action pill shows only while it is true. Written by the engine only; the
 * entry underneath keeps it, so a pop lands with the pill as the rider left it.
 *
 * [dragged]: a finger drag moved the page, and since then no ▲ ▼ ● has come (but a ▲ ▼ that
 * only scrolls on, or a ● that presses Next while the ring is hidden), no tap on a stop, and no
 * outcome that sets the focus or the scroll. While it is true and the rider does not see all of
 * the focus, ▲, ▼ and ● land on a stop the rider sees instead of scrolling back to the focus
 * (rule 27). Written by the engine only.
 */
data class Entry(
    val route: Destination,
    val focus: StopId? = null,
    val scroll: Int = 0,
    val view: ViewState = ViewState(),
    val moved: Boolean = false,
    val dragged: Boolean = false,
)

/** The whole navigator state. [ring] is one flag for the app and carries over between screens. */
data class ShellState(val stack: List<Entry>, val ring: Boolean = false)

/** The only input of the engine. */
sealed interface ShellEvent {
    /** One hardware key-down. */
    data class Press(val key: Key) : ShellEvent

    /** A tap on a stop: hide the ring, focus the stop, press it. */
    data class Tap(val stop: StopId) : ShellEvent

    /** A tap on the action pill: the same as ●. */
    data object TapPill : ShellEvent

    /** A tap on the back pill: the same as ◀. */
    data object TapBack : ShellEvent

    /**
     * A drag on the chip strip. [start]: the strip scroll when the touch went down. [dx]: the
     * finger's whole movement in px since then.
     */
    data class StripDrag(val start: Int, val dx: Int) : ShellEvent

    /** The page moved by a drag or a fling: [dy] is this animation frame's movement in px. */
    data class PageDrag(val dy: Int) : ShellEvent

    /** No input: build the frame again. */
    data object Refresh : ShellEvent

    /** A tap on a touch-only target: hide the ring, keep the focus, run the target's press. */
    data class TapTarget(val element: ElementId) : ShellEvent

    /** A finger was held on an element of [ScreenFrame.holds]: as [TapTarget], its own press. */
    data class Hold(val element: ElementId) : ShellEvent

    /** A finger has moved the content of [ScreenFrame.swipe] away: to the [next], or back. */
    data class Swipe(val next: Boolean) : ShellEvent

    /** A finger has put a part of [ScreenFrame.arrange] that stood at [from] at [to]. */
    data class Arrange(val from: Int, val to: Int) : ShellEvent
}

/** The four hardware keys: ▲ ▼ ● ◀. There is no left or right key. */
enum class Key { UP, DOWN, SELECT, BACK }

/**
 * What a press or a back action asks the navigator to do. The engine applies the fields in this
 * order: [focus], [scroll], [view], [drop], [go], [pop], [reset], [leave], [under], [say].
 *
 * [drop] removes from the stack every entry whose route it matches, before [go]. It is a
 * predicate, because the kit cannot read a [Destination]; so two equal outcomes are not `==`.
 *
 * [under]: with a [pop], the view state of the entry it comes back to: a pick may change what that
 * page is about (KE-242). Nothing when no entry went. [view] is that of the entry the press was
 * made on.
 */
data class Outcome(
    val go: Destination? = null,
    val pop: Int = 0,
    val reset: Destination? = null,
    val leave: Boolean = false,
    val focus: StopId? = null,
    val scroll: Int? = null,
    val view: ViewState? = null,
    val drop: ((Destination) -> Boolean)? = null,
    val say: Announcement? = null,
    val under: ViewState? = null,
)
