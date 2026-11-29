// STUB for doppio-gen strings
package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang

object FieldNamesJa : FieldNames {
    override val lang: Lang = Lang("ja")
    override fun name(id: FieldNameId): FieldName = FieldName("", emptyList())
    override val zoneWord: String = ""
    override fun blend(n: Int): String = ""
}
