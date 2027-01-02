package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.model.Lang

object FieldNameChars {
    fun of(lang: Lang): String = when (lang.value) {
        "de" -> DE
        "fr" -> FR
        "it" -> IT
        "pl" -> PL
        "uk" -> UK
        "ja" -> JA
        else -> EN
    }

    private const val EN = " #%./0123456789ABCDEFGHIKLMNOPRSTUVWXYZacefghilnoprstu"

    private const val DE = " %-./0123456789ABCDEFGHIKLMNOPQRSTUVWXYZcdefhimnoprstuzÖØÜö"

    private const val FR = " %+./0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZacdefghilnoprstuv°ÀÉé’−"

    private const val IT = " %+./0123456789ABCDEFGIKLMNOPQRSTUVWXYZaceilmnopqrstuzÀ’−"

    private const val PL = " %,./0123456789ABCDEFGHIJKLMNOPRSTUVWXYZabceijkmnoprstuwyzÓóĄąĆćĘŁŃńŚ" +
        "Żż"

    private const val UK = " %,./0123456789ADGIMNOPSViopІЇАБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЬЯабвдезийклм" +
        "норстучшщьі№"

    private const val JA = " ./0123456789ADGIKLMNOPSTVWiopいくしてでなのまりをアィイオギケサシスセゾタッテデトドバパブプペムャラリルレワ" +
        "ンー上下中予低体信停出到刻前力勾号回地坂均大定差平度得心拍数日時最本検標止残比気池没消深温獲率番登的皮目着秒索経膚行設費走距転速過部配量開間降離電頂" +
        "風高"
}
