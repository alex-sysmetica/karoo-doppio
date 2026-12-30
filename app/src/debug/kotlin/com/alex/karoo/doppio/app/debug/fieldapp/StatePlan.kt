package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.Why

/**
 * The states control: which readings each state gives, and the field `FieldAssembler` makes of
 * them. Nothing of the state table is copied: the words and dashes come from `content`. Only
 * `keepsLast`, `restsAtZero`, `needs`, `gate` and `role` are read, to pick a side and to write the
 * captions.
 */
object StatePlan {
    /** The reading of the side not asked for: its result is not used. */
    private val UNUSED: Reading = Reading.Searching

    /** Data stops for a value that does not keep its last number. */
    val STOPPED: Reading = Reading.Stopped(Reading.NoData(Why.NOT_YET))

    /**
     * The field of [pick] in [slot]: the samples, with each side in its state. [look]: how a zone
     * looks. [special]: a pair that a specialty field of one value shows is that field, with the
     * bar of its zones (KE-206).
     */
    fun content(
        slot: Slot,
        pick: SlotPick,
        ctx: AssembleCtx,
        look: ZoneLook = ZoneLook.TEXT,
        special: Boolean = false,
    ): FieldContent {
        if (pick.mainState == MainState.UNSET) {
            return FieldAssembler.content(slot, FieldConfig(), null, null, ctx)
        }
        val config = FieldConfig(main = pick.main, second = pick.second)
        val field = if (special) specialOf(pick) else null
        val sample = if (field == null) {
            FieldAssembler.sample(slot, config, ctx, look)
        } else {
            FieldAssembler.specialSample(PLACE, field, ctx)
        }
        val main = mainReading(pick, ctx.catalogue)
        val second = secondReading(pick, ctx.catalogue)
        if (sample !is FieldContent.Values || main == null && second == null) return sample
        val read = FieldAssembler.content(
            slot, config, main ?: UNUSED, second ?: UNUSED, ctx, look = look,
        )
        if (read !is FieldContent.Values) return read
        return sample.copy(
            main = if (main != null) read.main else sample.main,
            second = if (second != null) read.second else sample.second,
            // No state has a number, so its side has no place in the zones.
            bar = sample.bar?.let {
                it.copy(
                    now = it.now.takeIf { main == null },
                    average = it.average.takeIf { second == null },
                )
            },
        )
    }

    /** The specialty field of one value that shows the pair of [pick]; `null` where none does. */
    fun specialOf(pick: SlotPick): SpecialConfig? {
        val pair = FieldConfig(main = pick.main, second = pick.second)
        return listOf(SpecialIds.HEART_RATE, SpecialIds.POWER)
            .map { SpecialConfig(it).withCard(0) { pair } }
            .firstOrNull { ZoneFields.has(checkNotNull(it.zoneKind), pair) }
    }

    /** Only an unset field says which place it is in. */
    private val PLACE = SpecialSlot(1)

    /** The main's reading in its state; `null`: its sample, as live. */
    fun mainReading(pick: SlotPick, catalogue: Catalogue): Reading? = when (pick.mainState) {
        MainState.LIVE, MainState.UNSET -> null
        MainState.DATA_STOPS -> if (keepsLast(pick.main, catalogue)) null else STOPPED
        MainState.NEVER_HAD_ONE -> Reading.Searching
        MainState.CAUSE -> Reading.NoData(pick.cause)
    }

    /** The second value's reading in its state; `null`: its sample, as live, or none. */
    fun secondReading(pick: SlotPick, catalogue: Catalogue): Reading? {
        val second = pick.second ?: return null
        return when (pick.secondState) {
            SecondState.LIVE -> null
            SecondState.DATA_STOPS -> if (keepsLast(second, catalogue)) null else STOPPED
            SecondState.NEVER_HAD_ONE -> Reading.Searching
        }
    }

    private fun keepsLast(id: ValueId, catalogue: Catalogue): Boolean =
        catalogue.byId(id)?.keepsLast == true

    /**
     * One tile of the fill "One value, every state": [pick] with its states, and what it shows.
     */
    data class Tile(val title: String, val pick: SlotPick)

    /**
     * The fill for [value]: as the main beside [partner]'s second value in Live, Data stops and
     * Never had a number, as the second beside [partner]'s main in the same three, then the unset
     * Blend. A side the value's role does not allow has no tiles.
     */
    fun fill(value: ValueId, partner: SlotPick, catalogue: Catalogue): List<Tile> {
        val def = catalogue.byId(value)
        val role = def?.role ?: Role.BOTH
        val tiles = mutableListOf<Tile>()
        if (role != Role.SECOND_ONLY) {
            val second = partner.second?.takeIf { it != value }
            listOf(MainState.LIVE, MainState.DATA_STOPS, MainState.NEVER_HAD_ONE).forEach {
                tiles += Tile("main · ${stateName(it)}", SlotPick(value, second, mainState = it))
            }
        }
        if (role != Role.MAIN_ONLY) {
            val main = partner.main.takeIf { it != value }
                ?: catalogue.values.first { it.id != value && it.role != Role.SECOND_ONLY }.id
            listOf(SecondState.LIVE, SecondState.DATA_STOPS, SecondState.NEVER_HAD_ONE).forEach {
                tiles += Tile("second · ${stateName(it)}", SlotPick(main, value, secondState = it))
            }
        }
        val main = if (role == Role.SECOND_ONLY) partner.main else value
        tiles += Tile("unset Blend", SlotPick(main, null, mainState = MainState.UNSET))
        return tiles
    }

    /** The fill's caption for [value], from the catalogue. */
    fun caption(value: ValueId, ctx: AssembleCtx): String {
        val def = ctx.catalogue.byId(value) ?: return value.value
        val searching = words(StringIds.FIELD_SEARCHING, ctx)
        val stops = when {
            def.keepsLast -> "keeps its last number"
            def.restsAtZero -> "0 while the rider stands, else $searching"
            else -> searching
        }
        val lap = when (def.gate) {
            Gate.LAP_DONE -> "${words(StringIds.FIELD_NO_LAPS_YET, ctx)}, then "
            else -> ""
        }
        val before = when (def.needs) {
            Need.ROUTE -> words(StringIds.FIELD_NO_ROUTE, ctx)
            Need.GPS -> words(StringIds.FIELD_NO_GPS_SIGNAL, ctx)
            Need.SENSOR -> words(StringIds.FIELD_NO_SENSOR, ctx)
            Need.WORKOUT, Need.NONE -> "--"
        }
        val warming = if (def.warmsUp) "-- while it warms up, else " else ""
        val only = when (def.role) {
            Role.SECOND_ONLY -> " · second only"
            Role.MAIN_ONLY -> " · main only"
            Role.BOTH -> ""
        }
        return "${value.value} · data stops: $stops · before a number: $lap$warming$before$only"
    }

    private fun words(id: StringId, ctx: AssembleCtx): String = ctx.fieldStrings[id]

    fun stateName(state: MainState): String = when (state) {
        MainState.LIVE -> "Live"
        MainState.DATA_STOPS -> "Data stops"
        MainState.NEVER_HAD_ONE -> "Never had a number"
        MainState.CAUSE -> "A cause"
        MainState.UNSET -> "Unset Blend"
    }

    fun stateName(state: SecondState): String = when (state) {
        SecondState.LIVE -> "Live"
        SecondState.DATA_STOPS -> "Data stops"
        SecondState.NEVER_HAD_ONE -> "Never had a number"
    }
}
