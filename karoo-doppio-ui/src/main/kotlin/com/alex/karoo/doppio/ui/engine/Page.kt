package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.partOf
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One frame the engine built, with the context it was built in, and what the rules read from it:
 * the focus order, the elements by id, the largest page and strip scrolls. Lives for one `reduce`
 * only.
 *
 * Throws when a stop sits on an element the frame does not hold: a frame error, named by the
 * screen id and the stop id.
 */
internal class Page<C>(val ctx: C, val frame: ScreenFrame<C>) {
    /** The focus order: the frame's stops, the static Next stop last (rule 2). */
    val order: List<Stop<C>> =
        frame.stops.filterNot { it.isNext } + frame.stops.filter { it.isNext }

    /** The static Next stop, on a frame that has one: what ● presses while the ring is hidden. */
    val staticNext: Stop<C>? = order.lastOrNull()?.takeIf { it.isNext }

    private val elements: Map<ElementId, Element> = frame.elements.associateBy { it.id }

    init {
        frame.stops.forEach { stop ->
            check(stop.element in elements) {
                "Frame ${frame.id}: the stop ${stop.id.id} sits on ${stop.element.id}, " +
                    "which is not among its elements"
            }
        }
    }

    /** The chips of the frame's strip: the ✕ chip included. */
    private val chips: List<Chip> = frame.elements.filterIsInstance<Chip>()

    /** Whether the frame has a chip strip at all. */
    val hasStrip: Boolean get() = chips.isNotEmpty()

    /** The largest page scroll: the content height less the screen. */
    val maxScroll: Int = max(0, frame.contentHeight - Dims.SCREEN_H)

    /**
     * The largest strip scroll, derived from the chips: the right end of the last chip less
     * [EngineDims.STRIP_RIGHT]. No element carries it.
     */
    val maxStrip: Int =
        chips.maxOfOrNull { it.stripX + it.rect.w }?.let(ChipStrip::maxScroll) ?: 0

    /** The element a stop sits on. */
    fun element(stop: Stop<C>): Element = elements.getValue(stop.element)

    /**
     * The rect of [stop] itself: its element's, except for an option of a [Segmented], which
     * sits at its own [Segmented.optionRect], inside the box.
     */
    fun rectOf(stop: Stop<C>): RectPx {
        val element = element(stop)
        val part = if (element is Segmented) frame.partOf(stop.id) else WHOLE
        return if (element is Segmented && part != WHOLE) element.optionRect(part) else element.rect
    }

    /** [scroll] within 0 … [maxScroll]. */
    fun clampPage(scroll: Int): Int = scroll.coerceIn(0, maxScroll)

    /**
     * The scroll [to] a finger or a key moves the page to from [from], clamped. A page that got
     * shorter may stand past its end, as after a fold of its last section. Then it goes no
     * further, and back only as far as this move: not the whole way to its end at once (KE-163).
     */
    fun clampMove(to: Int, from: Int): Int = to.coerceIn(0, max(maxScroll, from))

    /** [scroll] within 0 … [maxStrip]. */
    fun clampStrip(scroll: Int): Int = scroll.coerceIn(0, maxStrip)

    /**
     * The next stop from [from] towards [key] (▲ or ▼): the stop its link names when that stop
     * exists, else its neighbour in the focus order, else none. No wrap-around (rules 2, 4, 16).
     * The stops inside a switch are neighbours of each other only, and no stop outside it has
     * one as its neighbour (rule 28).
     */
    fun next(from: Stop<C>, key: Key): Stop<C>? {
        val link = if (key == Key.UP) from.up else from.down
        link?.let { id -> order.firstOrNull { it.id == id } }?.let { return it }
        val level = order.filter { it.within == from.within }
        val at = level.indexOfFirst { it === from }
        if (at < 0) return null
        return level.getOrNull(if (key == Key.UP) at - 1 else at + 1)
    }

    /**
     * The page scroll that keeps [rect] whole (rule 13): its top not above the top limit, its
     * bottom not below `Dims.BOTTOM`, then clamped as a move from [scroll] ([clampMove]). Whole
     * px, a half rounded up.
     */
    fun scrollFor(rect: RectPx, scroll: Int): Int {
        val limit = topLimit() + EngineDims.FOCUS_MARGIN
        var to = scroll.toDouble()
        if (rect.y - to < limit) to = rect.y - limit
        if (rect.y + rect.h - to > Dims.BOTTOM) to = rect.y + rect.h - Dims.BOTTOM
        return clampMove(to.roundToInt(), scroll)
    }

    /**
     * The page scroll for the focus on [stop], from [scroll]: the one that keeps it whole
     * ([scrollFor]). On a page with blurred edges ([ScreenFrame.blursEdges]) the first stop that
     * scrolls shows the page from its top, and one from [ScreenFrame.endStop] on down to its
     * end: what stands over and under the stops, a heading or a help text, is no stop itself, so
     * the keys would leave it in the blur (KE-205). Only while the stop itself stays whole there.
     */
    fun focusScroll(stop: Stop<C>, scroll: Int): Int {
        val rect = rectOf(stop)
        val kept = scrollFor(rect, scroll)
        if (!frame.blursEdges) return kept
        val scrolling = order.filter { it.within == null && !element(it).fixed }
        val at = scrolling.indexOfFirst { it.id == (stop.within ?: stop.id) }
        val end = scrolling.indexOfFirst { it.id == frame.endStop }
            .takeIf { it >= 0 } ?: scrolling.lastIndex
        val to = when {
            at == 0 -> 0
            at >= end -> maxScroll
            else -> return kept
        }
        return if (scrollFor(rect, to) == to) to else kept
    }

