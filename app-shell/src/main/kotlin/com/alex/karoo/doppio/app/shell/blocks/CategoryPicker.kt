package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.PickerBand
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.PickerSection
import com.alex.karoo.doppio.ui.blocks.chipPicker

/**
 * Doppio's category picker, for `blends` and `pickValue`, over the kit's [chipPicker]: one section
 * per group of [categories], in order, with the group's id, its name, its icon and the count of
 * its [items] that are stops, a note being none, in the plural [noun].
 *
 * Under a filter, [tagged] gives another group's values tagged with the filter's group, each group
 * under its plain band with its own count. The catalogue's filter Auto-switch is the first chip and
 * has no section: under it, every group shows what [tagged] gives for it. So do [filters], whose
 * chips come last. ● on a chip says which
 * categories show, ● on a header that it folded or opened, through string keys. [onGrey]: as
 * [chipPicker]'s.
 */
fun categoryPicker(
    ctx: BuildCtx,
    bar: StringId,
    categories: List<GroupDef>,
    noun: PluralId,
    lead: PickerItem<BuildCtx>?,
    leadGap: Int,
    items: (GroupDef) -> List<PickerItem<BuildCtx>>,
    itemGap: Int,
    tagged: (filter: GroupDef, other: GroupDef) -> List<PickerItem<BuildCtx>> =
        { _, _ -> emptyList() },
    filters: List<GroupDef> = emptyList(),
    closing: Element?,
    start: List<StopId?>,
    onGrey: Boolean = false,
): ScreenFrame<BuildCtx> {
    val auto = ctx.catalogue.autoSwitch
    val groups = (categories + auto + filters).associateBy { it.id.value }
    val itemsOf = categories.associate { it.id.value to items(it) }
    fun group(section: PickerSection) = groups.getValue(section.id)
    fun chip(filter: GroupDef) =
        PickerSection(filter.id.value, ctx.t[filter.name], filter.iconSlot.ref(), count = "")
    return chipPicker(
        ui = ctx,
        title = ctx.t[bar],
        view = ctx.view,
        sections = categories.map {
            PickerSection(
                id = it.id.value,
                name = ctx.t[it.name],
                icon = it.iconSlot.ref(),
                count = ctx.t.plural(noun, itemsOf.getValue(it.id.value).stops()),
            )
        },
        lead = lead,
        leadGap = leadGap,
        items = { itemsOf.getValue(it.id) },
        itemGap = itemGap,
        tagged = { filter, other ->
            tagged(group(filter), group(other)).takeIf { it.isNotEmpty() }
                ?.let { PickerBand(ctx.t.plural(noun, it.stops()), it) }
        },
        closing = closing,
        start = start,
        announce = { section ->
            if (section == null) {
                Said(StringIds.SAID_SHOWING_ALL)
            } else {
                Said(StringIds.SAID_SHOWING_ONE, listOf(Arg.Str(group(section).name)))
            }
        },
        announceFold = { section, open ->
            Said(
                if (open) StringIds.SAID_EXPANDED else StringIds.SAID_COLLAPSED,
                listOf(Arg.Str(group(section).name)),
            )
        },
        onGrey = onGrey,
        extra = chip(auto),
        after = filters.map(::chip),
    )
}

private fun List<PickerItem<BuildCtx>>.stops(): Int = count { it.stop != null }
