package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import kotlin.enums.enumEntries
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Which JSON keys each stored record has, and how each key is read and written. Every key and
// every stored text is permanent: a rename reads as a default without any error.

/** How one kind of value stands in JSON. [decode] gives `null` for what it cannot read. */
internal open class JsonType<T : Any>(
    val decode: (JsonElement) -> T?,
    val encode: (T) -> JsonElement,
)

/** An enum, stored as [storedText] of its constant. [texts]: one per constant, in order. */
internal class EnumType<E : Enum<E>>(val name: String, entries: List<E>) : JsonType<E>(
    decode = { json -> json.text?.let { text -> entries.firstOrNull { it.storedText == text } } },
    encode = { JsonPrimitive(it.storedText) },
) {
    val texts: List<String> = entries.map { it.storedText }
}

/** The stored text of an enum constant: `MAIN_FIRST` is `main_first`. */
private val Enum<*>.storedText: String get() = name.lowercase()

/** One JSON key of a record [R] and the property behind it. A `null` property has no key. */
internal class JsonKey<R, T : Any>(
    val name: String,
    val type: JsonType<T>,
    private val get: (R) -> T?,
    private val set: R.(T) -> R,
) {
    /** Whether [raw] holds a value this key can read. */
    fun reads(raw: JsonObject): Boolean = value(raw) != null

    /** [record] with this key's value, or as it is when [raw] holds none this key can read. */
    fun read(raw: JsonObject, record: R): R = value(raw)?.let { record.set(it) } ?: record

    /** Puts the value of [new] into [raw] when it differs from the one of [old]. */
    fun write(raw: MutableMap<String, JsonElement>, old: R?, new: R) {
        val value = get(new)
        if (old != null && get(old) == value) return
        if (value == null) raw.remove(name) else raw[name] = type.encode(value)
    }

    private fun value(raw: JsonObject): T? = raw[name]?.let(type.decode)
}

/** The keys of one record. [fresh] is the record no key was read into. */
internal class RecordShape<R>(val fresh: R, val keys: List<JsonKey<R, *>>) {
    fun decode(raw: JsonObject): R = keys.fold(fresh) { record, key -> key.read(raw, record) }

    /**
     * [raw] with the keys whose value differs between [old] and [new], everything else as it
     * is. An [old] of `null` differs in every key. `null` when no key differs.
     */
    fun merge(raw: JsonObject, old: R?, new: R): JsonObject? {
        val merged = LinkedHashMap(raw)
        keys.forEach { it.write(merged, old, new) }
        return JsonObject(merged).takeIf { it != raw }
    }
}

private val JsonElement.text: String?
    get() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** The text of a number or of `true`, `false` and `null`. */
private val JsonElement.bare: String?
    get() = (this as? JsonPrimitive)?.takeUnless { it.isString }?.content

private val boolean = JsonType({ it.bare?.toBooleanStrictOrNull() }, { JsonPrimitive(it) })
private val long = JsonType({ it.bare?.toLongOrNull() }, { JsonPrimitive(it) })
private val string = JsonType({ it.text }, { JsonPrimitive(it) })
private val double = JsonType(
    { json -> json.bare?.toDoubleOrNull()?.takeIf { it.isFinite() } },
    { JsonPrimitive(it) },
)

private inline fun <reified E : Enum<E>> enumOf() =
    EnumType(E::class.java.simpleName, enumEntries<E>())

/** A value id is kept whether this build's catalogue knows it or not. */
private val valueId = JsonType({ json -> json.text?.let(::ValueId) }, { JsonPrimitive(it.value) })

/** The On tap choices this build offers ([TapIds.OFFERED]). Every other reads as `none`. */
private val tapId = JsonType(
    { json -> json.text?.let(::TapId)?.takeIf { it in TapIds.OFFERED } },
    { JsonPrimitive(it.value) },
)

/** A step of Bell volume. A number that is none reads as the default. */
private val bellVolume = JsonType(
    { json -> json.bare?.toIntOrNull()?.takeIf { it in BellVolume.STEPS } },
    { JsonPrimitive(it) },
)

/** A language is kept as it is: `LangRule` picks the language for one this build lacks. */
private val lang = JsonType({ json -> json.text?.let(::Lang) }, { JsonPrimitive(it.value) })

private fun colourIn(colours: ColourTable) = JsonType(
    { json -> json.text?.let(::ColourId)?.takeIf { colours.byId(it) != null } },
    { JsonPrimitive(it.value) },
)

/** A stored `style` of a field record is never decoded: it stays in the raw object. */
internal val fieldShape = RecordShape(
    FieldConfig(),
    listOf(
        JsonKey("main", valueId, FieldConfig::main) { copy(main = it) },
        JsonKey("second", valueId, FieldConfig::second) { copy(second = it) },
        JsonKey("tap", tapId, FieldConfig::tap) { copy(tap = it) },
        JsonKey("tapIcon", boolean, FieldConfig::tapIcon) { copy(tapIcon = it) },
        JsonKey("tapIconColour", enumOf<TapIconColour>(), FieldConfig::tapIconColour) {
            copy(tapIconColour = it)
        },
        JsonKey("bellVolume", bellVolume, FieldConfig::bellVolume) { copy(bellVolume = it) },
    ),
)

