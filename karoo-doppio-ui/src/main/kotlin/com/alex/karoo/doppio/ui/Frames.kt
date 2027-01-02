package com.alex.karoo.doppio.ui

import com.alex.karoo.doppio.ui.engine.PillSpec
import com.alex.karoo.doppio.ui.kit.Dims

// Screens and frames: what a screen builds from the app's context C, and what the engine hands
// the host. C is the app's own build context; the kit reads it only through UiCtx.

/** One screen: a pure function of its context. No state of its own, no Android type, no clock. */
fun interface Screen<C> {
    fun build(ctx: C): ScreenFrame<C>
}

/** The app's map of screens. The engine asks it for the screen of an entry's route. */
fun interface ScreenRegistry<C> {
    fun screen(route: Destination): Screen<C>
}

/**
 * The only part of an app's context the kit reads. The bound of the engine's `C`.
 *
 * [topButtonArrows] and [buttonText] are the app's own settings: the kit reads no system
 * setting. Neither decides whether a pill shows, and neither changes a spoken text. An app
 * without such settings answers with constants.
 */
interface UiCtx {
    /** The id of the screen being built: [ScreenFrame.id]. */
    val screen: String
    val measure: TextMeasure
    val texts: KitTexts

    /**
     * The app's Top button arrows switch: the two tabs by the top buttons show. It decides
     * [ShellFrame.tabs] and nothing else.
     */
    val topButtonArrows: Boolean

    /**
     * The app's Text on buttons switch: the pills draw their word under the mark. It decides
     * [Pill.showWord] and [PillSpec.showWord] and nothing else.
     */
    val buttonText: Boolean
}

/**
 * What a screen returns: elements with pixel rects, and the key stops in focus order.
 *
 * [id] is the screen's id, [UiCtx.screen]. In [stops] the list order is the focus order, and the
 * static Next stop comes last. [start] has the focus on a fresh entry; `null` on a screen without
 * stops. [contentHeight] is at least the screen height. [topInset] replaces the title bar's height
 * where the engine keeps the focused element whole; [hasBar]: the screen has a title bar.
 * [onBack] is the screen's own ◀ action; `null` pops, or leaves on a one-entry stack. [touch]
 * holds the touch-only targets. [centreStart] opens the page with the start stop about halfway
 * down, read on a `go` to this frame only; [wholeStart] opens it no further down than the start stop
 * needs to be whole on the screen, so what is over it stays in sight. [showsRing] `false`: the page never shows the focus
 * ring, as the Karoo's own pages whose only stops are pills (rule 25). [onGrey]: the page lies
 * on the light grey the Karoo has under the white cards of its own lists (KE-146).
 * [blursEdges]: the page scrolls under a blur at the top of the screen, down to `Dims.HEAD_H`, and
 * at its foot, from `Dims.FOOT_Y`; what stays in place there lies over it (KE-205). There the
 * focus on the first stop that scrolls shows the page from its top, and from [endStop] on, by
 * default the last stop that scrolls, down to its end. [touch]: what a tap presses beside the
 * stops, also around the stops of one element. [holds]: what a finger does that is held; elsewhere
 * a held finger is a tap when it leaves. [swipe]: what a finger does that goes sideways.
 * [arrange]: the element whose parts a held finger lifts and puts elsewhere (KE-242).
 */
data class ScreenFrame<C>(
    val id: String,
    val elements: List<Element>,
    val stops: List<Stop<C>>,
    val start: StopId?,
    val contentHeight: Int,
    val topInset: Int?,
    val hasBar: Boolean,
    val onBack: ((C) -> Outcome)?,
    val touch: List<TouchTarget<C>> = emptyList(),
    val centreStart: Boolean = false,
    val wholeStart: Boolean = false,
    val showsRing: Boolean = true,
    val onGrey: Boolean = false,
    val blursEdges: Boolean = false,
    val endStop: StopId? = null,
    val holds: List<TouchTarget<C>> = emptyList(),
    val swipe: Swipe<C>? = null,
    val arrange: Arrange<C>? = null,
)

/**
 * Whether the page at [y] on the screen, scrolled by [scroll], is under so much blur that it
 * cannot be read ([ScreenFrame.blursEdges]): a tap there means nothing on the page. The head is
 * there once the page has scrolled; the foot always is, and its upper half can still be read.
 */
fun ScreenFrame<*>.hidesAt(y: Int, scroll: Int): Boolean =
    blursEdges && (scroll > 0 && y < Dims.HEAD_H || y >= Dims.FOOT_BLIND_Y)

/** The part of a stop that sits on its element as a whole, with other stops inside it. */
const val WHOLE = -1

/**
 * Which part of its element the stop [stop] sits on: [WHOLE] when other stops are inside it
 * ([Stop.within]), else its index among this frame's other stops on the same element, in focus
 * order. An element with one stop has one part, 0. A [Segmented]'s option `k` is part `k`, so its
 * option stops come in option order. Throws when the frame has no such stop.
 */
fun <C> ScreenFrame<C>.partOf(stop: StopId): Int {
    val element = requireNotNull(stops.firstOrNull { it.id == stop }) {
        "Frame $id has no stop ${stop.id}"
    }.element
    val here = stops.filter { it.element == element }
    return partsOf(here, wholes())[here.indexOfFirst { it.id == stop }]
}

/** The stops of this frame that have others inside them ([Stop.within]). */
fun ScreenFrame<*>.wholes(): Set<StopId> = stops.mapNotNullTo(HashSet()) { it.within }

/**
 * The part of each of [stops], the stops of one element in focus order ([partOf]), in a frame
 * with these [wholes].
 */
fun partsOf(stops: List<Stop<*>>, wholes: Set<StopId>): List<Int> {
    var part = 0
    return stops.map { if (it.id in wholes) WHOLE else part++ }
}

