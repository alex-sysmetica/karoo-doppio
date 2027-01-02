package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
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
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightIdle
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.sun.Place
import com.alex.karoo.doppio.app.core.values.derived.AirMemory
import com.alex.karoo.doppio.app.core.values.derived.AirSpan
import com.alex.karoo.doppio.app.core.values.derived.ClimbStart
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
internal open class JsonKey<R, T : Any>(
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
        val was = old?.let(get)
        if (old != null && was == value) return
        if (value == null) raw.remove(name) else raw[name] = json(raw[name], was, value)
    }

    /** What is stored for [new] where [raw] stands, read as [old]. */
    protected open fun json(raw: JsonElement?, old: T?, new: T): JsonElement = type.encode(new)

    private fun value(raw: JsonObject): T? = raw[name]?.let(type.decode)
}

/**
 * A key whose value is a record of its own, of [shape]. A write merges into the object stored
 * there, as a write of a whole record does, so a key or a text this build does not know stays in
 * it. An object always reads as a record; anything else reads as none.
 */
internal class ObjectKey<R, T : Any>(
    name: String,
    private val shape: RecordShape<T>,
    get: (R) -> T?,
    set: R.(T) -> R,
) : JsonKey<R, T>(
    name,
    JsonType({ (it as? JsonObject)?.let(shape::decode) }, { shape.over(NOTHING, null, it) }),
    get,
    set,
) {
    override fun json(raw: JsonElement?, old: T?, new: T): JsonElement =
        shape.over(raw as? JsonObject ?: NOTHING, old, new)

    private companion object {
        val NOTHING = JsonObject(emptyMap())

        /** [raw] merged with [new], also when that changes nothing. */
        fun <T> RecordShape<T>.over(raw: JsonObject, old: T?, new: T): JsonObject =
            merge(raw, old, new) ?: raw
    }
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

/** An On tap choice out of [offered]. Every other reads as the default. */
private fun tapIn(offered: List<TapId>) = JsonType(
    { json -> json.text?.let(::TapId)?.takeIf { it in offered } },
    { JsonPrimitive(it.value) },
)

/** The choices of a field, and those for all fields. */
private val tapId = tapIn(TapIds.OFFERED)
private val tapForAll = tapIn(TapIds.FOR_ALL)

/** A step of Bell volume. A number that is none reads as the default. */
private val bellVolume = JsonType(
    { json -> json.bare?.toIntOrNull()?.takeIf { it in BellVolume.STEPS } },
    { JsonPrimitive(it) },
)

/** A length of a video, in seconds. A number that is none reads as the default. */
private val videoLength = JsonType(
    { json -> json.bare?.toIntOrNull()?.takeIf { it in VideoLength.SECONDS } },
    { JsonPrimitive(it) },
)

/** A language is kept as it is: `LangRule` picks the language for one this build lacks. */
private val lang = JsonType({ json -> json.text?.let(::Lang) }, { JsonPrimitive(it.value) })

/** Whole degrees north or east, up to [most] either way. */
private fun degrees(most: Int) = JsonType(
    { json -> json.bare?.toIntOrNull()?.takeIf { it in -most..most } },
    { JsonPrimitive(it) },
)

private fun colourIn(colours: ColourTable) = JsonType(
    { json -> json.text?.let(::ColourId)?.takeIf { colours.byId(it) != null } },
    { JsonPrimitive(it.value) },
)

/** The record of a Blend. Its `style` holds the keys of [ownStyleShape], those the rider set. */
internal fun fieldShape(colours: ColourTable) = RecordShape(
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
        JsonKey("videoLength", videoLength, FieldConfig::videoLength) { copy(videoLength = it) },
        JsonKey("captureBeep", boolean, FieldConfig::captureBeep) { copy(captureBeep = it) },
        JsonKey("trimPeaks", boolean, FieldConfig::trimPeaks) { copy(trimPeaks = it) },
        ObjectKey("style", ownStyleShape(colours), FieldConfig::style) { copy(style = it) },
    ),
)

/** The kind of a specialty field is kept whether this build has it or not. */
private val specialId =
    JsonType({ json -> json.text?.let(::SpecialId) }, { JsonPrimitive(it.value) })

/**
 * The left card's keys are named as a Blend's, the others' with the card's number. The field's On
 * tap, the icon of its tap and the settings of the tap are the left card's ([SpecialConfig]).
 * `style` is as a Blend's.
 */
