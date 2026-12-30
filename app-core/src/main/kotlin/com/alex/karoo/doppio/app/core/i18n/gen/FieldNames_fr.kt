package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNameRows
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesFr : FieldNames {
    override val lang: Lang = Lang("fr")

    override val zoneWord: String = "ZONE"

    internal val rows = FieldNameRows(
        lang = lang,
        names = mapOf(
            "ascent" to FieldName("DÉNIVELÉ", listOf("D+")),
            "ascent_remaining" to FieldName("DÉNIVELÉ RESTANT", listOf("D+ RESTANT", "D+ REST.")),
            "ascent_to_poi" to FieldName("D+ JUSQU’AU POI", listOf("D+ POI")),
            "avg_cadence" to FieldName("CADENCE MOY.", listOf("CAD. MOY.")),
            "avg_hr" to FieldName("FC MOY.", emptyList()),
            "avg_power" to FieldName("PUISSANCE MOY.", listOf("PUISS. MOY.", "W MOY.")),
            "avg_speed" to FieldName("VITESSE MOY.", listOf("VIT. MOY.")),
            "battery" to FieldName("BATTERIE", emptyList()),
            "battery_left" to FieldName("AUTONOMIE", listOf("AUTON.")),
            "cadence" to FieldName("CADENCE", emptyList()),
            "climb_avg_speed" to FieldName(
                "VITESSE MOY. MONTÉE",
                listOf("VIT. MOY. MONTÉE", "VIT. MONTÉE", "VIT. MONT."),
            ),
            "climb_height" to FieldName("D+ DE LA MONTÉE", listOf("D+ MONTÉE", "MONTÉE")),
            "climb_number" to FieldName("MONTÉE N°", listOf("MONT. N°")),
            "descent_remaining" to FieldName("DESCENTE RESTANTE", listOf("D− RESTANT", "D− REST.")),
            "descent_to_poi" to FieldName("D− JUSQU’AU POI", listOf("D− POI")),
            "dist_to_dest" to FieldName("DIST. RESTANTE", listOf("DIST. REST.", "RESTE")),
            "dist_to_top" to FieldName("DIST. SOMMET", listOf("AU SOMMET", "SOMMET")),
            "distance" to FieldName("DISTANCE", emptyList()),
            "drain" to FieldName("CONSO BATTERIE", listOf("CONSO BATT.", "CONSO")),
            "elevation" to FieldName("ALTITUDE", emptyList()),
            "eta" to FieldName("HEURE D’ARRIVÉE", listOf("ARRIVÉE")),
            "eta_at_poi" to FieldName("ARRIVÉE AU POI", listOf("ARR. POI")),
            "eta_at_top" to FieldName("ARRIVÉE AU SOMMET", listOf("ARR. SOMMET", "ARR. SOM.")),
            "gear_ratio" to FieldName("BRAQUET", emptyList()),
            "grade" to FieldName("PENTE", emptyList()),
            "grade_to_top" to FieldName(
                "PENTE JUSQU’AU SOMMET",
                listOf(
                    "PENTE RESTANTE",
                    "PENTE REST.",
                    "% SOMMET",
                ),
            ),
            "height_to_top" to FieldName("D+ JUSQU’AU SOMMET", listOf("D+ SOMMET", "D+ SOM.")),
            "hr" to FieldName("FC", emptyList()),
            "hr_zone" to FieldName("ZONE FC", emptyList()),
            "interval" to FieldName("INTERVALLE", listOf("INTERV.")),
            "interval_left" to FieldName(
                "INTERVALLE RESTANT",
                listOf(
                    "INTERV. RESTANT",
                    "INT. REST.",
                ),
            ),
            "lap_ascent" to FieldName("DÉNIVELÉ TOUR", listOf("D+ TOUR")),
            "lap_avg_cadence" to FieldName(
                "CADENCE MOY. TOUR",
                listOf(
                    "CADENCE TOUR",
                    "CAD. TOUR",
                ),
            ),
            "lap_avg_elevation" to FieldName(
                "ALTITUDE MOY. TOUR",
                listOf(
                    "ALT. MOY. TOUR",
                    "ALT. TOUR",
                ),
            ),
            "lap_avg_hr" to FieldName("FC MOY. TOUR", listOf("FC TOUR")),
            "lap_avg_power" to FieldName("PUISS. MOY. TOUR", listOf("PUISS. TOUR", "W TOUR")),
            "lap_avg_speed" to FieldName(
                "VITESSE MOY. TOUR",
                listOf(
                    "VIT. MOY. TOUR",
                    "VIT. TOUR",
                ),
            ),
            "lap_descent" to FieldName("DESCENTE TOUR", listOf("D− TOUR")),
            "lap_distance" to FieldName("DISTANCE TOUR", listOf("DIST. TOUR")),
            "lap_max_cadence" to FieldName("CADENCE MAX TOUR", listOf("CAD. MAX TOUR", "MAX TOUR")),
            "lap_max_elevation" to FieldName(
                "ALTITUDE MAX TOUR",
                listOf(
                    "ALT. MAX TOUR",
                    "MAX TOUR",
                ),
            ),
            "lap_max_hr" to FieldName("FC MAX TOUR", listOf("MAX TOUR")),
            "lap_max_power" to FieldName("PUISS. MAX TOUR", listOf("W MAX TOUR", "MAX TOUR")),
            "lap_max_speed" to FieldName("VITESSE MAX TOUR", listOf("VIT. MAX TOUR", "MAX TOUR")),
            "lap_min_elevation" to FieldName(
                "ALTITUDE MIN TOUR",
                listOf(
                    "ALT. MIN TOUR",
                    "MIN TOUR",
                ),
            ),
            "lap_np" to FieldName("NP TOUR", emptyList()),
            "lap_number" to FieldName("TOUR N°", emptyList()),
            "lap_time" to FieldName("TEMPS TOUR", listOf("TPS TOUR")),
            "lap_vam" to FieldName("VAM TOUR", emptyList()),
            "lap_w_kg" to FieldName("W/KG TOUR", emptyList()),
            "last_lap_ascent" to FieldName("D+ DERNIER TOUR", listOf("D+ DER. TOUR", "D+ DER.")),
            "last_lap_cadence" to FieldName(
                "CADENCE DERNIER TOUR",
                listOf(
                    "CAD. DER. TOUR",
                    "CAD. DER.",
                ),
            ),
            "last_lap_descent" to FieldName("D− DERNIER TOUR", listOf("D− DER. TOUR", "D− DER.")),
            "last_lap_distance" to FieldName(
                "DIST. DERNIER TOUR",
                listOf(
                    "DIST. DER. TOUR",
                    "DIST. DER.",
                ),
            ),
            "last_lap_hr" to FieldName("FC DERNIER TOUR", listOf("FC DER. TOUR", "FC DER.")),
            "last_lap_np" to FieldName("NP DERNIER TOUR", listOf("NP DER. TOUR", "NP DER.")),
            "last_lap_power" to FieldName(
                "PUISS. DERNIER TOUR",
                listOf(
                    "PUISS. DER. TOUR",
                    "W DER. TOUR",
                    "W DER.",
                ),
            ),
            "last_lap_speed" to FieldName(
                "VITESSE DERNIER TOUR",
                listOf(
                    "VIT. DER. TOUR",
                    "VIT. DER.",
                ),
            ),
            "last_lap_time" to FieldName("TEMPS DERNIER TOUR", listOf("DERNIER TOUR", "DER. TOUR")),
            "last_lap_w_kg" to FieldName(
                "W/KG DERNIER TOUR",
                listOf(
                    "W/KG DER. TOUR",
                    "W/KG DER.",
                ),
            ),
            "max_cadence" to FieldName("CADENCE MAX", listOf("CAD. MAX")),
            "max_hr" to FieldName("FC MAX", emptyList()),
            "max_power" to FieldName("PUISSANCE MAX", listOf("PUISS. MAX", "W MAX")),
            "max_speed" to FieldName("VITESSE MAX", listOf("VIT. MAX")),
            "paused_time" to FieldName("TEMPS DE PAUSE", listOf("PAUSE")),
            "power" to FieldName("PUISSANCE", listOf("PUISS.")),
            "power_10s" to FieldName("PUISSANCE 10S", listOf("PUISS. 10S")),
            "power_3s" to FieldName("PUISSANCE 3S", listOf("PUISS. 3S")),
            "power_zone" to FieldName("ZONE PUISSANCE", listOf("ZONE PUISS.", "ZONE W")),
            "ride_time" to FieldName("DURÉE DE LA SORTIE", listOf("DURÉE SORTIE", "DURÉE")),
            "speed" to FieldName("VITESSE", emptyList()),
            "sunrise" to FieldName("LEVER DU SOLEIL", listOf("LEVER")),
            "sunset" to FieldName("COUCHER DU SOLEIL", listOf("COUCHER")),
            "target_hr" to FieldName("FC CIBLE", emptyList()),
            "target_power" to FieldName("PUISSANCE CIBLE", listOf("PUISS. CIBLE", "W CIBLE")),
            "time_of_day" to FieldName("HEURE", emptyList()),
            "time_to_dest" to FieldName("ARRIVÉE DANS", listOf("ARR. DANS")),
            "time_to_poi" to FieldName("POI DANS", emptyList()),
            "time_to_sunrise" to FieldName("LEVER DU SOLEIL DANS", listOf("JOUR DANS")),
            "time_to_sunset" to FieldName("COUCHER DU SOLEIL DANS", listOf("NUIT DANS")),
            "time_to_top" to FieldName("SOMMET DANS", listOf("SOM. DANS")),
            "to_poi" to FieldName("DISTANCE AU POI", listOf("DIST. POI")),
            "total_time" to FieldName("TEMPS TOTAL", listOf("TPS TOTAL", "TOTAL")),
            "vam" to FieldName("VAM", emptyList()),
            "w_kg" to FieldName("W/KG", emptyList()),
            "wind" to FieldName("VENT", emptyList()),
            "zone" to FieldName("ZONE", emptyList()),
        ),
        blendTemplate = "BLEND {0}",
        specialTemplate = "SPECIALTY {0}",
        cards = mapOf(
            "ascent" to "D+",
            "ascent_remaining" to "D+ RES.",
            "avg_cadence" to "C. MOY.",
            "avg_power" to "W MOY.",
            "avg_speed" to "V MOY.",
            "battery" to "BATT.",
            "battery_left" to "AUTON.",
            "cadence" to "CAD.",
            "climb_avg_speed" to "V MONT.",
            "climb_height" to "MONT.",
            "climb_number" to "MONT N°",
            "descent_remaining" to "D− RES.",
            "descent_to_poi" to "D− POI",
            "dist_to_top" to "SOM",
            "distance" to "DIST.",
            "elevation" to "ALT.",
            "eta" to "ARR.",
            "eta_at_poi" to "POI À",
            "eta_at_top" to "SOM À",
            "gear_ratio" to "BRAQ.",
            "grade_to_top" to "% SOM",
            "height_to_top" to "D+ SOM",
            "hr_zone" to "Z. FC",
            "interval" to "INT.",
            "interval_left" to "FIN INT.",
            "lap_ascent" to "D+ TR",
            "lap_avg_cadence" to "CAD. TR",
            "lap_avg_elevation" to "ALT. TR",
            "lap_avg_hr" to "FC TR",
            "lap_avg_speed" to "VIT. TR",
            "lap_descent" to "D− TR",
            "lap_distance" to "DIST TR",
            "lap_max_cadence" to "MAX TR",
            "lap_max_elevation" to "MAX TR",
            "lap_max_hr" to "MAX TR",
            "lap_max_power" to "MAX TR",
            "lap_max_speed" to "MAX TR",
            "lap_min_elevation" to "MIN TR",
            "lap_np" to "NP TR",
            "lap_number" to "TOUR",
            "lap_time" to "TPS TR",
            "lap_vam" to "VAM TR",
            "lap_w_kg" to "W/KG TR",
            "last_lap_cadence" to "C. DER.",
            "last_lap_distance" to "DIST. D.",
            "last_lap_speed" to "V DER.",
            "last_lap_time" to "DER. TR",
            "last_lap_w_kg" to "W/KG D.",
            "max_cadence" to "C. MAX",
            "max_power" to "W MAX",
            "max_speed" to "V MAX",
            "power_10s" to "W 10S",
            "power_3s" to "W 3S",
            "ride_time" to "DURÉE",
            "speed" to "VIT.",
            "sunset" to "COUCH.",
            "target_hr" to "FC CIB.",
            "target_power" to "W CIB.",
            "time_to_dest" to "ARR. DS",
            "time_to_poi" to "POI DS",
            "time_to_sunrise" to "JOUR DS",
            "time_to_sunset" to "NUIT DS",
            "time_to_top" to "SOM DS",
            "to_poi" to "POI",
        ),
    )

    override fun name(id: FieldNameId): FieldName = rows.name(id)

    override fun card(id: FieldNameId): FieldName = rows.card(id)

    override fun blend(n: Int): String = rows.blend(n)

    override fun special(n: Int): String = rows.special(n)
}
