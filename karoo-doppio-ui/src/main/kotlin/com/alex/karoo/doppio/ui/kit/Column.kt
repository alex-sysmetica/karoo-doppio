package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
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

    /** Where the focus starts to show the end of the page ([ScreenFrame.endStop]). */
    var endStop: StopId? = null

    private val placed = mutableListOf<Element>()
    private val keyStops = mutableListOf<Stop<C>>()
    private val touchOnly = mutableListOf<TouchTarget<C>>()
    private val held = mutableListOf<TouchTarget<C>>()

    /** The elements so far, in the order they were added. */
    val elements: List<Element> get() = placed

    /** The stops so far, in the order they were added. */
    val stops: List<Stop<C>> get() = keyStops

    /** The touch-only targets so far. */
    val targets: List<TouchTarget<C>> get() = touchOnly

    /**
     * Adds [e] at the column's y, with its own x, width and height, and moves the column down by
     * its height and [gapAfter]. Returns the element as placed. Its lead or inner element moves
     * with it ([Element.at]): a maker places that in the element's rect as made (KE-69).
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

    /** Adds what a held finger does on an element. */
    fun hold(t: TouchTarget<C>) {
        held += t
    }

    /** The bottom of the lowest element that scrolls; 0 without one. */
    val bottom: Double
        get() = placed.filterNot { it.fixed }.maxOfOrNull { it.rect.y + it.rect.h } ?: 0.0

    /**
     * The page scrolls: content down to [bottom] and the tail under it are higher than the
     * screen, so it ends lower than [Dims.BOTTOM].
     */
    fun scrolls(bottom: Double = this.bottom): Boolean = contentHeight(bottom) > Dims.SCREEN_H

    /**
     * Gives every body text and small text ([GROWING]) and every numbered step that scrolls the
     * room its lines take, at the text's own pitch ([Text.pitchPx], [Heights.stepText]), where
     * its rect is lower, top first. Each element that scrolls and starts below its top moves
     * down as much, an inner element with its container, and so does the column's [y]. Texts
     * side by side, at one top, grow each by its own lines and move what is below them once, by
     * the most one of them grows. A box keeps its design height while its lines fit. Run again, it
     * changes nothing. [frame] runs it.
     */
    fun growBody() {
        val rows = placed.indices
            .filter { placed[it].let { e -> !e.fixed && e.textHeight() != null } }
            .groupBy { placed[it].rect.y }
            .toSortedMap()
            .values
        rows.forEach { row ->
            // The texts of one row keep a common top: whatever moved one moved all of them.
            val top = placed[row.first()].rect.y
            val d = row.maxOf { i -> placed[i].let { (it.textHeight() ?: it.rect.h) - it.rect.h } }
            if (d <= 0) return@forEach
            row.forEach { i ->
                val e = placed[i]
                placed[i] = e.at(e.rect.copy(h = e.textHeight() ?: e.rect.h))
            }
            placed.indices.forEach { j ->
                val other = placed[j]
                if (!other.fixed && other.rect.y > top) placed[j] = other.shifted(d)
            }
            if (top < y) y += d
        }
    }

    /**
     * The frame of the page: its id is [UiCtx.screen]; the static Next stop goes last; body texts
     * and steps grow first ([growBody]); the content height is the screen's height, or [bottom]
     * plus the tail under it, whichever is more; the page has a bar when a [TitleBar] is among
     * the elements. [bottom]: by default the lowest element that scrolls.
     */
    fun frame(
        start: StopId? = this.start,
        onBack: ((C) -> Outcome)? = null,
        topInset: Int? = null,
        centreStart: Boolean = false,
        bottom: Double? = null,
        showsRing: Boolean = true,
        blursEdges: Boolean = false,
    ): ScreenFrame<C> {
        growBody()
        val order = keyStops.filterNot { it.isNext } + keyStops.filter { it.isNext }
        return ScreenFrame(
            id = ui.screen,
            elements = placed.toList(),
            stops = order,
            start = start ?: order.firstOrNull()?.id,
            contentHeight = contentHeight(bottom ?: this.bottom),
            topInset = topInset,
            hasBar = placed.any { it is TitleBar },
            onBack = onBack,
            touch = touchOnly.toList(),
            centreStart = centreStart,
            showsRing = showsRing,
            blursEdges = blursEdges,
            endStop = endStop,
            holds = held.toList(),
        )
    }

    private fun contentHeight(bottom: Double): Int =
        max(Dims.SCREEN_H, ceil(bottom + EngineDims.TAIL).toInt())

    companion object {
        /** A rect of height [h] in the column, x 24 and 432 wide unless given; [add] sets its y. */
        fun rect(
            h: Double,
            x: Double = Dims.COL_X.toDouble(),
            w: Double = Dims.COL_W.toDouble(),
        ): RectPx = RectPx(x, 0.0, w, h)

        /** A rect of height [h] for a card of a list on grey ([Dims.LIST_GAP]). */
        fun listRect(h: Double): RectPx =
            rect(h, x = Dims.LIST_GAP.toDouble(), w = Dims.LIST_W.toDouble())
    }
}

/**
 * The styles whose texts take the room of their lines: body text, and the small lines of intros,
 * notes and footers, which the design drew in boxes for one size of them.
 */
private val GROWING = setOf(TextStyle.BODY, TextStyle.SMALL)

/** The room the lines of a growing text or a numbered step take; `null` for any other element. */
private fun Element.textHeight(): Double? = when {
    this is Text && style in GROWING -> max(rect.h, ceil(pitchPx * lines.size))
    this is Step -> max(rect.h, Heights.stepText(lines.size))
    else -> null
}

/** The element [dy] px lower, with the inner element it carries ([Element.at], KE-69). */
private fun Element.shifted(dy: Double): Element = at(rect.copy(y = rect.y + dy))
