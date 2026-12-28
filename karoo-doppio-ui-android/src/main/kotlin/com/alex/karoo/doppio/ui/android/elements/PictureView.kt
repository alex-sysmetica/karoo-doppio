package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.view.Choreographer
import android.view.Display
import android.view.View
import android.view.ViewTreeObserver
import androidx.core.graphics.withSave
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.android.MotionDriver
import com.alex.karoo.doppio.ui.android.MotionStage
import com.alex.karoo.doppio.ui.android.PictureSlots

/**
 * The view of [Picture]: the picture's still, or a plain box while the app has none.
 *
 * A picture with a motion moves while the element says so and the view is on screen: attached,
 * visible, in the window's bounds by more than a strip ([MotionDriver.seenEnough]), with the
 * screen on. The view asks the display for a frame only then, so a hidden picture draws nothing.
 * Off screen it stays at the frame it is at; a picture that may not move shows frame 0, the still.
 */
class PictureView(context: Context) : ElementView<Picture>(context) {
    private val driver = MotionDriver()
    private val box = RectF()
    private val seen = Rect()
    private var picture: PictureRef? = null
    private var pictures: PictureSlots? = null
    private var radius = 0f
    private var standIn = 0

    private var stage: MotionStage? = null
    private var asked = false
    private var ticking = false
    private var visible = false
    private var screenOn = true

    private val tick = Choreographer.FrameCallback { nanos ->
        ticking = false
        look()
        if (driver.frame(nanos)) {
            if (driver.drawn) invalidate()
            keepTicking()
        }
    }

    /** A scroll brings a picture on screen or takes it off without any other call to this view. */
    private val beforeDraw = ViewTreeObserver.OnPreDrawListener {
        look()
        true
    }

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Picture, deps: UiDeps) {
        speakOrHide(e.spoken)
        if (e.picture != picture || deps.pictures !== pictures) {
            close()
            picture = e.picture
            pictures = deps.pictures
            driver.motion = deps.pictures.motion(e.picture.name)
        }
        radius = e.radius.toFloat()
        standIn = deps.palette.fill
        driver.animated = e.animated
        look()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        screenOn = display?.state != Display.STATE_OFF
        viewTreeObserver.addOnPreDrawListener(beforeDraw)
        look()
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        super.onDetachedFromWindow()
        driver.onScreen = false
        close()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visible = isVisible
        look()
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        screenOn = screenState == View.SCREEN_STATE_ON
        look()
    }

    override fun onDraw(canvas: Canvas) {
        val picture = picture ?: return
        val pictures = pictures ?: return
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        val stage = stage
        if (stage == null || driver.still) {
            pictures.draw(canvas, picture, box, radius, standIn)
            return
        }
        canvas.withSave {
            pictures.clipCorners(this, box, radius)
            scale(box.width() / stage.width, box.height() / stage.height)
            stage.draw(this)
        }
    }

    /**
     * Looks whether the picture is on screen, and starts or stops the motion by it. A strip too
     * small to move opens the parts all the same: it shows the frame the motion is at, so nothing
     * jumps when more of the picture comes in.
     */
    private fun look() {
        if (driver.still) return
        val shown = isAttachedToWindow && visible && screenOn && getGlobalVisibleRect(seen)
        driver.onScreen = shown && MotionDriver.seenEnough(seen.height(), height)
        if (shown && stage == null) open() else if (driver.moving) keepTicking()
    }

    private fun keepTicking() {
        if (ticking) return
        ticking = true
        Choreographer.getInstance().postFrameCallback(tick)
    }

    /**
     * Asks for the motion's parts, once per picture and look. Until they are there the still
     * shows. Parts that come after the look turned are the other look's: they are not taken.
     */
    private fun open() {
        val wanted = picture ?: return
        if (asked) return
        asked = true
        val from = pictures ?: return
        from.open(wanted) { opened ->
            if (asked && wanted == picture && from === pictures) {
                stage = opened
                invalidate()
                if (opened != null) look()
            }
        }
    }

    /** Lets go of the motion's parts; the motion itself keeps its place while they are kept. */
    private fun close() {
        Choreographer.getInstance().removeFrameCallback(tick)
        ticking = false
        stage = null
        asked = false
    }
}
