package com.alex.karoo.doppio.app.ui.elements

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.ui.Cancellable
import com.alex.karoo.doppio.ui.android.elements.ArrangeView
import com.alex.karoo.doppio.ui.android.elements.CardShadow
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.floor
import com.alex.karoo.doppio.app.field.view.FieldView as FieldHost

/**
 * The view of [FieldStage]: the field in the middle, with its shadow, on one of two faces. A field
 * of another size is planned and drawn on the face at the back, unseen; once it is there, it comes
 * to the front. Both faces fade and scale as whole pictures, so a field's inside never moves with
 * them, and the last size stays until the next one is ready.
 *
 * With a [FieldStage.loop] the field in front steps through its frames, and a new size comes with
 * the frame of now. Nothing moves when the element is not animated or the system's animator scale
 * is 0.
 *
 * A finger can lift a card of a row and put it elsewhere in it (KE-242, [CardCarry]): the card goes
 * with the finger as one of its own, over the row, and the others make room. Once it is let go the
 * row stands in its new order at once, and the plan of the field as it is stored now takes its
 * place unseen.
 */
@SuppressLint("ViewConstructor")
class FieldStageView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<FieldStage>(context), ArrangeView {
    private var front = Face(context)
    private var back = Face(context)
    private var stage: FieldStage? = null

    /** The back face is on its way to the front: its picture is not there yet. */
    private var waiting = false
    private var change: ValueAnimator? = null

    /** The card a finger carries, and how far the others are on their way, from 0 to 1. */
    private var carry: CardCarry? = null
    private var share = 1f
    private var slide: ValueAnimator? = null

    /** The card in the air, until it is down; made when the first one is lifted. */
    private var air: CardInAir? = null
    private var ahead: Cancellable? = null

    /** The size [ahead] was asked for while the field rides. */
    private var aheadKey: String? = null
    private val clock = LoopClock<FieldShot>(this, fieldDeps.previews) { step() }
    private var deps: UiDeps? = null

    init {
        clipChildren = false
        back.visibility = View.INVISIBLE
        addView(back, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(front, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun bind(e: FieldStage, deps: UiDeps) {
        speakOrHide(e.spoken)
        this.deps = deps
        change?.end()
        // What the finger carries is of the field as it was.
        if (carry != null || front.key != e.shot.cellKey) down()
        aheadKey = null
        clock.bind(e.loop)
        val now = now(e)
        stage = now
        // The same size with another content or style, or the first field: no change of faces.
        waiting = front.key != null && front.key != e.shot.cellKey
        if (waiting) {
            back.show(now, deps)
        } else {
            back.cancel()
            front.show(now, deps)
        }
    }

    /** [e] with the frame of now of its loop, here and at the size after this one. */
    private fun now(e: FieldStage): FieldStage {
        val shot = clock.now ?: return e
        return e.copy(shot = shot, next = e.next?.let { shot.copy(cellKey = it.cellKey) })
    }

    /**
     * The next frame, but while one size takes the place of another: both stand still then. One
     * that was asked for already keeps its place among the previews that wait.
     */
    private fun step() {
        if (waiting || change != null) return
        val last = stage ?: return
        val now = now(last)
        if (now.shot == last.shot) return
        stage = now
        front.show(now, deps ?: return)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        clock.seen(isVisible)
    }

    /** [face] shows what it was asked for, or its skeleton. */
    private fun shown(face: Face) {
        val e = stage ?: return
        if (face === front && carry != null) down()
        face.place(e)
        if (face === front) return planAhead(e)
        if (!waiting) return
        waiting = false
        val last = front
        front = back
        back = last
        front.bringToFront()
        front.visibility = View.VISIBLE
        planAhead(e)
        if (e.animated && ValueAnimator.areAnimatorsEnabled() && width > 0) {
            turn(from = last, to = front)
        } else {
            settle()
        }
    }

    /**
     * The field after a tap, planned while this one is looked at. While it rides, one frame of the
     * next size is enough: that size is ready then, and its next frame is a small step from there.
     */
    private fun planAhead(e: FieldStage) {
        val next = e.next
        if (e.loop != null && next != null && next.cellKey == aheadKey) return
        aheadKey = next?.cellKey
        ahead?.cancel()
        ahead = next?.let { fieldDeps.previews.request(it) {} }
    }

    /** [to] fades in over [from], from a little smaller when it is the larger one, and back. */
    private fun turn(from: Face, to: Face) {
        val step = if (to.area >= from.area) STEP else -STEP
        val faces = listOf(from, to)
        // One picture each, so that a frame of the change draws no field again.
        faces.forEach { it.setLayerType(View.LAYER_TYPE_HARDWARE, null) }
        change = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = CHANGE_MS
            interpolator = EASE
            addUpdateListener {
                val f = it.animatedValue as Float
                to.pose(scale = 1 - step * (1 - f), alpha = f)
                // It stays whole at first: two half-clear cards would let the paper through.
                from.pose(scale = 1 + step * f, alpha = ((1 - f) / LEAVING).coerceAtMost(1f))
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    change = null
                    faces.forEach { it.setLayerType(View.LAYER_TYPE_NONE, null) }
                    settle()
                }
            })
            to.pose(scale = 1 - step, alpha = 0f)
            start()
        }
    }

