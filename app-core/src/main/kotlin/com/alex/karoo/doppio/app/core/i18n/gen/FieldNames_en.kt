package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNameRows
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesEn : FieldNames {
    override val lang: Lang = Lang("en")

    override val zoneWord: String = "ZONE"

    internal val rows = FieldNameRows(
        lang = lang,
        names = mapOf(
            "ascent" to FieldName("ASCENT", emptyList()),
            "ascent_remaining" to FieldName("ASCENT REMAINING", listOf("TO CLIMB")),
            "ascent_to_poi" to FieldName("ASCENT TO POI", listOf("POI ASC")),
            "avg_cadence" to FieldName("AVG CADENCE", listOf("AVG CAD")),
            "avg_hr" to FieldName("AVG HR", emptyList()),
            "avg_power" to FieldName("AVG POWER", listOf("AVG PWR")),
            "avg_speed" to FieldName("AVG SPEED", listOf("AVG SPD")),
            "battery" to FieldName("BATTERY", emptyList()),
            "battery_left" to FieldName("BATTERY LEFT", listOf("BATT LEFT")),
            "cadence" to FieldName("CADENCE", emptyList()),
            "climb_height" to FieldName("CLIMB HEIGHT", listOf("CLIMB")),
            "descent_remaining" to FieldName(
                "DESCENT REMAINING",
                listOf(
                    "DESCENT LEFT",
                    "DESC LEFT",
                ),
            ),
            "descent_to_poi" to FieldName("DESCENT TO POI", listOf("POI DESC")),
            "dist_to_dest" to FieldName("TO DEST", emptyList()),
            "dist_to_top" to FieldName("TO TOP", emptyList()),
            "distance" to FieldName("DISTANCE", emptyList()),
            "drain" to FieldName("DRAIN", emptyList()),
            "elevation" to FieldName("ELEVATION", listOf("ELEV")),
            "eta" to FieldName("ETA AT DEST", listOf("ETA")),
            "eta_at_poi" to FieldName("ETA AT POI", listOf("POI ETA")),
            "eta_at_top" to FieldName("ETA AT TOP", listOf("TOP ETA")),
            "gear_ratio" to FieldName("GEAR RATIO", emptyList()),
            "grade" to FieldName("GRADE", emptyList()),
            "grade_to_top" to FieldName("GRADE TO TOP", listOf("% TO TOP")),
            "height_to_top" to FieldName("HEIGHT TO TOP", listOf("UP TO TOP")),
            "hr" to FieldName("HR", emptyList()),
            "hr_zone" to FieldName("HR ZONE", emptyList()),
            "interval" to FieldName("INTERVAL", emptyList()),
            "interval_left" to FieldName("INTERVAL LEFT", listOf("INT LEFT")),
            "lap_ascent" to FieldName("LAP ASCENT", listOf("LAP ASC")),
            "lap_avg_cadence" to FieldName("LAP AVG CADENCE", listOf("LAP CADENCE", "LAP CAD")),
            "lap_avg_elevation" to FieldName(
                "LAP AVG ELEVATION",
                listOf(
                    "LAP AVG ELEV",
                    "LAP ELEV",
                ),
            ),
            "lap_avg_hr" to FieldName("LAP AVG HR", listOf("LAP HR")),
            "lap_avg_power" to FieldName("LAP AVG POWER", listOf("LAP POWER", "LAP PWR")),
            "lap_avg_speed" to FieldName("LAP AVG SPEED", listOf("LAP SPEED", "LAP SPD")),
            "lap_descent" to FieldName("LAP DESCENT", listOf("LAP DESC")),
            "lap_distance" to FieldName("LAP DISTANCE", listOf("LAP DIST")),
            "lap_max_cadence" to FieldName("LAP MAX CADENCE", listOf("LAP MAX CAD", "LAP MAX")),
            "lap_max_elevation" to FieldName(
                "LAP MAX ELEVATION",
                listOf(
                    "LAP MAX ELEV",
                    "LAP MAX",
                ),
            ),
            "lap_max_hr" to FieldName("LAP MAX HR", listOf("LAP MAX")),
            "lap_max_power" to FieldName("LAP MAX POWER", listOf("LAP MAX PWR", "LAP MAX")),
            "lap_max_speed" to FieldName("LAP MAX SPEED", listOf("LAP MAX")),
            "lap_min_elevation" to FieldName(
                "LAP MIN ELEVATION",
                listOf(
                    "LAP MIN ELEV",
                    "LAP MIN",
                ),
            ),
            "lap_np" to FieldName("LAP NP", emptyList()),
            "lap_number" to FieldName("LAP #", emptyList()),
            "lap_time" to FieldName("LAP TIME", emptyList()),
            "lap_vam" to FieldName("LAP VAM", emptyList()),
            "lap_w_kg" to FieldName("LAP W/KG", emptyList()),
            "last_lap_ascent" to FieldName("LAST LAP ASCENT", listOf("LL ASCENT", "LL ASC")),
            "last_lap_cadence" to FieldName("LAST LAP CADENCE", listOf("LL CADENCE", "LL CAD")),
            "last_lap_descent" to FieldName("LAST LAP DESCENT", listOf("LL DESCENT", "LL DESC")),
            "last_lap_distance" to FieldName("LAST LAP DISTANCE", listOf("LL DIST")),
            "last_lap_hr" to FieldName("LAST LAP HR", listOf("LL HR")),
            "last_lap_np" to FieldName("LAST LAP NP", listOf("LL NP")),
            "last_lap_power" to FieldName("LAST LAP POWER", listOf("LL POWER", "LL PWR")),
            "last_lap_speed" to FieldName("LAST LAP SPEED", listOf("LL SPEED", "LL SPD")),
            "last_lap_time" to FieldName("LAST LAP TIME", listOf("LL TIME")),
            "last_lap_w_kg" to FieldName("LAST LAP W/KG", listOf("LL W/KG")),
            "max_cadence" to FieldName("MAX CADENCE", listOf("MAX CAD")),
            "max_hr" to FieldName("MAX HR", emptyList()),
            "max_power" to FieldName("MAX POWER", listOf("MAX PWR")),
            "max_speed" to FieldName("MAX SPEED", listOf("MAX SPD")),
            "paused_time" to FieldName("PAUSED TIME", listOf("PAUSED")),
            "power" to FieldName("POWER", emptyList()),
            "power_10s" to FieldName("10S POWER", listOf("10S PWR")),
            "power_3s" to FieldName("3S POWER", emptyList()),
            "power_zone" to FieldName("POWER ZONE", listOf("PWR ZONE")),
            "ride_time" to FieldName("RIDE TIME", emptyList()),
            "speed" to FieldName("SPEED", emptyList()),
            "sunrise" to FieldName("SUNRISE", emptyList()),
            "sunset" to FieldName("SUNSET", emptyList()),
            "target_hr" to FieldName("TARGET HR", listOf("TGT HR")),
            "target_power" to FieldName("TARGET POWER", listOf("TGT POWER", "TGT PWR")),
            "time_of_day" to FieldName("TIME OF DAY", listOf("TIME")),
            "time_to_dest" to FieldName("TIME TO DEST", listOf("ARRIVE IN")),
            "time_to_poi" to FieldName("TIME TO POI", listOf("POI IN")),
            "time_to_sunrise" to FieldName("TIME TO SUNRISE", listOf("SUNRISE IN", "SUNRISE")),
            "time_to_sunset" to FieldName("TIME TO SUNSET", listOf("SUNSET IN", "SUNSET")),
            "time_to_top" to FieldName("TIME TO TOP", listOf("TOP IN")),
            "to_poi" to FieldName("TO POI", emptyList()),
            "total_time" to FieldName("TOTAL TIME", listOf("TOTAL")),
            "vam" to FieldName("VAM", emptyList()),
            "w_kg" to FieldName("W/KG", emptyList()),
            "wind" to FieldName("WIND", emptyList()),
            "zone" to FieldName("ZONE", emptyList()),
        ),
        blendTemplate = "BLEND {0}",
    )

    override fun name(id: FieldNameId): FieldName = rows.name(id)

    override fun blend(n: Int): String = rows.blend(n)
}
