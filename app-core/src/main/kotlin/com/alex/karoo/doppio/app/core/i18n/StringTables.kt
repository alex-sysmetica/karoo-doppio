// STUB: owned by G2
package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.model.Lang

/** The one way to the generated string tables. The stub answers English for every language. */
object StringTables {
    fun strings(lang: Lang): Strings = StringsEn

    fun fieldNames(lang: Lang): FieldNames = FieldNamesEn
}
