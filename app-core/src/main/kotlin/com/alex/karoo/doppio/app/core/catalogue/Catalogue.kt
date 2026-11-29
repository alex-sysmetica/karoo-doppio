// STUB: owned by C2
package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * The one read API over the generated value, group and blend tables. [values], [inGroup],
 * [tagged] and [blends] hold offered rows only; [byId] finds every row, offered or not, and
 * returns `null` for an id this build does not know.
 */
interface Catalogue {
    val values: List<ValueDef>
    fun byId(id: ValueId): ValueDef?
    val groups: List<GroupDef>
    fun inGroup(group: GroupId, role: PickRole): List<ValueDef>
    fun tagged(group: GroupId, role: PickRole): List<ValueDef>
    val blends: List<HouseBlend>
    val blendCategories: List<GroupDef>
    fun blendOf(main: ValueId?, second: ValueId?): HouseBlend?
}

/** The one implementation of [Catalogue]. */
@Suppress("UNUSED_PARAMETER")
class TableCatalogue(values: ValueTable, groups: GroupTable, blends: HouseBlendTable) : Catalogue {
    override val values: List<ValueDef> get() = TODO()
    override fun byId(id: ValueId): ValueDef? = TODO()
    override val groups: List<GroupDef> get() = TODO()
    override fun inGroup(group: GroupId, role: PickRole): List<ValueDef> = TODO()
    override fun tagged(group: GroupId, role: PickRole): List<ValueDef> = TODO()
    override val blends: List<HouseBlend> get() = TODO()
    override val blendCategories: List<GroupDef> get() = TODO()
    override fun blendOf(main: ValueId?, second: ValueId?): HouseBlend? = TODO()
}
