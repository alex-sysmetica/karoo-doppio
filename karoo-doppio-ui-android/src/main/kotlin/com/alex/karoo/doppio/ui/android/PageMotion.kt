package com.alex.karoo.doppio.ui.android

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.animation.PathInterpolator
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.android.elements.DotsView
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * How [ShellHost] moves from one page to another (owner, 2026-12-07, KE-93):
 *
 * - Two first-run pages of one group, both with page dots: the page slides sideways like a pager,
 *   forward to the left, back to the right. The dots stay where they are and their pill stretches
 *   to the next dot ([DotsView][com.alex.karoo.doppio.ui.android.elements.DotsView]); the bottom
 *   pills, which both pages share, stay.
 * - Any other new page: it zooms in from the centre and fades in over the old one, and the bottom
 *   pills slide in from their edges. Back to the page shown before: the page that leaves zooms
 *   out and fades over the one it uncovers, whose pills slide in.
 *
 * The host tells back from forward by the pages it showed: a page that was shown just before the
 * current one is back. A frame of the same page never moves. With the system's animator scale 0
 * nothing moves. Main thread only.
 */
@SuppressLint("ViewConstructor")
internal class PageMotion(context: Context, private val host: ShellHost) {
    /** The page that leaves, drawn once as a picture while it goes. */
    val ghost = Ghost(context)

    /** The pages shown, oldest first: enough to tell back from forward. */
    private val shown = ArrayList<String>()
    private var running: Animator? = null

    /** What [run] needs from the page before the host binds the next frame. */
    class Plan internal constructor(val kind: Kind, val forward: Boolean, val leaving: Int = -1)

    enum class Kind { PAGER, ZOOM }

    /**
     * Before the host shows [next] over [old]: the motion it calls for, with the page that leaves
     * drawn into [ghost]; `null` for none. Ends a motion that still runs.
     */
    fun prepare(old: ShellFrame<*>?, next: ShellFrame<*>, dragging: Boolean): Plan? {
        finish()
        val id = next.screen.id
        val back = shown.size >= 2 && shown[shown.size - 2] == id
        when {
            back -> shown.removeAt(shown.size - 1)
            shown.lastOrNull() != id -> shown.add(id)
        }
        if (shown.size > HISTORY) shown.removeAt(0)
        if (old == null || old.screen.id == id || dragging) return null
        if (!ValueAnimator.areAnimatorsEnabled() || host.width == 0) return null

        val from = old.dots()
        val to = next.dots()
        val plan = if (from != null && to != null && from.count == to.count &&
            from.current != to.current
        ) {
            Plan(Kind.PAGER, forward = to.current > from.current, leaving = from.current)
        } else {
            Plan(Kind.ZOOM, forward = !back)
        }
        if (plan.kind == Kind.PAGER) {
            // The page alone: the dots and the chrome stay on screen.
            val dots = host.page.view(to!!.id)
            dots?.visibility = View.INVISIBLE
            ghost.take(host.width, host.height) {
                it.translate(-host.page.scrollX.toFloat(), -host.page.scrollY.toFloat())
                host.page.draw(it)
            }
            dots?.visibility = View.VISIBLE
        } else {
            ghost.take(host.width, host.height) { host.drawPages(it) }
        }
        return plan
    }

    /** Runs [plan] once the host shows [next]. */
    fun run(plan: Plan, next: ShellFrame<*>) {
        when (plan.kind) {
            Kind.PAGER -> pager(plan.forward, plan.leaving, next)
            Kind.ZOOM -> if (plan.forward) zoomIn(next) else zoomOut(next)
        }
    }

    /** Ends a motion that runs: everything at its place, the ghost gone. */
    fun finish() {
        running?.end()
        running = null
    }

    private fun pager(forward: Boolean, leaving: Int, next: ShellFrame<*>) {
        val w = host.width.toFloat()
        val sign = if (forward) 1f else -1f
        val dots = next.dots()?.let { host.page.view(it.id) }
        val stretch = dots as? DotsView
        stretch?.leaving = leaving
        ghost.show(above = false)
        val cleanUp = {
            dots?.translationX = 0f
            stretch?.leaving = -1
            stretch?.move = 1f
        }
        animate(PAGER_MS, PAGER_EASE, cleanUp) { f ->
            val shift = sign * w * (1 - f)
            host.page.translationX = shift
            dots?.translationX = -shift
            ghost.translationX = shift - sign * w
            stretch?.move = f
        }
    }

