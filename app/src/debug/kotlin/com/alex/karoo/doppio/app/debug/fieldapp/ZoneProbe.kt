package com.alex.karoo.doppio.app.debug.fieldapp

import android.util.Log
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import com.alex.karoo.doppio.app.field.LegendCut
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import java.util.Locale

/**
 * DEBUG ONLY, a proof of concept ([HeaderLegend]): a heart-rate zone icon of its own, the heart
 * with three ascending bars in the legend column, as the zone chip's meter, where today the zone
 * shows the plain heart. The bars stand on the heart's bottom line, [GAP] units from the heart's
 * widest point at their height (decided).
 *
 * Only the Header legend variants show it ([swap]); today's Baseline keeps the plain heart.
 */
object ZoneProbe {
    /** The heart with the zone bars. */
    val HEART = IconId("probe_zone_heart")

    /** The clear units between the heart and the bars, at the bars' height. */
    private const val GAP = 1.5

    /** A little past the clear room, so the bars only just keep [GAP]. */
    private const val CLEAR = 0.05


    /** Each bar's width, the room between two, and their heights, short to tall. */
    private const val BAR_W = 2.4
    private const val BAR_GAP = 1.3
    private val HEIGHTS = listOf(4.5, 7.5, 10.5)

    private val path: IconPath? by lazy {
        val heart = IconPathsGen.of(IconIds.HR_HEART) ?: return@lazy null
        val ink = IconInkGen.shapeOf(IconIds.HR_HEART) ?: return@lazy null
        val bottom = ink.bottom
        val shape = LegendCut.Shape(heart.d, evenOdd = false)
        val right = LegendCut.right(shape, bottom - HEIGHTS.max() - GAP, bottom + GAP)
            ?: return@lazy null
        fun bars(left: Double) = HEIGHTS.mapIndexed { i, h ->
            val x = left + i * (BAR_W + BAR_GAP)
            val top = bottom - h
            "M${n(x)},${n(top)}L${n(x + BAR_W)},${n(top)}L${n(x + BAR_W)},${n(bottom)}" +
                "L${n(x)},${n(bottom)}Z"
        }.joinToString("")
        // Decided: [GAP] from the heart's widest point at the bars' height, not the real outlines.
        val bars = bars(right + GAP + CLEAR)
        val gap = LegendCut.distance(shape, listOf(LegendCut.Shape(bars, evenOdd = false)))
        Log.d("HeaderLegend", "gap probe_zone_heart CENTRE ZONE " +
            String.format(Locale.ROOT, "%.2f", gap))
        IconPath(heart.d + bars, IconPaint.Fill(evenOdd = false), IconOrigin.OWN)
    }

    /** The zone heart's path; `null` for any other id. */
    fun path(id: IconId): IconPath? = if (id == HEART) path else null

    /** The zone heart's ink, the heart's: the bars stand inside its rows. */
    fun ink(id: IconId): InkBox? = if (id == HEART) IconInkGen.of(IconIds.HR_HEART) else null

    /** The zone heart's shape, the heart's. */
    fun shapeInk(id: IconId): InkBox? =
        if (id == HEART) IconInkGen.shapeOf(IconIds.HR_HEART) else null

    /** [content] with a heart-rate zone's plain heart swapped for the zone heart. */
    fun swap(content: FieldContent): FieldContent {
        if (content !is FieldContent.Values) return content
        fun swap(second: Second): Second = when (second) {
            is Second.Zone ->
                if (second.icon == IconIds.HR_HEART) second.copy(icon = HEART) else second
            is Second.Held -> second.copy(last = swap(second.last))
            else -> second
        }
        return content.second?.let { content.copy(second = swap(it)) } ?: content
    }

    private fun n(v: Double): String = String.format(Locale.ROOT, "%.2f", v)
}
