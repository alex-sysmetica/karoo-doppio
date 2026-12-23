package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.engine.EngineDims
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * One finger on the screen: a tap, a sideways drag of the chip strip, or a drag and a fling of
 * the page. It decides which one a touch is, and what each animation frame of it moves.
 *
 * Plain Kotlin, so a JVM test reaches it (KE-163): [ShellHost] hands it the touches in px and is
 * its [Port] to the page, the clock and the fling. [slop]: how far a finger goes before it is no
 * tap, the system's own. [slowestFling]: from this speed on, in px a second, a page let go flies.
 */
internal class Finger(
    private val port: Port,
    private val slop: Int,
    private val slowestFling: Int,
) {
    /** What the finger sees of the page, and what it does to it. */
    interface Port {
        /** The page scroll on screen now: [goal], or on the way there. */
        val shown: Int

        /** The page scroll of the frame. */
        val goal: Int

        /** A tap at [x], [y]. */
        fun press(x: Int, y: Int)

        /** The strip that stood at [start] moves by [by] px in all, as the finger did. */
        fun dragStrip(start: Int, by: Int)

        /** The page moves by [dy] px, as the finger did. Whether it went along. */
        fun dragPage(dy: Int): Boolean

        /** Calls [onFrame] at the next animation frame, once. */
        fun askFrame()

        /** Forgets [askFrame]. */
        fun dropFrame()

        /** Starts a fling from [from] at [velocity] px a second. */
        fun fling(from: Int, velocity: Int)

        /** Where the fling is now; `null` once it is over. */
        fun flung(): Int?

        /** Ends the fling. */
        fun stopFling()
    }

    /** The finger is down, and nothing has ended its touch. */
    private var live = false
    private var downX = 0f
    private var downY = 0f

    /** It may still be a tap. */
    private var tap = false

    /**
     * The strip's scroll when the finger went down in the chip band, so that it drags the strip
     * and never the page; else `null`.
     */
    private var strip: Int? = null
    private var stripMoved = false

    /** The finger's movement along the strip, and the last one sent. */
    private var stripWanted = 0
    private var stripSent = 0
    private var pageMoved = false
    private var flinging = false

    /** The y the page drag is measured from: the slop is not jumped over. */
    private var origin = 0f

    /** Where the drag has the content, and how much of it was sent, in px from [origin]. */
    private var wanted = 0
    private var sent = 0

    /** The finger goes down at [x], [y]; in the chip band [strip] is the strip's scroll now. */
    fun down(x: Float, y: Float, strip: Int?) {
        val caught = flinging
        letGo()
        live = true
        downX = x
        downY = y
        // A finger that stops a fling only stops it.
        tap = !caught
        this.strip = strip
        stripSent = 0
    }

    fun move(x: Float, y: Float) {
        if (!live) return
        val dx = x - downX
        val dy = y - downY
        if (strip != null) {
            if (abs(dx) >= EngineDims.DRAG_SLOP) stripMoved = true
            if (stripMoved || abs(dy) > slop) tap = false
            stripWanted = dx.roundToInt()
            if (stripMoved) askFrame()
            return
        }
        if (abs(dx) > slop || abs(dy) > slop) tap = false
        if (!pageMoved && abs(dy) > slop) {
            pageMoved = true
            origin = downY + slop * sign(dy)
            // A page still easing is caught where it is: the rest of its way is taken back.
            sent = port.shown - port.goal
        }
        if (pageMoved) {
            wanted = (y - origin).roundToInt()
            askFrame()
        }
    }

    /** The finger leaves at [x], [y], its last movement. [velocity]: its speed down the page. */
    fun up(x: Float, y: Float, velocity: () -> Int) {
        move(x, y)
        if (!live) return
        if (tap) {
            letGo()
            port.press(downX.toInt(), downY.toInt())
            return
        }
        if (stripMoved) dragStrip()
        if (!pageMoved) return letGo()
        live = false
        pageMoved = false
        val speed = velocity()
        if (abs(speed) >= slowestFling) {
            flinging = true
            port.fling(wanted, speed)
        }
    }

    /** Ends the drag and the fling. The rest of this touch does nothing. */
    fun letGo() {
        port.dropFrame()
        port.stopFling()
        live = false
        tap = false
        flinging = false
        pageMoved = false
        stripMoved = false
    }

    /** One animation frame: one event with the movement since the last one. */
    fun onFrame() {
        if (stripMoved) return dragStrip()
        if (flinging) {
            val at = port.flung()
            if (at == null) flinging = false else wanted = at
        }
        val dy = wanted - sent
        sent = wanted
        val moved = dy == 0 || port.dragPage(dy)
        // The end of the page: there is nothing left to fling.
        if (!moved) flinging = false
        if (flinging) askFrame()
    }

    private fun askFrame() {
        port.dropFrame()
        port.askFrame()
    }

    private fun dragStrip() {
        val start = strip ?: return
        if (stripWanted == stripSent) return
        stripSent = stripWanted
        port.dragStrip(start, stripWanted)
    }
}
