// STUB for doppio-gen tokens
package com.alex.karoo.doppio.app.core.field.gen

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.CellTable

object CellTableGen : CellTable {
    override val all: List<CellMetrics> = emptyList()
    override fun byKey(key: String): CellMetrics? = null
}
