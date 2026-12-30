package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNameRows
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesUk : FieldNames {
    override val lang: Lang = Lang("uk")

    override val zoneWord: String = "ЗОНА"

    internal val rows = FieldNameRows(
        lang = lang,
        names = mapOf(
            "ascent" to FieldName("НАБІР ВИСОТИ", listOf("НАБІР")),
            "ascent_remaining" to FieldName("ЗАЛИШОК НАБОРУ", listOf("ЩЕ НАБРАТИ", "НАБРАТИ")),
            "ascent_to_poi" to FieldName("НАБІР ДО POI", emptyList()),
            "avg_cadence" to FieldName("СЕР. КАДЕНС", listOf("СЕР.КАД.")),
            "avg_hr" to FieldName("СЕР. ПУЛЬС", listOf("СЕР. ЧСС")),
            "avg_power" to FieldName("СЕР. ПОТУЖНІСТЬ", listOf("СЕР. ПОТУЖН.", "СЕР. ВТ")),
            "avg_speed" to FieldName("СЕР. ШВИДКІСТЬ", listOf("СЕР. ШВИДК.", "СЕР. ШВ.")),
            "battery" to FieldName("БАТАРЕЯ", emptyList()),
            "battery_left" to FieldName("ЧАС ДО РОЗРЯДУ", listOf("ДО РОЗРЯДУ", "ДО РОЗР.")),
            "cadence" to FieldName("КАДЕНС", emptyList()),
            "climb_avg_speed" to FieldName(
                "СЕР. ШВИДК. НА ПІДЙОМІ",
                listOf("ШВИДК. НА ПІДЙ.", "ШВ. ПІДЙ."),
            ),
            "climb_height" to FieldName("ВИСОТА ПІДЙОМУ", listOf("ВИС. ПІДЙОМУ", "ПІДЙОМ")),
            "climb_number" to FieldName("ПІДЙОМ №", listOf("ПІДЙ. №")),
            "descent_remaining" to FieldName("ЗАЛИШОК СПУСКУ", listOf("ЩЕ СПУСК")),
            "descent_to_poi" to FieldName("СПУСК ДО POI", emptyList()),
            "dist_to_dest" to FieldName("ДО ФІНІШУ", listOf("ФІНІШ")),
            "dist_to_top" to FieldName("ДО ВЕРШИНИ", listOf("ВЕРШИНА")),
            "distance" to FieldName("ВІДСТАНЬ", emptyList()),
            "drain" to FieldName("ВИТРАТА ЗАРЯДУ", listOf("ВИТРАТА")),
            "elevation" to FieldName("ВИСОТА", emptyList()),
            "eta" to FieldName("ПРИБУТТЯ ДО ФІНІШУ", listOf("ПРИБ. ДО ФІНІШУ", "ПРИБУТТЯ")),
            "eta_at_poi" to FieldName("ПРИБУТТЯ ДО POI", listOf("ПРИБ. ДО POI", "ПРИБ. POI")),
            "eta_at_top" to FieldName("ПРИБУТТЯ НА ВЕРШИНУ", listOf("ПРИБ. НА ВЕРШ.", "ПРИБ.ВЕРШ.")),
            "gear_ratio" to FieldName("ПЕРЕДАТНЕ ЧИСЛО", listOf("ПЕРЕДАЧА")),
            "grade" to FieldName("УХИЛ", emptyList()),
            "grade_to_top" to FieldName("УХИЛ ДО ВЕРШИНИ", listOf("УХИЛ ДО ВЕРШ.", "УХИЛ ВЕРШ.")),
            "height_to_top" to FieldName("ВИСОТА ДО ВЕРШИНИ", listOf("ВИС. ДО ВЕРШ.", "ВИС. ВЕРШ.")),
            "hr" to FieldName("ПУЛЬС", emptyList()),
            "hr_zone" to FieldName("ЗОНА ПУЛЬСУ", listOf("ЗОНА ЧСС")),
            "interval" to FieldName("ІНТЕРВАЛ", emptyList()),
            "interval_left" to FieldName("ЗАЛИШОК ІНТЕРВАЛУ", listOf("ЗАЛ. ІНТЕРВ.", "ЗАЛИШОК")),
            "lap_ascent" to FieldName("НАБІР ВИСОТИ КОЛА", listOf("НАБІР КОЛА", "НАБ.КОЛА")),
            "lap_avg_cadence" to FieldName("СЕР. КАДЕНС КОЛА", listOf("КАДЕНС КОЛА", "КАД.КОЛА")),
            "lap_avg_elevation" to FieldName("СЕР. ВИСОТА КОЛА", listOf("ВИСОТА КОЛА", "ВИС.КОЛА")),
            "lap_avg_hr" to FieldName("СЕР. ПУЛЬС КОЛА", listOf("ПУЛЬС КОЛА")),
            "lap_avg_power" to FieldName("СЕР. ПОТУЖН. КОЛА", listOf("ПОТУЖН. КОЛА", "ВТ КОЛА")),
            "lap_avg_speed" to FieldName("СЕР. ШВИДК. КОЛА", listOf("ШВИДК. КОЛА", "ШВ. КОЛА")),
            "lap_descent" to FieldName("СПУСК КОЛА", listOf("СП. КОЛА")),
            "lap_distance" to FieldName("ВІДСТАНЬ КОЛА", listOf("ВІДСТ. КОЛА")),
            "lap_max_cadence" to FieldName(
                "МАКС. КАДЕНС КОЛА",
                listOf(
                    "ПІК КАД. КОЛА",
                    "ПІК КАД.К.",
                ),
            ),
            "lap_max_elevation" to FieldName(
                "МАКС. ВИСОТА КОЛА",
                listOf(
                    "ПІК ВИС. КОЛА",
                    "ПІК ВИС.К.",
                ),
            ),
            "lap_max_hr" to FieldName("МАКС. ПУЛЬС КОЛА", listOf("ПІК ЧСС КОЛА", "ПІК ЧСС К.")),
            "lap_max_power" to FieldName(
                "МАКС. ПОТУЖН. КОЛА",
                listOf(
                    "МАКС. ВТ КОЛА",
                    "ПІК ВТ К.",
                ),
            ),
            "lap_max_speed" to FieldName("МАКС. ШВИДК. КОЛА", listOf("МАКС. КОЛА", "ПІК КОЛА")),
            "lap_min_elevation" to FieldName(
                "МІН. ВИСОТА КОЛА",
                listOf(
                    "МІН.ВИС.КОЛА",
                    "МІН.ВИС.К.",
                ),
            ),
            "lap_np" to FieldName("NP КОЛА", emptyList()),
            "lap_number" to FieldName("КОЛО №", emptyList()),
            "lap_time" to FieldName("ЧАС КОЛА", emptyList()),
            "lap_vam" to FieldName("VAM КОЛА", emptyList()),
            "lap_w_kg" to FieldName("ВТ/КГ КОЛА", listOf("ВТ/КГ К.")),
            "last_lap_ascent" to FieldName(
                "НАБІР ВИСОТИ ОСТ. КОЛА",
                listOf(
                    "НАБІР ОСТ.",
                    "НАБ. ОСТ.",
                ),
            ),
            "last_lap_cadence" to FieldName("КАДЕНС ОСТ. КОЛА", listOf("КАДЕНС ОСТ.", "КАД. ОСТ.")),
            "last_lap_descent" to FieldName("СПУСК ОСТ. КОЛА", listOf("СПУСК ОСТ.", "СП. ОСТ.")),
            "last_lap_distance" to FieldName(
                "ВІДСТАНЬ ОСТ. КОЛА",
                listOf(
                    "ВІДСТ. ОСТ.",
                    "ВІД. ОСТ.",
                ),
            ),
            "last_lap_hr" to FieldName("ПУЛЬС ОСТ. КОЛА", listOf("ПУЛЬС ОСТ.")),
            "last_lap_np" to FieldName("NP ОСТ. КОЛА", listOf("NP ОСТ.")),
            "last_lap_power" to FieldName("ПОТУЖН. ОСТ. КОЛА", listOf("ВТ ОСТ. КОЛА", "ВТ ОСТ.")),
            "last_lap_speed" to FieldName("ШВИДК. ОСТ. КОЛА", listOf("ШВ. ОСТ. КОЛА", "ШВ. ОСТ.")),
            "last_lap_time" to FieldName("ЧАС ОСТ. КОЛА", listOf("ЧАС ОСТ.")),
            "last_lap_w_kg" to FieldName("ВТ/КГ ОСТ. КОЛА", listOf("ВТ/КГ ОСТ.", "ВТ/КГ ОС.")),
            "max_cadence" to FieldName("МАКС. КАДЕНС", listOf("ПІК КАД.")),
            "max_hr" to FieldName("МАКС. ПУЛЬС", listOf("МАКС.ЧСС", "ПІК ЧСС")),
            "max_power" to FieldName("МАКС. ПОТУЖНІСТЬ", listOf("МАКС. ПОТУЖН.", "МАКС. ВТ")),
            "max_speed" to FieldName(
                "МАКС. ШВИДКІСТЬ",
                listOf(
                    "МАКС. ШВИДК.",
                    "МАКС. ШВ.",
                    "МАКС.ШВ.",
                ),
            ),
            "np" to FieldName("NP", emptyList()),
            "paused_time" to FieldName("ЧАС НА ПАУЗІ", listOf("ПАУЗА")),
            "power" to FieldName("ПОТУЖНІСТЬ", listOf("ПОТУЖН.")),
            "power_10s" to FieldName("ПОТУЖНІСТЬ 10С", listOf("ПОТУЖН. 10С", "ВТ 10С")),
            "power_3s" to FieldName("ПОТУЖНІСТЬ 3С", listOf("ПОТУЖН. 3С")),
            "power_zone" to FieldName("ЗОНА ПОТУЖНОСТІ", listOf("ЗОНА ПОТУЖН.")),
            "ride_time" to FieldName("ЧАС ЗАЇЗДУ", listOf("ЗАЇЗД")),
            "speed" to FieldName("ШВИДКІСТЬ", listOf("ШВИДК.")),
            "sunrise" to FieldName("СХІД СОНЦЯ", listOf("СХІД")),
            "sunset" to FieldName("ЗАХІД СОНЦЯ", listOf("ЗАХІД")),
            "target_hr" to FieldName("ЦІЛЬОВИЙ ПУЛЬС", listOf("ЦІЛЬ ПУЛЬС")),
            "target_power" to FieldName("ЦІЛЬОВА ПОТУЖНІСТЬ", listOf("ЦІЛЬ ПОТУЖН.", "ЦІЛЬ ВТ")),
            "time_of_day" to FieldName("ЧАС ДОБИ", emptyList()),
            "time_to_dest" to FieldName("ЧАС ДО ФІНІШУ", listOf("ЧАС ДО ФІН.")),
            "time_to_poi" to FieldName("ЧАС ДО POI", emptyList()),
            "time_to_sunrise" to FieldName("ДО СХОДУ СОНЦЯ", listOf("ДО СХОДУ")),
            "time_to_sunset" to FieldName("ДО ЗАХОДУ СОНЦЯ", listOf("ДО ЗАХОДУ", "ДО ЗАХ.")),
            "time_to_top" to FieldName("ЧАС ДО ВЕРШИНИ", listOf("ЧАС ДО ВЕРШ.", "ВЕРШ. ЗА")),
            "to_poi" to FieldName("ДО POI", emptyList()),
            "total_time" to FieldName("ЗАГАЛЬНИЙ ЧАС", listOf("ЗАГ. ЧАС")),
            "vam" to FieldName("VAM", emptyList()),
            "w_kg" to FieldName("ВТ/КГ", emptyList()),
            "wind" to FieldName("ВІТЕР", emptyList()),
            "zone" to FieldName("ЗОНА", emptyList()),
        ),
        blendTemplate = "БЛЕНД {0}",
        specialTemplate = "СПЕШЕЛТІ {0}",
        cards = mapOf(
            "ascent_to_poi" to "НАБ. POI",
            "avg_cadence" to "СЕР.",
            "avg_hr" to "СЕР.",
            "avg_speed" to "СЕР.",
            "battery_left" to "ЗАПАС",
            "descent_remaining" to "ЩЕ ВНИЗ",
            "descent_to_poi" to "СП. POI",
            "dist_to_top" to "ВЕРШ.",
            "distance" to "ВІДСТ.",
            "eta" to "ПРИБ.",
            "eta_at_poi" to "НА POI",
            "eta_at_top" to "НА ВЕРШ.",
            "grade_to_top" to "СЕР. %",
            "height_to_top" to "ВГОРУ",
            "interval" to "ІНТ.",
            "interval_left" to "ЗАЛИШ.",
            "lap_ascent" to "НАБ. К.",
            "lap_avg_cadence" to "КАД. К.",
            "lap_avg_elevation" to "ВИС. К.",
            "lap_avg_hr" to "ЧСС К.",
            "lap_avg_speed" to "ШВ. К.",
            "lap_descent" to "СП. К.",
            "lap_distance" to "ВІД. К.",
            "lap_max_cadence" to "ПІК К.",
            "lap_max_elevation" to "ПІК К.",
            "lap_max_hr" to "ПІК К.",
            "lap_max_power" to "ПІК К.",
            "lap_max_speed" to "ПІК К.",
            "lap_min_elevation" to "МІН. К.",
            "lap_np" to "NP К.",
            "lap_time" to "КОЛО",
            "lap_vam" to "VAM К.",
            "last_lap_hr" to "ЧСС ОСТ.",
            "max_power" to "МАКС.",
            "max_speed" to "МАКС.",
            "power" to "ВАТИ",
            "power_3s" to "ВТ 3С",
            "target_hr" to "ЦІЛЬ",
            "time_of_day" to "ЧАС",
            "time_to_dest" to "ФІН. ЗА",
            "time_to_poi" to "POI ЗА",
            "time_to_sunrise" to "ДО СХ.",
        ),
    )

    override fun name(id: FieldNameId): FieldName = rows.name(id)

    override fun card(id: FieldNameId): FieldName = rows.card(id)

    override fun blend(n: Int): String = rows.blend(n)

    override fun special(n: Int): String = rows.special(n)
}
