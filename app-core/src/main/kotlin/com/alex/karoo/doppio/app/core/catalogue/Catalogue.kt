package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * The one read API over the value, group and blend tables. [values], [inGroup],
 * [tagged] and [blends] hold offered rows only, in table order; [byId] finds every row, offered
 * or not, and returns `null` for an id this build does not know.
 */
interface Catalogue {
    val values: List<ValueDef>
    fun byId(id: ValueId): ValueDef?

    /** The picker groups. [blendCategories] is another list, though some ids are in both. */
    val groups: List<GroupDef>

    /**
     * The filter Auto-switch of the value lists and the blends (KE-184): the values with
     * [ValueDef.auto] and the blends that hold one. No value and no blend has it as its group.
     */
    val autoSwitch: GroupDef

    /** The values of one picker group that may fill [role]. */
    fun inGroup(group: GroupId, role: PickRole): List<ValueDef>

    /**
     * The values of the other picker groups that carry [group] as a tag and may fill [role]: what
     * a filter chip shows beside its own group, each group in its place in [groups]. Table order
     * keeps the values of one group together. Every auto-switch value has the tag of [autoSwitch].
     */
    fun tagged(group: GroupId, role: PickRole): List<ValueDef>

    val blends: List<HouseBlend>
    val blendCategories: List<GroupDef>

    /** The filters of the blends after their categories: picker groups, and no blend's category. */
    val blendFilters: List<GroupDef>

    /** Whether [blend] holds an auto-switch value: what the filter [autoSwitch] shows of them. */
    fun isAuto(blend: HouseBlend): Boolean

    /**
     * Whether [filter] finds [blend] in the category it is in: [autoSwitch] finds it by [isAuto],
     * one of [blendFilters] when either of its two values is in that picker group. A category
     * finds no blend of another one.
     */
    fun finds(filter: GroupDef, blend: HouseBlend): Boolean

    /**
     * The values a field with [id] may show: the sides of an auto-switch value, and the sides of a
     * side that is one itself, else [id] alone.
     */
    fun shownBy(id: ValueId): Set<ValueId>

    /**
     * Whether [a] and [b] can show the same number, so that one field never takes both: they are
     * one value, or auto-switch values with a side in common, or one is a side of the other.
     */
    fun overlap(a: ValueId, b: ValueId): Boolean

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
    override val autoSwitch: GroupDef = groups.autoSwitch
    override fun inGroup(group: GroupId, role: PickRole): List<ValueDef> =
        values.filter { it.group == group && it.role.fills(role) }

    override fun tagged(group: GroupId, role: PickRole): List<ValueDef> =
        values.filter { it.group != group && it.has(group) && it.role.fills(role) }

    private fun ValueDef.has(tag: GroupId): Boolean =
        tag in tags || auto && tag == autoSwitch.id

    override val blends: List<HouseBlend> = blends.rows.filter { blend ->
        listOf(blend.main, blend.second).all { rows[it]?.offered == true }
    }
    override val blendCategories: List<GroupDef> = groups.blendCategories
    override fun isAuto(blend: HouseBlend): Boolean =
        listOf(blend.main, blend.second).any { byId(it)?.auto == true }

    override val blendFilters: List<GroupDef> = groups.blendFilters
    override fun finds(filter: GroupDef, blend: HouseBlend): Boolean = when (filter) {
        autoSwitch -> isAuto(blend)
        in blendFilters -> listOf(blend.main, blend.second).any { byId(it)?.group == filter.id }
        else -> false
    }

    override fun overlap(a: ValueId, b: ValueId): Boolean =
        a == b || shownBy(a).any { it in shownBy(b) }

    override fun shownBy(id: ValueId): Set<ValueId> = when (val from = byId(id)?.source) {
        is SourceDef.Auto -> shownBy(from.first) + shownBy(from.second)
        else -> setOf(id)
    }

    override fun blendOf(main: ValueId?, second: ValueId?): HouseBlend? =
        blends.firstOrNull { it.main == main && it.second == second }
}

private fun Role.fills(role: PickRole): Boolean = when (role) {
    PickRole.MAIN -> this != Role.SECOND_ONLY
    PickRole.SECOND -> this != Role.MAIN_ONLY
}
