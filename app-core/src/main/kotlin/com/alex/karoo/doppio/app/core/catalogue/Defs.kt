package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.field.FieldExtra
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.DerivedId
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId

// The catalogue's row types and table interfaces. The rows are in catalogue/gen/.

/**
 * One value of the catalogue.
 *
 * - [tags]: the other picker groups whose filter chip also lists the value.
 * - [icons]: the value's one icon as a main value; [secondIcon]: the same id, as a second
 *   value. The id is an icon's, or a choice id that `IconChoices` turns into one by the style.
 * - [sample]: what previews show, a text the value's own formatter can produce.
 * - [keepsLast]: the value keeps its last number when its data stops, as main and as second,
 *   until the ride goes idle. The time to a sunrise or a sunset goes on after that too.
 * - [needs]: what the value needs before its first number; it picks the word the field shows
 *   when the value never had a number this ride.
 * - [restsAtZero]: the value is 0 while the Karoo says its stream is idle, and its zero is a bare
 *   `0`. The speed was seen to do both on the Karoo's own field; power and cadence follow it. Only
 *   for a value that is 0 when the rider stops: never the heart rate.
 * - [warmsUp]: the value takes some data before its first number, as Normalized Power takes 30 s
 *   of power. Until then its points come without it, or with the Karoo's sign for none yet
 *   (`Hold`): that says nothing of the sensor, so the field shows `--`. The last lap's do so as
 *   well after a lap without a sensor. That sign also ends a number the value had, as on a new
 *   lap; in any other gap [keepsLast] goes first.
 */
data class ValueDef(
    val id: ValueId,
    val group: GroupId,
    val role: Role,
    val tags: List<GroupId>,
    val name: StringId,
    val fieldName: FieldNameId,
    val icons: List<IconId>,
    val secondIcon: IconId?,
    val source: SourceDef,
    val format: FormatId,
    val unit: UnitFamily,
    val gate: Gate,
    val sample: Sample,
    val offered: Boolean,
    val trust: Trust,
    val keepsLast: Boolean,
    val needs: Need,
    val restsAtZero: Boolean = false,
    val warmsUp: Boolean = false,
) {
    /** An auto-switch value: it shows one of two others, and the lists say so with a tag. */
    val auto: Boolean get() = source is SourceDef.Auto

    /** A value nobody could try: the lists say so with a tag (KE-240). */
    val untested: Boolean get() = trust == Trust.UNTESTED
}

/**
 * What a value needs before its first number. [WORKOUT] and [NONE] give `--`. A last-lap value's
 * lap is no need: its [Gate] says it, and once a lap is done something else is missing.
 */
enum class Need { ROUTE, GPS, SENSOR, WORKOUT, NONE }

/** Which picker may offer the value: main, second, or both. */
enum class Role { BOTH, SECOND_ONLY, MAIN_ONLY }

/** Picks the text rule in `Formatter`. */
enum class FormatId { INT, DEC_1, DEC_2, DURATION, CLOCK, PERCENT, DRAIN, N_OF_TOTAL, ZONE }

/** Picks the unit conversion in `Formatter`. */
enum class UnitFamily { NONE, SPEED, DISTANCE, ELEVATION, TEMPERATURE }

/**
 * What must be true before the value has a number. Two are evaluated in code: [LAP_DONE], and
 * [ROUTE] when the route ends.
 */
enum class Gate { NONE, LAP_DONE, ROUTE, CLIMB, WORKOUT, BATTERY_1PCT }

/**
 * How well the raw unit of the value is known. [UNTESTED]: nobody could try the value at all, for
 * want of its sensor. It ships all the same, and the lists say so with a tag.
 */
enum class Trust { DEVICE, SDK, IDENTITY, REPORTED, UNTESTED }

/** The example a preview draws in place of a live value. */
sealed interface Sample {
    data class Text(val text: String) : Sample

