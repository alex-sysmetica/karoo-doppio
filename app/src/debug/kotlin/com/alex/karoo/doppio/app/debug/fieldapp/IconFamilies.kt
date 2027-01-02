package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds

/**
 * A family of value icons on the field app's Icons page, in the order of the value picker: a
 * plain icon and the icons built on it or beside it, siblings side by side, those no value uses
 * yet last. Every icon stands in exactly one family; a new one is added here by hand.
 *
 * - [title]: the family's heading.
 * - [icons]: its icons, in page order, by the ids the values name. Each style draws a marked one
 *   with its own twin ([IconSet.drawing]). A zone names the plain heart or bolt, as its value
 *   does, so its icon stands here by the id of Header's twin ([ZONES]).
 */
enum class IconFamily(val title: String, val icons: List<IconId>) {
    SPEED(
        "Speed",
        listOf(
            IconIds.SPEED, IconIds.AC_AVG_TIPS_SPEED, IconIds.SP_TR_MAX_SPEED,
            IconIds.LS_BADGE_SPEED, IconIds.LS_BADGE_AVG_SPEED, IconIds.LS_BADGE_MAX_SPEED,
            IconIds.LS_PAST_CHECK_SPEED, IconIds.CL_BADGE_AVG_SPEED,
            IconIds.SP_TR_MIN_SPEED,
        ),
    ),
    POWER(
        "Power",
        listOf(
            IconIds.BOLT, HeaderIconIds.ZONE_BOLT, IconIds.AC_AVG_TIPS_BOLT,
            IconIds.SP_TRC_MAX_BOLT,
            IconIds.WK_TGT_MOD_14_TR_BOLT,
            IconIds.LS_BADGE_BOLT, IconIds.LS_BADGE_AVG_BOLT, IconIds.LS_BADGE_MAX_BOLT,
            IconIds.LS_PAST_CHECK_BOLT,
            IconIds.SG_WKG, IconIds.LS_WKG_WEIGHT, IconIds.LS_LAST_WKG_WEIGHT,
            IconIds.SP_TRC_MIN_BOLT,
        ),
    ),
    HEART_RATE(
        "Heart rate",
        listOf(
            IconIds.HR_HEART, HeaderIconIds.ZONE_HEART, IconIds.AC_AVG_TIPS_HEART,
            IconIds.WK_TGT_MOD_14_BR_HEART,
            IconIds.LS_BADGE_HEART, IconIds.LS_BADGE_AVG_HEART, IconIds.LS_TOP_MAX_HEART,
            IconIds.LS_PAST_CHECK_HEART,
            IconIds.SP_TR_MAX_HEART, IconIds.SP_TR_MIN_HEART,
        ),
    ),
    CADENCE(
        "Cadence",
        listOf(
            IconIds.CD_CRANK, IconIds.AC_AVG_TIPS_CADENCE,
            IconIds.LS_BADGE_CADENCE, IconIds.LS_BADGE_AVG_CADENCE, IconIds.LS_TOP_MAX_CADENCE,
            IconIds.LS_LAST_CADENCE,
            IconIds.SP_TRK_MAX_CADENCE, IconIds.SP_TRK_MIN_CADENCE,
        ),
    ),
    ELEVATION(
        "Elevation",
        listOf(
            IconIds.SG_ELEV_SEA,
            IconIds.LS_BADGE_ELEV, IconIds.LS_BADGE_AVG_ELEV,
            IconIds.LS_BADGE_MAX_ELEV, IconIds.LS_BADGE_MIN_ELEV,
        ),
    ),
    CLIMB(
        "Climb",
        listOf(
            IconIds.CL_GRADE, IconIds.CL_GTT_LEFT,
            IconIds.LS_ASCENT, IconIds.TT_ASCENT_REM, IconIds.TT_ASCENT_POI,
            IconIds.LS_BADGE_ASCENT, IconIds.LS_LAST_ASCENT,
            IconIds.TT_DESCENT_REM, IconIds.TT_DESCENT_POI,
            IconIds.LS_BADGE_DESCENT, IconIds.LS_LAST_DESCENT,
            IconIds.CL_VAM_NEEDLE, IconIds.LS_BADGE_VAM,
            IconIds.CL_CH_DIM, IconIds.CL_HTT_SKY, IconIds.CL_NO_SKY,
        ),
    ),
    DISTANCE(
        "Distance and places",
        listOf(
            IconIds.NV_DISTANCE, IconIds.LS_BADGE_DISTANCE, IconIds.LS_LAST_DISTANCE,
            IconIds.NV_ROUTE_FLAG, IconIds.NV_ROUTE_PIN, IconIds.TT_ROUTE_SUMMIT,
        ),
    ),
    TIME(
        "Time",
        listOf(
            IconIds.TIMER, IconIds.BT_TIMER_PLAY_LG, IconIds.BT_TIMER_PAUSE,
            IconIds.LS_NOTCH_TIMER, IconIds.LS_PAST_CHECK_TIMER,
            IconIds.TT_WATCH_PEAKS, IconIds.NV_WATCH_FLAG, IconIds.NV_WATCH_PIN,
            IconIds.NV_CLOCK, IconIds.NV_MTN_CLOCK, IconIds.NV_FLAG_CLOCK_A28,
            IconIds.NV_PIN_CLOCK_NEST,
        ),
    ),
    SUN(
        "Sun",
        listOf(
            IconIds.NV_SUNRISE, IconIds.NV_SUNSET, IconIds.NV_TSR_ARR_TR, IconIds.NV_TSUN_ARR_TR,
        ),
    ),
    TEMPERATURE(
        "Temperature",
        listOf(
            IconIds.TP_AIR, IconIds.TP_MIN_AIR, IconIds.TP_MAX_AIR, IconIds.TP_AVG_AIR,
            IconIds.TP_CORE, IconIds.TP_AVG_CORE, IconIds.TP_MAX_CORE,
            IconIds.TP_BADGE_CORE, IconIds.TP_BADGE_AVG_CORE, IconIds.TP_BADGE_MAX_CORE,
            IconIds.TP_SKIN, IconIds.TP_AVG_SKIN, IconIds.TP_MAX_SKIN,
            IconIds.TP_BADGE_SKIN, IconIds.TP_BADGE_AVG_SKIN, IconIds.TP_BADGE_MAX_SKIN,
        ),
    ),
    BATTERY(
        "Battery",
        listOf(IconIds.BT_BAT_LEVEL, IconIds.BT_DRAIN, IconIds.BT_LEFT_WATCH),
    ),
    WORKOUT(
        "Workout and lap number",
        listOf(IconIds.WK_IV_BARS, IconIds.WK_WATCH_WEDGE, IconIds.LS_NO_HASH),
    ),
    OTHER(
        "Placeholder and wind",
        listOf(IconIds.DP_GLYPH, IconIds.WIND),
    ),
    ;

    companion object {
        /** The icons of the zones, by the ids they have on the page, and the plain icon of each. */
        val ZONES: Map<IconId, IconId> = mapOf(
            HeaderIconIds.ZONE_HEART to IconIds.HR_HEART,
            HeaderIconIds.ZONE_BOLT to IconIds.BOLT,
        )
    }
}

/**
 * The Icons page's order: the families one after the other, the icons numbered from 1. An icon has
 * one number, and one place, in both styles.
 */
object IconFamilies {
    /** Every icon of a sub-page, family by family. */
    val icons: List<IconId> = IconFamily.entries.flatMap { it.icons }

    private val numbers: Map<IconId, Int> =
        icons.withIndex().associate { (index, id) -> id to index + 1 }

    private val families: Map<IconId, IconFamily> = IconFamily.entries
        .flatMap { family -> family.icons.map { it to family } }.toMap()

    /** The number of [id] on the page, from 1. Fails for an id the page does not show. */
    fun number(id: IconId): Int = requireNotNull(numbers[id]) { "${id.value} is in no family" }

    /** The family of [id]; `null` for an id the page does not show. */
    fun of(id: IconId): IconFamily? = families[id]
}
