package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Announcement
import com.alex.karoo.doppio.ui.Arrange
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.KitTexts
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.ceil
import kotlin.math.max

// Hand-made inputs of the engine's rule tests: a route, an announcement, the kit's words, a
// context over a small store, and a frame builder. No fixture.

/** A test route: a screen by name. */
data class Place(val name: String) : Destination

/** A test announcement. */
data class Note(val text: String) : Announcement

/** The kit's words, fixed: the pill words as a reader sees them, the rest marked by name. */
object FixedTexts : KitTexts {
    override fun pill(word: PillWord): String = when (word) {
        PillWord.OPEN -> "Open"
        PillWord.SELECT -> "Select"
        PillWord.FILTER -> "Filter"
        PillWord.TURN_ON -> "Turn on"
        PillWord.TURN_OFF -> "Turn off"
        PillWord.SHOW_ALL -> "Show all"
        PillWord.COLLAPSE -> "Collapse"
        PillWord.EXPAND -> "Expand"
        PillWord.CLEAR -> "Clear"
        PillWord.DELETE -> "Delete"
        PillWord.SETUP -> "Setup"
        PillWord.HOME -> "Home"
        PillWord.CHANGE -> "Change"
    }

    override val back: String = "Back"
    override val backSpoken: String = "Back"
    override val on: String = "On"
    override val off: String = "Off"
    override val selected: String = "selected"
    override val stateOn: String = "on"
    override val stateOff: String = "off"
    override val expanded: String = "expanded"
    override val collapsed: String = "collapsed"
    override val shownAlone: String = "shown alone"
    override val showAllCategories: String = "Show all categories"
    override fun positionOption(k: Int, n: Int): String = "option $k of $n"
    override fun positionOptionIn(k: Int, n: Int, group: String): String =
        "option $k of $n in $group"
    override fun positionOptionGroup(k: Int, n: Int, group: String): String =
        "option $k of $n, $group"
    override fun positionLanguage(k: Int, n: Int): String = "language $k of $n"
    override fun positionColour(k: Int, n: Int): String = "colour $k of $n"
    override fun positionCategory(k: Int, n: Int): String = "category $k of $n"
    override fun pageOf(group: String, k: Int, n: Int): String = "$group, page $k of $n"
    override fun versionOf(name: String): String = "Version $name"
    override fun joinComma(a: String, b: String): String = "$a, $b"
    override fun joinPeriod(a: String, b: String): String = "$a. $b"
    override fun upper(text: String): String = text.uppercase()
    override fun titleSpoken(title: String): String = title
}

/** Every character 10 px wide. The engine measures nothing; a context must carry one. */
object TenPx : TextMeasure {
    override fun width(text: String, style: TextStyle): Double = text.length * 10.0
}

/** The records a press writes and every build reads: the two switches, flags, the presses. */
class Store {
    var arrows = false
    var words = false
    val flags = mutableSetOf<String>()

    /** The stops pressed, in order. */
    val pressed = mutableListOf<String>()
}

/**
 * The test context of one entry. It reads the store when it is made, as an app's context holds
 * the records of its moment: so a switch a press flips shows only in a context made after it.
 */
class TestCtx(val place: Place, val view: ViewState, val root: Boolean, val store: Store) : UiCtx {
    override val screen: String = place.name
    override val measure: TextMeasure = TenPx
    override val texts: KitTexts = FixedTexts
    override val topButtonArrows: Boolean = store.arrows
    override val buttonText: Boolean = store.words
}