internal fun styleShape(colours: ColourTable) = RecordShape(
    StyleSettings(),
    listOf(
        JsonKey("layout", enumOf<Layout>(), StyleSettings::layout) { copy(layout = it) },
        JsonKey("iconOrder", enumOf<IconOrder>(), StyleSettings::iconOrder) {
            copy(iconOrder = it)
        },
        JsonKey("secondarySize", enumOf<SecondarySize>(), StyleSettings::secondarySize) {
            copy(secondarySize = it)
        },
        JsonKey("secondaryFont", enumOf<SecondaryFont>(), StyleSettings::secondaryFont) {
            copy(secondaryFont = it)
        },
        JsonKey("secondaryLine", enumOf<Line>(), StyleSettings::secondaryLine) {
            copy(secondaryLine = it)
        },
        JsonKey("longNames", enumOf<LongNames>(), StyleSettings::longNames) {
            copy(longNames = it)
        },
        JsonKey("mainSize", enumOf<MainSize>(), StyleSettings::mainSize) { copy(mainSize = it) },
        JsonKey("colour", colourIn(colours), StyleSettings::colour) { copy(colour = it) },
        JsonKey("highlight", enumOf<Highlight>(), StyleSettings::highlight) {
            copy(highlight = it)
        },
        JsonKey("zoneColours", enumOf<ZoneColours>(), StyleSettings::zoneColours) {
            copy(zoneColours = it)
        },
        JsonKey("zoneTint", enumOf<ZoneTint>(), StyleSettings::zoneTint) { copy(zoneTint = it) },
        JsonKey("zoneMeter", boolean, StyleSettings::zoneMeter) { copy(zoneMeter = it) },
        JsonKey("lapAvgBar", boolean, StyleSettings::lapAvgBar) { copy(lapAvgBar = it) },
        JsonKey("mainTone", enumOf<MainTone>(), StyleSettings::mainTone) { copy(mainTone = it) },
        JsonKey("mainBold", enumOf<Bold>(), StyleSettings::mainBold) { copy(mainBold = it) },
        JsonKey("secondBold", enumOf<Bold>(), StyleSettings::secondBold) {
            copy(secondBold = it)
        },
        JsonKey("headerLapAvgBar", boolean, StyleSettings::headerLapAvgBar) {
            copy(headerLapAvgBar = it)
        },
    ),
)

internal val appShape = RecordShape(
    AppSettings(),
    listOf(
        JsonKey("language", lang, AppSettings::language) { copy(language = it) },
        JsonKey("fieldNamesEnglish", boolean, AppSettings::fieldNamesEnglish) {
            copy(fieldNamesEnglish = it)
        },
        JsonKey("updateNotices", boolean, AppSettings::updateNotices) { copy(updateNotices = it) },
        JsonKey("dataIcons", boolean, AppSettings::dataIcons) { copy(dataIcons = it) },
        JsonKey("animateExamples", boolean, AppSettings::animateExamples) {
            copy(animateExamples = it)
        },
        JsonKey("topButtonArrows", boolean, AppSettings::topButtonArrows) {
            copy(topButtonArrows = it)
        },
        JsonKey("buttonText", boolean, AppSettings::buttonText) { copy(buttonText = it) },
        JsonKey("reduceAnimation", boolean, AppSettings::reduceAnimation) {
            copy(reduceAnimation = it)
        },
        JsonKey("controlCenterCards", boolean, AppSettings::controlCenterCards) {
            copy(controlCenterCards = it)
        },
        JsonKey("cardColour", enumOf<CardColour>(), AppSettings::cardColour) {
            copy(cardColour = it)
        },
        JsonKey("tourEachTime", boolean, AppSettings::tourEachTime) { copy(tourEachTime = it) },
        JsonKey("setupEachTime", boolean, AppSettings::setupEachTime) {
            copy(setupEachTime = it)
        },
        JsonKey("debugLogs", boolean, AppSettings::debugLogs) { copy(debugLogs = it) },
        JsonKey("longCities", boolean, AppSettings::longCities) { copy(longCities = it) },
        JsonKey("mechanicTexts", boolean, AppSettings::mechanicTexts) {
            copy(mechanicTexts = it)
        },
    ),
)

internal val stateShape = RecordShape(
    AppState(),
    listOf(
        JsonKey("introDone", boolean, AppState::introDone) { copy(introDone = it) },
        JsonKey("seenOnRide", boolean, AppState::seenOnRide) { copy(seenOnRide = it) },
        JsonKey("whatsNewSeen", string, AppState::whatsNewSeen) { copy(whatsNewSeen = it) },
        JsonKey("kitSeen", boolean, AppState::kitSeen) { copy(kitSeen = it) },
        JsonKey("cardHelpSeen", boolean, AppState::cardHelpSeen) { copy(cardHelpSeen = it) },
        JsonKey("voiceAsked", boolean, AppState::voiceAsked) { copy(voiceAsked = it) },
    ),
)

/**
 * [RecordShape.fresh] only stands in until every key is read: a record without one of
 * [rideNeeds] is no memory. The two keys of the device's start may be missing.
 */
internal val rideShape = RecordShape(
    RideMemory(batteryPct = 0.0, rideTimeMs = 0L, wallMs = 0L),
    listOf(
        JsonKey("batteryPct", double, RideMemory::batteryPct) { copy(batteryPct = it) },
        JsonKey("rideTimeMs", long, RideMemory::rideTimeMs) { copy(rideTimeMs = it) },
        JsonKey("wallMs", long, RideMemory::wallMs) { copy(wallMs = it) },
        JsonKey("boot", long, RideMemory::boot) { copy(boot = it) },
        JsonKey("upMs", long, RideMemory::upMs) { copy(upMs = it) },
    ),
)

/** The keys no ride memory is without. */
internal val rideNeeds = setOf("batteryPct", "rideTimeMs", "wallMs")
