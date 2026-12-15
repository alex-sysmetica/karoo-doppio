package com.alex.karoo.doppio.app.core.model.gen

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.model.PresetDef
import com.alex.karoo.doppio.app.core.model.PresetId
import com.alex.karoo.doppio.app.core.model.PresetTable
import com.alex.karoo.doppio.app.core.model.StringId

object PresetTableGen : PresetTable {
    override val rows: List<PresetDef> = listOf(
        PresetDef(
            id = PresetIds.BASELINE,
            name = StringId("baseline"),
            spoken = StringId("preset_baseline_desc"),
            kit = 1,
            layout = Layout.BASELINE,
            highlight = Highlight.MAIN,
            iconOrder = IconOrder.MAIN_FIRST,
            line = Line.BELOW,
        ),
        PresetDef(
            id = PresetIds.HEADER_RIGHT,
            name = StringId("header"),
            spoken = StringId("preset_header_right_desc"),
            kit = 6,
            layout = Layout.HEADER,
            highlight = Highlight.MAIN,
            iconOrder = IconOrder.MAIN_FIRST,
            line = Line.BELOW,
        ),
        PresetDef(
            id = PresetIds.BASELINE_SECOND_COLOUR,
            name = StringId("baseline_second_in_colour"),
            spoken = StringId("preset_baseline_second_in_colour_desc"),
            kit = 2,
            layout = Layout.BASELINE,
            highlight = Highlight.SECONDARY,
            iconOrder = IconOrder.MAIN_FIRST,
            line = Line.BELOW,
        ),
        PresetDef(
            id = PresetIds.HEADER_SECOND_COLOUR,
            name = StringId("header_second_in_colour"),
            spoken = StringId("preset_header_second_in_colour_desc"),
            kit = 5,
            layout = Layout.HEADER,
            highlight = Highlight.SECONDARY,
            iconOrder = IconOrder.MAIN_FIRST,
            line = Line.BELOW,
        ),
        PresetDef(
            id = PresetIds.BASELINE_SECOND_FIRST,
            name = StringId("baseline_second_first"),
            spoken = StringId("preset_baseline_second_first_desc"),
            kit = 3,
            layout = Layout.BASELINE,
            highlight = Highlight.SECONDARY,
            iconOrder = IconOrder.SECONDARY_FIRST,
            line = Line.BELOW,
        ),
        PresetDef(
            id = PresetIds.HEADER_ABOVE,
            name = StringId("header_above_the_name"),
            spoken = StringId("preset_header_above_the_name_desc"),
            kit = 9,
            layout = Layout.HEADER,
            highlight = Highlight.SECONDARY,
            iconOrder = IconOrder.MAIN_FIRST,
            line = Line.ABOVE,
        ),
    )

    override fun byId(id: PresetId): PresetDef? = rows.firstOrNull { it.id == id }
}
