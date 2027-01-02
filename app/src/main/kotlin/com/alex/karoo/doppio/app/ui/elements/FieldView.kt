package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldSkeleton
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.ui.FieldPreviews
import com.alex.karoo.doppio.ui.android.elements.CardShadow
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.ceil
import com.alex.karoo.doppio.app.field.view.FieldView as FieldHost

/**
 * The view of [Field]: one field, or the app's empty cup, drawn by the field module's own view at
 * the element's scale and turn. With [Field.shadow] it draws the soft shadow of a card on the
 * drafting paper round the card, never under it, scaled and turned with the field.
 *
 * The turned drawing and the shadow reach past the rect: nothing here clips them. The registry
 * makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldView(context: Context, fieldDeps: FieldDeps) : ElementView<Field>(context) {
    private val slot = PreviewSlot(fieldDeps, context) { invalidate() }
    private val clock = LoopClock<FieldShot>(this, fieldDeps.previews) { step() }
    private var bone = 0
    private val shadow = CardShadow(FieldTokensGen.page.cornerRadius.toFloat())
    private var field: Field? = null

    /** The frame of its loop it was last asked to show. */
    private var frame: FieldShot? = null

    /** The corner of a ride page's cell, at the field's scale. */
    override var cardRadius: Float? = null
        private set

    init {
        setWillNotDraw(false)
        clipChildren = false
        addView(slot.host, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun bind(e: Field, deps: UiDeps) {
        speakOrHide(e.spoken)
        field = e
        cardRadius = FieldTokensGen.page.cornerRadius * e.scale.toFloat()
        shadow.dress(deps.palette)
        bone = deps.palette.fill
        clock.bind(e.loop)
        show()
        invalidate()
    }

    /** The field, or the frame of now of its loop. */
    private fun show() {
        val e = field ?: return
        frame = clock.now
        slot.show(
            frame ?: e.shot, CardLook.CARD, e.scale.toFloat(), e.rotationDeg.toFloat(), bone = bone,
        )
    }

    /** The next frame. One that was asked for already keeps its place among those that wait. */
    private fun step() {
        if (clock.now != frame) show()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        clock.seen(isVisible)
    }

    override fun onDraw(canvas: Canvas) {
        val field = field ?: return
        if (!field.shadow) return
        val w = slot.shownW
        val h = slot.shownH
        if (w == 0 || h == 0) return
        // The picture on screen, not the element: a new one may still be on its way.
        val turn = slot.shownTurn
        shadow.draw(canvas, w, h, slot.shownScale, turn, width / 2f, height / 2f)
    }
}

/**
 * One field picture of a view: the field module's view [host], and the shot it shows, handed off
 * by [PreviewHandOff]: a new shot cancels the one still on its way; the last picture stays until
 * the new one is ready; the empty cup needs no plan; where nothing was shown yet, the card's
 * skeleton stands in. [onShown] runs each time something is shown, with its size known.
 */
internal class PreviewSlot(
    fieldDeps: FieldDeps,
    context: Context,
    private val onShown: () -> Unit,
) {
    private val previews: FieldPreviews = fieldDeps.previews
    val host = FieldHost(context, fieldDeps.book, fieldDeps.paths).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** The grey of the skeleton's shapes, from the last [show]. */
    private var bone = 0

    private val handOff = PreviewHandOff(
        request = { shot: Shot, onReady: (PreviewFrame) -> Unit ->
            previews.request(shot, onReady)
        },
        face = object : PreviewHandOff.Face<PreviewFrame> {
            override fun field(
                frame: PreviewFrame,
                card: CardLook,
                scale: Float,
                rotationDeg: Float,
                cups: String?,
            ) {
                picture = Picture(frame, card, cups)
                draw(scale, rotationDeg)
                shown(frame.plan.w, frame.plan.h, scale, rotationDeg)
            }

            override fun skeleton(
                skeleton: FieldSkeleton.Card,
                theme: Theme,
                scale: Float,
                rotationDeg: Float,
            ) {
                picture = null
                host.showSkeleton(skeleton, bone, theme, scale, rotationDeg)
                shown(skeleton.w, skeleton.h, scale, rotationDeg)
            }

            override fun cup(words: String, card: CardLook, theme: Theme, scale: Float) {
                picture = null
                host.showEmptyCup(words, card, theme, scale)
                shown(PreviewCell.W, PreviewCell.H, scale, 0f)
            }
        },
    )

    /** A field on screen: its [frame] on its [card], and what stands in its empty cards. */
    private class Picture(val frame: PreviewFrame, val card: CardLook, val cups: String?)

    private var picture: Picture? = null

    /** The field on screen as it was planned; `null` while that is the cup or a skeleton. */
    val frame: PreviewFrame? get() = picture?.frame

    /**
     * How the field on screen differs from its plan, and each that comes after it, while a card of
     * it is in the air (KE-242); `null`: not at all.
     */
    private var bent: ((FieldPlan) -> FieldPlan)? = null

    /** Draws the field on screen as [bent] has it from now on, at its place and scale. */
    fun bend(bent: ((FieldPlan) -> FieldPlan)?) {
        this.bent = bent
        draw(shownScale, shownTurn)
    }

    /** [plan] is the field on screen now, until the next one comes: its cards in a new order. */
    fun settleAs(plan: FieldPlan) {
        val last = picture ?: return
        picture = Picture(last.frame.copy(plan = plan), last.card, last.cups)
    }

    private fun draw(scale: Float, rotationDeg: Float) {
        val now = picture ?: return
        val frame = bent?.let { now.frame.copy(plan = it(now.frame.plan)) } ?: now.frame
        host.show(frame, now.card, scale, rotationDeg, now.cups)
    }

    /** The width and the height of what is shown, unscaled; 0 while nothing is. */
    var shownW = 0
        private set
    var shownH = 0
        private set

    /** The scale and the turn of what is shown. The empty cup is never turned. */
    var shownScale = 1f
        private set
    var shownTurn = 0f
        private set

    /**
     * Shows [shot] on [card], scaled by [scale] and turned by [rotationDeg] about the centre. A
     * skeleton standing in draws its shapes in [bone], the palette's `fill`.
     */
    fun show(shot: Shot, card: CardLook, scale: Float, rotationDeg: Float = 0f, bone: Int) {
        this.bone = bone
        handOff.show(shot, card, scale, rotationDeg)
    }

    /** Drops the picture on its way, if any. */
    fun cancel() = handOff.cancel()

    private fun shown(w: Int, h: Int, scale: Float, turn: Float) {
        shownW = w
        shownH = h
        shownScale = scale
        shownTurn = turn
        onShown()
    }
}

/** The layout params of a child of [w] × [h] px at the top left: placed by its translation. */
internal fun childParams(w: Float, h: Float): FrameLayout.LayoutParams =
    FrameLayout.LayoutParams(ceil(w).toInt(), ceil(h).toInt())
