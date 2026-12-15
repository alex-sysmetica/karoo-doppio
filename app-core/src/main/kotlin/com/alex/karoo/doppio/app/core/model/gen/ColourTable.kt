package com.alex.karoo.doppio.app.core.model.gen

import com.alex.karoo.doppio.app.core.model.ColourDef
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.StringId

object ColourTableGen : ColourTable {
    override val rows: List<ColourDef> = listOf(
        ColourDef(
            id = ColourIds.KAROO,
            name = StringId("colour_karoo"),
            light = "#129A5E",
            dark = "#32E09A",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.NOIR,
            name = StringId("colour_noir"),
            light = "#000000",
            dark = "#FFFFFF",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.MINT,
            name = StringId("colour_mint"),
            light = "#009199",
            dark = "#06D5E0",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.FOREST,
            name = StringId("colour_forest"),
            light = "#406B33",
            dark = "#94BF66",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.BLUEBERRY,
            name = StringId("colour_blueberry"),
            light = "#3485EB",
            dark = "#64B5F6",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.COBALT,
            name = StringId("colour_cobalt"),
            light = "#0050C8",
            dark = "#3A78FF",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.LAVENDER,
            name = StringId("colour_lavender"),
            light = "#7834EF",
            dark = "#A570FF",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.RASPBERRY,
            name = StringId("colour_raspberry"),
            light = "#D9126F",
            dark = "#FF52A3",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.CHERRY,
            name = StringId("colour_cherry"),
            light = "#D6001C",
            dark = "#FF4757",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.PUMPKIN,
            name = StringId("colour_pumpkin"),
            light = "#D96200",
            dark = "#FF851A",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.HONEY,
            name = StringId("colour_honey"),
            light = "#C9A100",
            dark = "#FFC20A",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.DOPPIO,
            name = StringId("colour_doppio"),
            light = "#9B5D31",
            dark = "#D89264",
            offered = true,
        ),
        ColourDef(
            id = ColourIds.MOKA_POT,
            name = null,
            light = "#858585",
            dark = "#7D7D7D",
            offered = false,
        ),
        ColourDef(
            id = ColourIds.STARLIGHT,
            name = null,
            light = "#40208F",
            dark = "#B497FF",
            offered = false,
        ),
    )

    override fun byId(id: ColourId): ColourDef? = rows.firstOrNull { it.id == id }
}
