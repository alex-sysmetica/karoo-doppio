package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.model.Lang

object FieldNameChars {
    fun of(lang: Lang): String = when (lang.value) {
        "de" -> DE
        "pl" -> PL
        "uk" -> UK
        "ja" -> JA
        else -> EN
    }

    private const val EN = " #%./0123456789ABCDEFGHIKLMNOPRSTUVWXYZacefghilnoprstu"

    private const val DE = " -./0123456789ABCDEFGHIKLMNOPQRSTUVWXZcdefhimnoprstuzÖØÜö"

    private const val PL = " ,./0123456789ABCDEFGHIJKLMNOPRSTUVWXYZabceijkmnoprstuwyzÓóĄąĆćĘŁŃńŚŻż"

    private const val UK = " ,./0123456789ADGIMNOPSViopІЇАБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЬЯабвдезийклмн" +
        "орстучшщьі№"

    private const val JA = " ./0123456789ADGIKLMNOPSVWgikopいくしてでなのまりをアイギケサスセゾタッテデトドバパブプムラリルレワンー上下" +
        "中予低信停出到刻前力勾号回地坂均大定差平度得心拍数日時最本検標止残比池没消獲率番登的目着秒索経総行設費走距転速過配量開間降離電頂風高"
}
