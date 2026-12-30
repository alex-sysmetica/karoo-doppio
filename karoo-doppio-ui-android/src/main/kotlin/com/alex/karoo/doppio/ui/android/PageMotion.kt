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
import androidx.core.graphics.withTranslation
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.android.elements.DotsView
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.motion.PageTurn

/**
 * How [ShellHost] moves from one page to another (KE-93):
 *
 * - Two first-run pages of one group, both with page dots: the page slides sideways like a pager,
 *   forward to the left, back to the right. The dots stay where they are and their pill stretches
 *   to the next dot ([DotsView][com.alex.karoo.doppio.ui.android.elements.DotsView]), a dot
 *   that the group adds or takes away dropping in or rising out as it goes.
 * - Two other first-run pages (Welcome and the first page of a group, say), or two of the pages
 *   after an update, which have no dots (KE-214): the same slide, the new page's dots, if any,
 *   coming in with it. A zoom looks bad there.
 * - Any other new page: it zooms in from the centre and fades in over the old one. Back to the
 *   page shown before: the page that leaves zooms out and fades over the one it uncovers.
 * - The pills are not part of it: they are on the host's [PillLayer], over the page that leaves
 *   too, and move by their own rule (KE-102). The picture of the page that leaves never holds
 *   one.
 *
 * The host tells back from forward by the pages it showed: a page that was shown just before the
 * current one is back. A frame of the same page never moves, and lets a motion that runs go on:
 * a key pressed while a page comes in moves the ring, it does not throw the page to its end. One
 * exception: a new app language, where the page fades from a picture of its old words
 * ([prepareFade], [runFade]).
 * With the system's animator scale 0 nothing moves. Main thread only.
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
        val fresh: Set<ElementId> = emptySet(),
    ) {
        /** How the page turns, for the pills over it. */
        val turn: PageTurn
            get() = if (kind == Kind.PAGER) PageTurn.PAGER else PageTurn.ZOOM
    }

    enum class Kind { PAGER, ZOOM }

    /**
     * Before the host shows [next] over [old]: the motion it calls for, with the page that leaves
     * drawn into [ghost]; `null` for none. Another page, or a drag, ends a motion that still
     * runs; another frame of the same page lets it run on.
     */
    fun prepare(old: ShellFrame<*>?, next: ShellFrame<*>, dragging: Boolean): Plan? {
        val id = next.screen.id
        if (old != null && old.screen.id == id && !dragging) return null
        finish()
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
        // What only the new page has fixed fades in while the page slides. Its pills, Skip among
        // them, are the pill layer's.
        val fresh = next.fixedIds() - old.fixedIds()
        // The places in the full row: a page the group adds or takes away on the way does not
        // stop the dots from staying put (the dots view drops it in or out).
        val fromAt = from?.place(from.current)
        val toAt = to?.place(to.current)
        val plan = when {
            from != null && to != null && from.full == to.full && fromAt != toAt -> Plan(
                Kind.PAGER,
                forward = toAt!! > fromAt!!,
                leaving = fromAt,
                fresh = fresh,
            )
            old.isInRow() && next.isInRow() ->
                Plan(Kind.PAGER, forward = !back, fresh = fresh)
            else -> Plan(Kind.ZOOM, forward = !back)
        }
        if (plan.kind == Kind.PAGER) {
            // The page alone: the chrome stays on screen. What only the old page has fixed leaves
            // with it, and so do dots that count other pages than the new page's.
            val gone = old.fixedIds() - next.fixedIds()
            val dots = from?.id?.takeIf { plan.leaving < 0 }
            val leaving = (gone + setOfNotNull(dots)).mapNotNull { host.chrome.view(it) }
            ghost.take(host.width, host.height) {
                it.withTranslation(-host.page.scrollX.toFloat(), -host.page.scrollY.toFloat()) {
                    host.page.draw(it)
                }
                host.edges.forEach { edge -> edge.drawInPlace(it) }
                leaving.forEach { view ->
                    it.withTranslation(view.left.toFloat(), view.top.toFloat()) { view.draw(it) }
                }
            }
        } else {
            // The page and its chrome: the pills are over the ghost, live.
            ghost.take(host.width, host.height) { host.drawPages(it) }
        }
        return plan
    }

    /** Runs [plan] once the host shows [next]. */
    fun run(plan: Plan, next: ShellFrame<*>) {
        when (plan.kind) {
            Kind.PAGER -> pager(plan.forward, plan.leaving, plan.fresh, next)
            Kind.ZOOM -> if (plan.forward) zoomIn() else zoomOut()
        }
    }

    /** Before a frame of the same page in another language: the page as it is, to fade from. */
    fun prepareFade() {
        finish()
        ghost.take(host.width, host.height) { host.drawPages(it) }
    }

    /** Fades the picture [prepareFade] took off the page the host shows now. */
    fun runFade() {
        ghost.show(above = true)
        animate(FADE_MS, FADE_EASE, cleanUp = {}) { f -> ghost.alpha = 1 - f }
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
        val w = host.width.toFloat()
        val sign = if (forward) 1f else -1f
        // Dots that both pages show hold still and stretch; new ones come in with their page.
        val dots = next.dots()?.let { host.chrome.view(it.id) }
        val arriving = fresh.mapNotNull { host.chrome.view(it) }.filter { it !== dots }
        val stretch = if (leaving >= 0) dots as? DotsView else null
        val slides = listOf(host.page) + host.edges + listOfNotNull(dots.takeIf { leaving < 0 })
        stretch?.leaving = leaving
        ghost.show(above = false)
        val cleanUp = {
            stretch?.leaving = -1
            stretch?.move = 1f
        }
        animate(PAGER_MS, PAGER_EASE, cleanUp) { f ->
            val shift = sign * w * (1 - f)
            for (v in slides) v.translationX = shift
            ghost.translationX = shift - sign * w
            stretch?.move = f
            for (v in arriving) v.alpha = f
        }
    }

    private fun zoomIn() {
        val zoomed = host.chromeViews() + host.page + host.edges
        ghost.show(above = false)
        animate(ZOOM_MS, ZOOM_EASE, cleanUp = {}) { f ->
            val scale = ZOOM_FROM + (1 - ZOOM_FROM) * f
            for (v in zoomed) v.zoom(scale, alpha = f)
            ghost.alpha = 1 - f
        }
    }

    private fun zoomOut() {
        ghost.show(above = true)
        animate(ZOOM_MS, ZOOM_EASE, cleanUp = {}) { f ->
            ghost.zoom(1 - (1 - ZOOM_FROM) * f, alpha = 1 - f)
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
                host.edges.forEach { it.reset() }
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

        /** A new app language: the old words fade off the page, as Skip's word changes. */
        const val FADE_MS = 250L
        val FADE_EASE = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    }
}

/** The page dots of a frame, if it has them. */
private fun ShellFrame<*>.dots(): Dots? = screen.elements.firstOrNull { it is Dots } as Dots?

/** The ids of the frame's fixed elements: its chrome. */
private fun ShellFrame<*>.fixedIds(): Set<ElementId> =
    screen.elements.filter { it.fixed }.map { it.id }.toSet()

/** A page of a row that a static Next pill leads through: of the first run, or after an update. */
private fun ShellFrame<*>.isInRow(): Boolean =
    screen.elements.any { it is Pill && it.isStatic }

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
