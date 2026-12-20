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
 *   with its own twin ([IconSet.drawing]). The heart of a heart rate zone is Header's only
 *   ([HeaderIconIds.ZONE_HEART]), so it stands here by Header's id.
 */
enum class IconFamily(val title: String, private val icons: List<IconId>) {
    SPEED(
        "Speed",
        listOf(
            IconIds.SPEED, IconIds.AC_AVG_TIPS_SPEED, IconIds.SP_TR_MAX_SPEED,
            IconIds.LS_BADGE_SPEED, IconIds.LS_BADGE_AVG_SPEED, IconIds.LS_BADGE_MAX_SPEED,
            IconIds.LS_PAST_CHECK_SPEED,
            IconIds.SP_TR_MIN_SPEED,
        ),
    ),
    POWER(
        "Power",
        listOf(
            IconIds.BOLT, IconIds.AC_AVG_TIPS_BOLT, IconIds.SP_TRC_MAX_BOLT,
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
            IconIds.CL_CH_DIM, IconIds.CL_HTT_SKY,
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

    /** The family's icons in [set], in page order. */
    fun ids(set: IconSet): List<IconId> =
        if (set == IconSet.HEADER) icons else icons - HeaderIconIds.ZONE_HEART
}

/**
 * The Icons page's order: the families one after the other, the icons numbered from 1. An icon has
 * one number in both styles, so Baseline leaves out the number of Header's zone heart.
 */
object IconFamilies {
    private val all: List<IconId> = IconFamily.entries.flatMap { it.ids(IconSet.HEADER) }

    private val numbers: Map<IconId, Int> =
        all.withIndex().associate { (index, id) -> id to index + 1 }

    private val families: Map<IconId, IconFamily> = IconFamily.entries
        .flatMap { family -> family.ids(IconSet.HEADER).map { it to family } }.toMap()

    /** Every icon of [set]'s sub-page, family by family. */
    fun icons(set: IconSet): List<IconId> = IconFamily.entries.flatMap { it.ids(set) }

    /** The number of [id] on the page, from 1. Fails for an id the page does not show. */
    fun number(id: IconId): Int = requireNotNull(numbers[id]) { "${id.value} is in no family" }

    /** The family of [id]; `null` for an id the page does not show. */
    fun of(id: IconId): IconFamily? = families[id]
}
