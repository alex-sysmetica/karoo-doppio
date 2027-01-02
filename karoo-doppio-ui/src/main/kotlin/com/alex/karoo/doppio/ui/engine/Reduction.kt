package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Announcement
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.motion.PillBar
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One `reduce`: a working copy of the state, changed by one event, then turned into a [Reduced].
 * Made for one call and dropped after it, so no context outlives the call.
 *
 * Every page is built through [ctx] with the entry it shows and whether that entry is the bottom
 * of the stack it is built in. A press runs with the context of the page it is on; every page
 * after it is built again, so an edit the press made through its context is in the next build.
 *
 * [shown] is the screen on display, for a drag, ▲ and ▼ (see [ShellEngine.readsShown]).
 */
internal class Reduction<C : UiCtx>(
    private val screens: ScreenRegistry<C>,
    private val ctx: (entry: Entry, root: Boolean) -> C,
    state: ShellState,
    private val shown: ScreenFrame<C>?,
) {
    private val stack = state.stack.toMutableList()
    private var ring = state.ring
    private var said: Announcement? = null

    /** Set by an outcome that leaves the app: the state before that outcome. */
    private var left: ShellState? = null

    /** The page the frame that follows may show as it is ([keep]). */
    private var kept: Kept<C>? = null

    /** How far [anchor] moved the scroll of the page the frame shows. */
    private var anchored = 0

    init {
        require(stack.isNotEmpty()) { "The stack holds no entry" }
    }

    private var top: Entry
        get() = stack.last()
        set(value) {
            stack[stack.lastIndex] = value
        }

    fun reduce(event: ShellEvent): Reduced<C> {
        when (event) {
            is ShellEvent.Press -> press(event.key)
            ShellEvent.TapPill -> press(Key.SELECT)
            is ShellEvent.Tap -> tap(event.stop)
            ShellEvent.TapBack -> tapBack()
            is ShellEvent.TapTarget -> tapTarget(event.element) { it.touch }
            is ShellEvent.Hold -> tapTarget(event.element) { it.holds }
            is ShellEvent.Swipe -> swipe(event.next)
            is ShellEvent.Arrange -> arrange(event.from, event.to)
            is ShellEvent.StripDrag -> stripDrag(event.start, event.dx)
            is ShellEvent.PageDrag -> pageDrag(event.dy)
            ShellEvent.Refresh -> Unit
        }
        return result()
    }

    /**
     * One key. ▲ ▼ press no stop and run no outcome: they change the ring, the focus, the page
     * scroll, the strip scroll, `moved` and `dragged`, and of these a screen builds from the strip
     * scroll alone, at which its chips sit. So they read the screen on display when the app gives
     * it, and the frame that follows shows that same page unless they moved the strip (KE-115).
     */
    private fun press(key: Key) {
        if (key != Key.UP && key != Key.DOWN) return press(build(), key)
        val page = shownPage() ?: build()
        keep(page)
        press(page, key)
    }

    /**
     * One key on [page], in the order of the checks of one key press.
     *
     * While the ring is hidden the rider sees no focus, only the pill beside ●. So on a page with
     * a static Next ● presses it, wherever the focus is, and the focus stays there: ▲ and ▼
     * still start on it, also after ◀ (rule 9, KE-158). On any other page ● shows the ring.
     */
    private fun press(page: Page<C>, key: Key) {
        if (key == Key.BACK) { // rules 28, 30, 10
            if (!comesOut(page) && !letsGo(page)) back(page)
            return
        }
        if (page.order.isEmpty()) { // rule 11
            if (key != Key.SELECT) scrollBy(page, key, EngineDims.STEP_PAGE)
            return
        }
        val focus = checkNotNull(resolve(page)) // rule 3
        if (!page.frame.showsRing) { // rule 25
            if (key == Key.SELECT) {
                select(page, focus)
            } else {
                scrollBy(page, key, EngineDims.STEP_PAGE)
            }
            return
        }
        if (key == Key.SELECT && !ring) { // rule 9, before rule 27: Next is always in sight
            page.staticNext?.let { return select(page, it) }
        }
        if (top.dragged) { // rule 27
            if (!page.onScreen(focus, top.scroll)) return land(page, focus, key)
            top = top.copy(dragged = false)
        }
        if (key != Key.SELECT) top = top.copy(moved = true) // rule 20
        when {
            key == Key.SELECT && !ring -> { // rule 9
                ring = true
                keepWhole(page, focus)
            }
            key == Key.SELECT -> select(page, focus)
            !ring -> { // rule 8
                ring = true
                keepWhole(page, focus)
            }
            else -> {
                val next = page.next(focus, key) // rules 2, 4
                if (next != null) {
                    top = top.copy(focus = next.id)
                    keepWhole(page, next) // rules 13, 14
                } else if (focus.within == null) { // rule 28: no scroll inside a switch
                    if (key == Key.UP && top.scroll == 0 && page.staticNext != null) {
                        hideRing() // rule 30
                    } else {
                        scrollBy(page, key, EngineDims.STEP_STOPS) // rule 12
                    }
                }
            }
        }
    }

    /**
     * ▲, ▼ or ● after a finger drag, while the rider does not see all of [focus] (rule 27, KE-115).
     * The key lands the focus, with the ring, where the rider sees it, and presses nothing:
     * - on the first stop in the focus order that scrolls and shows whole ([Page.onScreen]);
     * - with none, on a stop that scrolls and is cut on the key's side ([Page.cutAt]): ▲ the
     *   first, ▼ the last, ● the last cut on either side;
     * - with none, ▼ on a page past its end, which it cannot scroll on, on the last stop that
     *   scrolls (KE-163);
     * - with none, ▲ ▼ scroll on by [EngineDims.STEP_STOPS] and `dragged` stays, and ● shows
     *   the ring on the focus.
     *
     * The stop it lands on is kept whole: one that shows whole moves by the band's margin at
     * most, 16 px at the top or 19 px over the pills, but for the first and the last of a page
     * with blurred edges, which show its top and its end ([Page.focusScroll]). ▲ ▼ set `moved`
     * (rule 20). It is never an option inside a switch, but the whole switch (rule 28).
     */
    private fun land(page: Page<C>, focus: Stop<C>, key: Key) {
        if (key != Key.SELECT) top = top.copy(moved = true)
        val scrolling = page.order.filter { it.within == null && !page.element(it).fixed }
        val target = scrolling.firstOrNull { page.onScreen(it, top.scroll) }
            ?: scrolling.filter { page.cutAt(it, top.scroll, key) }
                .let { if (key == Key.UP) it.firstOrNull() else it.lastOrNull() }
            ?: scrolling.lastOrNull().takeIf { key == Key.DOWN && top.scroll > page.maxScroll }
        when {
            target != null -> {
                ring = true
                top = top.copy(focus = target.id)
                keepWhole(page, target)
            }
            key == Key.SELECT -> {
                ring = true
                keepWhole(page, focus)
            }
            else -> scrollBy(page, key, EngineDims.STEP_STOPS)
        }
    }

    /**
     * Whether ▲ ▼ ● would land (rule 27): a finger dragged the page and the rider does not see
     * all of [focus]. Then the contextual pill hides, as its tap would not press [focus], and
     * the tabs stay ▲ ▼, as with the ring hidden.
     */
    private fun lands(page: Page<C>, focus: Stop<C>): Boolean =
        top.dragged && !page.onScreen(focus, top.scroll)

    /**
     * ● on [stop]: it presses it. The ring shows from then on, except after a pill's press (the
     * static Next, Skip): the Karoo never focuses its own pills, so the page a pill opens starts
     * without the ring until ▲ or ▼ (rule 26, KE-107).
     */
    private fun select(page: Page<C>, stop: Stop<C>) {
        ring = !(stop.isNext || PillBar.isPill(page.element(stop)))
        run(page, stop)
    }

    /**
     * Presses [stop] of [page] and does what it asks. A press that asks for no place on the page
     * leaves the stop where the rider pressed it ([anchor]).
     */
    private fun run(page: Page<C>, stop: Stop<C>) {
        val outcome = stop.press(page.ctx)
        if (outcome == null || outcome.staysPut) anchor(page, stop)
        outcome?.let(::apply)
        picked(stop)
    }

    /** Whether an outcome says nothing about the page, the place on it or the stack. */
    private val Outcome.staysPut: Boolean get() = copy(say = null) == Outcome()

    /**
     * Rule 29 (KE-223): a press may put something on the page over the [stop] it was made on, or
     * take it away, as the first setting of a field's own style does. The page then scrolls by as
     * much, so the stop stays under the finger and under the ring. It may stand past its end for
     * that, as after a fold (KE-163), but never over its top. A stop that scrolls with nothing, a
     * pill or a chip, needs none of it, and one that went has no place.
     *
     * The page built here is the one the frame that follows shows ([keep]).
     */
    private fun anchor(page: Page<C>, stop: Stop<C>) {
        if (page.element(stop).fixed) return
        val now = build().also(::keep)
        val same = now.order.firstOrNull { it.id == stop.id } ?: return
        val by = (now.rectOf(same).y - page.rectOf(stop).y).roundToInt()
        val scroll = max(0, top.scroll + by)
        anchored = scroll - top.scroll
        top = top.copy(scroll = scroll)
    }

    /** The pick of an option inside a switch comes back out to the whole switch (rule 28). */
    private fun picked(stop: Stop<C>) {
        if (stop.within != null && top.focus == stop.id) top = top.copy(focus = stop.within)
    }

    /**
     * ◀ inside a switch, while the ring shows there, only comes out to the whole switch: nothing
     * is picked and the page stays (rule 28). Whether it did. It runs no press, so the frame
     * that follows shows [page].
     */
    private fun comesOut(page: Page<C>): Boolean {
        val option = page.order.firstOrNull { it.id == top.focus } ?: return false
        val whole = page.order.firstOrNull { it.id == option.within } ?: return false
        if (!ring || lands(page, option)) return false
        keep(page)
        top = top.copy(focus = whole.id)
        keepWhole(page, whole)
        return true
    }

    /**
     * ◀ on a page with a static Next, while the ring is on a whole switch, only hides the ring
     * (rule 30, KE-214). ● goes into a switch and a pick comes back out to it, so without this the
     * way on is ▼ through every stop down to Next. With the ring hidden ● is Next again (rule 9).
     * The page and the focus stay, so ▲ ▼ go on from there, and the next ◀ leaves the page. A
     * switch that the rider does not see all of, since a finger dragged the page, is as one
     * without the ring ([lands]). Whether it did. It runs no press, so the frame that follows
     * shows [page].
     *
     * ▲ past the first stop does the same beside a static Next, on a page at its top: there is
     * nothing above to go to ([press]).
     */
    private fun letsGo(page: Page<C>): Boolean {
        if (!ring || page.staticNext == null) return false
        val whole = resolve(page) ?: return false
        if (page.order.none { it.within == whole.id } || lands(page, whole)) return false
        keep(page)
        hideRing()
        return true
    }

    /** A tap on a stop: hide the ring, focus the stop, press it (rule 7). */
    private fun tap(id: StopId) {
        val page = build()
        val stop = page.order.firstOrNull { it.id == id } ?: return
        hideRing()
        top = top.copy(focus = stop.id, dragged = false)
        run(page, stop)
    }

    /** A tap on the back pill: hide the ring, then ◀ (rules 7, 10, 28). */
    private fun tapBack() {
        val page = build()
        val out = comesOut(page)
        hideRing()
        if (!out) back(page)
    }

    /** A finger went sideways: hide the ring, keep the focus, show the next or the one before. */
    private fun swipe(next: Boolean) {
        val page = build()
        val swipe = page.frame.swipe ?: return
        hideRing()
        (if (next) swipe.next else swipe.previous)?.invoke(page.ctx)?.let(::apply)
    }

    /** A finger has put a part elsewhere: hide the ring, keep the focus, run the page's press. */
    private fun arrange(from: Int, to: Int) {
        val page = build()
        val arrange = page.frame.arrange ?: return
        hideRing()
        arrange.press(page.ctx, from, to)?.let(::apply)
    }

    /**
     * A tap on a touch-only target, or a finger held on one: hide the ring, keep the focus, run its
     * press (rule 7).
     */
    private fun tapTarget(element: ElementId, of: (ScreenFrame<C>) -> List<TouchTarget<C>>) {
        val page = build()
        val target = of(page.frame).firstOrNull { it.element == element } ?: return
        hideRing()
        target.press(page.ctx)?.let(::apply)
    }

    /**
     * The strip scrolls to [start] less the finger's movement, clamped (rule 23). The strip's
     * length is read from the screen on display when the app gives it, else from one build. The
     * chips sit at the strip scroll, so the frame that follows builds the page again only when
     * the strip moved; else it shows the page read (KE-115).
     */
    private fun stripDrag(start: Int, dx: Int) {
        val page = shownPage() ?: build()
        keep(page)
        if (page.hasStrip) {
            top = top.copy(view = top.view.copy(stripScroll = page.clampStrip(start - dx)))
        }
    }

    /**
     * The page scrolls against the finger's movement, clamped ([Page.clampMove]: a page that
     * stands past its end goes back with the finger only); a drag that moves it sets
     * `dragged` (rule 27). A drag changes the scroll and `dragged` alone, and no screen builds
     * from them, so the page it scrolls is the screen on display when the app gives it, else
     * one build; the frame that follows shows that same page.
     */
    private fun pageDrag(dy: Int) {
        val page = shownPage() ?: build()
        keep(page)
        val scroll = page.clampMove(top.scroll - dy, from = top.scroll)
        if (scroll != top.scroll) top = top.copy(scroll = scroll, dragged = true) // rule 27
    }

    /** [shown] with a fresh context of the top entry, when it is that entry's screen. */
    private fun shownPage(): Page<C>? {
        val frame = shown ?: return null
        val context = ctx(top, stack.size == 1)
        return if (frame.id == context.screen) Page(context, frame) else null
    }

    /** ◀ at once: the frame's own back action, else pop one entry, else leave (rule 10). */
    private fun back(page: Page<C>) {
        apply(
            page.frame.onBack?.invoke(page.ctx)
                ?: if (stack.size == 1) Outcome(leave = true) else Outcome(pop = 1),
        )
    }

    /**
     * An outcome, in its order: focus, scroll and view on the current entry, then drop, go, pop,
     * reset, leave, the view of the entry a pop comes back to, then say. The ring and the `moved`
     * of an entry that stays are not touched (rule 6). A focus it sets is kept whole (rule 13),
     * within a page the press made shorter too; a scroll it sets is clamped, and so is the scroll
     * of an entry a pop comes back to: what was done above it may have made its page shorter
     * (KE-176). It may have moved the focus there as well, as a colour of a field's own does: while
     * the ring shows, the focus is kept whole on the way back too (KE-223).
     *
     * The press has run, so the page built here to place them, or by [go], is the one the frame
     * that follows shows, unless the rest of the outcome changes what it is built from ([keep]).
     */
    private fun apply(outcome: Outcome) {
        val before = ShellState(stack.toList(), ring)
        outcome.focus?.let { top = top.copy(focus = it) }
        outcome.scroll?.let { top = top.copy(scroll = it, dragged = false) }
        outcome.view?.let { top = top.copy(view = it) }
        val here = if (outcome.focus != null || outcome.scroll != null || outcome.view != null) {
            build().also(::keep)
        } else {
            null
        }
        if (here != null && outcome.scroll != null) {
            top = top.copy(scroll = here.clampPage(top.scroll))
        }
        if (here != null && outcome.view != null) {
            val strip = here.clampStrip(top.view.stripScroll)
            top = top.copy(view = top.view.copy(stripScroll = strip))
        }
        val current = top

        outcome.drop?.let { drop -> stack.removeAll { drop(it.route) } }
        outcome.go?.let(::go)
        repeat(outcome.pop) { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
        outcome.reset?.let {
            stack.clear()
            stack += Entry(it)
        }
        if (outcome.leave) left = before
        if (left == null && stack.size < before.stack.size && outcome.pop > 0) {
            outcome.under?.let { top = top.copy(view = it) }
            val page = build().also(::keep)
            top = top.copy(scroll = page.clampPage(top.scroll))
            if (ring && page.frame.showsRing) resolve(page)?.let { keepWhole(page, it) }
        }
        check(left != null || stack.isNotEmpty()) { "An outcome emptied the stack" }

        if (here != null && outcome.focus != null && left == null && stack.last() === current) {
            here.order.firstOrNull { it.id == outcome.focus }
                ?.let { keepWhole(here, it, from = here.clampPage(top.scroll)) }
        }
        said = outcome.say
    }

    /**
     * A fresh entry on top; a `centreStart` frame opens centred (rules 3, 24), a `wholeStart` one
     * with its start stop whole.
     */
    private fun go(route: Destination) {
        stack += Entry(route)
        val page = build().also(::keep)
        val scroll = when {
            page.frame.centreStart -> page.centred()
            page.frame.wholeStart -> page.whole()
            else -> null
        }
        if (scroll != null) top = top.copy(scroll = scroll)
    }

    /**
     * The focus of the top entry (rule 3): its stop while the frame has it, else the start stop,
     * else the first stop. Written back into the entry; `moved` stays.
     */
    private fun resolve(page: Page<C>): Stop<C>? {
        val stop = page.order.firstOrNull { it.id == top.focus }
            ?: page.order.firstOrNull { it.id == page.frame.start }
            ?: page.order.firstOrNull()
        if (top.focus != stop?.id) top = top.copy(focus = stop?.id)
        return stop
    }

    /**
     * Keep [stop] whole (rules 13, 14): a chip scrolls the strip, a fixed element nothing, any
     * other stop the page, by its own rect (a segmented option's, not its box's), as a move
     * [from] a page scroll ([Page.focusScroll]). The focus is placed, so `dragged` is cleared
     * (rule 27).
     */
    private fun keepWhole(page: Page<C>, stop: Stop<C>, from: Int = top.scroll) {
        val element = page.element(stop)
        when {
            element is Chip -> top = top.copy(
                view = top.view.copy(stripScroll = page.stripFor(element, top.view.stripScroll)),
            )
            element.fixed -> Unit
            else -> top = top.copy(scroll = page.focusScroll(stop, from))
        }
        top = top.copy(dragged = false)
    }

    private fun scrollBy(page: Page<C>, key: Key, px: Int) {
        val to = top.scroll + if (key == Key.DOWN) px else -px
        top = top.copy(scroll = page.clampMove(to, from = top.scroll))
    }

    /** A tap hides the ring and clears `moved` on every entry, before its press runs (rule 7). */
    private fun hideRing() {
        ring = false
        stack.replaceAll { it.copy(moved = false) }
    }

    /**
     * Keeps [page], built from the top entry as it is now, so that the frame that follows shows
     * it instead of building it again (KE-115, KE-163). Never a page a press may still run on
     * after this: the press may edit what it is built from.
     */
    private fun keep(page: Page<C>) {
        kept = Kept(page, top, root = stack.size == 1)
    }

    /**
     * The kept page while the top entry still builds the same: the same route and view, and the
     * same place in the stack. Not once the chip strip moved, or the entry is off the top.
     */
    private fun keptPage(): Page<C>? = kept?.takeIf {
        it.entry.route == top.route && it.entry.view == top.view && it.root == (stack.size == 1)
    }?.page

    private fun build(): Page<C> {
        val context = ctx(top, stack.size == 1)
        return Page(context, screens.screen(top.route).build(context))
    }

    /**
     * The new state and its frame: the page the event kept, else the top entry built again, its
     * focus resolved, the tabs and the pill read from the context of that page. After a leave,
     * the state before it.
     */
    private fun result(): Reduced<C> {
        left?.let {
            stack.clear()
            stack += it.stack
            ring = it.ring
        }
        val page = keptPage() ?: build()
        val focus = resolve(page)
        val context = page.ctx
        val ringShown = ring && page.frame.showsRing // rule 25
        val lands = focus != null && lands(page, focus) // rule 27
        // Rule 20; no pill while ● would land elsewhere (rule 27).
        val pill = focus?.takeIf { ringShown && top.moved && !it.isNext && !lands }?.pill
        val frame = ShellFrame(
            screen = page.frame,
            focus = focus?.id,
            ring = ringShown,
            scroll = top.scroll,
            stripScroll = top.view.stripScroll,
            tabs = if (context.topButtonArrows) {
                page.tabs(focus, ringShown && !lands, top.scroll)
            } else {
                null
            },
            pill = pill?.let { pillOf(it, context) }, // rule 21
            anchored = anchored, // rule 29
        )
        val effects = listOfNotNull(said?.let(Effect::Say), Effect.Leave.takeIf { left != null })
        return Reduced(ShellState(stack.toList(), ring), frame, effects)
    }

    /** A page with what it was built from: its [entry], and whether that was the [root]. */
    private class Kept<C>(val page: Page<C>, val entry: Entry, val root: Boolean)
}
