package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNameRows
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesDe : FieldNames {
    override val lang: Lang = Lang("de")

    override val zoneWord: String = "ZONE"

    internal val rows = FieldNameRows(
        lang = lang,
        names = mapOf(
            "ascent" to FieldName("HÖHENMETER", listOf("HM")),
            "ascent_remaining" to FieldName("ÜBRIGE HÖHENMETER", listOf("REST-HM")),
            "ascent_to_poi" to FieldName("HÖHENMETER BIS POI", listOf("HM BIS POI")),
            "avg_cadence" to FieldName("Ø-TRITTFREQUENZ", listOf("Ø-TRITTFR.", "Ø-TF")),
            "avg_hr" to FieldName("Ø-HF", emptyList()),
            "avg_power" to FieldName("Ø-LEISTUNG", listOf("Ø-LEIST.")),
            "avg_speed" to FieldName("Ø-GESCHWINDIGKEIT", listOf("Ø-TEMPO")),
            "battery" to FieldName("AKKU", emptyList()),
            "battery_left" to FieldName("AKKU-RESTZEIT", listOf("AKKUZEIT")),
            "cadence" to FieldName("TRITTFREQUENZ", listOf("TRITTFREQ.", "TRITTFR.")),
            "climb_height" to FieldName("ANSTIEGSHÖHE", listOf("ANSTIEG")),
            "descent_remaining" to FieldName("ÜBRIGE TIEFENMETER", listOf("REST-TM")),
            "descent_to_poi" to FieldName("TIEFENMETER BIS POI", listOf("TM BIS POI")),
            "dist_to_dest" to FieldName("BIS ZUM ZIEL", listOf("BIS ZIEL")),
            "dist_to_top" to FieldName("BIS ZUM GIPFEL", listOf("BIS GIPFEL", "GIPFEL")),
            "distance" to FieldName("DISTANZ", emptyList()),
            "drain" to FieldName("VERBRAUCH", listOf("VERBR.")),
            "elevation" to FieldName("HÖHE", emptyList()),
            "eta" to FieldName("ANKUNFT AM ZIEL", listOf("ANK. AM ZIEL", "ANKUNFT")),
            "eta_at_poi" to FieldName("ANKUNFT AM POI", listOf("ANK. AM POI", "ANK. POI")),
            "eta_at_top" to FieldName("ANKUNFT AM GIPFEL", listOf("ANK. AM GIPFEL", "ANK. GIPFEL")),
            "gear_ratio" to FieldName("ÜBERSETZUNG", listOf("ÜBERSETZ.", "ÜBERS.")),
            "grade" to FieldName("STEIGUNG", emptyList()),
            "grade_to_top" to FieldName("STEIGUNG BIS GIPFEL", listOf("Ø-STEIGUNG", "Ø-STEIG.")),
            "height_to_top" to FieldName(
                "HÖHENMETER BIS GIPFEL",
                listOf(
                    "HM BIS GIPFEL",
                    "NOCH HM",
                ),
            ),
            "hr" to FieldName("HERZFREQUENZ", listOf("HF")),
            "hr_zone" to FieldName("HF-ZONE", emptyList()),
            "interval" to FieldName("INTERVALL", listOf("INTERV.")),
            "interval_left" to FieldName(
                "RESTZEIT INTERVALL",
                listOf(
                    "RESTZEIT INT.",
                    "REST INT.",
                ),
            ),
            "lap_ascent" to FieldName("HÖHENMETER RUNDE", listOf("HM RUNDE", "HM RD.")),
            "lap_avg_cadence" to FieldName("Ø-TRITTFREQ. RUNDE", listOf("Ø-TF RUNDE", "TF RUNDE")),
            "lap_avg_elevation" to FieldName("Ø-HÖHE RUNDE", listOf("Ø-HÖHE")),
            "lap_avg_hr" to FieldName("Ø-HF RUNDE", listOf("HF RUNDE")),
            "lap_avg_power" to FieldName("Ø-LEISTUNG RUNDE", listOf("Ø-W RUNDE", "W RUNDE")),
            "lap_avg_speed" to FieldName("Ø-GESCHW. RUNDE", listOf("TEMPO RUNDE", "TEMPO RD.")),
            "lap_descent" to FieldName("TIEFENMETER RUNDE", listOf("TM RUNDE")),
            "lap_distance" to FieldName("RUNDENDISTANZ", listOf("RUNDENDIST.", "DIST. RD.")),
            "lap_max_cadence" to FieldName(
                "MAX. TRITTFREQ. RUNDE",
                listOf(
                    "MAX. TF RD.",
                    "MAX. RD.",
                ),
            ),
            "lap_max_elevation" to FieldName("MAX. HÖHE RUNDE", listOf("MAX. HÖHE", "MAX.HÖHE")),
            "lap_max_hr" to FieldName("MAX. HF RUNDE", listOf("MAX. HF RD.", "MAX. RD.")),
            "lap_max_power" to FieldName(
                "MAX. LEISTUNG RUNDE",
                listOf(
                    "MAX. W RUNDE",
                    "MAX. W RD.",
                    "MAX. RD.",
                ),
            ),
            "lap_max_speed" to FieldName("MAX. GESCHW. RUNDE", listOf("VMAX RUNDE", "VMAX RD.")),
            "lap_min_elevation" to FieldName("MIN. HÖHE RUNDE", listOf("MIN. HÖHE", "MIN.HÖHE")),
            "lap_np" to FieldName("NP RUNDE", emptyList()),
            "lap_number" to FieldName("RUNDE NR.", listOf("RD. NR.")),
            "lap_time" to FieldName("RUNDENZEIT", listOf("RUNDE")),
            "lap_vam" to FieldName("VAM RUNDE", listOf("VAM RD.")),
            "lap_w_kg" to FieldName("W/KG RUNDE", listOf("W/KG RD.")),
            "last_lap_ascent" to FieldName("HÖHENMETER LETZTE RUNDE", listOf("HM LETZTE", "HM LR")),
            "last_lap_cadence" to FieldName("TRITTFREQ. LETZTE RUNDE", listOf("TF LETZTE")),
            "last_lap_descent" to FieldName(
                "TIEFENMETER LETZTE RUNDE",
                listOf(
                    "TM LETZTE",
                    "TM LR",
                ),
            ),
            "last_lap_distance" to FieldName("DISTANZ LETZTE RUNDE", listOf("DIST. LR")),
            "last_lap_hr" to FieldName("HF LETZTE RUNDE", listOf("HF LETZTE", "HF LR")),
            "last_lap_np" to FieldName("NP LETZTE RUNDE", listOf("NP LETZTE")),
            "last_lap_power" to FieldName("LEISTUNG LETZTE RUNDE", listOf("W LETZTE", "W LR")),
            "last_lap_speed" to FieldName(
                "GESCHW. LETZTE RUNDE",
                listOf(
                    "TEMPO LETZTE",
                    "TEMPO LR",
                ),
            ),
            "last_lap_time" to FieldName("ZEIT LETZTE RUNDE", listOf("ZEIT LETZTE", "ZEIT LR")),
            "last_lap_w_kg" to FieldName("W/KG LETZTE RUNDE", listOf("W/KG LR")),
            "max_cadence" to FieldName("MAX. TRITTFREQ.", listOf("MAX. TF")),
            "max_hr" to FieldName("MAX. HF", emptyList()),
            "max_power" to FieldName("MAX. LEISTUNG", listOf("MAX. W")),
            "max_speed" to FieldName("MAX. GESCHWINDIGKEIT", listOf("VMAX")),
            "paused_time" to FieldName("PAUSENZEIT", listOf("PAUSE")),
            "power" to FieldName("LEISTUNG", emptyList()),
            "power_10s" to FieldName("10S-LEISTUNG", listOf("10S-WATT")),
            "power_3s" to FieldName("3S-LEISTUNG", listOf("3S-WATT")),
            "power_zone" to FieldName("LEISTUNGSZONE", listOf("LEIST.-ZONE", "W-ZONE")),
            "ride_time" to FieldName("FAHRZEIT", emptyList()),
            "speed" to FieldName("GESCHWINDIGKEIT", listOf("GESCHW.")),
            "sunrise" to FieldName("SONNENAUFGANG", listOf("SONNENAUF.", "AUFGANG")),
            "sunset" to FieldName("SONNENUNTERGANG", listOf("SONNENUNT.", "UNTERG.")),
            "target_hr" to FieldName("ZIEL-HF", emptyList()),
            "target_power" to FieldName("ZIELLEISTUNG", listOf("ZIELWATT")),
            "time_of_day" to FieldName("UHRZEIT", emptyList()),
            "time_to_dest" to FieldName("ZEIT BIS ZIEL", listOf("RESTZEIT")),
            "time_to_poi" to FieldName("ZEIT BIS POI", listOf("ZEIT POI", "POI IN")),
            "time_to_sunrise" to FieldName("ZEIT BIS SONNENAUFGANG", listOf("BIS HELL", "HELL")),
            "time_to_sunset" to FieldName(
                "ZEIT BIS SONNENUNTERGANG",
                listOf(
                    "BIS DUNKEL",
                    "DUNKEL",
                ),
            ),
            "time_to_top" to FieldName("ZEIT BIS GIPFEL", listOf("ZEIT GIPFEL", "GIPFEL IN")),
            "to_poi" to FieldName("BIS ZUM POI", listOf("BIS POI")),
            "total_time" to FieldName("GESAMTZEIT", listOf("GESAMT")),
            "vam" to FieldName("VAM", emptyList()),
            "w_kg" to FieldName("W/KG", emptyList()),
            "wind" to FieldName("WIND", emptyList()),
            "zone" to FieldName("ZONE", emptyList()),
        ),
        blendTemplate = "BLEND {0}",
        specialTemplate = "SPECIALTY {0}",
        cards = mapOf(
            "ascent_to_poi" to "HM POI",
            "avg_power" to "Ø-WATT",
            "avg_speed" to "Ø-V",
            "battery_left" to "REICHT",
            "cadence" to "TF",
            "climb_height" to "ANST.",
            "descent_to_poi" to "TM POI",
            "distance" to "DIST.",
            "eta" to "ANK.",
            "eta_at_poi" to "POI AN",
            "eta_at_top" to "TOP AN",
            "grade" to "STEIG.",
            "grade_to_top" to "TOP %",
            "height_to_top" to "HM TOP",
            "interval_left" to "REST",
            "lap_ascent" to "HM RD",
            "lap_avg_cadence" to "TF RD",
            "lap_avg_hr" to "HF RD",
            "lap_avg_power" to "W RD",
            "lap_avg_speed" to "V RD",
            "lap_descent" to "TM RD",
            "lap_distance" to "DIST RD",
            "lap_max_cadence" to "MAX RD",
            "lap_max_elevation" to "MAX RD",
            "lap_max_hr" to "MAX RD",
            "lap_max_power" to "MAX RD",
            "lap_max_speed" to "MAX RD",
            "lap_min_elevation" to "MIN RD",
            "lap_np" to "NP RD",
            "lap_vam" to "VAM RD",
            "lap_w_kg" to "W/KG RD",
            "last_lap_cadence" to "TF LR",
            "last_lap_distance" to "DIST LR",
            "last_lap_np" to "NP LR",
            "last_lap_speed" to "V LR",
            "power" to "WATT",
            "power_10s" to "10S W",
            "power_3s" to "3S W",
            "ride_time" to "ZEIT",
            "speed" to "TEMPO",
            "sunrise" to "AUFG.",
            "sunset" to "UNTERG.",
            "target_power" to "ZIEL W",
            "time_to_dest" to "ZIEL IN",
            "time_to_top" to "TOP IN",
        ),
    )

    override fun name(id: FieldNameId): FieldName = rows.name(id)

    override fun card(id: FieldNameId): FieldName = rows.card(id)

    override fun blend(n: Int): String = rows.blend(n)

    override fun special(n: Int): String = rows.special(n)
}
