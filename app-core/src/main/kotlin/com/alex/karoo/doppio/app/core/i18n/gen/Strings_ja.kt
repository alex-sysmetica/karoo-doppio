// STUB for doppio-gen strings
package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.StringId

object StringsJa : Strings {
    const val I18N_HASH = ""

    override val lang: Lang = Lang("ja")
    override fun get(id: StringId): String = ""
    override fun format(id: StringId, vararg args: Any): String = ""
    override fun plural(id: PluralId, n: Int): String = ""
}
