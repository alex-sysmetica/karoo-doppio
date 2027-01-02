package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.engine.EngineDims
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * One finger on the screen: a tap, a hold, a part that is lifted and carried elsewhere, a sideways
 * drag of the chip strip or of a page that shows one of several things, or a drag and a fling of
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

        /** The finger rests at [x], [y]. Whether that means something there. */
        fun hold(x: Int, y: Int): Boolean

        /** The finger rests at [x], [y]. Whether it lifts something there, to carry it. */
        fun lift(x: Int, y: Int): Boolean

        /** What was lifted is carried by [dx] px in all. */
        fun carry(dx: Int)

        /** The finger leaves it there, or with [keep] `false` it goes back where it was. */
        fun put(keep: Boolean)

        /** The page shows one of several things, which a finger moves sideways. */
        val swipes: Boolean

        /** That thing is moved by [dx] px in all. */
        fun swipe(dx: Int)

        /** The finger leaves it there, at [velocity] px a second; 0 and 0: it goes back. */
        fun swiped(dx: Int, velocity: Int)

        /** Calls [onHold] once the finger has rested for the system's time, unless forgotten. */
        fun askHold()

        /** Forgets [askHold]. */
        fun dropHold()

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

    /** The finger moves the page's thing sideways, and the x that is measured from. */
    private var swiping = false
    private var side = 0f

    /** The finger carries what it lifted. */
    private var carrying = false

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
        if (tap) port.askHold()
    }

    /**
     * The finger has rested where it went down. It lifts what it can carry from there. Where a hold
     * means something else, the rest of this touch does nothing; where it means nothing, the touch
     * goes on as it was, a tap when it leaves.
     */
    fun onHold() {
        if (!live || !tap) return
        if (port.lift(downX.toInt(), downY.toInt())) {
            tap = false
            carrying = true
        } else if (port.hold(downX.toInt(), downY.toInt())) {
            letGo()
        }
    }

    fun move(x: Float, y: Float) {
        if (!live) return
        val dx = x - downX
        val dy = y - downY
        if (carrying) return port.carry(dx.roundToInt())
        if (strip != null) {
            if (abs(dx) >= EngineDims.DRAG_SLOP) stripMoved = true
            if (stripMoved || abs(dy) > slop) noTap()
            stripWanted = dx.roundToInt()
            if (stripMoved) askFrame()
            return
        }
        if (abs(dx) > slop || abs(dy) > slop) noTap()
        if (!pageMoved && !swiping && port.swipes && abs(dx) > slop && abs(dx) > abs(dy)) {
            swiping = true
            side = downX + slop * sign(dx)
        }
        if (swiping) return port.swipe((x - side).roundToInt())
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

    private fun noTap() {
        tap = false
        port.dropHold()
    }

    /**
     * The finger leaves at [x], [y], its last movement. [velocity]: its speed down the page, and
     * [across]: to the right.
     */
    fun up(x: Float, y: Float, across: () -> Int = { 0 }, velocity: () -> Int) {
        move(x, y)
        if (!live) return
        if (carrying) {
            // Over before what it asks for is done: that may show another page, which lets go.
            carrying = false
            live = false
            return port.put(keep = true)
        }
        if (swiping) {
            swiping = false
            live = false
            return port.swiped((x - side).roundToInt(), across())
        }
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
        port.dropHold()
        port.stopFling()
        live = false
        tap = false
        flinging = false
        pageMoved = false
        stripMoved = false
        if (swiping) port.swiped(0, 0)
        swiping = false
        if (carrying) {
            carrying = false
            port.put(keep = false)
        }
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