internal fun specialShape(colours: ColourTable) = RecordShape(
    SpecialConfig(),
    buildList {
        add(JsonKey("kind", specialId, SpecialConfig::kind) { copy(kind = it) })
        for (i in 0 until Specials.CARDS) {
            val n = if (i == 0) "" else "${i + 1}"
            add(
                JsonKey("main$n", valueId, { r: SpecialConfig -> r.cards[i].main }) { id ->
                    withCard(i) { it.copy(main = id) }
                },
            )
            add(
                JsonKey("second$n", valueId, { r: SpecialConfig -> r.cards[i].second }) { id ->
                    withCard(i) { it.copy(second = id) }
                },
            )
            add(
                JsonKey("trimPeaks$n", boolean, { r: SpecialConfig -> r.cards[i].trimPeaks }) {
                    on -> withCard(i) { it.copy(trimPeaks = on) }
                },
            )
        }
        add(JsonKey("names", enumOf<CardNames>(), SpecialConfig::names) { copy(names = it) })
        add(JsonKey("secondIcon", boolean, SpecialConfig::secondIcon) { copy(secondIcon = it) })
        add(
            JsonKey("averageTitle", enumOf<AverageTitle>(), SpecialConfig::averageTitle) {
                copy(averageTitle = it)
            },
        )
        add(
            JsonKey("averageColour", enumOf<AverageColour>(), SpecialConfig::averageColour) {
                copy(averageColour = it)
            },
        )
        add(
            JsonKey("tap", tapId, { r: SpecialConfig -> r.cards[0].tap }) { tap ->
                withCard(0) { it.copy(tap = tap) }
            },
        )
        add(
            JsonKey("tapIcon", boolean, { r: SpecialConfig -> r.cards[0].tapIcon }) { shows ->
                withCard(0) { it.copy(tapIcon = shows) }
            },
        )
        add(
            JsonKey(
                "tapIconColour", enumOf<TapIconColour>(),
                { r: SpecialConfig -> r.cards[0].tapIconColour },
            ) { colour -> withCard(0) { it.copy(tapIconColour = colour) } },
        )
        add(
            JsonKey("bellVolume", bellVolume, { r: SpecialConfig -> r.cards[0].bellVolume }) { v ->
                withCard(0) { it.copy(bellVolume = v) }
            },
        )
        add(
            JsonKey("videoLength", videoLength, { r: SpecialConfig -> r.cards[0].videoLength }) {
                v -> withCard(0) { it.copy(videoLength = v) }
            },
        )
        add(
            JsonKey("captureBeep", boolean, { r: SpecialConfig -> r.cards[0].captureBeep }) { v ->
                withCard(0) { it.copy(captureBeep = v) }
            },
        )
        add(
            ObjectKey("style", ownStyleShape(colours), SpecialConfig::style) { copy(style = it) },
        )
    },
)

/** The style of all Blends, the record `style`. */
internal fun styleShape(colours: ColourTable) =
    RecordShape(StyleSettings(), styleKeys(colours).map { it.shared })

/** The style settings that are one field's own, `style` inside its record (KE-199, KE-209). */
internal fun ownStyleShape(colours: ColourTable) =
    RecordShape(StylePatch(), styleKeys(colours).map { it.own })

/**
 * One style setting. It is stored under the same name and as the same type for all Blends
 * ([shared]) and for one ([own]).
 */
private class StyleKey<T : Any>(
    name: String,
    type: JsonType<T>,
    get: (StyleSettings) -> T?,
    set: StyleSettings.(T) -> StyleSettings,
    getOwn: (StylePatch) -> T?,
    setOwn: StylePatch.(T) -> StylePatch,
) {
    val shared: JsonKey<StyleSettings, T> = JsonKey(name, type, get, set)
    val own: JsonKey<StylePatch, T> = JsonKey(name, type, getOwn, setOwn)
}

