package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNameRows
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesPl : FieldNames {
    override val lang: Lang = Lang("pl")

    override val zoneWord: String = "STREFA"

    internal val rows = FieldNameRows(
        lang = lang,
        names = mapOf(
            "ascent" to FieldName("WZNIOS", emptyList()),
            "ascent_remaining" to FieldName("POZOSTAŁY WZNIOS", listOf("ZOSTAŁO")),
            "ascent_to_poi" to FieldName("WZNIOS DO POI", emptyList()),
            "avg_cadence" to FieldName("ŚR. KADENCJA", listOf("ŚR. KAD.")),
            "avg_hr" to FieldName("ŚR. TĘTNO", listOf("ŚR.TĘTNO")),
            "avg_power" to FieldName("ŚR. MOC", emptyList()),
            "avg_speed" to FieldName("ŚR. PRĘDKOŚĆ", listOf("ŚR. PRĘDK.", "ŚR.PRĘD.")),
            "battery" to FieldName("BATERIA", emptyList()),
            "battery_left" to FieldName("CZAS BATERII", listOf("ZAPAS")),
            "cadence" to FieldName("KADENCJA", emptyList()),
            "climb_height" to FieldName(
                "WYSOKOŚĆ PODJAZDU",
                listOf(
                    "WYS. PODJAZDU",
                    "WYS. PODJ.",
                    "PODJAZD",
                ),
            ),
            "descent_remaining" to FieldName("POZOSTAŁY ZJAZD", listOf("POZ. ZJAZD")),
            "descent_to_poi" to FieldName("ZJAZD DO POI", emptyList()),
            "dist_to_dest" to FieldName("DO CELU", emptyList()),
            "dist_to_top" to FieldName("DO SZCZYTU", listOf("DO SZCZ.")),
            "distance" to FieldName("DYSTANS", emptyList()),
            "drain" to FieldName("ZUŻYCIE", emptyList()),
            "elevation" to FieldName("WYSOKOŚĆ", emptyList()),
            "eta" to FieldName("PRZYJAZD DO CELU", listOf("PRZYJ. DO CELU", "PRZYJAZD")),
            "eta_at_poi" to FieldName("PRZYJAZD DO POI", listOf("W POI")),
            "eta_at_top" to FieldName("PRZYJAZD NA SZCZYT", listOf("PRZYJ. NA SZCZ.", "NA SZCZ.")),
            "gear_ratio" to FieldName("PRZEŁOŻENIE", listOf("PRZEŁOŻ.")),
            "grade" to FieldName("NACHYLENIE", listOf("NACHYL.")),
            "grade_to_top" to FieldName(
                "NACHYLENIE DO SZCZYTU",
                listOf(
                    "NACHYL. DO SZCZ.",
                    "NACH. SZCZ.",
                    "ŚR.NACH.",
                ),
            ),
            "height_to_top" to FieldName("WYSOKOŚĆ DO SZCZYTU", listOf("DO GÓRY")),
            "hr" to FieldName("TĘTNO", emptyList()),
            "hr_zone" to FieldName("STREFA TĘTNA", listOf("STR. TĘTNA", "STR.TĘT.")),
            "interval" to FieldName("INTERWAŁ", emptyList()),
            "interval_left" to FieldName("DO KOŃCA INTERWAŁU", listOf("DO KOŃCA INT.", "DO KOŃCA")),
            "lap_ascent" to FieldName("WZNIOS OKR.", listOf("WZN. OKR.")),
            "lap_avg_cadence" to FieldName(
                "ŚR. KADENCJA OKR.",
                listOf(
                    "KADENCJA OKR.",
                    "KAD. OKR.",
                    "KAD.OKR.",
                ),
            ),
            "lap_avg_elevation" to FieldName("ŚR. WYSOKOŚĆ OKR.", listOf("ŚR. WYS.")),
            "lap_avg_hr" to FieldName("ŚR. TĘTNO OKR.", listOf("TĘTNO OKR.", "TĘT.OKR.")),
            "lap_avg_power" to FieldName("ŚR. MOC OKR.", listOf("MOC OKR.")),
            "lap_avg_speed" to FieldName(
                "ŚR. PRĘDKOŚĆ OKR.",
                listOf(
                    "PRĘDKOŚĆ OKR.",
                    "PRĘDK. OKR.",
                    "PRĘD.OKR",
                ),
            ),
            "lap_descent" to FieldName("ZJAZD OKR.", listOf("ZJAZD")),
            "lap_distance" to FieldName("DYSTANS OKR.", listOf("DYST. OKR.", "DYST.OKR")),
            "lap_max_cadence" to FieldName(
                "MAKS. KADENCJA OKR.",
                listOf(
                    "MAKS. KAD. OKR.",
                    "MAKS.KAD.",
                    "KAD.MAX",
                ),
            ),
            "lap_max_elevation" to FieldName("MAKS. WYSOKOŚĆ OKR.", listOf("WYS.MAX")),
            "lap_max_hr" to FieldName("MAKS. TĘTNO OKR.", listOf("MAKS. TĘTNO", "MAKS.TĘT.")),
            "lap_max_power" to FieldName("MAKS. MOC OKR.", listOf("MAKS.MOC")),
            "lap_max_speed" to FieldName(
                "MAKS. PRĘDKOŚĆ OKR.",
                listOf(
                    "MAKS. PRĘD. OKR.",
                    "MAKS. OKR.",
                    "MAKS.OKR",
                ),
            ),
            "lap_min_elevation" to FieldName("MIN. WYSOKOŚĆ OKR.", listOf("MIN. WYS.")),
            "lap_np" to FieldName("NP OKR.", emptyList()),
            "lap_number" to FieldName("NR OKR.", emptyList()),
            "lap_time" to FieldName("CZAS OKR.", listOf("OKR.")),
            "lap_vam" to FieldName("VAM OKR.", emptyList()),
            "lap_w_kg" to FieldName("W/KG OKR.", listOf("W/KG")),
            "last_lap_ascent" to FieldName("WZNIOS OST. OKR.", listOf("WZNIOS OST.", "WZN.OST.")),
            "last_lap_cadence" to FieldName("KADENCJA OST. OKR.", listOf("KAD. OST.")),
            "last_lap_descent" to FieldName("ZJAZD OST. OKR.", listOf("ZJAZD OST.", "ZJ. OST.")),
            "last_lap_distance" to FieldName("DYSTANS OST. OKR.", listOf("DYST. OST.")),
            "last_lap_hr" to FieldName("TĘTNO OST. OKR.", listOf("TĘTNO OST.", "TĘT.OST.")),
            "last_lap_np" to FieldName("NP OST. OKR.", listOf("NP OST.")),
            "last_lap_power" to FieldName("MOC OST. OKR.", listOf("MOC OST.")),
            "last_lap_speed" to FieldName(
                "PRĘDKOŚĆ OST. OKR.",
                listOf(
                    "PRĘD. OST. OKR.",
                    "PRĘD. OST.",
                    "PRĘD.OST",
                ),
            ),
            "last_lap_time" to FieldName("CZAS OST. OKR.", listOf("OST.OKR.")),
            "last_lap_w_kg" to FieldName("W/KG OST. OKR.", listOf("W/KG OST.")),
            "max_cadence" to FieldName("MAKS. KADENCJA", listOf("MAKS.KAD.")),
            "max_hr" to FieldName("MAKS. TĘTNO", listOf("MAKS.TĘT.")),
            "max_power" to FieldName("MAKS. MOC", listOf("MAKS.MOC")),
            "max_speed" to FieldName(
                "MAKS. PRĘDKOŚĆ",
                listOf(
                    "MAKS. PRĘD.",
                    "MAKS. PR.",
                    "MAKS.PR.",
                ),
            ),
            "paused_time" to FieldName("CZAS POSTOJU", listOf("POSTÓJ")),
            "power" to FieldName("MOC", emptyList()),
            "power_10s" to FieldName("MOC 10 S", emptyList()),
            "power_3s" to FieldName("MOC 3 S", emptyList()),
            "power_zone" to FieldName("STREFA MOCY", listOf("STR.MOCY")),
            "ride_time" to FieldName("CZAS JAZDY", listOf("JAZDA")),
            "speed" to FieldName("PRĘDKOŚĆ", emptyList()),
            "sunrise" to FieldName("WSCHÓD SŁOŃCA", listOf("WSCHÓD")),
            "sunset" to FieldName("ZACHÓD SŁOŃCA", listOf("ZACHÓD")),
            "target_hr" to FieldName("TĘTNO DOCELOWE", listOf("CEL TĘTNA", "CEL TĘT.")),
            "target_power" to FieldName("MOC DOCELOWA", listOf("CEL MOCY")),
            "time_of_day" to FieldName("GODZINA", emptyList()),
            "time_to_dest" to FieldName("CZAS DO CELU", listOf("DO METY")),
            "time_to_poi" to FieldName("CZAS DO POI", emptyList()),
            "time_to_sunrise" to FieldName("CZAS DO WSCHODU", listOf("DO WSCHODU", "DO WSCH.")),
            "time_to_sunset" to FieldName("CZAS DO ZACHODU", listOf("DO ZACHODU", "DO ZACH.")),
            "time_to_top" to FieldName("CZAS DO SZCZYTU", listOf("CZAS DO SZCZ.", "DO SZCZ.")),
            "to_poi" to FieldName("DO POI", emptyList()),
            "total_time" to FieldName("CZAS CAŁKOWITY", listOf("ŁĄCZNIE")),
            "vam" to FieldName("VAM", emptyList()),
            "w_kg" to FieldName("W/KG", emptyList()),
            "wind" to FieldName("WIATR", emptyList()),
            "zone" to FieldName("STREFA", emptyList()),
        ),
        blendTemplate = "BLEND {0}",
    )

    override fun name(id: FieldNameId): FieldName = rows.name(id)

    override fun blend(n: Int): String = rows.blend(n)
}
