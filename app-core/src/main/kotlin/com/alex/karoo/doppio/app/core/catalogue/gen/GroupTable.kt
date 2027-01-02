package com.alex.karoo.doppio.app.core.catalogue.gen

import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.catalogue.GroupTable
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.IconSlot

object GroupTableGen : GroupTable {
    override val groups: List<GroupDef> = listOf(
        GroupDef(
            id = GroupIds.SPEED,
            name = StringIds.SPEED,
            iconSlot = IconSlot("cat_speed"),
        ),
        GroupDef(
            id = GroupIds.POWER,
            name = StringIds.POWER,
            iconSlot = IconSlot("cat_power"),
        ),
        GroupDef(
            id = GroupIds.HEART_RATE,
            name = StringIds.HEART_RATE,
            iconSlot = IconSlot("cat_heart_rate"),
        ),
        GroupDef(
            id = GroupIds.CADENCE,
            name = StringIds.CADENCE,
            iconSlot = IconSlot("cat_cadence"),
        ),
        GroupDef(
            id = GroupIds.CLIMB,
            name = StringIds.CLIMB,
            iconSlot = IconSlot("cat_climb"),
        ),
        GroupDef(
            id = GroupIds.DISTANCE,
            name = StringIds.DISTANCE,
            iconSlot = IconSlot("cat_distance"),
        ),
        GroupDef(
            id = GroupIds.TIME,
            name = StringIds.TIME,
            iconSlot = IconSlot("cat_time"),
        ),
        GroupDef(
            id = GroupIds.NAVIGATION,
            name = StringIds.NAVIGATION,
            iconSlot = IconSlot("cat_navigation"),
        ),
        GroupDef(
            id = GroupIds.TEMPERATURE,
            name = StringIds.TEMPERATURES,
            iconSlot = IconSlot("cat_temperature"),
        ),
        GroupDef(
            id = GroupIds.BATTERY,
            name = StringIds.BATTERY,
            iconSlot = IconSlot("cat_battery"),
        ),
        GroupDef(
            id = GroupIds.WORKOUT,
            name = StringIds.WORKOUT,
            iconSlot = IconSlot("cat_workout"),
        ),
        GroupDef(
            id = GroupIds.LAP,
            name = StringIds.LAP,
            iconSlot = IconSlot("cat_lap"),
        ),
    )

    override val autoSwitch: GroupDef = GroupDef(
        id = GroupIds.AUTO_SWITCH,
        name = StringIds.AUTO_SWITCH,
        iconSlot = IconSlot("cat_auto_switch"),
    )

    override val blendCategories: List<GroupDef> = listOf(
        GroupDef(
            id = GroupIds.SPEED,
            name = StringIds.SPEED,
            iconSlot = IconSlot("cat_speed"),
        ),
        GroupDef(
            id = GroupIds.POWER,
            name = StringIds.POWER,
            iconSlot = IconSlot("cat_power"),
        ),
        GroupDef(
            id = GroupIds.HEART_RATE,
            name = StringIds.HEART_RATE,
            iconSlot = IconSlot("cat_heart_rate"),
        ),
        GroupDef(
            id = GroupIds.CADENCE,
            name = StringIds.CADENCE,
            iconSlot = IconSlot("cat_cadence"),
        ),
        GroupDef(
            id = GroupIds.CLIMB,
            name = StringIds.CLIMB,
            iconSlot = IconSlot("cat_climb"),
        ),
        GroupDef(
            id = GroupIds.TRIP,
            name = StringIds.TRIP,
            iconSlot = IconSlot("cat_trip"),
        ),
        GroupDef(
            id = GroupIds.POI,
            name = StringIds.POI,
            iconSlot = IconSlot("cat_poi"),
        ),
        GroupDef(
            id = GroupIds.TIME,
            name = StringIds.TIME,
            iconSlot = IconSlot("cat_time"),
        ),
        GroupDef(
            id = GroupIds.TEMPERATURE,
            name = StringIds.TEMPERATURES,
            iconSlot = IconSlot("cat_temperature"),
        ),
        GroupDef(
            id = GroupIds.BATTERY,
            name = StringIds.BATTERY,
            iconSlot = IconSlot("cat_battery"),
        ),
    )

    override val blendFilters: List<GroupDef> =
        groups.filter { it.id == GroupIds.WORKOUT || it.id == GroupIds.LAP }
}
