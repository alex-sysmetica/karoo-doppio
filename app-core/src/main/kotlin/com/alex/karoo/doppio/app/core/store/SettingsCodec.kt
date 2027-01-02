package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.ColourTable
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.values.derived.AirMemory
import com.alex.karoo.doppio.app.core.values.derived.ClimbStart
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * The decoded records of the file [SettingsCodec.FILE] at one moment. [fields] has one entry
 * per Blend, in slot order, [specials] one per place for a specialty field. [raw] holds the JSON
 * object each record was read from or last
 * written as, by storage key; an absent or corrupt record has none. Records and raw objects are
 * swapped together, never apart.
 */
data class Snapshot(
    val fields: List<FieldConfig>,
    val style: StyleSettings,
    val app: AppSettings,
    val state: AppState,
    val raw: Map<String, JsonObject>,
    val specials: List<SpecialConfig> = List(Specials.COUNT) { SpecialConfig() },
) {
    /** The text to store under [key], `null` when there is no record to store. */
    fun text(key: String): String? = raw[key]?.toString()
}

/** What [SettingsCodec.read] found. [corrupt]: the keys whose record could not be decoded. */
class Loaded(val snapshot: Snapshot, val corrupt: List<String>)

/** What [SettingsCodec.merge] made. [changed]: the keys whose text must be written. */
class Merged(val snapshot: Snapshot, val changed: Set<String>)

/**
 * What [SettingsCodec.readRide] found. [corrupt]: there is a text, and it cannot be decoded.
 * [raw] is `null` then: the next memory starts from nothing.
 */
class LoadedRide(val ride: RideMemory?, val raw: JsonObject?, val corrupt: Boolean)

/**
 * Reads and writes the stored records key by key. A record is one JSON object, stored as text
 * under one key of a [KeyValue]; every JSON key is mapped by hand. The codec never destroys
 * what it does not understand:
 *
 * - An absent key, an id this build does not know, a wrong JSON type and a number out of range
 *   read as that key's default. One bad key costs that key, never the record. A value id and a
 *   language are read as stored, known or not.
 * - A write merges into the record's raw object only the keys whose decoded value the edit
 *   changed. So an unknown key, and the text behind a key that reads as its default, stay until
 *   the rider changes that key. The same holds inside a field's own style, the object under
 *   `style` of its record (KE-199); once a field has none, its whole object goes.
 * - A text that is no JSON object is corrupt: the record reads as its defaults and its key is
 *   reported. The codec copies nothing and logs nothing: the stores do.
 *
 * [colours] is the table a stored colour id is checked against. It holds no state: any thread.
 */
class SettingsCodec(colours: ColourTable) {
    private val styleShape = styleShape(colours)
    private val fieldShape = fieldShape(colours)
    private val specialShape = specialShape(colours)

    /**
     * Every key the codec reads and writes, as `<file>/<key>` and `<file>/<key>.<jsonKey>`.
     * The keys inside a field record's `style` are those of the record `style`, and not listed
     * again.
     */
    val keys: List<String> = buildList {
        fun <R> record(file: String, key: String, shape: RecordShape<R>) {
            add("$file/$key")
            shape.keys.forEach { add("$file/$key.${it.name}") }
        }
        add("$FILE/$SCHEMA_KEY")
        slots.forEach { record(FILE, fieldKey(it), fieldShape) }
        specialSlots.forEach { record(FILE, specialKey(it), specialShape) }
        record(FILE, STYLE_KEY, styleShape)
        record(FILE, APP_KEY, appShape)
        record(FILE, STATE_KEY, stateShape)
        record(RUNTIME_FILE, RIDE_KEY, rideShape)
        record(RUNTIME_FILE, CLIMB_KEY, climbShape)
        record(RUNTIME_FILE, AIR_KEY, airShape)
        record(RUNTIME_FILE, PLACE_KEY, placeShape)
        add("$RUNTIME_FILE/$DECLINED_KEY")
    }

    /** The stored text of every constant of every enum a record stores, by the enum's name. */
    val enumTexts: Map<String, List<String>> =
        (fieldShape.keys + specialShape.keys + styleShape.keys + appShape.keys)
            .mapNotNull { it.type as? EnumType<*> }
            .associate { it.name to it.texts }

    /** Decodes every record of the file [FILE]. It never throws. */
    fun read(kv: KeyValue): Loaded {
        val raw = LinkedHashMap<String, JsonObject>()
        val corrupt = mutableListOf<String>()
        fun <R> record(key: String, shape: RecordShape<R>): R {
            val text = kv.string(key) ?: return shape.fresh
            val json = parse(text)
            if (json == null) {
                corrupt += key
                return shape.fresh
            }
            raw[key] = json
            return shape.decode(json)
        }
        val snapshot = Snapshot(
            fields = slots.map { record(fieldKey(it), fieldShape) },
            style = record(STYLE_KEY, styleShape),
            app = record(APP_KEY, appShape),
            state = record(STATE_KEY, stateShape),
            raw = raw,
            specials = specialSlots.map { record(specialKey(it), specialShape) },
        )
        return Loaded(snapshot, corrupt)
    }