    /**
     * Whether the rider sees all of [stop] at [scroll] (rule 27): a fixed element always, any
     * other stop from the top limit, without its margin, down to the pills' top `Dims.PILL_Y`.
     * Looser than the band of [scrollFor], which keeps a focus 16 px under the top limit and
     * 19 px over the pills.
     */
    fun onScreen(stop: Stop<C>, scroll: Int): Boolean =
        element(stop).fixed || rectOf(stop).let {
            it.y - scroll >= topLimit() && it.y + it.h - scroll <= Dims.PILL_Y
        }

    /**
     * Whether [stop], one that scrolls, shows in part at [scroll], cut on the side [towards]
     * points to (rule 27): [Key.UP] by the top limit, [Key.DOWN] by `Dims.PILL_Y`, any other
     * key by either.
     */
    fun cutAt(stop: Stop<C>, scroll: Int, towards: Key): Boolean {
        val rect = rectOf(stop)
        val top = rect.y - scroll
        val bottom = rect.y + rect.h - scroll
        if (bottom <= topLimit() || top >= Dims.PILL_Y) return false
        val atTop = top < topLimit()
        val atBottom = bottom > Dims.PILL_Y
        return when (towards) {
            Key.UP -> atTop
            Key.DOWN -> atBottom
            else -> atTop || atBottom
        }
    }

    /** The strip scroll that keeps [chip] whole ([ChipStrip.keepWhole]), then clamped. */
    fun stripFor(chip: Chip, strip: Int): Int =
        clampStrip(ChipStrip.keepWhole(chip.stripX, chip.rect.w, strip))

    /**
     * The page scroll a [ScreenFrame.centreStart] frame opens at (rule 24): the start stop's
     * middle halfway between the top limit and `Dims.BOTTOM`, clamped, whole px with a half
     * rounded up. `null` when the start is no stop, or sits on a fixed element or a chip.
     */
    fun centred(): Int? {
        val start = order.firstOrNull { it.id == frame.start } ?: return null
        val element = element(start)
        if (element.fixed || element is Chip) return null
        val rect = rectOf(start)
        val middle = (topLimit() + Dims.BOTTOM) / 2.0
        return clampPage((rect.y + rect.h / 2 - middle).roundToInt())
    }

    /**
     * The page scroll a [ScreenFrame.wholeStart] frame opens at: the least that shows the start
     * stop whole ([scrollFor]). `null` when the start is no stop, or sits on a fixed element.
     */
    fun whole(): Int? = order.firstOrNull { it.id == frame.start }
        ?.takeUnless { element(it).fixed }?.let { scrollFor(rectOf(it), scroll = 0) }

    /**
     * What the two top buttons do now (rule 19). While the ring is hidden they stay ▲ ▼, except
     * on a frame without stops. Then, from [focus]: a sideways arrow while the next stop that way
     * is in the same strip, ▼ for ▲ on a chip whose next stop up is out of the strip, idle when
     * there is no stop that way and nothing left to scroll. Inside a switch a sideways arrow
     * each, or ▲ ▼ where its options stand one under the other, idle at its ends: there the
     * buttons never scroll (rule 28).
     */
    fun tabs(focus: Stop<C>?, ring: Boolean, scroll: Int): Tabs {
        if (!ring && order.isNotEmpty()) return Tabs(TabMark.UP, TabMark.DOWN)
        fun towards(key: Key) = focus?.let { next(it, key) }
        val inside = focus?.within != null
        fun can(key: Key) = towards(key) != null ||
            !inside && if (key == Key.UP) scroll > 0 else scroll < maxScroll
        fun beside(key: Key) =
            inside && towards(key)?.let { rectOf(it).y == rectOf(focus).y } == true
        val inStrip = focus?.inStrip == true
        val up = when {
            !can(Key.UP) -> TabMark.IDLE
            beside(Key.UP) -> TabMark.LEFT
            inStrip && towards(Key.UP)?.inStrip == true -> TabMark.LEFT
            inStrip && towards(Key.UP) != null -> TabMark.DOWN
            else -> TabMark.UP
        }
        val down = when {
            !can(Key.DOWN) -> TabMark.IDLE
            beside(Key.DOWN) -> TabMark.RIGHT
            inStrip && towards(Key.DOWN)?.inStrip == true -> TabMark.RIGHT
            else -> TabMark.DOWN
        }
        return Tabs(up, down)
    }

    /** The top limit before the margin: the frame's inset, else the bar, else the screen's top. */
    private fun topLimit(): Int = frame.topInset ?: if (frame.hasBar) EngineDims.BAR_H else 0
}
