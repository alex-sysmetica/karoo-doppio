package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * The picker's three tabs, built from the catalogue, grouped as the app's value picker groups
 * them: a new value appears with no change here.
 */
class PickerModel(private val catalogue: Catalogue) {
    /** One group of a tab and its values, in the catalogue's order. */
    data class Group(val def: GroupDef, val values: List<ValueDef>)

    /** One category of house blends. */
    data class Blends(val def: GroupDef, val blends: List<HouseBlend>)

    /** Every value that can be a main, in its picker group. */
    val main: List<Group> = groups(PickRole.MAIN) { true }

    /** Every value that can be a second beside [main]; None is the tab's last row. */
    fun second(main: ValueId): List<Group> = groups(PickRole.SECOND) { it.id != main }

    /** The house blends in their categories. */
    val blends: List<Blends> = catalogue.blendCategories.map { category ->
        Blends(category, catalogue.blends.filter { it.category == category.id })
    }.filter { it.blends.isNotEmpty() }

    /**
     * The field app's own group after the house blends: every lap and last-lap value as a main,
     * each with the next lap value of its kind (speed, power, …) as its second, so every lap
     * icon shows in both rows across the group. A kind of one takes the next lap value.
     */
    val lapPairs: List<Pair<ValueDef, ValueDef>> = run {
        val mains = catalogue.inGroup(GroupIds.LAP, PickRole.MAIN)
        val seconds = catalogue.inGroup(GroupIds.LAP, PickRole.SECOND)
        fun kind(v: ValueDef) = v.tags.firstOrNull() ?: v.group
        mains.mapNotNull { main ->
            val same = seconds.filter { kind(it) == kind(main) && it.id != main.id }
            val after = same.firstOrNull { seconds.indexOf(it) > seconds.indexOf(main) }
            val second = after ?: same.firstOrNull()
                ?: seconds.firstOrNull { seconds.indexOf(it) > seconds.indexOf(main) }
                ?: seconds.firstOrNull { it.id != main.id }
            second?.let { main to it }
        }
    }

    private fun groups(role: PickRole, keep: (ValueDef) -> Boolean): List<Group> =
        catalogue.groups.map { Group(it, catalogue.inGroup(it.id, role).filter(keep)) }
            .filter { it.values.isNotEmpty() }
}
