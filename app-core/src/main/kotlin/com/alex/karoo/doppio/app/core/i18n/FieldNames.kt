package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

/**
 * The names a field draws, in one language: a value's header name with its short steps, the
 * zone word and the names of Blend n and of specialty field n. No code changes their case.
 */
interface FieldNames {
    val lang: Lang
    fun name(id: FieldNameId): FieldName

    /**
     * The name on a card of a specialty field, a third of the width of a full field (KE-201): with
     * one more short step made for it where the name's own are too long there.
     */
    fun card(id: FieldNameId): FieldName
    val zoneWord: String
    fun blend(n: Int): String
    fun special(n: Int): String
}
