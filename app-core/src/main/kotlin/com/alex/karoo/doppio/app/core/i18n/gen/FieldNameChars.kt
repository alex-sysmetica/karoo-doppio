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

    private const val DE = " -./0123456789ABCDEFGHIKLMNOPQRSTUVWXYZacefghilmnoprstuzÖØÜ"

    private const val PL = " ,./0123456789ABCDEFGHIJKLMNOPRSTUVWXYZabcefghijklnoprstuwyÓĄĆćĘŁŃŚŻ"

    private const val UK = " ,./0123456789ADGILMNOPRSVYacefghilnoprstuІЇАБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШ" +
        "ЩЬЯабвиклнорстушщь№"

    private const val JA = " ./0123456789ADGIKLMNOPRSVWYacefghiklnoprstuしてでのまりアイギケスゾタッテデドバパブプムラリル" +
        "レワンー上下予低停出到刻前力勾号回地坂均大定差平度得心拍数日時最本標止残比池没消獲率番登的目着秒経総行設費走距転速過配量間降離電頂風高"
}
