package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesDe
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesJa
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesPl
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesUk
import com.alex.karoo.doppio.app.core.i18n.gen.StringsDe
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJa
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPl
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUk
import com.alex.karoo.doppio.app.core.model.Lang

/**
 * The one way to the generated string tables. A [Lang] that is none of the five gets English;
 * [LangRule] never returns one.
 */
object StringTables {
    private val stringsByLang: Map<Lang, Strings> =
        listOf(StringsEn, StringsDe, StringsPl, StringsUk, StringsJa).associateBy { it.lang }

    private val fieldNamesByLang: Map<Lang, FieldNames> =
        listOf(FieldNamesEn, FieldNamesDe, FieldNamesPl, FieldNamesUk, FieldNamesJa)
            .associateBy { it.lang }

    /** The five languages of the tables, English first: the languages [LangRule] knows. */
    internal val langs: List<Lang> = stringsByLang.keys.toList()

    /** English, the table a [Lang] outside the five gets. */
    internal val english: Lang = StringsEn.lang

    fun strings(lang: Lang): Strings = stringsByLang[lang] ?: StringsEn

    fun fieldNames(lang: Lang): FieldNames = fieldNamesByLang[lang] ?: FieldNamesEn
}