private fun styleKeys(colours: ColourTable): List<StyleKey<*>> = listOf(
    StyleKey(
        "layout", enumOf<Layout>(),
        StyleSettings::layout, { copy(layout = it) },
        StylePatch::layout, { copy(layout = it) },
    ),
    StyleKey(
        "iconOrder", enumOf<IconOrder>(),
        StyleSettings::iconOrder, { copy(iconOrder = it) },
        StylePatch::iconOrder, { copy(iconOrder = it) },
    ),
    StyleKey(
        "secondarySize", enumOf<SecondarySize>(),
        StyleSettings::secondarySize, { copy(secondarySize = it) },
        StylePatch::secondarySize, { copy(secondarySize = it) },
    ),
    StyleKey(
        "secondaryFont", enumOf<SecondaryFont>(),
        StyleSettings::secondaryFont, { copy(secondaryFont = it) },
        StylePatch::secondaryFont, { copy(secondaryFont = it) },
    ),
    StyleKey(
        "secondaryLine", enumOf<Line>(),
        StyleSettings::secondaryLine, { copy(secondaryLine = it) },
        StylePatch::secondaryLine, { copy(secondaryLine = it) },
    ),
    StyleKey(
        "longNames", enumOf<LongNames>(),
        StyleSettings::longNames, { copy(longNames = it) },
        StylePatch::longNames, { copy(longNames = it) },
    ),
    StyleKey(
        "mainSize", enumOf<MainSize>(),
        StyleSettings::mainSize, { copy(mainSize = it) },
        StylePatch::mainSize, { copy(mainSize = it) },
    ),
    StyleKey(
        "colour", colourIn(colours),
        StyleSettings::colour, { copy(colour = it) },
        StylePatch::colour, { copy(colour = it) },
    ),
    StyleKey(
        "highlight", enumOf<Highlight>(),
        StyleSettings::highlight, { copy(highlight = it) },
        StylePatch::highlight, { copy(highlight = it) },
    ),
    StyleKey(
        "zoneColours", enumOf<ZoneColours>(),
        StyleSettings::zoneColours, { copy(zoneColours = it) },
        StylePatch::zoneColours, { copy(zoneColours = it) },
    ),
    StyleKey(
        "zoneTint", enumOf<ZoneTint>(),
        StyleSettings::zoneTint, { copy(zoneTint = it) },
        StylePatch::zoneTint, { copy(zoneTint = it) },
    ),
    StyleKey(
        "lapAvgBar", boolean,
        StyleSettings::lapAvgBar, { copy(lapAvgBar = it) },
        StylePatch::lapAvgBar, { copy(lapAvgBar = it) },
    ),
    StyleKey(
        "mainTone", enumOf<MainTone>(),
        StyleSettings::mainTone, { copy(mainTone = it) },
        StylePatch::mainTone, { copy(mainTone = it) },
    ),
    StyleKey(
        "mainBold", enumOf<Bold>(),
        StyleSettings::mainBold, { copy(mainBold = it) },
        StylePatch::mainBold, { copy(mainBold = it) },
    ),
    StyleKey(
        "secondBold", enumOf<Bold>(),
        StyleSettings::secondBold, { copy(secondBold = it) },
        StylePatch::secondBold, { copy(secondBold = it) },
    ),
    StyleKey(
        "headerLapAvgBar", boolean,
        StyleSettings::headerLapAvgBar, { copy(headerLapAvgBar = it) },
        StylePatch::headerLapAvgBar, { copy(headerLapAvgBar = it) },
    ),
    StyleKey(
        "zoneLook", enumOf<ZoneLook>(),
        StyleSettings::zoneLook, { copy(zoneLook = it) },
        StylePatch::zoneLook, { copy(zoneLook = it) },
    ),
    StyleKey(
        "zoneNumber", boolean,
        StyleSettings::zoneNumber, { copy(zoneNumber = it) },
        StylePatch::zoneNumber, { copy(zoneNumber = it) },
    ),
    StyleKey(
        "averageBar", boolean,
        StyleSettings::averageBar, { copy(averageBar = it) },
        StylePatch::averageBar, { copy(averageBar = it) },
    ),
    StyleKey(
        "over1000", boolean,
        StyleSettings::over1000, { copy(over1000 = it) },
        StylePatch::over1000, { copy(over1000 = it) },
    ),
    StyleKey(
        "lastZones", boolean,
        StyleSettings::lastZones, { copy(lastZones = it) },
        StylePatch::lastZones, { copy(lastZones = it) },
    ),
    StyleKey(
        "barOneColour", boolean,
        StyleSettings::barOneColour, { copy(barOneColour = it) },
        StylePatch::barOneColour, { copy(barOneColour = it) },
    ),
    StyleKey(
        "zoneMain", boolean,
        StyleSettings::zoneMain, { copy(zoneMain = it) },
        StylePatch::zoneMain, { copy(zoneMain = it) },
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
        JsonKey("nightMode", enumOf<NightMode>(), AppSettings::nightMode) { copy(nightMode = it) },
        JsonKey("nightIdle", enumOf<NightIdle>(), AppSettings::nightIdle) { copy(nightIdle = it) },
        JsonKey("homeRider", enumOf<HomeRider>(), AppSettings::homeRider) {
            copy(homeRider = it)
        },
        JsonKey("tap", tapForAll, AppSettings::tap) { copy(tap = it) },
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
        JsonKey("nightAsked", boolean, AppState::nightAsked) { copy(nightAsked = it) },
        JsonKey("updateSeen", string, AppState::updateSeen) { copy(updateSeen = it) },
    ),
)

