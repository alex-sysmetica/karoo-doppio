// STUB for doppio-gen app-data
package com.alex.karoo.doppio.app.core.model.gen

import com.alex.karoo.doppio.app.core.model.ColourDef
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable

object ColourTableGen : ColourTable {
    override val rows: List<ColourDef> = emptyList()
    override fun byId(id: ColourId): ColourDef? = null
}
