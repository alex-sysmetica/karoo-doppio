package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.StringId

/**
 * All app texts of one language, by stable id. A plain lookup: no Android resource, no locale
 * switch. [format] fills the `{0}` … placeholders, so a caller never joins parts by hand.
 */
interface Strings {
    val lang: Lang
    operator fun get(id: StringId): String
    fun format(id: StringId, vararg args: Any): String
    fun plural(id: PluralId, n: Int): String
}
