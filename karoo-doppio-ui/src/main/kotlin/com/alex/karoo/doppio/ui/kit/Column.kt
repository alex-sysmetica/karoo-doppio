package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.engine.EngineDims
import kotlin.math.ceil
import kotlin.math.max

/**
 * A page being built: elements added downwards from [y], and the stops, in focus order. It closes
 * into a [ScreenFrame] with [frame].
 *
 * [add] moves an element to the column's [y] and keeps its own x, width and height; [rect] gives
 * the column's x and width, 24 and 432, for an element that has none of its own. An element with
 * its own x and width, a row at x 0 and 480 wide, passes them to [rect].
 */
class Column<C>(val ui: UiCtx, y: Int) {
    /** Where the next element goes. A block may step it. */
    var y: Double = y.toDouble()

    /** The stop that has focus on a fresh entry; `null`: the first stop. */
    var start: StopId? = null

    private val placed = mutableListOf<Element>()
    private val keyStops = mutableListOf<Stop<C>>()
    private val touchOnly = mutableListOf<TouchTarget<C>>()

    /** The elements so far, in the order they were added. */
    val elements: List<Element> get() = placed

    /** The stops so far, in the order they were added. */
    val stops: List<Stop<C>> get() = keyStops

    /** The touch-only targets so far. */
    val targets: List<TouchTarget<C>> get() = touchOnly

    /**
     * Adds [e] at the column's y, with its own x, width and height, and moves the column down by
     * its height and [gapAfter]. Returns the element as placed.
     */
    fun add(e: Element, gapAfter: Int = 0): Element {
        val at = e.at(e.rect.copy(y = y))
        placed += at
        y += e.rect.h + gapAfter
        return at
    }

    /** Adds [e] where its rect says: a fixed element, or one beside the column. The y stays. */
    fun put(e: Element): Element {
        placed += e
        return e
    }

    /** Adds a key stop, in focus order. */
    fun stop(s: Stop<C>) {
        keyStops += s
    }

    /** Adds a touch-only target. */
    fun touch(t: TouchTarget<C>) {
        touchOnly += t
    }

    /**
     * The frame of the page: its id is [UiCtx.screen]; the static Next stop goes last; the
     * content height is the screen's height, or the lowest element that scrolls plus the tail
     * under it, whichever is more; the page has a bar when a [TitleBar] is among the elements.
     */
    fun frame(
        start: StopId? = this.start,
        onBack: ((C) -> Outcome)? = null,
        topInset: Int? = null,
        centreStart: Boolean = false,
    ): ScreenFrame<C> {
        val order = keyStops.filterNot { it.isNext } + keyStops.filter { it.isNext }
        val lowest = placed.filterNot { it.fixed }.maxOfOrNull { it.rect.y + it.rect.h } ?: 0.0
        return ScreenFrame(
            id = ui.screen,
            elements = placed.toList(),
            stops = order,
            start = start ?: order.firstOrNull()?.id,
            contentHeight = max(Dims.SCREEN_H, ceil(lowest + EngineDims.TAIL).toInt()),
            topInset = topInset,
            hasBar = placed.any { it is TitleBar },
            onBack = onBack,
            touch = touchOnly.toList(),
            centreStart = centreStart,
        )
    }

    companion object {
        /** A rect of height [h] in the column, x 24 and 432 wide unless given; [add] sets its y. */
        fun rect(
            h: Double,
            x: Double = Dims.COL_X.toDouble(),
            w: Double = Dims.COL_W.toDouble(),
        ): RectPx = RectPx(x, 0.0, w, h)
    }
}