/**
 * A page that shows one of several things, in [element]: a finger that goes left brings the [next],
 * one that goes right the [previous]; `null` where there is none.
 */
data class Swipe<C>(
    val element: ElementId,
    val next: ((C) -> Outcome?)?,
    val previous: ((C) -> Outcome?)?,
)

/**
 * A page with parts in a row, in [element], whose order the rider changes: a finger that is held on
 * one lifts it and carries it sideways. Once it was let go at another place, [press] gets the one
 * it was lifted from and the one it was put at, both from 0. No key does this, so the page or one
 * it opens has a stop that does the same.
 */
data class Arrange<C>(
    val element: ElementId,
    val press: (C, from: Int, to: Int) -> Outcome?,
)

/**
 * A touch-only target: an element a tap presses that is no key stop. Never in the focus order,
 * never the start, no pill. Its element keeps its own [Element.spoken]. An element with stops on
 * its parts may be one too: a tap beside the parts then means the target.
 */
data class TouchTarget<C>(val element: ElementId, val press: (C) -> Outcome?)

/**
 * One key stop: the element it sits on, its links, its pill word, its spoken text and what ●
 * does.
 *
 * An explicit [up] or [down] link wins over the list order. [inStrip]: the stop is a chip of the
 * strip. [isNext]: the static Next pill. [within]: the stop this one is inside, on the same
 * element or on the [OptionGroup] round this one's own: an option of a switch that is one stop as
 * a whole (rule 28). ▲ ▼ reach it only after ●
 * on that stop, whose [press] answers with the option to start on ([Outcome.focus]); a finger
 * reaches it always. [pill] `null` hides the action pill. [spoken] speaks for
 * the stop's element, whose own [Element.spoken] stays `null`. [press] runs on ● and on a tap,
 * with the context of the entry; it returns `null` to stay. It is a lambda, so two equal stops
 * are not `==`.
 */
data class Stop<C>(
    val id: StopId,
    val element: ElementId,
    val up: StopId? = null,
    val down: StopId? = null,
    val inStrip: Boolean = false,
    val isNext: Boolean = false,
    val within: StopId? = null,
    val pill: PillWord?,
    val spoken: Spoken,
    val press: (C) -> Outcome?,
)

/**
 * The spoken text of a stop, or of an element that is no stop's element. Read in this order:
 * label, state, role, then the formatted [position].
 */
data class Spoken(
    val label: String,
    val state: String?,
    val role: SpokenRole,
    val position: String? = null,
)

/** The kind of control a screen reader announces. */
enum class SpokenRole { BUTTON, SWITCH, OPTION, HEADING, IMAGE, TEXT }

/**
 * The things ● can do on a focused stop, each with its mark. ✓ only confirms a choice;
 * a chip filters, a switch draws itself as it will be, Change goes inside a row of options.
 */
enum class PillWord(val mark: MarkId) {
    OPEN(MarkIds.CHEVRON),
    SELECT(MarkIds.TICK),
    FILTER(MarkIds.FILTER),
    TURN_ON(MarkIds.SWITCH_ON),
    TURN_OFF(MarkIds.SWITCH_OFF),
    SHOW_ALL(MarkIds.FILTER_OFF),
    COLLAPSE(MarkIds.COLLAPSE),
    EXPAND(MarkIds.EXPAND),
    CLEAR(MarkIds.CLEAR),
    DELETE(MarkIds.BIN),
    SETUP(MarkIds.SETUP),
    HOME(MarkIds.HOME),
    CHANGE(MarkIds.CHANGE),
}

/**
 * The place of an element in device px on the 480 × 800 screen. For an element that scrolls,
 * [y] is a page position; for a fixed one, a screen position. `Double`: computed sizes are not
 * whole numbers.
 */
data class RectPx(val x: Double, val y: Double, val w: Double, val h: Double)

/** The width of one line of text in a [TextStyle], in px. It never breaks lines. */
interface TextMeasure {
    fun width(text: String, style: TextStyle): Double
}

/** The result of one `reduce`: the new state, the frame to show, the effects to run in order. */
data class Reduced<C>(val state: ShellState, val frame: ShellFrame<C>, val effects: List<Effect>)

/** What the engine cannot do itself. The app's controller runs it. */
sealed interface Effect {
    /** Turn the announcement into text and announce it. */
    data class Say(val said: Announcement) : Effect

    /** Close the app. */
    data object Leave : Effect
}

/**
 * One moment of the UI, complete: the screen's frame, the focused stop, the ring flag, the page
 * scroll, the strip scroll, the tabs and the contextual pill. [tabs] `null`: the app's Top button
 * arrows is off ([UiCtx.topButtonArrows]). [pill] `null`: no contextual pill. The static Next
 * pill and the back pill are elements of [screen] and depend on neither; while [pill] is set on
 * a page with a static Next pill, the host draws the contextual pill in its place.
 *
 * [anchored]: by how much of [scroll] the page followed a stop that its own press moved. The page
 * goes there at once, with its new content: eased, the stop would be seen to slide away and back.
 */
data class ShellFrame<C>(
    val screen: ScreenFrame<C>,
    val focus: StopId?,
    val ring: Boolean,
    val scroll: Int,
    val stripScroll: Int,
    val tabs: Tabs?,
    val pill: PillSpec?,
    val anchored: Int = 0,
)

/** What the two top buttons do now: the mark by ▲ and the mark by ▼. */
data class Tabs(val up: TabMark, val down: TabMark)

/** One tab's mark: an arrow, a sideways arrow inside a strip, or idle. */
enum class TabMark { UP, DOWN, LEFT, RIGHT, IDLE }
