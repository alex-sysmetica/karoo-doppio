package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldSkeleton
import com.alex.karoo.doppio.app.ui.Cancellable

/**
 * What one preview slot shows as its shots come and go. A new shot cancels the one still on its
 * way, then:
 * - the empty cup shows at once: it needs no plan;
 * - a field whose frame is kept shows at once, as [request] answers at once;
 * - a field still being planned leaves the last picture in place until its frame comes. Where no
 *   picture was shown yet, its card's skeleton stands in meanwhile ([standsIn]; KE-101, stand-in
 *   C), so a card never sits as a white gap and the field comes into a frame already in place.
 *
 * Plain Kotlin, so a JVM test reaches it: [request] plans a shot, [face] draws. [F] is the frame
 * a plan gives.
 */
internal class PreviewHandOff<F>(
    private val request: (Shot, (F) -> Unit) -> Cancellable,
    private val face: Face<F>,
) {
    /** What a slot draws. */
    interface Face<F> {
        /** The planned field [frame] on [card], scaled and turned. */
        fun field(frame: F, card: CardLook, scale: Float, rotationDeg: Float)

        /** The skeleton of a field still being planned in [theme], its [bones]. */
        fun skeleton(
            bones: List<FieldSkeleton.Bone>,
            theme: Theme,
            scale: Float,
            rotationDeg: Float,
        )

        /** The empty cup with its [words], in [theme]. It is never turned. */
        fun cup(words: String, card: CardLook, theme: Theme, scale: Float)
    }

    private var shot: Shot? = null
    private var pending: Cancellable? = null

    /** Whether a picture, a field or the cup, was shown. The skeleton is none. */
    private var pictured = false

    /** Shows [shot] on [card], scaled by [scale] and turned by [rotationDeg] about the centre. */
    fun show(shot: Shot, card: CardLook, scale: Float, rotationDeg: Float) {
        cancel()
        this.shot = shot
        if (shot is FieldShot && shot.content == null) {
            face.cup(shot.emptyWords.orEmpty(), card, shot.palette.theme, scale)
            pictured = true
            return
        }
        pending = request(shot) { frame ->
            if (this.shot !== shot) return@request
            pending = null
            face.field(frame, card, scale, rotationDeg)
            pictured = true
        }
        val field = shot as? FieldShot ?: return
        if (!pictured && standsIn(field, card)) {
            face.skeleton(skeletonOf(field), field.palette.theme, scale, rotationDeg)
        }
    }

    /** Drops the picture on its way, if any. */
    fun cancel() {
        pending?.cancel()
        pending = null
    }
}

/**
 * The skeleton's shapes for [shot]: its layout's, without the parts it does not draw, a Single
 * shot's second value and its icon, and the icons when Data icons is off.
 */
internal fun skeletonOf(shot: FieldShot): List<FieldSkeleton.Bone> {
    val values = shot.content as? FieldContent.Values
    return FieldSkeleton.bones(
        shot.style.layout,
        second = values == null || values.second != null,
        icons = shot.style.dataIcons,
    )
}

/**
 * Whether [shot] on [card] has a skeleton while it is being planned: a field with a plan, on its
 * card, in the preview cell the skeleton is drawn for. The empty cup needs no plan, and a zone
 * chip has no card.
 */
internal fun standsIn(shot: Shot, card: CardLook): Boolean =
    card == CardLook.CARD && shot is FieldShot && shot.content != null &&
        shot.cellKey == PreviewCell.KEY