    /**
     * A duration as its length, not as a text: `48:00` alone and `0:48` beside a value of an hour
     * or more are the same 48 minutes (`PairUnit`).
     */
    data class Duration(val h: Int = 0, val min: Int = 0, val s: Int = 0) : Sample {
        val seconds: Double get() = ((h * 60 + min) * 60 + s).toDouble()
    }

    /** Draws "ZONE n" of 5 (heart rate) or 7 (power), "ZONE n.tenth" where a field has tenths. */
    data class Zone(val n: Int, val tenth: Int = 9) : Sample
}

/**
 * A value's source as data, so `:app-core` never imports the SDK. [Stream.typeId] and the field
 * ids are the SDK's id strings; read a value by its field key, never by `singleValue`.
 */
sealed interface SourceDef {
    data class Stream(val typeId: String, val fieldId: String) : SourceDef

    /**
     * Two keys of one data point: n of total. Without its total a point is one without the key;
     * where the value does not need it ([needsTotal] is false), it is the number n alone.
     */
    data class StreamPair(
        val typeId: String,
        val aId: String,
        val bId: String,
        val needsTotal: Boolean = true,
    ) : SourceDef

    data class ZoneStream(val typeId: String, val fieldId: String, val kind: ZoneKind) : SourceDef

    /** One of Doppio's own calculations, by its id in `DerivedTable`. */
    data class Derived(val calc: DerivedId) : SourceDef

    /**
     * An auto-switch value (KE-184): one of two other values of the catalogue, whichever [rule]
     * picks now. The field is then that value's own, with its name, icon and format. [first] is
     * the side of the previews and of a field that has no number yet; the row's own name, icon
     * and sample are its.
     *
     * With [AutoRule.POI_FIRST] a side may be an auto-switch value itself, one level deep: the
     * field is then that one's side.
     */
    data class Auto(val first: ValueId, val second: ValueId, val rule: AutoRule) : SourceDef
}

/** How an auto-switch value picks its side. The rules are in `AutoPick` and `NextStop`. */
enum class AutoRule {
    /** The sunset or the sunrise, whichever comes first. */
    NEXT_EVENT,

    /** What is left to climb, until nearly all that is left is a descent. */
    CLIMB_FIRST,

    /** The way to the next POI, and once the last one is reached the way to the destination. */
    POI_FIRST,
}

/** A picker group or a blend category. [iconSlot] is `cat_<id>`. */
data class GroupDef(val id: GroupId, val name: StringId, val iconSlot: IconSlot)

/**
 * One suggested pair: its category, its two values, one line that says what it tells, and its
 * own two samples. A blend has no id: a field is a house blend when `Catalogue.blendOf` matches.
 */
data class HouseBlend(
    val category: GroupId,
    val main: ValueId,
    val second: ValueId,
    val line: StringId,
    val mainSample: Sample,
    val secondSample: Sample,
)

/**
 * One example field of the app, as data. Turned into content by `FieldAssembler.demo`. [zone]: the
 * second value is this zone, and [zoneTenth] says how far through it, 0 to 9 (KE-206).
 */
data class DemoField(
    val label: FieldNameId,
    val main: ValueId?,
    val second: ValueId?,
    val icons: List<IconId>,
    val secondIcon: IconId?,
    val mainText: String,
    val secondText: String?,
    val zone: Int?,
    val extra: FieldExtra?,
    val zoneTenth: Int = 9,
)

/** Every value row, offered or not. Read through `Catalogue`. */
interface ValueTable {
    val rows: List<ValueDef>
}

/** The picker groups, the blend categories and the other filters. Read through `Catalogue`. */
interface GroupTable {
    val groups: List<GroupDef>
    val blendCategories: List<GroupDef>
    val blendFilters: List<GroupDef>
    val autoSwitch: GroupDef
}

/** The house blends, in list order. Read through `Catalogue`. */
interface HouseBlendTable {
    val rows: List<HouseBlend>
}
