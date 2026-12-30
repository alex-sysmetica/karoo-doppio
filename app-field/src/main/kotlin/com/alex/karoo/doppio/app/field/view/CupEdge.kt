package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The empty cup's dashed edge, in preview-cell px: a [LINE] px grey line of [DASH] px dashes and
 * [GAP] px gaps, as judged on the Karoo (KE-104). The build's first edge, a 1 px line of
 * 3 px dashes, could hardly be seen at a card's 0.8. Plain Kotlin, so a JVM test reaches it.
 */
object CupEdge {
    const val LINE = 2f
    const val DASH = 16f
    const val GAP = 10f

    /** The inset of the stroked frame: the line lies inside the card's outline. */
    const val INSET = LINE / 2

    /** The corner radius of the stroked frame. */
    val radius: Float = FieldTokensGen.page.cornerRadius - INSET

    /** The length of the stroked frame, once round. */
    val perimeter: Float =
        perimeterOf(PreviewCell.W, PreviewCell.H)

    /** The length of the stroked frame of a card of [w] × [h] with corners of [r], once round. */
    fun perimeterOf(w: Int, h: Int, r: Float = radius): Float {
        val straight = (w - 2 * INSET - 2 * r) + (h - 2 * INSET - 2 * r)
        return 2 * straight + 2 * PI.toFloat() * r
    }

    /**
     * The dash and the gap, stretched alike so a whole number of them goes once round
     * [perimeter]: every gap is the same, so no two dashes close up where the path starts (in the
     * first draw two dashes nearly met at the top-left corner).
     */
    fun intervals(perimeter: Float = this.perimeter): FloatArray {
        val period = DASH + GAP
        val n = max(1, (perimeter / period).roundToInt())
        val stretch = perimeter / (n * period)
        return floatArrayOf(DASH * stretch, GAP * stretch)
    }
}
