package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.widget.FrameLayout
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldSkeleton
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.ui.FieldPreviews
import com.alex.karoo.doppio.ui.android.UiPalette
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.ceil
import kotlin.math.max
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
    private val shadow = CardShadow()
    private var field: Field? = null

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
        slot.show(
            e.shot, CardLook.CARD, e.scale.toFloat(), e.rotationDeg.toFloat(),
            bone = deps.palette.fill,
        )
        invalidate()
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
            ) {
                host.show(frame, card, scale, rotationDeg)
                shown(frame.plan.w, frame.plan.h, scale, rotationDeg)
            }

            override fun skeleton(
                bones: List<FieldSkeleton.Bone>,
                scale: Float,
                rotationDeg: Float,
            ) {
                host.showSkeleton(bones, bone, scale, rotationDeg)
                shown(PreviewCell.W, PreviewCell.H, scale, rotationDeg)
            }

            override fun cup(words: String, card: CardLook, scale: Float) {
                host.showEmptyCup(words, card, scale)
                shown(PreviewCell.W, PreviewCell.H, scale, 0f)
            }
        },
    )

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

/**
 * The soft shadow of a field's card on the drafting paper: a blur of 6 px, 2 px down, round the
 * card and never under it, as the panel draws it round its inner field. Drawn in the field's own
 * frame: scaled from the top-left corner and turned about the view's centre with the field.
 *
 * The blur is made once, on the CPU, into a bitmap the size of the scaled card and its margin,
 * then only that bitmap is drawn. Blurring the card on every draw cost each frame of a page's
 * zoom some 4 ms and its first frames 10 to 25 ms more on the Karoo, as the zoom's scale changes
 * from frame to frame, so More on the menu opened sluggishly the first time (KE-108).
 */
internal class CardShadow {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val card = Path()
    private var ink = 0
    private var ground = 0
    private var baked: Baked? = null

    /** Takes the shadow's colour, and an opaque ground for the card that is never drawn. */
    fun dress(palette: UiPalette) {
        if (palette.cellShadow != ink || palette.page != ground) baked = null
        ink = palette.cellShadow
        ground = palette.page
    }

    /**
     * Draws the shadow of a card of [w] × [h], scaled by [scale] and turned by [rotationDeg] about
     * ([pivotX], [pivotY]). The scale is worked into the sizes, not the canvas, so the blur is as
     * wide as the scaled card's.
     */
    fun draw(
        canvas: Canvas,
        w: Int,
        h: Int,
        scale: Float,
        rotationDeg: Float,
        pivotX: Float,
        pivotY: Float,
    ) {
        val shadow = bake(w, h, scale)
        val save = canvas.save()
        if (rotationDeg != 0f) canvas.rotate(rotationDeg, pivotX, pivotY)
        canvas.drawBitmap(shadow.bitmap, -shadow.margin, -shadow.margin, bitmapPaint)
        canvas.restoreToCount(save)
    }

    /** The shadow of a card of [w] × [h] at [scale], made once and kept while they stay. */
    private fun bake(w: Int, h: Int, scale: Float): Baked {
        baked?.takeIf { it.w == w && it.h == h && it.scale == scale }?.let { return it }
        val cardW = w * scale
        val cardH = h * scale
        // Three sigmas hold the whole blur; the offset down comes on top.
        val margin = ceil(BLUR_REACH * SIGMA * scale + DOWN * scale).toInt().toFloat()
        val bitmap = Bitmap.createBitmap(
            ceil(cardW + 2 * margin).toInt(),
            ceil(cardH + 2 * margin).toInt(),
            Bitmap.Config.ARGB_8888,
        )
        // No density: any canvas draws it pixel for pixel, as the picture slots' bitmaps.
        bitmap.density = Bitmap.DENSITY_NONE
        val radius = FieldTokensGen.page.cornerRadius * scale
        card.rewind()
        card.addRoundRect(0f, 0f, cardW, cardH, radius, radius, Path.Direction.CW)
        paint.color = ground
        paint.setShadowLayer(blurRadius(scale), 0f, DOWN * scale, ink)
        Canvas(bitmap).apply {
            translate(margin, margin)
            clipOutPath(card)
            drawPath(card, paint)
        }
        return Baked(w, h, scale, bitmap, margin).also { baked = it }
    }

    private class Baked(
        val w: Int,
        val h: Int,
        val scale: Float,
        val bitmap: Bitmap,
        val margin: Float,
    )

    /** The radius `setShadowLayer` takes for a blur of sigma `SIGMA × scale`. */
    private fun blurRadius(scale: Float): Float =
        max(MIN_RADIUS, (SIGMA * scale - SIGMA_BASE) / SIGMA_PER_RADIUS)

    private companion object {
        /** A blur of 6 px: sigma 3. */
        const val SIGMA = 3f
        const val DOWN = 2f

        /** How many sigmas from the card's edge the blur still shows. */
        const val BLUR_REACH = 3f

        // Skia turns a shadow's radius into the blur's sigma as 0.57735 × radius + 0.5.
        const val SIGMA_PER_RADIUS = 0.57735f
        const val SIGMA_BASE = 0.5f

        /** A radius of 0 would draw no shadow at all. */
        const val MIN_RADIUS = 0.1f
    }
}

/** The layout params of a child of [w] × [h] px at the top left: placed by its translation. */
internal fun childParams(w: Float, h: Float): FrameLayout.LayoutParams =
    FrameLayout.LayoutParams(ceil(w).toInt(), ceil(h).toInt())