    /**
     * Merges an edit. [new] holds the edited records; its [Snapshot.raw] is ignored, the raw
     * objects of [old] are the ones merged into.
     */
    fun merge(old: Snapshot, new: Snapshot): Merged {
        val raw = LinkedHashMap(old.raw)
        val changed = LinkedHashSet<String>()
        fun <R> record(key: String, shape: RecordShape<R>, from: R, to: R) {
            val merged = shape.merge(old.raw[key] ?: EMPTY, from, to) ?: return
            raw[key] = merged
            changed += key
        }
        slots.forEachIndexed { i, slot ->
            record(fieldKey(slot), fieldShape, old.fields[i], new.fields[i])
        }
        specialSlots.forEachIndexed { i, slot ->
            record(specialKey(slot), specialShape, old.specials[i], new.specials[i])
        }
        record(STYLE_KEY, styleShape, old.style, new.style)
        record(APP_KEY, appShape, old.app, new.app)
        record(STATE_KEY, stateShape, old.state, new.state)
        return Merged(new.copy(raw = raw), changed)
    }

    // One record from its JSON text, by the rules of a stored one. null: it cannot be decoded.

    fun field(text: String): FieldConfig? = parse(text)?.let(fieldShape::decode)
    fun special(text: String): SpecialConfig? = parse(text)?.let(specialShape::decode)
    fun style(text: String): StyleSettings? = parse(text)?.let(styleShape::decode)
    fun app(text: String): AppSettings? = parse(text)?.let(appShape::decode)
    fun state(text: String): AppState? = parse(text)?.let(stateShape::decode)

    companion object {
        /** The file of the settings. Permanent, like every key below. */
        const val FILE = "doppio"

        /** The file of the state that is no setting. */
        const val RUNTIME_FILE = "doppio_runtime"

        const val SCHEMA_KEY = "schema"
        const val STYLE_KEY = "style"
        const val APP_KEY = "app"
        const val STATE_KEY = "state"
        const val RIDE_KEY = "ride"
        const val CLIMB_KEY = "climb"
        const val AIR_KEY = "air"
        const val PLACE_KEY = "place"

        /** 1 while the rider's last answer to a capture of the screen is no (KE-216). */
        const val DECLINED_KEY = "captureDeclined"

        /** The key of one Blend's record. */
        fun fieldKey(slot: Slot): String = "field.${slot.n}"

        /** The key of one specialty field's record. */
        fun specialKey(slot: SpecialSlot): String = "special.${slot.n}"

        /** Decodes the record [RIDE_KEY] of the file [RUNTIME_FILE]. It never throws. */
        fun readRide(kv: KeyValue): LoadedRide {
            val text = kv.string(RIDE_KEY) ?: return LoadedRide(null, null, corrupt = false)
            val raw = parse(text)
            val ride = raw?.let(::rideOf) ?: return LoadedRide(null, null, corrupt = true)
            return LoadedRide(ride, raw, corrupt = false)
        }

        /** The raw object to store for [new]: [raw] with the keys that differ from [old]. */
        fun mergeRide(raw: JsonObject?, old: RideMemory?, new: RideMemory): JsonObject {
            val base = raw ?: EMPTY
            return rideShape.merge(base, old, new) ?: base
        }

        /** As [readPlace]: where the climb began, that the rider is on or was on last (KE-233). */
        fun readClimb(kv: KeyValue): ClimbStart? = whole(kv, CLIMB_KEY, climbShape)

        /** The text to store for [climb]: the record holds nothing else. */
        fun climbText(climb: ClimbStart): String =
            requireNotNull(climbShape.merge(EMPTY, null, climb)).toString()

        /** As [readPlace]: what is known of the ride's air temperatures (KE-240). */
        fun readAir(kv: KeyValue): AirMemory? = whole(kv, AIR_KEY, airShape, airMayLack)

        /** The text to store for [air]: the record holds nothing else. */
        fun airText(air: AirMemory): String =
            requireNotNull(airShape.merge(EMPTY, null, air)).toString()

        /**
         * Decodes the record [PLACE_KEY] of the file [RUNTIME_FILE]. It never throws: a record
         * that is not whole is no place, and the next ride writes another.
         */
        fun readPlace(kv: KeyValue): LastPlace? = whole(kv, PLACE_KEY, placeShape)

        /**
         * The record [key] by [shape]; `null` without it, or without one of its keys but those it
         * [mayLack].
         */
        private fun <T : Any> whole(
            kv: KeyValue,
            key: String,
            shape: RecordShape<T>,
            mayLack: Set<String> = emptySet(),
        ): T? {
            val raw = kv.string(key)?.let(::parse) ?: return null
            return shape.takeIf { all ->
                all.keys.all { it.name in mayLack || it.reads(raw) }
            }?.decode(raw)
        }

        /** The text to store for [place]: the record holds nothing else. */
        fun placeText(place: LastPlace): String =
            requireNotNull(placeShape.merge(EMPTY, null, place)).toString()

        internal val slots = (1..Blends.COUNT).map(::Slot)
        internal val specialSlots = (1..Specials.COUNT).map(::SpecialSlot)

        private val EMPTY = JsonObject(emptyMap())

        /** Without one of [rideNeeds], or with one that cannot be read, it is unreadable. */
        private fun rideOf(raw: JsonObject): RideMemory? =
            rideShape.takeIf { shape ->
                shape.keys.all { it.name !in rideNeeds || it.reads(raw) }
            }?.decode(raw)

        /** `null` when [text] is no JSON object, whatever the parser throws at it. */
        private fun parse(text: String): JsonObject? =
            try {
                Json.parseToJsonElement(text) as? JsonObject
            } catch (_: RuntimeException) {
                null
            }
    }
}
