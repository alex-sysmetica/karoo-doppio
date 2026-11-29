package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

/**
 * The names a field draws, in one language: a value's header name with its short steps, the
 * zone word and the name of Blend n. No code changes their case.
 */
interface FieldNames {
    val lang: Lang
    fun name(id: FieldNameId): FieldName
    val zoneWord: String
    fun blend(n: Int): String
}
