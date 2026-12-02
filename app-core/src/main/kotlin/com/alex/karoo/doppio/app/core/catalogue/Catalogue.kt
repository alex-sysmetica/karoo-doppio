package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * The one read API over the generated value, group and blend tables. [values], [inGroup],
 * [tagged] and [blends] hold offered rows only, in table order; [byId] finds every row, offered
 * or not, and returns `null` for an id this build does not know.
 */
interface Catalogue {
    val values: List<ValueDef>
    fun byId(id: ValueId): ValueDef?

    /** The picker groups. [blendCategories] is another list, though some ids are in both. */
    val groups: List<GroupDef>

    /** The values of one picker group that may fill [role]. */
    fun inGroup(group: GroupId, role: PickRole): List<ValueDef>

    /**
     * The values of the other picker groups that carry [group] as a tag and may fill [role]: what
     * a filter chip shows after its own group. Table order keeps the values of one group together.
     */
    fun tagged(group: GroupId, role: PickRole): List<ValueDef>

    val blends: List<HouseBlend>
    val blendCategories: List<GroupDef>

    /**
     * The house blend of exactly this main and this second value. A reversed pair is another
     * blend or none, and a field with one value is never a house blend.
     */
    fun blendOf(main: ValueId?, second: ValueId?): HouseBlend?
}

/** The one implementation of [Catalogue]. It holds no state beyond its rows: any thread. */
class TableCatalogue(values: ValueTable, groups: GroupTable, blends: HouseBlendTable) : Catalogue {
    private val rows: Map<ValueId, ValueDef> = values.rows.associateBy { it.id }

    override val values: List<ValueDef> = values.rows.filter { it.offered }
    override fun byId(id: ValueId): ValueDef? = rows[id]

    override val groups: List<GroupDef> = groups.groups
    override fun inGroup(group: GroupId, role: PickRole): List<ValueDef> =
        values.filter { it.group == group && it.role.fills(role) }

    override fun tagged(group: GroupId, role: PickRole): List<ValueDef> =
        values.filter { it.group != group && group in it.tags && it.role.fills(role) }

    override val blends: List<HouseBlend> = blends.rows.filter { blend ->
        listOf(blend.main, blend.second).all { rows[it]?.offered == true }
    }
    override val blendCategories: List<GroupDef> = groups.blendCategories
    override fun blendOf(main: ValueId?, second: ValueId?): HouseBlend? =
        blends.firstOrNull { it.main == main && it.second == second }
}

private fun Role.fills(role: PickRole): Boolean = when (role) {
    PickRole.MAIN -> this != Role.SECOND_ONLY
    PickRole.SECOND -> this != Role.MAIN_ONLY
}