/**
 * [RecordShape.fresh] only stands in until every key is read: a record without one of
 * [rideNeeds] is no memory. The keys of the device's start and of the battery's steps may be
 * missing.
 */
internal val rideShape = RecordShape(
    RideMemory(batteryPct = 0.0, rideTimeMs = 0L, wallMs = 0L),
    listOf(
        JsonKey("batteryPct", double, RideMemory::batteryPct) { copy(batteryPct = it) },
        JsonKey("rideTimeMs", long, RideMemory::rideTimeMs) { copy(rideTimeMs = it) },
        JsonKey("wallMs", long, RideMemory::wallMs) { copy(wallMs = it) },
        JsonKey("boot", long, RideMemory::boot) { copy(boot = it) },
        JsonKey("upMs", long, RideMemory::upMs) { copy(upMs = it) },
        JsonKey("firstPct", double, RideMemory::firstPct) { copy(firstPct = it) },
        JsonKey("firstRideMs", long, RideMemory::firstRideMs) { copy(firstRideMs = it) },
        JsonKey("stepPct", double, RideMemory::stepPct) { copy(stepPct = it) },
        JsonKey("stepRideMs", long, RideMemory::stepRideMs) { copy(stepRideMs = it) },
    ),
)

/** The keys no ride memory is without. */
internal val rideNeeds = setOf("batteryPct", "rideTimeMs", "wallMs")

/** A record without one of its keys is no start of a climb. */
internal val climbShape = RecordShape(
    ClimbStart(distanceM = 0.0, movingMs = 0L),
    listOf(
        JsonKey("distanceM", double, ClimbStart::distanceM) { copy(distanceM = it) },
        JsonKey("movingMs", long, ClimbStart::movingMs) { copy(movingMs = it) },
    ),
)

/** As [climbShape]: a record without one of its keys but [airMayLack] is no memory of the air. */
internal val airShape = RecordShape(
    AirMemory(0L, 0L, boot = null, upMs = null, null, null, low = 0.0, high = 0.0),
    listOf(
        JsonKey("rideTimeMs", long, AirMemory::rideTimeMs) { copy(rideTimeMs = it) },
        JsonKey("wallMs", long, AirMemory::wallMs) { copy(wallMs = it) },
        JsonKey("boot", long, AirMemory::boot) { copy(boot = it) },
        JsonKey("upMs", long, AirMemory::upMs) { copy(upMs = it) },
        JsonKey("distanceM", double, AirMemory::distanceM) { copy(distanceM = it) },
        JsonKey("distanceMs", long, AirMemory::distanceMs) { copy(distanceMs = it) },
        JsonKey("low", double, AirMemory::low) { copy(low = it) },
        JsonKey("high", double, AirMemory::high) { copy(high = it) },
        JsonKey("stillMs", long, AirMemory::stillMs) { copy(stillMs = it) },
        JsonKey("stoodMs", long, AirMemory::stoodMs) { copy(stoodMs = it) },
        JsonKey("rolledMs", long, AirMemory::rolledMs) { copy(rolledMs = it) },
    ) + spanKeys("all", AirMemory::all) { copy(all = it) } +
        spanKeys("trimmed", AirMemory::trimmed) { copy(trimmed = it) },
)

/** What is not known of every moment: the time since the device started, and the distance. */
internal val airMayLack: Set<String> = setOf("boot", "upMs", "distanceM", "distanceMs")

/** The four keys of one [AirSpan] of the record, each with [name] in front. */
private fun spanKeys(
    name: String,
    get: (AirMemory) -> AirSpan,
    set: AirMemory.(AirSpan) -> AirMemory,
): List<JsonKey<AirMemory, *>> = listOf(
    JsonKey("${name}Lowest", double, { get(it).lowest }) { v -> set(get(this).copy(lowest = v)) },
    JsonKey("${name}Highest", double, { get(it).highest }) { v ->
        set(get(this).copy(highest = v))
    },
    JsonKey("${name}Average", double, { get(it).average }) { v ->
        set(get(this).copy(average = v))
    },
    JsonKey("${name}CountedMs", long, { get(it).countedMs }) { v ->
        set(get(this).copy(countedMs = v))
    },
)

/** As [climbShape]: a record without one of its keys is no place. */
internal val placeShape = RecordShape(
    LastPlace(Place(lat = 0, lng = 0), zone = ""),
    listOf(
        JsonKey("lat", degrees(90), { it.place.lat }) { copy(place = place.copy(lat = it)) },
        JsonKey("lng", degrees(180), { it.place.lng }) { copy(place = place.copy(lng = it)) },
        JsonKey("zone", string, LastPlace::zone) { copy(zone = it) },
    ),
)
