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
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.android.elements.DotsView
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * How [ShellHost] moves from one page to another (owner, 2026-12-07, KE-93):
 *
 * - Two first-run pages of one group, both with page dots: the page slides sideways like a pager,
 *   forward to the left, back to the right. The dots stay where they are and their pill stretches
 *   to the next dot ([DotsView][com.alex.karoo.doppio.ui.android.elements.DotsView]); the bottom
 *   pills, which both pages share, stay.
 * - Two other first-run pages (Welcome and the first page of a group, say): the same slide,
 *   the new page's dots coming in with it (owner, 2026-12-07: the zoom looked bad there).
 * - Any other new page: it zooms in from the centre and fades in over the old one. Back to the
 *   page shown before: the page that leaves zooms out and fades over the one it uncovers.
 * - A bottom pill slides in from its edge only when the old page had no pill in its place; one
 *   that both pages show stays where it is (owner, 2026-12-07).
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
    class Plan internal constructor(
        val kind: Kind,
        val forward: Boolean,
        val leaving: Int = -1,
        val stay: Set<ElementId> = emptySet(),
        val fresh: Set<ElementId> = emptySet(),
    )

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
        // A bottom pill both pages show stays put; only a new one slides in.
        val stay = old.bottomPills().map { it.id }.toSet() intersect
            next.bottomPills().map { it.id }.toSet()
        // What only the new page has fixed (its Skip, say) fades in while the page slides.
        val fresh = next.fixedIds() - old.fixedIds()
        val plan = when {
            from != null && to != null && from.count == to.count && from.current != to.current ->
                Plan(
                Kind.PAGER,
                forward = to.current > from.current,
                leaving = from.current,
                fresh = fresh,
            )
            old.isFirstRun() && next.isFirstRun() ->
                Plan(Kind.PAGER, forward = !back, fresh = fresh)
            else -> Plan(Kind.ZOOM, forward = !back, stay = stay)
        }
        if (plan.kind == Kind.PAGER) {
            // The page alone: the chrome stays on screen, and the dots when both pages have them.
            val dots = if (plan.leaving >= 0) to?.let { host.page.view(it.id) } else null
            dots?.visibility = View.INVISIBLE
            ghost.take(host.width, host.height) {
                it.translate(-host.page.scrollX.toFloat(), -host.page.scrollY.toFloat())
                host.page.draw(it)
            }
            dots?.visibility = View.VISIBLE
        } else {
            // Without the pills that stay: they do not move, so the picture must not hold them.
            val hidden = plan.stay.mapNotNull { host.chrome.view(it) }
            hidden.forEach { it.visibility = View.INVISIBLE }
            ghost.take(host.width, host.height) { host.drawPages(it) }
            hidden.forEach { it.visibility = View.VISIBLE }
        }
        return plan
    }

    /** Runs [plan] once the host shows [next]. */
    fun run(plan: Plan, next: ShellFrame<*>) {
        when (plan.kind) {
            Kind.PAGER -> pager(plan.forward, plan.leaving, plan.fresh, next)
            Kind.ZOOM -> if (plan.forward) zoomIn(next, plan.stay) else zoomOut(next, plan.stay)
        }
    }

    /** Ends a motion that runs: everything at its place, the ghost gone. */
    fun finish() {
        running?.end()
        running = null
    }

    private fun pager(
        forward: Boolean,
        leaving: Int,
        fresh: Set<ElementId>,
        next: ShellFrame<*>,
    ) {
        val arriving = fresh.mapNotNull { host.chrome.view(it) }
        val w = host.width.toFloat()
        val sign = if (forward) 1f else -1f
        // Dots that both pages show hold still and stretch; new ones come in with their page.
        val dots = if (leaving >= 0) next.dots()?.let { host.page.view(it.id) } else null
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
            for (v in arriving) v.alpha = f
        }
    }

    private fun zoomIn(next: ShellFrame<*>, stay: Set<ElementId>) {
        val pills = slideIn(next, stay)
        val still = stay.mapNotNull { host.chrome.view(it) }
        val zoomed = host.chromeViews().filter { it !in pills && it !in still } + host.page
        ghost.show(above = false)
        animate(ZOOM_MS, ZOOM_EASE, cleanUp = { pills.forEach { it.translationX = 0f } }) { f ->
            val scale = ZOOM_FROM + (1 - ZOOM_FROM) * f
            for (v in zoomed) v.zoom(scale, alpha = f)
            ghost.alpha = 1 - f
            slide(pills, f)
        }
    }

    private fun zoomOut(next: ShellFrame<*>, stay: Set<ElementId>) {
        val pills = slideIn(next, stay)
        ghost.show(above = true)
        animate(ZOOM_MS, ZOOM_EASE, cleanUp = { pills.forEach { it.translationX = 0f } }) { f ->
            ghost.zoom(1 - (1 - ZOOM_FROM) * f, alpha = 1 - f)
            slide(pills, f)
        }
    }

    /** The bottom pills of [next] that the old page lacks, each off screen past its own edge. */
    private fun slideIn(next: ShellFrame<*>, stay: Set<ElementId>): List<View> = next.bottomPills()
        .filter { it.id !in stay }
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

/** The ids of the frame's fixed elements: its chrome. */
private fun ShellFrame<*>.fixedIds(): Set<ElementId> =
    screen.elements.filter { it.fixed }.map { it.id }.toSet()

/** The pills at the bottom of the screen, in the chrome. */
private fun ShellFrame<*>.bottomPills(): List<Pill> = screen.elements
    .filter { it is Pill && it.fixed && it.rect.y >= Dims.PILL_Y }
    .map { it as Pill }

/** A first-run page: only those show the version between their bottom pills. */
private fun ShellFrame<*>.isFirstRun(): Boolean = screen.elements.any { it is VersionLabel }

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
