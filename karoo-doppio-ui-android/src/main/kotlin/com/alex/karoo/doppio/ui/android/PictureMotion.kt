package com.alex.karoo.doppio.ui.android

import android.graphics.Bitmap
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.ColourRef

/**
 * How one picture moves. The app supplies one per moving picture and registers it with
 * [PictureSlots.register]; `PictureView` drives it through a [MotionDriver].
 *
 * The motion holds where it is: at first frame 0, the still picture, then whatever [advance] made
 * of it. So a picture that was hidden goes on where it was. One instance serves every view of
 * that picture.
 */
interface PictureMotion {
    /** Moves on by [seconds]. Main thread. */
    fun advance(seconds: Double)

    /**
     * Opens what the motion draws with, in the colour [tint] of a tinted picture. `null` when a
     * part is missing: the picture then stands still. Runs off the main thread, so it reads
     * nothing that [advance] changes.
     */
    fun open(parts: PictureParts, tint: ColourRef?): MotionStage?
}

/** A motion's opened parts, ready to draw. Main thread only. */
interface MotionStage {
    /** The size the stage draws at, in px. A view of another size scales it. */
    val width: Int
    val height: Int

    /** Draws the frame the motion is at. Allocates nothing. */
    fun draw(canvas: Canvas)
}

/** The parts of a moving picture, found by name among the app's resources. */
interface PictureParts {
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

    /** The view is attached and seen, on a screen that is on. */
    var onScreen = false
        set(value) {
            field = value
            if (!moving) last = NONE
        }

    /** Whether the picture moves now: the view asks for a frame only while it does. */
    val moving: Boolean get() = motion != null && animated && onScreen

    /** Whether the picture shows frame 0, its still, wherever the motion is. */
    val still: Boolean get() = motion == null || !animated

    /**
     * One display frame at [nanos]: moves the motion on by the time since the last frame, at most
     * [LONGEST_STEP], so a dropped frame never makes a jump. The first frame after a pause moves
     * nothing. Returns whether the picture is moving.
     */
    fun frame(nanos: Long): Boolean {
        if (!moving) return false
        if (last != NONE) motion?.advance(((nanos - last) / 1e9).coerceIn(0.0, LONGEST_STEP))
        last = nanos
        return true
    }

    companion object {
        /** The longest step of one frame, in seconds. */
        const val LONGEST_STEP = 0.1

        /** No frame yet since the last pause. */
        private const val NONE = Long.MIN_VALUE
    }
}
