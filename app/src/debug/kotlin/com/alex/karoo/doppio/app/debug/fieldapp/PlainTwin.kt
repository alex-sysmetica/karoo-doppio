package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds

/**
 * The plain drawing an icon is built on, for the Plain icon layer of the Icons page: outlined
 * behind the icon, it shows what the icon's marks, cuts and details change. Every plain drawing
 * is one of the app's own icons, [PLAIN].
 *
 * - The speed, power, heart-rate and cadence families stand on their family's plain drawing,
 *   except the W/KG icons, which are built on none.
 * - An ascent stands on ASCENT's drawing, a VAM on SPEED's, a watch or a sun's time-to on
 *   TIMER's, a distance or a route on DISTANCE's.
 *
 * [of] is `null` for a plain drawing itself and for an icon built on none of them: TIME OF DAY's
 * clock and GRADE among them, as no other icon is built on them.
 */
object PlainTwin {
    /** The plain drawings an icon can stand on. */
    val PLAIN: List<IconId> = listOf(
        IconIds.SPEED, IconIds.BOLT, IconIds.HR_HEART, IconIds.CD_CRANK, IconIds.LS_ASCENT,
        IconIds.TIMER, IconIds.NV_DISTANCE,
    )

    private val BY_FAMILY: Map<IconFamily, IconId> = mapOf(
        IconFamily.SPEED to IconIds.SPEED,
        IconFamily.POWER to IconIds.BOLT,
        IconFamily.HEART_RATE to IconIds.HR_HEART,
        IconFamily.CADENCE to IconIds.CD_CRANK,
    )

    /** The icons built on the stopwatch. */
    private val WATCHES: Set<IconId> = setOf(
        IconIds.TIMER, IconIds.BT_TIMER_PLAY_LG, IconIds.BT_TIMER_PAUSE, IconIds.LS_NOTCH_TIMER,
        IconIds.LS_PAST_CHECK_TIMER, IconIds.TT_WATCH_PEAKS, IconIds.NV_WATCH_FLAG,
        IconIds.NV_WATCH_PIN, IconIds.WK_WATCH_WEDGE, IconIds.BT_LEFT_WATCH,
    )

    /** The plain drawing behind [id]; `null` for a plain drawing itself or none. */
    fun of(id: IconId): IconId? = twin(id)?.takeIf { it != id }

    private fun twin(id: IconId): IconId? {
        val name = id.value
        val family = IconFamilies.of(id)
        val byFamily = family?.let { BY_FAMILY[it] }
        return when {
            "wkg" in name -> null
            byFamily != null -> byFamily
            "ascent" in name -> IconIds.LS_ASCENT
            "vam" in name -> IconIds.SPEED
            id in WATCHES || name.startsWith("nv_ts") -> IconIds.TIMER
            family == IconFamily.DISTANCE -> IconIds.NV_DISTANCE
            else -> null
        }
    }
}
