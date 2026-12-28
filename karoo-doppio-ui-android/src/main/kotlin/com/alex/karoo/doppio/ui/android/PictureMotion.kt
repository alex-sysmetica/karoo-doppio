package com.alex.karoo.doppio.ui.android

import android.graphics.Bitmap
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.PictureRef

/**
 * How one picture moves. The app supplies one per moving picture and registers it with
 * [PictureSlots.register]; `PictureView` drives it through a [MotionDriver].
 *
 * The motion holds where it is: at first frame 0, the still picture, then whatever [advance] made
 * of it. So a picture that was hidden goes on where it was, as long as its stage is kept. When
 * the stage has to be opened again, in another colour for example, the still shows meanwhile, and
 * the motion starts from it ([restart]). One instance serves every view of that picture.
 */
interface PictureMotion {
    /** Goes back to frame 0: its stage is about to be opened, and the still shows. Main thread. */
    fun restart()

    /** Moves on by [seconds]. Main thread. */
    fun advance(seconds: Double)

    /**
     * How many frames a second the picture draws, at most the display's: the view skips the
     * frames in between, so a lower rate also costs less. Read on every frame.
     */
    val framesPerSecond: Int get() = 60

    /**
     * Whether what is open was made for a choice of the app that has changed since: the next view
     * that asks for the picture then gets it opened again, from its still. Main thread.
     */
    val stale: Boolean get() = false

    /**
     * Opens what the motion draws [picture] with, in its colour and version. `null` when a part
     * is missing: the picture then stands still. Runs off the main thread, so it reads nothing
     * that [advance] changes.
     */
    fun open(parts: PictureParts, picture: PictureRef): MotionStage?
}

/** A motion's opened parts, ready to draw. Main thread only. */
interface MotionStage {
    /** The size the stage draws at, in px. A view of another size scales it. */
    val width: Int
    val height: Int

    /** Draws the frame the motion is at. Allocates nothing. */
    fun draw(canvas: Canvas)
}

/**
 * Puts the still of a picture together from parts, where a file for each of its colours and
 * versions would take too much room. The app supplies one per such picture and registers it with
 * [PictureSlots.register].
 */
fun interface PictureMaker {
    /** The still of [picture]; `null` when a part is missing. Main thread. */
    fun make(parts: PictureParts, picture: PictureRef): Bitmap?
}

/** The parts of a picture, found by name among the app's resources, in one look. */
interface PictureParts {
    /** The look the parts are in ([PictureSlots.inLook]); `null`: the plain one. */
    val look: String?

    /** The drawable `pic_<name>` in its own pixels; `null` when it is missing. */
    fun bitmap(name: String): Bitmap?

    /** The text of the raw resource `pic_<name>`; `null` when it is missing. */
    fun text(name: String): String?
}

/**
 * When a picture moves, and how far per frame. It moves only while it is [animated] and
 * [onScreen]; else it stays at the frame it is at, and the time that passes counts for nothing.
 */
class MotionDriver {
    private var last = NONE

    /** The picture's motion; `null`: a still picture. */
    var motion: PictureMotion? = null
        set(value) {
            if (field !== value) last = NONE
            field = value
        }

    /** The element's flag: the picture may move. */
    var animated = false
        set(value) {
            field = value
            if (!moving) last = NONE
        }

    /** The view is attached and [seenEnough], on a screen that is on. */
    var onScreen = false
        set(value) {
            field = value
            if (!moving) last = NONE
        }

    /** Whether the picture moves now: the view asks for a frame only while it does. */
    val moving: Boolean get() = motion != null && animated && onScreen

    /** Whether the picture shows frame 0, its still, wherever the motion is. */
    val still: Boolean get() = motion == null || !animated

    /** When the next frame is due at the motion's rate ([PictureMotion.framesPerSecond]). */
    private var due = NONE

    /** Whether the last [frame] moved the picture on: the view draws only then. */
    var drawn = false
        private set

    /**
     * One display frame at [nanos]. When a frame of the motion's rate is due, moves the motion on
     * by the time since the frame drawn last, at most [LONGEST_STEP], so a dropped frame never
     * makes a jump, and sets [drawn]; between due frames it leaves the picture where it is. The
     * first frame after a pause moves nothing. Returns whether the picture is moving.
     */
    fun frame(nanos: Long): Boolean {
        drawn = false
        if (!moving) return false
        val m = motion ?: return false
        val interval = (1e9 / m.framesPerSecond.coerceIn(1, 60)).toLong()
        if (last != NONE) {
            // A display frame a little early still counts: vsync times jitter.
            if (nanos < due - SLACK) return true
            m.advance(((nanos - last) / 1e9).coerceIn(0.0, LONGEST_STEP))
            due = maxOf(due + interval, nanos - interval / 2)
        } else {
            due = nanos + interval
        }
        last = nanos
        drawn = true
        return true
    }

    companion object {
        /** The longest step of one frame, in seconds. */
        const val LONGEST_STEP = 0.1

        /** The least of a picture's height that must show for it to move, in px. */
        private const val LEAST_SEEN = 24

        /**
         * Whether [seen] px of a picture [height] px high are enough to move it. The strip a page
         * scrolled to its end leaves of its first picture is not: a frame of it costs as much as
         * one of the whole picture.
         */
        fun seenEnough(seen: Int, height: Int): Boolean = seen >= minOf(LEAST_SEEN, height)

        /** How early a display frame may come and still be the due one, in ns. */
        private const val SLACK = 4_000_000L

        /** No frame yet since the last pause. */
        private const val NONE = Long.MIN_VALUE
    }
}
