package com.alex.karoo.doppio.ui.android

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.Interpolator
import android.widget.FrameLayout
import android.widget.OverScroller
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.android.elements.ArrangeView
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.SwipeView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.bindAny
import com.alex.karoo.doppio.ui.android.elements.speak
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.hidesAt
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.motion.PageTurn
import com.alex.karoo.doppio.ui.motion.PillBar
import com.alex.karoo.doppio.ui.partOf
import com.alex.karoo.doppio.ui.partsOf
import com.alex.karoo.doppio.ui.wholes
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shows any [ShellFrame] with plain views: one view per element at its rect, the page scrolled,
 * the chrome in place, the pills over everything ([PillLayer]), the focus drawn. It decides
 * nothing: [show] draws what the frame says, and what a finger or a screen reader does leaves as
 * a [ShellEvent] through [events].
 *
 * [events] runs the event and shows the frame that follows before it returns. The host tells a
 * drag's frame from any other by that: it follows a drag at once and eases every other scroll.
 *
 * No view takes Android's input focus: the focus is [ShellFrame.focus]. Main thread only.
 */
@SuppressLint("ViewConstructor")
class ShellHost(
    context: Context,
    factory: ElementViewFactory,
    deps: UiDeps,
    private val events: (ShellEvent) -> Unit,
) : FrameLayout(context) {
    internal val page = ElementLayer(context, factory, events)
    internal val chrome = ChromeLayer(context, factory, events)

    /** The blurred head and foot of a page that scrolls; gone on any other page (KE-205). */
    internal val edges = EdgeBlur.Edge.entries.map { EdgeBlur(context, page, it) }

    /** The pills, over everything else, the picture of a page that leaves included (KE-102). */
    internal val pills = PillLayer(context, factory, events)
    private val motion = PageMotion(context, this)

    /**
     * Page motion stands still (the app's Reduce animation switch, KE-94): the next page
     * appears at once, the dots jump, the page scroll is not eased and the pills neither slide
     * nor fade.
     */
    var reduceMotion = false
    private val touch = Touch()
    private val accessibility = context.getSystemService(AccessibilityManager::class.java)
    private var presses = Presses.NONE

    /** The scroll the page goes to: that of the frame. */
    private var goal = 0
    private var easing: ValueAnimator? = null

    /** A page drag's event is on its way: the frame shown now follows the finger. */
    private var dragging = false

    /** The frame on screen. `null`: none was shown yet. */
    var frame: ShellFrame<*>? = null
        private set

    /** What every view draws with: the last [show]'s. */
    private var deps: UiDeps = deps

    /** What the page of the frame on screen lies on: the palette's page, or its grey ground. */
    private val ground: Int
        get() = deps.palette.let { if (frame?.screen?.onGrey == true) it.greyGround else it.page }

    /** The page scroll on screen now: the frame's, or on the way there. */
    val shownScroll: Int get() = page.scrollY

    init {
        setBackgroundColor(deps.palette.page)
        clipChildren = false
        isFocusable = false
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        addView(motion.ghost, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val (head, foot) = edges
        addView(head, LayoutParams(LayoutParams.MATCH_PARENT, Dims.HEAD_H, Gravity.TOP))
        addView(foot, LayoutParams(LayoutParams.MATCH_PARENT, Dims.FOOT_H, Gravity.BOTTOM))
        addView(chrome, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(pills, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /**
     * The next frame, when it is of the same page, fades in over a picture of this one, as the
     * app's words change all at once: the app calls it before a change of its language (KE-105).
     * Not with Reduce animation, the animator scale 0, or during a drag.
     */
    fun fadeNextFrame() {
        fadeNext = true
    }

    private var fadeNext = false

    /**
     * Shows [frame]. Views are kept by element id and type; what did not change is not touched.
     *
     * [deps]: what its views draw with. A new one binds every attached view again, once, and only
     * after the picture of the page that leaves is taken: that page goes in its own look (KE-163).
     * [still]: the pills and the ring are simply there, as they changed while nobody saw them.
     */
    fun show(frame: ShellFrame<*>, deps: UiDeps = this.deps, still: Boolean = false) {
        val old = this.frame
        val sameScreen = old != null && old.screen.id == frame.screen.id
        val fade = fadeNext && sameScreen && !dragging && !pillsStill
        fadeNext = false
        val plan = motion.prepare(old, frame, dragging || reduceMotion)
        if (fade) motion.prepareFade()
        this.frame = frame
        val dressed = deps !== this.deps
        this.deps = deps
        if (!sameScreen || dressed) setBackgroundColor(ground)
        for (edge in edges) {
            edge.ground = ground
            edge.pageHeight = frame.screen.contentHeight
            edge.visibility = if (frame.screen.blursEdges) VISIBLE else GONE
        }
        // A drag or ▲ ▼ may show the very screen on display again (KE-115): its presses stay.
        if (old?.screen !== frame.screen) presses = Presses(frame)
        if (!dragging && (!sameScreen || old.moved(frame))) touch.finger.letGo()
        movePage(old, frame, eased = sameScreen && !dragging && !reduceMotion)
        // The first frame's pills are simply there, as its page is.
        val turn = plan?.turn ?: PageTurn.NONE
        place(frame, turn, still = still || old == null || pillsStill)
        plan?.let { motion.run(it, frame) }
        if (fade) motion.runFade()
        if (old != null && (!sameScreen || old.focus != frame.focus)) moveReader()
    }

    /** Whether [to] has the page or the focus elsewhere: a fling would carry the focus away. */
    private fun ShellFrame<*>.moved(to: ShellFrame<*>): Boolean =
        scroll != to.scroll || focus != to.focus || ring != to.ring

    /** The view of the element [id]; `null` while it is too far from the screen to be attached. */
    internal fun view(id: ElementId): ElementView<*>? =
        pills.view(id) ?: chrome.view(id) ?: page.view(id)

    /** The pills stand still: Reduce animation, the system's animator scale 0, no size yet. */
    private val pillsStill: Boolean
        get() = reduceMotion || !ValueAnimator.areAnimatorsEnabled() || width == 0

    private fun movePage(old: ShellFrame<*>?, frame: ShellFrame<*>, eased: Boolean) {
        if (eased && easing != null && goal == frame.scroll) return
        easing?.cancel()
        easing = null
        goal = frame.scroll
        val height = frame.screen.contentHeight
        val before = old?.screen?.contentHeight ?: height
        val from = glideStart(page.scrollY, goal, height, before, frame.anchored)
        // The system's animator scale 0 means no motion.
        if (!eased || from == goal || !ValueAnimator.areAnimatorsEnabled()) {
            page.scrollTo(0, goal)
            return
        }
        page.scrollTo(0, from)
        val move = ValueAnimator.ofInt(from, goal)
        // As the Karoo's own lists: longer for a longer way (KE-93).
        val screens = abs(goal - from).toFloat() / Dims.SCREEN_H
        move.duration = ((screens + 1) * EngineDims.SCROLL_MS).toLong()
        move.interpolator = GLIDE
        move.addUpdateListener {
            page.scrollTo(0, it.animatedValue as Int)
            if (it.animatedFraction == 1f) arrive()
        }
        easing = move
        move.start()
    }

    /** The blurred edges follow the page: its scroll, and what a view on it draws anew. */
    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        if (child !== page || frame?.screen?.blursEdges != true) return
        val same = target === page || aiming
        val ridden = if (same) null else elementOf(target)?.takeIf { it.rides }
        for (edge in edges) when {
            same -> edge.invalidate()
            ridden != null -> edge.rode(ridden)
            else -> edge.pageChanged()
        }
    }

    /** The view of the page's element that [target] is, or is inside of. */
    private fun elementOf(target: View): ElementView<*>? =
        generateSequence(target) { it.parent as? View }.firstOrNull { it.parent === page }
            as? ElementView<*>

    /** The ring moves: what a view then draws anew is no change of the page. */
    private var aiming = false

    /** Draws the screen as it is now, the page at its scroll and the chrome over it. */
    internal fun drawPages(canvas: Canvas) {
        canvas.drawColor(ground)
        canvas.save()
        canvas.translate(-page.scrollX.toFloat(), -page.scrollY.toFloat())
        page.draw(canvas)
        canvas.restore()
        edges.forEach { it.drawInPlace(canvas) }
        chrome.draw(canvas)
    }

    /** The views of the chrome, its ring among them. */
    internal fun chromeViews(): List<View> = (0 until chrome.childCount).map(chrome::getChildAt)

    /** Puts the page that leaves under the new one, or over it; always under the pills. */
    internal fun placeGhost(above: Boolean) {
        val ghost = motion.ghost
        removeView(ghost)
        val at = if (above) indexOfChild(pills) else 0
        addView(ghost, at, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** The page is where it was going: what is far from there goes. */
    private fun arrive() {
        easing = null
        frame?.let { place(it) }
    }

    /**
     * Binds the views of what is near the screen and of what stays in place. [turn]: how the page
     * changes under the pills; [still]: the pills go to their places at once.
     */
    private fun place(
        frame: ShellFrame<*>,
        turn: PageTurn = PageTurn.NONE,
        still: Boolean = pillsStill,
    ) {
        // From where the page is to where it goes, so nothing is missing on the way. A page with
        // blurred edges has all its views from the start: one that comes or goes would have both
        // edges made again in the middle of a scroll (KE-214).
        val whole = frame.screen.blursEdges
        val top = min(page.scrollY, goal) - ATTACHED_BEYOND
        val bottom = max(page.scrollY, goal) + Dims.SCREEN_H + ATTACHED_BEYOND
        val near = frame.screen.elements.filter {
            !it.fixed && (whole || it.rect.y < bottom && it.rect.y + it.rect.h > top)
        }
        if (page.show(near, deps, presses)) edges.forEach(EdgeBlur::pageChanged)
        chrome.show(frame, deps, presses)
        pills.show(frame, deps, presses, turn, still)

        val stop = frame.screen.stops.firstOrNull { frame.ring && it.id == frame.focus }
        val part = stop?.let { frame.screen.partOf(it.id) } ?: 0
        val onPage = stop?.let { page.view(it.element) }
        aiming = true
        page.ring.aim(onPage, part, deps.palette, still, followed = frame.anchored)
        aiming = false
        chrome.ring.aim(stop?.let { chrome.view(it.element) }, part, deps.palette, still)
        pills.ring.aim(stop?.let { pills.view(it.element) }, part, deps.palette, still)
    }

    /** The key focus moved: a screen reader that is on follows it, and reads the new stop. */
    // Android's input focus would take the reader along by itself. This focus is the frame's.
    @SuppressLint("AccessibilityFocus")
    private fun moveReader() {
        if (!accessibility.isTouchExplorationEnabled) return
        // After the layout, so that the reader finds the view in its place.
        post {
            val screen = frame?.screen
            val stop = screen?.stops?.firstOrNull { it.id == frame?.focus } ?: return@post
            view(stop.element)?.partView(screen.partOf(stop.id))
                ?.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
        }
    }

    /**
     * What a tap at ([x], [y]) means. What stays in place is over the page, and the pills over
     * that: a tap on one never reaches what is under it. Nor does one where the blurred edge of
     * the page cannot be read (KE-205).
     */
    private fun pressAt(x: Int, y: Int): ShellEvent? {
        val screen = frame?.screen
        // A pill's tap area past its look holds while nothing that can be pressed is beside it.
        val reach = page.scrollY == 0 || screen?.blursEdges == true
        return when {
            pills.covers(x, y, reach) -> pills.pressAt(x, y, reach)
            chrome.covers(x, y) -> chrome.pressAt(x, y)
            screen?.hidesAt(y, page.scrollY) == true -> null
            else -> page.pressAt(x, y + page.scrollY)
        }
    }

    /** What a finger held at ([x], [y]) means: only what scrolls can be held, where it is seen. */
    private fun holdAt(x: Int, y: Int): ShellEvent? {
        val screen = frame?.screen ?: return null
        if (screen.holds.isEmpty() || !seesPage(screen, x, y)) return null
        val at = y + page.scrollY
        val ids = screen.holds.mapTo(HashSet()) { it.element }
        return screen.elements.lastOrNull {
            val (left, top, w, h) = it.rect
            it.id in ids && x >= left && x < left + w && at >= top && at < top + h
        }?.let { ShellEvent.Hold(it.id) }
    }

    /** Whether ([x], [y]) is on the page itself, where it can be read: nothing lies over it. */
    private fun seesPage(screen: ScreenFrame<*>, x: Int, y: Int): Boolean =
        !pills.covers(x, y, false) && !chrome.covers(x, y) && !screen.hidesAt(y, page.scrollY)

    /** The host alone reads the finger: no view under it is touched. */
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    // A view's click is its accessibility action, wired by the layers; the host itself has none.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        touch.on(event)
        return true
    }

    override fun onDetachedFromWindow() {
        motion.finish()
        pills.finish()
        touch.finger.letGo()
        easing?.cancel()
        easing = null
        page.scrollTo(0, goal)
        super.onDetachedFromWindow()
    }

    /**
     * The touches of the screen, for the [finger], which decides what each one is; and its way to
     * the page: the events, the animation frames and the fling.
     */
    private inner class Touch : Finger.Port {
        private val system = ViewConfiguration.get(context)
        private val fastestFling = system.scaledMaximumFlingVelocity.toFloat()
        private val fling = OverScroller(context)
        private val tick = Runnable { finger.onFrame() }
        private val held = Runnable { finger.onHold() }

        /** The speed of the finger that is down. */
        private var speed: VelocityTracker? = null

        val finger =
            Finger(this, system.scaledTouchSlop, system.scaledMinimumFlingVelocity)

        fun on(event: MotionEvent) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> down(event)
                MotionEvent.ACTION_MOVE -> {
                    speed?.addMovement(event)
                    finger.move(event.x, event.y)
                }
                MotionEvent.ACTION_UP -> {
                    speed?.addMovement(event)
                    finger.up(event.x, event.y, ::across, ::velocity)
                    recycle()
                }
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                    finger.letGo()
                    recycle()
                }
            }
        }

        private fun down(event: MotionEvent) {
            recycle()
            val frame = frame ?: return finger.letGo()
            speed = VelocityTracker.obtain().apply { addMovement(event) }
            val inBand = frame.screen.elements.any {
                it is ChipBand && event.y >= it.rect.y && event.y <= it.rect.y + it.rect.h
            }
            finger.down(event.x, event.y, frame.stripScroll.takeIf { inBand })
            // The slop of the strip is small: only the finger's own points count there, not the
            // ones the system works out between them for a smooth page drag.
            if (inBand) requestUnbufferedDispatch(event)
        }

        private fun velocity(): Int = speedOf { it.yVelocity }

        private fun across(): Int = speedOf { it.xVelocity }

        private fun speedOf(way: (VelocityTracker) -> Float): Int {
            val speed = speed ?: return 0
            speed.computeCurrentVelocity(MS_PER_S, fastestFling)
            return way(speed).roundToInt()
        }

        private val swiped: SwipeView?
            get() = frame?.screen?.swipe?.let { view(it.element) as? SwipeView }

        override val swipes: Boolean get() = swiped != null

        override fun swipe(dx: Int) {
            swiped?.swipe(dx.toFloat())
        }

        override fun swiped(dx: Int, velocity: Int) {
            swiped?.letGo(dx.toFloat(), velocity.toFloat()) { events(ShellEvent.Swipe(it)) }
        }

        /** The view a part of which the finger carries: it is let go there, whatever page shows. */
        private var arranged: ArrangeView? = null

        override fun lift(x: Int, y: Int): Boolean {
            val screen = frame?.screen ?: return false
            val view = screen.arrange?.let { view(it.element) } ?: return false
            if (view !is ArrangeView || !seesPage(screen, x, y)) return false
            val left = x - view.left
            val top = y + page.scrollY - view.top
            val inside = left in 0 until view.width && top in 0 until view.height
            if (!inside || !view.lift(left.toFloat(), top.toFloat())) return false
            arranged = view
            return true
        }

        override fun carry(dx: Int) {
            arranged?.carry(dx.toFloat())
        }

        override fun put(keep: Boolean) {
            val view = arranged ?: return
            arranged = null
            view.put(keep) { from, to -> events(ShellEvent.Arrange(from, to)) }
        }

        private fun recycle() {
            speed?.recycle()
            speed = null
        }

        override val shown: Int get() = page.scrollY
        override val goal: Int get() = this@ShellHost.goal

        override fun press(x: Int, y: Int) {
            pressAt(x, y)?.let(events)
        }

        override fun hold(x: Int, y: Int): Boolean {
            val event = holdAt(x, y) ?: return false
            events(event)
            return true
        }

        override fun askHold() {
            postDelayed(held, ViewConfiguration.getLongPressTimeout().toLong())
        }

        override fun dropHold() {
            removeCallbacks(held)
        }

        override fun dragStrip(start: Int, by: Int) = events(ShellEvent.StripDrag(start, by))

        override fun dragPage(dy: Int): Boolean {
            val before = frame?.scroll
            dragging = true
            try {
                events(ShellEvent.PageDrag(dy))
            } finally {
                dragging = false
            }
            return frame?.scroll != before
        }

        override fun askFrame() = postOnAnimation(tick)

        override fun dropFrame() {
            removeCallbacks(tick)
        }

        override fun fling(from: Int, velocity: Int) =
            fling.fling(0, from, 0, velocity, 0, 0, Int.MIN_VALUE, Int.MAX_VALUE)

        override fun flung(): Int? = if (fling.computeScrollOffset()) fling.currY else null

        override fun stopFling() = fling.forceFinished(true)
    }

    private companion object {
        /** How far over and under the screen an element's view is still attached, in px. */
        const val ATTACHED_BEYOND = 400

        const val MS_PER_S = 1000

        /** The Karoo's own list scroll: quintic, fast out of the start, a long settle. */
        val GLIDE = Interpolator { t -> 1 - (1 - t).let { it * it * it * it * it } }
    }
}

/** One press on [part] of an element: the event it sends, and the stop's spoken text. */
internal data class PartPress(
    val event: ShellEvent,
    val spoken: Spoken? = null,
    val part: Int = 0,
)

/** What a finger or a screen reader can press in one frame. A view never knows its stop. */
internal class Presses private constructor(
    private val stops: Map<ElementId, List<PartPress>>,
    private val targets: Set<ElementId>,
) {
    constructor(frame: ShellFrame<*>) : this(
        frame.screen.wholes().let { wholes ->
            frame.screen.stops.groupBy { it.element }.mapValues { (_, stops) ->
                stops.zip(partsOf(stops, wholes)) { stop, part ->
                    PartPress(ShellEvent.Tap(stop.id), stop.spoken, part)
                }
            }
        },
        frame.screen.touch.mapTo(HashSet()) { it.element },
    )

    /** The presses of [e], one per stop on it, each with its `ScreenFrame.partOf`. */
    fun of(e: Element): List<PartPress> = when {
        e.id == PillBar.CONTEXTUAL -> listOf(PartPress(ShellEvent.TapPill))
        e is Pill && e.side == PillSide.BACK -> listOf(PartPress(ShellEvent.TapBack))
        // Around the stops of an element that is a target too, a tap means the target.
        e.id in stops && e.id in targets ->
            stops.getValue(e.id) + PartPress(ShellEvent.TapTarget(e.id), part = WHOLE)
        e.id in stops -> stops.getValue(e.id)
        e.id in targets -> listOf(PartPress(ShellEvent.TapTarget(e.id)))
        else -> emptyList()
    }

    companion object {
        val NONE = Presses(emptyMap(), emptySet())
    }
}

/**
 * One element on screen: its view, bound to it, with each stop's click and spoken text on the
 * part the stop sits on.
 */
internal class Shown(val view: ElementView<*>, private val send: (ShellEvent) -> Unit) {
    lateinit var element: Element
        private set
    var presses: List<PartPress> = emptyList()
        private set
    private var deps: UiDeps? = null

    /** How often the view was bound. */
    var binds = 0
        private set

    fun bind(e: Element, deps: UiDeps, presses: List<PartPress>) {
        if (deps === this.deps && e == element && presses == this.presses) return
        this.presses.forEach {
            val target = view.partView(it.part)
            target.isClickable = false
            ViewCompat.removeAccessibilityAction(target, CLICK.id)
        }
        element = e
        this.deps = deps
        this.presses = presses
        view.bindAny(e, deps)
        binds++
        presses.forEach { press ->
            val target = view.partView(press.part)
            // After the bind, so the stop's text wins over what the view set. The click comes
            // last: it keeps the role the text brings.
            press.spoken?.let(target::speak)
            // A clickable view takes the input focus unless it is told not to.
            target.isFocusable = false
            target.isClickable = true
            ViewCompat.replaceAccessibilityAction(target, CLICK, null) { _, _ ->
                send(press.event)
                true
            }
        }
    }

    /**
     * Whether ([x], [y]), in the layer's coordinates, is on this view, or on its [part]. The
     * whole view counts with its [ElementView.reach] when [reach].
     */
    fun isAt(x: Int, y: Int, part: View = view, reach: Boolean = false): Boolean {
        val box = Rect(0, 0, part.width, part.height)
        if (reach && part === view) {
            val reach = view.reach
            box.set(-reach.left, -reach.top, box.right + reach.right, box.bottom + reach.bottom)
        }
        (view.parent as ViewGroup).offsetDescendantRectToMyCoords(part, box)
        return box.contains(x, y)
    }

    private companion object {
        val CLICK: AccessibilityActionCompat = AccessibilityActionCompat.ACTION_CLICK
    }
}

/**
 * Holds one view per element at the element's rect, in the order of the elements, and draws the
 * focus of the one that has it. It never clips a view: a turned one draws its corners outside its
 * rect.
 */
@SuppressLint("ViewConstructor")
internal open class ElementLayer(
    context: Context,
    private val factory: ElementViewFactory,
    private val send: (ShellEvent) -> Unit,
) : ViewGroup(context) {
    private val byId = LinkedHashMap<ElementId, Shown>()
    val ring = RingOverlay(this)

    /** What is attached, in the order it is drawn in. */
    val shown: Collection<Shown> get() = byId.values

    init {
        clipChildren = false
        isChildrenDrawingOrderEnabled = true
    }

    fun view(id: ElementId): ElementView<*>? = byId[id]?.view

    /**
     * Shows exactly [elements]. A view is kept when its element's id and type stay. Returns
     * whether a view came or went; one that is bound anew draws itself anew.
     */
    fun show(elements: List<Element>, deps: UiDeps, presses: Presses): Boolean {
        val before = byId.keys.toList()
        val old = HashMap(byId)
        byId.clear()
        for (e in elements) {
            val kept = old[e.id]?.takeIf { it.element.javaClass == e.javaClass }
            if (kept != null) old.remove(e.id)
            val now = kept ?: Shown(factory.create(e, context), send)
            now.bind(e, deps, presses.of(e))
            require(byId.put(e.id, now) == null) { "Two elements have the id ${e.id.id}" }
        }
        old.values.forEach { removeView(it.view) }
        byId.values.forEachIndexed(::put)
        return old.isNotEmpty() || byId.keys.toList() != before
    }

    /** Puts a view at its rect, as child [index]. Moving a child never detaches its view. */
    private fun put(index: Int, shown: Shown) {
        val view = shown.view
        val at = shown.element.rect.toPx()
        if (view.parent == null) {
            addView(view, index, Place(at))
            return
        }
        if (getChildAt(index) !== view) {
            detachViewFromParent(view)
            attachViewToParent(view, index, view.layoutParams)
            invalidate()
        }
        val place = view.layoutParams as Place
        if (place.at != at) {
            place.at = at
            view.requestLayout()
        }
    }

    /**
     * What a tap at ([x], [y]) means, in this layer's coordinates: the topmost stop or pill
     * there, else the topmost touch-only target. A finger picks an option of a switch, never the
     * switch as a whole.
     */
    fun pressAt(x: Int, y: Int, reach: Boolean = false): ShellEvent? {
        var target: ShellEvent? = null
        for (shown in byId.values.toList().asReversed()) {
            val presses = shown.presses.filter {
                it.part != WHOLE || it.event is ShellEvent.TapTarget
            }
            presses.forEach { press ->
                if (shown.isAt(x, y, shown.view.touchView(press.part), reach)) {
                    if (press.event !is ShellEvent.TapTarget) return press.event
                    target = target ?: press.event
                }
            }
        }
        return target
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val at = (child.layoutParams as Place).at
            child.measure(exactly(at.width()), exactly(at.height()))
        }
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            getDefaultSize(suggestedMinimumHeight, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val at = (child.layoutParams as Place).at
            child.layout(at.left, at.top, at.right, at.bottom)
        }
        // The ring is drawn round a view that may have moved.
        invalidate()
    }

    /** How many of the last views are drawn over the focused one. */
    protected open val overFocus: Int get() = 0

    /**
     * The focused view is drawn after the others, but for [overFocus]: its ring is over them. One
     * that is not [ElementView.lifted] keeps its place.
     */
    override fun getChildDrawingOrder(childCount: Int, drawingPosition: Int): Int {
        val focused = ring.view?.takeIf { it.lifted }?.let(::indexOfChild) ?: -1
        val last = childCount - 1 - overFocus
        return when {
            focused < 0 || drawingPosition < focused || drawingPosition > last -> drawingPosition
            drawingPosition == last -> focused
            else -> drawingPosition + 1
        }
    }

    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        if (ringless) return super.drawChild(canvas, child, drawingTime)
        ring.draw(canvas, child, over = false)
        val more = super.drawChild(canvas, child, drawingTime)
        ring.draw(canvas, child, over = true)
        return more
    }

    /** A ring that is fading out goes over every view of the layer. */
    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (!ringless) ring.drawFading(canvas)
    }

    /** The views alone, for a picture that outlives the focus. */
    fun drawWithoutRing(canvas: Canvas) {
        ringless = true
        try {
            draw(canvas)
        } finally {
            ringless = false
        }
    }

    private var ringless = false

    /** Explored by touch, a layer is no thing of its own: only the views on it are. */
    override fun onHoverEvent(event: MotionEvent): Boolean = false

    override fun checkLayoutParams(p: LayoutParams?): Boolean = p is Place

    private fun exactly(px: Int) = MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY)

    /** The place of a view in its layer, in px. */
    private class Place(var at: Rect) : LayoutParams(at.width(), at.height())
}

/** A rect on whole px: each edge rounded by itself, so two rects that touch still do. */
internal fun RectPx.toPx(): Rect =
    Rect(x.roundToInt(), y.roundToInt(), (x + w).roundToInt(), (y + h).roundToInt())
