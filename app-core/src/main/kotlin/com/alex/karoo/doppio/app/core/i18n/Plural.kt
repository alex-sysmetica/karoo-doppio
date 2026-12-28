package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.StringsFr
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJa
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPl
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUk
import com.alex.karoo.doppio.app.core.model.Lang
import kotlin.math.abs

/**
 * The plural rule per language: the CLDR category of a whole number, as `Intl.PluralRules`
 * gives it. The result is the category's keyword, the key of a plural form in the tables:
 * [ONE], [FEW], [MANY] or [OTHER].
 *
 * | Languages | Categories |
 * |---|---|
 * | `en`, `de`, `it` | one, other |
 * | `fr` | one (0 is one of them), other |
 * | `pl`, `uk` | one, few, many (other is for fractions, which no count has) |
 * | `ja` | other |
 *
 * Any other language follows English, as `StringTables` answers it. The languages
 * are the string tables' own [Lang] values, so no language tag is typed here.
 */
object Plural {
    const val ONE = "one"
    const val FEW = "few"
    const val MANY = "many"
    const val OTHER = "other"

    fun category(lang: Lang, n: Int): String {
        val i = abs(n.toLong())
        val mod10 = i % 10
        val mod100 = i % 100
        return when (lang) {
            StringsJa.lang -> OTHER
            StringsFr.lang -> if (i <= 1L) ONE else OTHER
            StringsPl.lang -> when {
                i == 1L -> ONE
                mod10 in 2L..4L && mod100 !in 12L..14L -> FEW
                else -> MANY
            }
            StringsUk.lang -> when {
                mod10 == 1L && mod100 != 11L -> ONE
                mod10 in 2L..4L && mod100 !in 12L..14L -> FEW
                else -> MANY
            }
            else -> if (i == 1L) ONE else OTHER
        }
    }
}
