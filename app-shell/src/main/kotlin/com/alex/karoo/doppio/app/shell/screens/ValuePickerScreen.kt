package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.field.placeZone
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.IconLead
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.blocks.SETTING_HELP_GAP
import com.alex.karoo.doppio.app.shell.blocks.SETTING_LABEL_GAP
import com.alex.karoo.doppio.app.shell.blocks.categoryPicker
import com.alex.karoo.doppio.app.shell.blocks.exampleBand
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.greyStrip
import com.alex.karoo.doppio.app.shell.blocks.settingHelp
import com.alex.karoo.doppio.app.shell.blocks.settingLabel
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.floor

/**
 * The screen `pickValue`, the value picker: the catalogue's values in their picker groups on one
 * picker page, for the main or the second value (`ctx.route.role`) of the Blend of
 * `ctx.route.slot`.
 *
 * - Each value is an option `v-<g>-<j>`: `g` the group's place in the whole group list, `j` the
 *   option's place among the options shown for this role. It shows the value's icon as the field
 *   draws it in this role, its name and its sample. The other role's value is unavailable, and
 *   so is an auto-switch value beside one of its two sides (`Catalogue.overlap`): it stays a
 *   stop, says why in its second line, and ● only says it again. An auto-switch value has its
 *   tag ([FieldTag]) after its sample.
 * - Under a filter, the groups keep their order: the filter's own group, and each other group's
 *   values tagged with it under that group's plain band; there `j` counts within the band. The
 *   filter Auto-switch has no group of its own, only the bands.
 * - For the second value, Single shot `none` comes first, selected while the Blend has no second
 *   value. For the main value, the page ends with a note that zones are second values only.
 * - The page opens on Single shot while there is no second value, else on the current value, else
 *   on its section header, else on `v-0-0`.
 *
 * ● on a value writes it and goes back; ● on the current one goes back; ● on Single shot clears
 * the second value and goes back. Only a new pick of a zone stays: it opens Zone detail right
 * under the zone ([Page.zoneDetail], KE-202), where a zone picked earlier has it too, and goes to
 * its strip, with the zone and all under it on the screen.
 */
object ValuePickerScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val page = Page(ctx)
        val catalogue = ctx.catalogue
        val groups = catalogue.groups
        val filter =
            (groups + catalogue.autoSwitch).firstOrNull { it.id.value == ctx.view.filter }
        val own = groups.withIndex().associate { (g, group) ->
            group.id to page.options(g, group, catalogue.inGroup(group.id, page.role))
        }

        /** The options of [group] that the filter [chip] finds. */
        fun tagged(chip: GroupDef, group: GroupDef) = page.options(
            groups.indexOf(group),
            group,
            catalogue.tagged(chip.id, page.role).filter { it.group == group.id },
        )
        val bands = filter?.let { chip -> groups.associate { it.id to tagged(chip, it) } }
        val shown = if (filter == null) {
            own.values.flatten()
        } else {
            own[filter.id].orEmpty() + bands.orEmpty().values.flatten()
        }
        val current = shown.firstOrNull { (it.element as Option).selected }?.stop?.id
        val home = groups.indexOfFirst { it.id == page.currentDef?.group }
        return categoryPicker(
            ctx = ctx,
            bar = if (page.role == PickRole.MAIN) {
                StringIds.BAR_MAIN_VALUE
            } else {
                StringIds.BAR_SECOND_VALUE
            },
            categories = groups,
            noun = PluralIds.N_VALUES,
            lead = if (page.role == PickRole.SECOND) page.single() else null,
            leadGap = SINGLE_GAP,
            items = { own.getValue(it.id) },
            itemGap = OPTION_GAP,
            tagged = { chip, other ->
                // Another chip asks for its first item, when it is pressed.
                if (chip == filter) bands?.get(other.id).orEmpty() else tagged(chip, other)
            },
            closing = if (page.role == PickRole.MAIN) note(ctx) else null,
            start = listOf(
                SINGLE.takeIf { page.role == PickRole.SECOND && page.field.second == null },
                current,
                StopId("h$home").takeIf { home >= 0 },
                StopId("v-0-0"),
            ),
            onGrey = true,
        )
    }

    /** What every option of one build shares: the Blend, the role, the values it holds. */
    private class Page(val ctx: BuildCtx) {
        val slot: Slot = requireNotNull(ctx.route.slot) { "pickValue opened without a Blend" }
        val role: PickRole = requireNotNull(ctx.route.role) { "pickValue opened without a role" }
        val field: FieldConfig = ctx.ui.fields[slot.n - 1]
        private val current = if (role == PickRole.MAIN) field.main else field.second
        private val other = if (role == PickRole.MAIN) field.second else field.main

        /** The current value, when the picker offers it. */
        val currentDef: ValueDef? = current?.let { ctx.catalogue.byId(it) }?.takeIf { it.offered }

        private val style = ctx.style
        private val palette = FieldAssembler.palette(style, Theme.LIGHT)
        private val ink = if (role == PickRole.MAIN) ColourRole.MainIcon else ColourRole.Secondary

        /** The options of [values], the items of [group], group [g] of the whole list. */
        fun options(g: Int, group: GroupDef, values: List<ValueDef>): List<PickerItem<BuildCtx>> {
            val name = ctx.t[group.name]
            return values.mapIndexed { j, value ->
                val position = ctx.texts.positionOptionGroup(j + 1, values.size, name)
                option(StopId("v-$g-$j"), value, position)
            }
        }

        private fun option(stop: StopId, value: ValueDef, position: String): PickerItem<BuildCtx> {
            val id = ElementId(stop.id)
            val title = ctx.valueNames[value.name]
            val taken = other != null && ctx.catalogue.overlap(value.id, other)
            // Taken by a value that switches to this one, or that this one switches to.
            val partner = other?.takeIf { taken && it != value.id }?.let(ctx.catalogue::byId)
            val selected = value.id == current
            val sub = when {
                !taken -> sampleOf(value)
                partner != null -> ctx.t.format(
                    StringIds.PICK_VALUE_ALREADY_IN_FIELD,
                    ctx.valueNames[partner.name],
                )
                role == PickRole.MAIN -> ctx.t[StringIds.PICK_VALUE_ALREADY_SECOND]
                else -> ctx.t[StringIds.PICK_VALUE_ALREADY_MAIN]
            }
            val icons = if (role == PickRole.MAIN) value.icons else listOfNotNull(value.secondIcon)
            val titleLines = Lines.split(title, TextStyle.TITLE, SUB_W_ICON, ctx.measure)
            val subLines = Lines.split(sub, TextStyle.SUB, SUB_W_ICON, ctx.measure)
            val tag = FieldTag.of(value)?.beside(ctx, subLines, TagAt.SUB, SUB_W_ICON)
            val height = Heights.listOption(titleLines.size, subLines.size, tag)
            val rect = Column.listRect(height)
            return PickerItem(
                Option(
                    id = id,
                    rect = rect,
                    variant = OptionVariant.VALUE,
                    title = titleLines,
                    sub = subLines,
                    lead = IconLeads(
                        id = ElementId("${id.id}.lead"),
                        rect = leadRect(rect),
                        icons = icons.map { IconLead(placed(it, value), ink) },
                        palette = palette,
                    ),
                    flag = null,
                    sample = emptyList(),
                    selected = selected,
                    enabled = !taken,
                    onGrey = true,
                    tag = tag,
                ),
                Stop(
                    id = stop,
                    element = id,
                    pill = if (taken) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        FieldTag.spoken(ctx, value, title),
                        selected,
                        position,
                        state = when {
                            !taken -> null
                            partner != null -> ctx.t.format(
                                StringIds.STATE_UNAVAILABLE_IN_FIELD,
                                ctx.valueNames[partner.name],
                            )
                            else -> ctx.t[StringIds.STATE_UNAVAILABLE_OTHER_VALUE]
                        },
                    ),
                    press = { c ->
                        when {
                            partner != null -> Outcome(
                                say = Said(
                                    StringIds.SAID_UNAVAILABLE_IN_FIELD,
                                    listOf(Arg.Value(value.id), Arg.Value(partner.id)),
                                ),
                            )
                            taken -> Outcome(
                                say = Said(
                                    StringIds.SAID_UNAVAILABLE_OTHER_VALUE,
                                    listOf(Arg.Value(value.id)),
                                ),
                            )
                            selected -> Outcome(pop = 1)
                            role == PickRole.SECOND && value.isZone -> {
                                c.editor.field(slot) {
                                    it.copy(second = value.id, zoneDetail = ZoneDetail.NONE)
                                }
                                // From the top, so that the strip comes in at the bottom with the
                                // zone over it, also where the other zone's strip was just closed.
                                Outcome(focus = StopId(DETAIL), scroll = 0)
                            }
                            else -> {
                                c.editor.field(slot) {
                                    if (role == PickRole.MAIN) {
                                        it.copy(main = value.id)
                                    } else {
                                        it.copy(second = value.id)
                                    }
                                }
                                Outcome(pop = 1)
                            }
                        }
                    },
                ),
                under = if (selected && value.isZone) ::zoneDetail else null,
            )
        }

        /**
         * Zone detail (`FieldConfig.zoneDetail`), under the zone that is picked: the Blend's own
         * field on its band, the setting's name, a line on what it is and its strip. The strip has
         * the choices of the field's layout: Both is Header's alone, and a Blend that has it stored
         * shows Tenths on Baseline ([ZoneDetail.on]). ● stores a choice, the page stays and the
         * example follows.
         */
        private fun zoneDetail(col: Column<BuildCtx>) {
            col.y += DETAIL_TOP
            // An empty Blend has no field to show.
            if (!field.isEmpty && field.known(ctx.catalogue)) {
                val shot = Samples.ofSlot(ctx, slot)
                exampleBand(col, "zdEx", shot, exampleLabel(ctx, shot, slot), DETAIL_BAND_GAP)
            }
            val name = ctx.t[StringIds.ZONE_DETAIL]
            settingLabel(col, ctx, "l-zoneDetail", name, SETTING_HELP_GAP)
            settingHelp(
                col, ctx, "d-zoneDetail", StringIds.ZONE_DETAIL_HELP, gapAfter = SETTING_LABEL_GAP,
            )
            val choices = ZoneDetail.of(style.layout)
            val current = choices.indexOf(field.zoneDetail.on(style.layout))
            greyStrip(
                col, ctx, DETAIL, name,
                words = choices.map { ctx.t[wordOf(it)] },
                current = current,
                gapAfter = DETAIL_TAIL,
            ) { c, k ->
                if (k != current) c.editor.field(slot) { it.copy(zoneDetail = choices[k]) }
            }
        }

        private fun wordOf(detail: ZoneDetail): StringId = when (detail) {
            ZoneDetail.NONE -> StringIds.ZONE_DETAIL_NONE
            ZoneDetail.TENTHS -> StringIds.ZONE_DETAIL_TENTHS
            ZoneDetail.METER -> StringIds.ZONE_DETAIL_METER
            ZoneDetail.BOTH -> StringIds.ZONE_DETAIL_BOTH
        }

        private val ValueDef.isZone: Boolean get() = format == FormatId.ZONE

        /** Single shot: the Blend without a second value. */
        fun single(): PickerItem<BuildCtx> {
            val selected = field.second == null
            val name = ctx.t[StringIds.SINGLE_SHOT]
            val title = Lines.split(name, TextStyle.TITLE, SUB_W, ctx.measure)
            val sub = Lines.split(
                ctx.t[StringIds.PICK_VALUE_SINGLE_SUB],
                TextStyle.SUB,
                SUB_W,
                ctx.measure,
            )
            return PickerItem(
                Option(
                    id = ElementId(SINGLE.id),
                    rect = Column.listRect(Heights.listOption(title.size, sub.size)),
                    variant = OptionVariant.VALUE,
                    title = title,
                    sub = sub,
                    lead = null,
                    flag = null,
                    sample = emptyList(),
                    selected = selected,
                    enabled = true,
                    onGrey = true,
                ),
                Stop(
                    id = SINGLE,
                    element = ElementId(SINGLE.id),
                    pill = PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        ctx.t[StringIds.PICK_VALUE_SINGLE_LABEL],
                        selected,
                        position = null,
                    ),
                    press = { c ->
                        if (!selected) c.editor.field(slot) { it.copy(second = null) }
                        Outcome(pop = 1)
                    },
                ),
            )
        }

        /**
         * The drawing the field draws for [icon] of [value] in the Blend's style, with the
         * style's lap average bar. Baseline: its own drawing, its marks above and below the shape
         * (KE-145). Header: its own legend drawing (KE-141). In both a zone has its own icon.
         */
        private fun placed(icon: IconId, value: ValueDef): IconId {
            val zone = value.sample is Sample.Zone
            return when (style.layout) {
                Layout.BASELINE -> {
                    val bar = style.lapAvgBar
                    if (zone) {
                        BaselineIconsGen.placeZone(IconChoicesGen, icon, bar)
                    } else {
                        BaselineIconsGen.place(IconChoicesGen, icon, bar)
                    }
                }
                Layout.HEADER -> {
                    val bar = style.headerLapAvgBar
                    if (zone) {
                        HeaderIconsGen.placeZone(IconChoicesGen, icon, bar)
                    } else {
                        HeaderIconsGen.place(IconChoicesGen, icon, bar)
                    }
                }
            }
        }

        /**
         * What the field shows of [value]: a clock in the Karoo's clock rule, any other text as it
         * is, a zone as the zone word and n.
         */
        private fun sampleOf(value: ValueDef): String = when (val sample = value.sample) {
            is Sample.Text -> if (value.format == FormatId.CLOCK) {
                Formatter.clockText(sample.text, ctx.env.clock24h)
            } else {
                sample.text
            }
            is Sample.Duration -> Formatter.durationText(sample.seconds)
            is Sample.Zone -> "${ctx.names.zoneWord} ${sample.n}"
        }
    }

    /** The note at the end of the main value's page. No stop. */
    private fun note(ctx: BuildCtx) = Text(
        id = ElementId("note"),
        rect = Column.rect(NOTE_H),
        style = TextStyle.SMALL,
        lines = Lines.split(
            ctx.t[StringIds.PICK_VALUE_ZONES_NOTE],
            TextStyle.SMALL,
            Dims.COL_W.toDouble(),
            ctx.measure,
        ),
    )

    /**
     * The icon's box in front of the title of an option at [option], half way down it, on a whole
     * px. The block
     * moves the lead with its option ([Option.at], KE-69).
     */
    private fun leadRect(option: RectPx) = RectPx(
        option.x + LEAD_X,
        option.y + floor((option.h - LEAD) / 2),
        LEAD,
        LEAD,
    )

    private val SINGLE = StopId("none")

    /** The strip of Zone detail, a stop as a whole. */
    private const val DETAIL = "zoneDetail"

    /**
     * Zone detail: the room over its band beside the option's own gap, between the band and the
     * setting's name, and under the strip.
     */
    private const val DETAIL_TOP = 4
    private const val DETAIL_BAND_GAP = 12
    private const val DETAIL_TAIL = 20

    /** The gap between two options, and the gap after Single shot. */
    private const val OPTION_GAP = Dims.LIST_GAP
    private const val SINGLE_GAP = 16

    /** The note's height. */
    private const val NOTE_H = 60.0

    /**
     * The icon's box and its x in the option: the option's border and padding. The box is the 38
     * units of the drawings at 1 px each, and a drawing fills about 32 of them (KE-146). The title
     * starts [Dims.LIST_LEAD_GAP] after the box; a Header drawing's legend reaches at most 13 px
     * into it (KE-141), a Baseline drawing's marks 4 px, and 5 px above the box (KE-145).
     */
    private const val LEAD = 38.0
    private const val LEAD_X = 20.0

    /**
     * The width of an option's title and second line, with the icon in front, 326, and without,
     * 382: they end 8 px before the tick, which is 30 wide.
     */
    private const val SUB_W = Dims.LIST_W - LEAD_X - 8 - 30 - Dims.LIST_PAD
    private const val SUB_W_ICON = SUB_W - LEAD - Dims.LIST_LEAD_GAP
}
