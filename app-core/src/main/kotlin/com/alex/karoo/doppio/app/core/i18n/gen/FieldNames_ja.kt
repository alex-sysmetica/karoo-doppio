package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNameRows
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesJa : FieldNames {
    override val lang: Lang = Lang("ja")

    override val zoneWord: String = "ゾーン"

    internal val rows = FieldNameRows(
        lang = lang,
        names = mapOf(
            "ascent" to FieldName("獲得標高", emptyList()),
            "ascent_remaining" to FieldName("残り獲得標高", listOf("残り登坂")),
            "ascent_to_poi" to FieldName("POIまでの獲得標高", listOf("POI登坂")),
            "avg_cadence" to FieldName("平均ケイデンス", listOf("平均回転数", "平均回転")),
            "avg_hr" to FieldName("平均心拍数", listOf("平均心拍")),
            "avg_power" to FieldName("平均パワー", listOf("平均出力")),
            "avg_speed" to FieldName("平均速度", emptyList()),
            "battery" to FieldName("バッテリー", listOf("電池")),
            "battery_left" to FieldName("バッテリー残り時間", listOf("電池残り時間", "電池残り")),
            "cadence" to FieldName("ケイデンス", listOf("回転数")),
            "climb_height" to FieldName("登りの標高差", listOf("総標高差")),
            "descent_remaining" to FieldName("残り下降量", emptyList()),
            "descent_to_poi" to FieldName("POIまでの下降量", listOf("POI下降量")),
            "dist_to_dest" to FieldName("目的地まで", listOf("残距離")),
            "dist_to_top" to FieldName("頂上まで", emptyList()),
            "distance" to FieldName("距離", emptyList()),
            "drain" to FieldName("消費率", emptyList()),
            "elevation" to FieldName("標高", emptyList()),
            "eta" to FieldName("目的地到着予定時刻", listOf("目的地到着予定", "到着予定")),
            "eta_at_poi" to FieldName("POI到着予定時刻", listOf("POI到着予定", "POI到着")),
            "eta_at_top" to FieldName("頂上到着予定時刻", listOf("頂上到着予定", "頂上到着")),
            "gear_ratio" to FieldName("ギア比", emptyList()),
            "grade" to FieldName("勾配", emptyList()),
            "grade_to_top" to FieldName("頂上までの勾配", listOf("残り勾配")),
            "height_to_top" to FieldName("頂上までの標高差", listOf("残り標高差", "残り標高")),
            "hr" to FieldName("心拍数", emptyList()),
            "hr_zone" to FieldName("心拍ゾーン", listOf("ゾーン")),
            "interval" to FieldName("インターバル", listOf("本数")),
            "interval_left" to FieldName("インターバル残り", listOf("残り時間")),
            "lap_ascent" to FieldName("ラップ獲得標高", listOf("LAP獲得標高", "LAP獲得")),
            "lap_avg_cadence" to FieldName(
                "ラップ平均ケイデンス",
                listOf(
                    "ラップケイデンス",
                    "ラップ回転数",
                    "LAP回転数",
                    "LAP回転",
                ),
            ),
            "lap_avg_elevation" to FieldName("ラップ平均標高", listOf("LAP平均標高", "平均標高")),
            "lap_avg_hr" to FieldName("ラップ平均心拍数", listOf("ラップ心拍数", "ラップ心拍", "LAP心拍")),
            "lap_avg_power" to FieldName("ラップ平均パワー", listOf("LAP出力")),
            "lap_avg_speed" to FieldName("ラップ平均速度", listOf("ラップ速度", "LAP速度")),
            "lap_descent" to FieldName("ラップ下降量", listOf("LAP下降量", "下降量")),
            "lap_distance" to FieldName("ラップ距離", listOf("LAP距離")),
            "lap_max_cadence" to FieldName("ラップ最大ケイデンス", listOf("LAP最大回転", "最大回転")),
            "lap_max_elevation" to FieldName("ラップ最高標高", listOf("LAP最高標高", "最高標高")),
            "lap_max_hr" to FieldName("ラップ最大心拍数", listOf("ラップ最大心拍", "LAP最大心拍", "最大心拍")),
            "lap_max_power" to FieldName("ラップ最大パワー", listOf("LAP最大W")),
            "lap_max_speed" to FieldName("ラップ最高速度", listOf("ラップ最高速", "LAP最高速", "LAP最高")),
            "lap_min_elevation" to FieldName("ラップ最低標高", listOf("LAP最低標高", "最低標高")),
            "lap_np" to FieldName("ラップNP", listOf("LAP NP")),
            "lap_number" to FieldName("ラップ番号", listOf("LAP番号")),
            "lap_time" to FieldName("ラップタイム", listOf("ラップ")),
            "lap_vam" to FieldName("ラップVAM", listOf("LAP VAM")),
            "lap_w_kg" to FieldName("ラップW/KG", listOf("LAP W/KG")),
            "last_lap_ascent" to FieldName("前ラップ獲得標高", listOf("前LAP獲得標高", "前獲得標高")),
            "last_lap_cadence" to FieldName("前ラップケイデンス", listOf("前ラップ回転数", "前LAP回転", "前回転")),
            "last_lap_descent" to FieldName("前ラップ下降量", listOf("前LAP下降量", "前下降量")),
            "last_lap_distance" to FieldName("前ラップ距離", listOf("前LAP距離", "前距離")),
            "last_lap_hr" to FieldName("前ラップ心拍数", listOf("前ラップ心拍", "前ラップ")),
            "last_lap_np" to FieldName("前ラップNP", listOf("前LAP NP")),
            "last_lap_power" to FieldName("前ラップパワー", listOf("前ラップ出力", "前ラップ")),
            "last_lap_speed" to FieldName("前ラップ速度", listOf("前ラップ")),
            "last_lap_time" to FieldName("前ラップタイム", listOf("前ラップ")),
            "last_lap_w_kg" to FieldName("前ラップW/KG", listOf("前LAP W/KG", "前W/KG")),
            "max_cadence" to FieldName("最大ケイデンス", listOf("最大回転")),
            "max_hr" to FieldName("最大心拍数", listOf("最大心拍")),
            "max_power" to FieldName("最大パワー", listOf("最大出力")),
            "max_speed" to FieldName("最高速度", emptyList()),
            "paused_time" to FieldName("停止時間", emptyList()),
            "power" to FieldName("パワー", emptyList()),
            "power_10s" to FieldName("10秒パワー", listOf("10秒出力")),
            "power_3s" to FieldName("3秒パワー", listOf("3秒出力")),
            "power_zone" to FieldName("パワーゾーン", listOf("ゾーン")),
            "ride_time" to FieldName("走行時間", emptyList()),
            "speed" to FieldName("速度", emptyList()),
            "sunrise" to FieldName("日の出", emptyList()),
            "sunset" to FieldName("日没", emptyList()),
            "target_hr" to FieldName("目標心拍数", listOf("目標心拍")),
            "target_power" to FieldName("目標パワー", listOf("目標出力")),
            "time_of_day" to FieldName("時刻", emptyList()),
            "time_to_dest" to FieldName("目的地までの時間", listOf("到着まで")),
            "time_to_poi" to FieldName("POIまでの時間", listOf("POIまで")),
            "time_to_sunrise" to FieldName("日の出までの時間", listOf("日の出まで")),
            "time_to_sunset" to FieldName("日没までの時間", listOf("日没まで")),
            "time_to_top" to FieldName("頂上までの時間", listOf("登頂まで")),
            "to_poi" to FieldName("POIまで", emptyList()),
            "total_time" to FieldName("経過時間", emptyList()),
            "vam" to FieldName("VAM", emptyList()),
            "w_kg" to FieldName("W/kg", emptyList()),
            "wind" to FieldName("風", emptyList()),
            "zone" to FieldName("ゾーン", emptyList()),
        ),
        blendTemplate = "ブレンド{0}",
    )

    override fun name(id: FieldNameId): FieldName = rows.name(id)

    override fun blend(n: Int): String = rows.blend(n)
}