    private fun zoomIn(next: ShellFrame<*>) {
        val pills = slideIn(next)
        val zoomed = host.chromeViews().filter { it !in pills } + host.page
        ghost.show(above = false)
        animate(ZOOM_MS, ZOOM_EASE, cleanUp = { pills.forEach { it.translationX = 0f } }) { f ->
            val scale = ZOOM_FROM + (1 - ZOOM_FROM) * f
            for (v in zoomed) v.zoom(scale, alpha = f)
            ghost.alpha = 1 - f
            slide(pills, f)
        }
    }

    private fun zoomOut(next: ShellFrame<*>) {
        val pills = slideIn(next)
        ghost.show(above = true)
        animate(ZOOM_MS, ZOOM_EASE, cleanUp = { pills.forEach { it.translationX = 0f } }) { f ->
            ghost.zoom(1 - (1 - ZOOM_FROM) * f, alpha = 1 - f)
            slide(pills, f)
        }
    }

    /** The bottom pills of [next], each starting off screen past its own edge. */
    private fun slideIn(next: ShellFrame<*>): List<View> = next.screen.elements
        .filter { it is Pill && it.fixed && it.rect.y >= Dims.PILL_Y }
        .mapNotNull { e ->
            host.chrome.view(e.id)?.also {
                it.tag = if (e.rect.x + e.rect.w / 2 < Dims.SCREEN_W / 2) -1 else 1
            }
        }

    /** The pills on their way in: they start [PILL_DELAY] into the motion and land with it. */
    private fun slide(pills: List<View>, f: Float) {
        val p = ((f - PILL_DELAY) / (1 - PILL_DELAY)).coerceIn(0f, 1f)
        for (pill in pills) {
            val side = pill.tag as Int
            val out = if (side < 0) pill.left + pill.width else host.width - pill.left
            pill.translationX = side * out * (1 - PILL_EASE.getInterpolation(p))
        }
    }

    private fun animate(
        ms: Long,
        ease: PathInterpolator,
        cleanUp: () -> Unit,
        step: (Float) -> Unit,
    ) {
        val motion = ValueAnimator.ofFloat(0f, 1f)
        motion.duration = ms
        motion.interpolator = ease
        motion.addUpdateListener { step(it.animatedValue as Float) }
        motion.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                step(1f)
                cleanUp()
                host.page.reset()
                host.chromeViews().forEach { it.reset() }
                ghost.hide()
                if (running === animation) running = null
            }
        })
        running = motion
        step(0f)
        motion.start()
    }

    /** A picture of the page that leaves, as large as the host. */
    @SuppressLint("ViewConstructor")
    internal inner class Ghost(context: Context) : View(context) {
        private var picture: Bitmap? = null

        init {
            visibility = GONE
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        /** Draws [draw] into the picture, at the host's size. */
        fun take(w: Int, h: Int, draw: (Canvas) -> Unit) {
            val bitmap = picture?.takeIf { it.width == w && it.height == h }
                ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { picture = it }
            bitmap.eraseColor(0)
            draw(Canvas(bitmap))
        }

        fun show(above: Boolean) {
            host.placeGhost(above)
            visibility = VISIBLE
            invalidate()
        }

        fun hide() {
            visibility = GONE
            reset()
        }

        override fun onDraw(canvas: Canvas) {
            picture?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        }
    }

    private companion object {
        /** Pages shown kept for telling back from forward. */
        const val HISTORY = 32

        /** The pager's slide: the Karoo's own list motion, fast out of the start. */
        const val PAGER_MS = 320L
        val PAGER_EASE = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)

        /** The zoom from the centre: from this scale to 1, fading in. */
        const val ZOOM_FROM = 0.9f
        const val ZOOM_MS = 280L
        val ZOOM_EASE = PathInterpolator(0f, 0f, 0.2f, 1f)

        /** The pills come in once this share of the zoom has gone, and land with it. */
        const val PILL_DELAY = 0.15f
        val PILL_EASE = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
    }
}

/** The page dots of a frame, if it has them. */
private fun ShellFrame<*>.dots(): Dots? = screen.elements.firstOrNull { it is Dots } as Dots?

/** Scales from the middle of the screen, whatever the view's own place. */
private fun View.zoom(scale: Float, alpha: Float) {
    pivotX = Dims.SCREEN_W / 2f - left
    pivotY = Dims.SCREEN_H / 2f - top
    scaleX = scale
    scaleY = scale
    this.alpha = alpha
}

private fun View.reset() {
    translationX = 0f
    scaleX = 1f
    scaleY = 1f
    alpha = 1f
}