/** A plain element: a box a stop sits on, or one that only takes room. */
data class Box(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * Builds one hand-made frame in the context [ctx]. Elements are 432 px wide boxes at x 24 unless
 * said otherwise; a stop sits on a box of its own id. A chip sits at its strip x less the
 * context's strip scroll, as the host draws it. The content height is the screens' rule:
 * `max(800, lowest element + TAIL)` over the elements that are not fixed.
 */
class FrameBuilder(private val id: String, val ctx: TestCtx) {
    private val elements = mutableListOf<Element>()
    private val stops = mutableListOf<Stop<TestCtx>>()
    private val touch = mutableListOf<TouchTarget<TestCtx>>()
    var start: String? = null
    var topInset: Int? = null
    var hasBar = false
    var centreStart = false
    var wholeStart = false
    var showsRing = true
    var blursEdges = false
    var endStop: String? = null
    var contentHeight: Int? = null
    var onBack: ((TestCtx) -> Outcome)? = null
    var arrange: Arrange<TestCtx>? = null

    /** An element that is no stop. */
    fun box(id: String, y: Double, h: Double = 60.0, fixed: Boolean = false) {
        elements += Box(ElementId(id), RectPx(24.0, y, 432.0, h), fixed)
    }

    /** A stop on a box of its own. Its press, unless given, notes itself and returns nothing. */
    fun stop(
        id: String,
        y: Double,
        h: Double = 60.0,
        pill: PillWord? = PillWord.OPEN,
        up: String? = null,
        down: String? = null,
        fixed: Boolean = false,
        isNext: Boolean = false,
        press: (TestCtx) -> Outcome? = { it.store.pressed += id; null },
    ) {
        box(id, y, h, fixed)
        stops += Stop(
            StopId(id), ElementId(id), up?.let(::StopId), down?.let(::StopId), inStrip = false,
            isNext = isNext, pill = pill, spoken = Spoken(id, null, SpokenRole.BUTTON),
            press = press,
        )
    }

    /** The Skip pill of a first-run page: a fixed stop at the top right. */
    fun skip(press: (TestCtx) -> Outcome? = { it.store.pressed += "skip"; null }) {
        elements += SkipPill(
            ElementId("skip"), RectPx(318.0, 10.0, 150.0, 52.0), fixed = true, word = "Skip",
        )
        stops += Stop(
            StopId("skip"), ElementId("skip"), pill = PillWord.HOME,
            spoken = Spoken("skip", null, SpokenRole.BUTTON), press = press,
        )
    }

    /** The static Next pill: a fixed stop by the bottom-right key, last in the focus order. */
    fun next(press: (TestCtx) -> Outcome? = { it.store.pressed += "next"; null }) =
        stop("next", y = 683.0, h = 100.0, pill = null, fixed = true, isNext = true, press = press)

    /** A chip of the strip, 66 px wide unless said otherwise, at [stripX] in the strip. */
    fun chip(
        id: String,
        stripX: Int,
        w: Double = 66.0,
        up: String? = null,
        pill: PillWord = PillWord.FILTER,
        press: (TestCtx) -> Outcome? = { it.store.pressed += id; null },
    ) {
        val x = stripX - ctx.view.stripScroll.toDouble()
        elements += Chip(
            ElementId(id), RectPx(x, 70.0, w, 66.0), fixed = true, slot = null,
            isClear = false, picked = false, stripX = stripX,
        )
        stops += Stop(
            StopId(id), ElementId(id), up = up?.let(::StopId), inStrip = true, pill = pill,
            spoken = Spoken(id, null, SpokenRole.BUTTON), press = press,
        )
    }

    /**
     * A segmented control: a box 76 px high whose [n] options are stops `<id>-<k>` on the box,
     * option `k` as part `k`. Each option sits [Dims.SEG_INSET] inside the box. With [start] the
     * box is a stop as a whole too, [id], its options inside it: ● on it goes to option [start].
     */
    fun segmented(id: String, y: Double, n: Int, start: Int? = null) {
        val room = 432.0 - 2 * Dims.SEG_INSET - Dims.SEG_GAP * (n - 1)
        elements += Segmented(
            ElementId(id), RectPx(24.0, y, 432.0, 76.0), options = List(n) { "o$it" },
            selected = 0, widths = List(n) { room / n },
        )
        if (start != null) {
            stops += Stop(
                StopId(id), ElementId(id), pill = PillWord.CHANGE,
                spoken = Spoken(id, null, SpokenRole.BUTTON),
                press = { Outcome(focus = StopId("$id-$start")) },
            )
        }
        repeat(n) { k ->
            val stop = "$id-$k"
            stops += Stop(
                StopId(stop), ElementId(id), within = start?.let { StopId(id) },
                pill = PillWord.SELECT,
                spoken = Spoken(stop, null, SpokenRole.OPTION),
                press = { it.store.pressed += stop; null },
            )
        }
    }

    /**
     * A switch whose [n] options are boxes of their own, one under the other, 80 px apart: the
     * whole on a group round them, [id], the options `<id>-<k>` inside it. ● on the whole goes to
     * option [start].
     */
    fun group(id: String, y: Double, n: Int, start: Int) {
        elements += OptionGroup(ElementId(id), RectPx(12.0, y, 456.0, 80.0 * n - 20))
        stops += Stop(
            StopId(id), ElementId(id), pill = PillWord.CHANGE,
            spoken = Spoken(id, null, SpokenRole.BUTTON),
            press = { Outcome(focus = StopId("$id-$start")) },
        )
        repeat(n) { k ->
            stop("$id-$k", y + 80 * k, pill = PillWord.SELECT)
            stops[stops.lastIndex] = stops.last().copy(within = StopId(id))
        }
    }

    /** A touch-only target on a box of its own. */
    fun target(id: String, y: Double, press: (TestCtx) -> Outcome?) {
        box(id, y)
        touch += TouchTarget(ElementId(id), press)
    }

    /** A stop whose element the frame does not hold: a frame error. */
    fun strayStop(id: String) {
        stops += Stop(
            StopId(id), ElementId("nowhere"), pill = null,
            spoken = Spoken(id, null, SpokenRole.BUTTON), press = { null },
        )
    }

    fun frame(): ScreenFrame<TestCtx> {
        val lowest = elements.filterNot { it.fixed }.maxOfOrNull { it.rect.y + it.rect.h } ?: 0.0
        return ScreenFrame(
            id = id,
            elements = elements.toList(),
            stops = stops.toList(),
            start = (start ?: stops.firstOrNull { !it.isNext }?.id?.id)?.let(::StopId),
            contentHeight = contentHeight ?: max(800, ceil(lowest).toInt() + EngineDims.TAIL),
            topInset = topInset,
            hasBar = hasBar,
            onBack = onBack,
            touch = touch.toList(),
            centreStart = centreStart,
            wholeStart = wholeStart,
            showsRing = showsRing,
            blursEdges = blursEdges,
            endStop = endStop?.let(::StopId),
            arrange = arrange,
        )
    }
}

/**
 * An engine over hand-made screens, with its state between events. Every context the engine asks
 * for is noted in [built], with the root flag it was asked with; every screen it builds, in
 * [builds].
 */
class Rig(private val screens: Map<String, FrameBuilder.() -> Unit>) {
    constructor(vararg screens: Pair<String, FrameBuilder.() -> Unit>) : this(screens.toMap())

    val store = Store()
    val built = mutableListOf<Pair<String, Boolean>>()

    /** The screens the last event built, by name. */
    val builds = mutableListOf<String>()
    private val engine = ShellEngine<TestCtx> { route ->
        val name = (route as Place).name
        Screen { ctx ->
            builds += name
            FrameBuilder(name, ctx).apply(screens.getValue(name)).frame()
        }
    }
    var state = ShellState(emptyList())
    lateinit var last: Reduced<TestCtx>

    /** A stack of fresh entries on [places], the last on top. */
    fun open(vararg places: String, ring: Boolean = false): Rig = also {
        state = ShellState(places.map { Entry(Place(it)) }, ring)
    }

    /** The top entry changed by [change]. */
    fun top(change: (Entry) -> Entry): Rig = also {
        state = state.copy(stack = state.stack.dropLast(1) + change(state.stack.last()))
    }

    /**
     * Runs [event]; [shown] is the screen on display, as the app gives it for the events of
     * [ShellEngine.readsShown].
     */
    fun send(event: ShellEvent, shown: ScreenFrame<TestCtx>? = null): Reduced<TestCtx> {
        built.clear()
        builds.clear()
        last = engine.reduce(state, event, ::ctx, shown)
        state = last.state
        return last
    }

    fun press(vararg keys: Key): Reduced<TestCtx> {
        keys.forEach { send(ShellEvent.Press(it)) }
        return last
    }

    val top: Entry get() = state.stack.last()
    val screen: String get() = (top.route as Place).name
    val focus: String? get() = last.frame.focus?.id
    val pill: PillWord? get() = last.frame.pill?.word

    /** The element [id] of the last frame. */
    fun element(id: String): Element = last.frame.screen.elements.single { it.id.id == id }

    private fun ctx(entry: Entry, root: Boolean): TestCtx {
        val place = entry.route as Place
        built += place.name to root
        return TestCtx(place, entry.view, root, store)
    }
}

private val NO_PRESS: (TestCtx) -> Outcome? = { null }
private val NO_BACK: (TestCtx) -> Outcome = { Outcome() }
private val NO_MOVE: (TestCtx, Int, Int) -> Outcome? = { _, _, _ -> null }

/** [frame] with the lambdas of its screen made one: two builds never share them. */
fun comparable(frame: ShellFrame<TestCtx>): ShellFrame<TestCtx> = frame.copy(
    screen = frame.screen.copy(
        stops = frame.screen.stops.map { it.copy(press = NO_PRESS) },
        onBack = frame.screen.onBack?.let { NO_BACK },
        touch = frame.screen.touch.map { it.copy(press = NO_PRESS) },
        arrange = frame.screen.arrange?.copy(press = NO_MOVE),
    ),
)
