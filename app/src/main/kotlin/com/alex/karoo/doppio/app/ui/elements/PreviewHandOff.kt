package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.SpecialCell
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
 *   So it does when that picture is of the other theme: no light card stays on a page that turned
 *   dark (KE-176).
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
        /**
         * The planned field [frame] on [card], scaled and turned. [cups]: what stands in its empty
         * cards ([FieldShot.emptyWords]).
         */
        fun field(frame: F, card: CardLook, scale: Float, rotationDeg: Float, cups: String?)

        /** The [skeleton] of a field still being planned in [theme], scaled and turned. */
        fun skeleton(
            skeleton: FieldSkeleton.Card,
            theme: Theme,
            scale: Float,
            rotationDeg: Float,
        )

        /** The empty cup with its [words], in [theme]. It is never turned. */
        fun cup(words: String, card: CardLook, theme: Theme, scale: Float)
    }

    private var shot: Shot? = null
    private var pending: Cancellable? = null

    /** The theme of the picture, a field or the cup, that was shown. The skeleton is none. */
    private var pictured: Theme? = null

    /** Shows [shot] on [card], scaled by [scale] and turned by [rotationDeg] about the centre. */
    fun show(shot: Shot, card: CardLook, scale: Float, rotationDeg: Float) {
        cancel()
        this.shot = shot
        if (shot is FieldShot && shot.content == null) {
            face.cup(shot.emptyWords.orEmpty(), card, shot.palette.theme, scale)
            pictured = shot.palette.theme
            return
        }
        pending = request(shot) { frame ->
            if (this.shot !== shot) return@request
            pending = null
            face.field(frame, card, scale, rotationDeg, (shot as? FieldShot)?.emptyWords)
            pictured = shot.theme
        }
        val field = shot as? FieldShot ?: return
        if (pictured != field.theme && standsIn(field, card)) {
            face.skeleton(skeletonOf(field), field.theme, scale, rotationDeg)
            pictured = null
        }
    }

    /** Drops the picture on its way, if any. */
    fun cancel() {
        pending?.cancel()
        pending = null
    }
}

/** The theme [this] is drawn in. */
private val Shot.theme: Theme
    get() = when (this) {
        is FieldShot -> palette.theme
        is ChipShot -> palette.theme
        is BarShot -> palette.theme
    }

/**
 * The skeleton for [shot]: its layout's shapes, or those of a row of cards, whole or in small, or
 * of one of them, without the parts it does not draw: an empty card, a Single shot's second value
 * and its icon, and the icons when Data icons is off.
 */
internal fun skeletonOf(shot: FieldShot): FieldSkeleton.Card {
    val icons = shot.style.dataIcons
    val content = shot.content
    if (content is FieldContent.Cards) {
        val seconds = content.cards.map { card -> card?.let { it.second != null } }
        val alone = shot.card?.let(seconds::getOrNull)
        return when {
            alone != null -> FieldSkeleton.rowCard(alone, icons)
            shot.cellKey == PreviewCell.KEY -> FieldSkeleton.smallRow(seconds, icons)
            else -> FieldSkeleton.row(seconds, icons)
        }
    }
    val second = content !is FieldContent.Values || content.second != null
    return FieldSkeleton.card(FieldSkeleton.bones(shot.style.layout, second, icons))
}

/**
 * Whether [shot] on [card] has a skeleton while it is being planned: a field with a plan, on its
 * card, in the cell the skeleton is drawn for: the preview cell, or a specialty field's. The
 * empty cup needs no plan, and a zone's chip or bar has no card.
 */
internal fun standsIn(shot: Shot, card: CardLook): Boolean {
    if (card != CardLook.CARD || shot !is FieldShot) return false
    return when (shot.content) {
        null -> false
        is FieldContent.Cards -> shot.cellKey == SpecialCell.KEY || shot.cellKey == PreviewCell.KEY
        else -> shot.cellKey == PreviewCell.KEY
    }
}
