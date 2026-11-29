// STUB for doppio-gen app-data
package com.alex.karoo.doppio.app.core.model.gen

import com.alex.karoo.doppio.app.core.model.PresetDef
import com.alex.karoo.doppio.app.core.model.PresetId
import com.alex.karoo.doppio.app.core.model.PresetTable

object PresetTableGen : PresetTable {
    override val rows: List<PresetDef> = emptyList()
    override fun byId(id: PresetId): PresetDef? = null
}