    /** The front face as it stays, the back one out of sight. */
    private fun settle() {
        front.pose(scale = 1f, alpha = 1f)
        back.pose(scale = 1f, alpha = 1f)
        back.visibility = View.INVISIBLE
    }

    /** Whether anything moves. */
    private val moves: Boolean
        get() = stage?.animated == true && ValueAnimator.areAnimatorsEnabled() && width > 0

    override fun lift(x: Float, y: Float): Boolean {
        if (waiting || change != null) return false
        down()
        val frame = front.frame ?: return false
        val (left, top) = front.inField(x, y)
        val at = CardCarry.at(frame.plan, left, top) ?: return false
        val carry = CardCarry(frame.plan, at)
        this.carry = carry
        share = 1f
        val air = air ?: CardInAir(context).also {
            air = it
            addView(it, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        air.show(PreviewFrame(frame.plan.cards[at].plan, frame.palette), deps ?: return false)
        air.at(frame.plan.cards[at].x.toFloat())
        air.up()
        front.bend { carry.row(share) }
        return true
    }

    override fun carry(dx: Float) {
        val carry = carry ?: return
        val goes = carry.carry(dx / front.scale, share)
        air?.at(carry.card.x + carry.dx)
        if (!goes) return
        slide?.cancel()
        if (!moves) {
            share = 1f
            return front.bend { carry.row(share) }
        }
        slide = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SLIDE_MS
            interpolator = EASE
            addUpdateListener {
                share = it.animatedValue as Float
                front.bend { carry.row(share) }
            }
            start()
        }
    }

    override fun put(keep: Boolean, then: (from: Int, to: Int) -> Unit) {
        val carry = carry ?: return
        if (!keep) carry.back()
        this.carry = null
        slide?.cancel()
        slide = null
        val to = carry.to
        front.settleAs(carry.put())
        // Its place stays faint until the card is there, also in the plan that comes meanwhile.
        front.bend { CardCarry.ghosted(it, to) }
        air?.land(carry.placeOf(to))
        if (to != carry.from) then(carry.from, to)
    }

    /** No card is in the air any more: the row as it was planned last. */
    private fun down() {
        carry = null
        slide?.cancel()
        slide = null
        air?.gone()
        front.bend(null)
    }

    override fun onDetachedFromWindow() {
        change?.end()
        down()
        ahead?.cancel()
        super.onDetachedFromWindow()
    }

    /** One field with its shadow, in the middle of the stage. */
    private inner class Face(context: Context) : FrameLayout(context) {
        private val shadow = CardShadow(FieldTokensGen.page.cornerRadius.toFloat())
        private val slot = PreviewSlot(fieldDeps, context) { shown(this) }

        /** The cell it was last asked to show. */
        var key: String? = null
            private set

        /** The size of what it shows, in px². */
        val area: Float get() = slot.shownW * slot.shownH * slot.shownScale * slot.shownScale

        init {
            setWillNotDraw(false)
            clipChildren = false
            addView(slot.host)
        }

        /** The field it shows as it was planned; `null` while it shows none. */
        val frame: PreviewFrame? get() = slot.frame

        /** The scale its field is shown at. */
        val scale: Float get() = slot.shownScale

        /** The point ([x], [y]) of the stage in px of the field. */
        fun inField(x: Float, y: Float): Pair<Float, Float> =
            (x - slot.host.translationX) / scale to (y - slot.host.translationY) / scale

        /** Where the field's left edge and its top are on the stage. */
        val corner: Pair<Float, Float> get() = slot.host.translationX to slot.host.translationY

        fun bend(bent: ((FieldPlan) -> FieldPlan)?) = slot.bend(bent)

        fun settleAs(plan: FieldPlan) = slot.settleAs(plan)

        fun show(e: FieldStage, deps: UiDeps) {
            key = e.shot.cellKey
            shadow.dress(deps.palette)
            slot.show(e.shot, CardLook.CARD, e.scale.toFloat(), bone = deps.palette.fill)
        }

        fun cancel() = slot.cancel()

        /** Puts what it shows in the middle of [e], on whole px. */
        fun place(e: FieldStage) {
            val w = slot.shownW * slot.shownScale
            val h = slot.shownH * slot.shownScale
            val size = childParams(w, h)
            val last = slot.host.layoutParams
            // A field that rides has ten pictures a second, all of one size: no new layout.
            val same = last.width == size.width && last.height == size.height
            if (!same) slot.host.layoutParams = size
            slot.host.translationX = floor((e.rect.w.toFloat() - w) / 2)
            slot.host.translationY = floor((e.rect.h.toFloat() - h) / 2)
            invalidate()
        }

        fun pose(scale: Float, alpha: Float) {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }

        override fun onDraw(canvas: Canvas) {
            if (slot.shownW == 0) return
            val save = canvas.save()
            canvas.translate(slot.host.translationX, slot.host.translationY)
            shadow.draw(canvas, slot.shownW, slot.shownH, slot.shownScale, 0f, 0f, 0f)
            canvas.restoreToCount(save)
        }
    }

    /**
     * A card of the row in front, lifted: a card of its own, a little larger, with the shadow of
     * one that is higher over the paper.
     */
    private inner class CardInAir(context: Context) : FrameLayout(context) {
        private val shadow = CardShadow(FieldTokensGen.page.cornerRadius.toFloat(), high = HIGH)
        private val host = FieldHost(context, fieldDeps.book, fieldDeps.paths).apply {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private var w = 0
        private var h = 0
        private var scale = 1f

        init {
            setWillNotDraw(false)
            clipChildren = false
            addView(host)
        }

        fun show(card: PreviewFrame, deps: UiDeps) {
            w = card.plan.w
            h = card.plan.h
            scale = front.scale
            shadow.dress(deps.palette)
            host.show(card, CardLook.CARD, scale)
            val size = childParams(w * scale, h * scale)
            host.layoutParams = size
            layoutParams = LayoutParams(size.width, size.height)
            pivotX = w * scale / 2
            pivotY = h * scale / 2
            visibility = View.VISIBLE
            bringToFront()
            invalidate()
        }

        /** Its left edge is at [x] px of the field. */
        fun at(x: Float) {
            val (left, top) = front.corner
            translationX = left + x * scale
            translationY = top
        }

        /** It comes up from the row. */
        fun up() {
            animate().cancel()
            if (!moves) return sized(UP)
            sized(1f)
            animate().scaleX(UP).scaleY(UP).setDuration(UP_MS).setInterpolator(EASE)
                .withEndAction(null)
        }

        /** It goes down to its place, [x] px from the field's left edge, and is the row's again. */
        fun land(x: Float) {
            animate().cancel()
            if (!moves) return down()
            val (left, _) = front.corner
            animate().scaleX(1f).scaleY(1f).translationX(left + x * scale)
                .setDuration(LAND_MS).setInterpolator(EASE).withEndAction(::down)
        }

        fun gone() {
            animate().cancel()
            visibility = View.INVISIBLE
        }

        private fun sized(by: Float) {
            scaleX = by
            scaleY = by
        }

        override fun onDraw(canvas: Canvas) {
            if (w > 0) shadow.draw(canvas, w, h, scale, 0f, 0f, 0f)
        }
    }

    private companion object {
        const val CHANGE_MS = 240L
        val EASE = PathInterpolator(0.2f, 0f, 0f, 1f)

        /** How much larger a card in the air is, and how much higher than the row it seems. */
        const val UP = 1.06f
        const val HIGH = 3f

        /** How long a card takes up and down, and the others to make room. */
        const val UP_MS = 120L
        const val LAND_MS = 180L
        const val SLIDE_MS = 180L

        /** How much a face scales while it comes or goes. */
        const val STEP = 0.06f

        /** The part of the change in which the last size fades out, at its end. */
        const val LEAVING = 0.6f
    }
}
