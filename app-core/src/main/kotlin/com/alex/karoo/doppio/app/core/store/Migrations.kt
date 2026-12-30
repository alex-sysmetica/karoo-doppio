package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondarySize
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Brings the settings file from a stored schema to this build's, before any record is read.
 *
 * A step reads and writes the [KeyValue] and nothing else, and touches only the keys it
 * migrates. The store writes the new number after the steps, so a step can meet a file it has
 * already changed when the process died in between: it must leave such a file as it is.
 *
 * A new key with a default needs no step and leaves [SCHEMA] alone.
 *
 * A Blend may hold any style setting of its own, under `style` inside its record `field.<n>`
 * (KE-199), and a specialty field inside its `special.<n>` (KE-209): a step that changes a style
 * key must change it there too, as [zoneLookStep] does. The steps up to schema 5 need not, as no
 * build wrote one before, nor need [zoneDetailStep] look into a specialty field: `zoneMeter` was
 * retired before there was one.
 */
object Migrations {
    private const val FIRST = 1

    /**
     * `steps[0]` leads from schema 1 to 2, `steps[1]` from 2 to 3, `steps[2]` from 3 to 4,
     * `steps[3]` from 4 to 5, `steps[4]` from 5 to 6, `steps[5]` from 6 to 7.
     */
    private val steps: List<(KeyValue) -> Unit> = listOf(
        ::secondarySizeSteps, ::rightSideStep, ::markPlaceStep, ::autoSwitchStep,
        ::zoneDetailStep, ::zoneLookStep,
    )

    /** The schema this build reads and writes. */
    val SCHEMA: Int = FIRST + steps.size

    /** Runs the steps from the stored schema [from] on. A schema above [SCHEMA] runs none. */
    fun run(from: Int, kv: KeyValue) = run(from, kv, steps)

    internal fun run(from: Int, kv: KeyValue, steps: List<(KeyValue) -> Unit>) =
        steps.drop(maxOf(from, FIRST) - FIRST).forEach { step -> step(kv) }

    /**
     * Schema 1 to 2: Secondary size was a number 1 … 6 and is now a step −3 … 3, stored by its
     * name. A number becomes the step of its look in the stored layout
     * ([SecondarySize.migrated]); a layout this build does not read is Baseline, as the codec
     * reads it. A name is the new kind already and stays. Any other value stays too, and reads as
     * the default: the codec reads a wrong type so. A record that is no JSON object is the
     * codec's to report.
     */
    internal fun secondarySizeSteps(kv: KeyValue) {
        val key = SettingsCodec.STYLE_KEY
        val text = kv.string(key) ?: return
        val record = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: return
        val old = record[SIZE] as? JsonPrimitive ?: return
        if (old.isString) return
        val header = (record[LAYOUT] as? JsonPrimitive)?.takeIf { it.isString }?.content == HEADER
        val layout = if (header) Layout.HEADER else Layout.BASELINE
        val size = old.intOrNull?.let { SecondarySize.migrated(it, layout) } ?: return
        val moved = JsonObject(record + (SIZE to JsonPrimitive(size.name.lowercase())))
        kv.write(mapOf(key to moved.toString()))
    }

    /**
     * Schema 2 to 3: Header's Left side is gone (KE-99), so a stored Secondary side `left`
     * becomes `right`, whatever the layout: Baseline never read it, and a rider who turns to
     * Header later must not meet the old side. `left` is never reused. Any other value stays as
     * it is, `right` among them, so a file the step has already changed is left alone; a record
     * that is no JSON object is the codec's to report. Since KE-114 no record reads the key: this
     * step is its one reader, and it stays, as each schema's step does.
     */
    internal fun rightSideStep(kv: KeyValue) {
        val key = SettingsCodec.STYLE_KEY
        val text = kv.string(key) ?: return
        val record = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: return
        val side = record[SIDE] as? JsonPrimitive ?: return
        if (!side.isString || side.content != LEFT) return
        val moved = JsonObject(record + (SIDE to JsonPrimitive(RIGHT)))
        kv.write(mapOf(key to moved.toString()))
    }

    /**
     * Schema 3 to 4: every mark of a value icon has one place (KE-145), so the stored choice of
     * Icon marks goes, whatever it holds. The key is never reused. A style without it, as the step
     * leaves one, stays as it is; a record that is no JSON object is the codec's to report.
     */
    internal fun markPlaceStep(kv: KeyValue) {
        val key = SettingsCodec.STYLE_KEY
        val text = kv.string(key) ?: return
        val record = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: return
        if (MARK_PLACE !in record) return
        kv.write(mapOf(key to JsonObject(record - MARK_PLACE).toString()))
    }

    /**
     * Schema 4 to 5: six house blends hold an auto-switch value in place of one of its two sides
     * (KE-184), and so does a Blend that holds one of those pairs, once. The pair decides, not who
     * filled the Blend: the file does not say. Any other pair stays, and so do the Blend's other
     * keys; a Blend that holds a new pair, as the step leaves one, is none of the old ones. A
     * record that is no JSON object is the codec's to report.
     */
    internal fun autoSwitchStep(kv: KeyValue) {
        val moved = SettingsCodec.slots.mapNotNull { slot ->
            val key = SettingsCodec.fieldKey(slot)
            val record = kv.string(key)?.let { text ->
                runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            } ?: return@mapNotNull null
            val main = (record[MAIN] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val second = (record[SECOND] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val (newMain, newSecond) = AUTO_PAIRS[main to second] ?: return@mapNotNull null
            val pair = mapOf(MAIN to JsonPrimitive(newMain), SECOND to JsonPrimitive(newSecond))
            key to JsonObject(record + pair).toString()
        }
        if (moved.isNotEmpty()) kv.write(moved.toMap())
    }

    /**
     * Schema 5 to 6: Zone meter, one switch for every zone, is now a choice of each Blend
     * (KE-202, `zoneDetail`). A Blend with a zone goes on showing what it did: its bars, or with
     * the switch off none. The switch is the Blend's own where it has one, else that of all
     * Blends, else on, as it was from the start. Then the key goes, from both places, in the same
     * write. It is never reused. A Blend without a zone gets nothing: a zone it is given later
     * starts at None. One that has a choice already keeps it; a record that is no JSON object is
     * the codec's to report.
     */
    internal fun zoneDetailStep(kv: KeyValue) {
        fun record(key: String): JsonObject? = kv.string(key)?.let { text ->
            runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        }

        fun switch(style: JsonObject?): Boolean? = (style?.get(ZONE_METER) as? JsonPrimitive)
            ?.takeUnless { it.isString }?.booleanOrNull

        val style = record(SettingsCodec.STYLE_KEY)
        val moved = LinkedHashMap<String, String>()
        for (slot in SettingsCodec.slots) {
            val key = SettingsCodec.fieldKey(slot)
            val old = record(key) ?: continue
            val own = old[STYLE] as? JsonObject
            val new = LinkedHashMap(old)
            if (own != null && ZONE_METER in own) {
                val rest = JsonObject(own - ZONE_METER)
                if (rest.isEmpty()) new.remove(STYLE) else new[STYLE] = rest
            }
            val second = (old[SECOND] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (second in ZONES && ZONE_DETAIL !in old) {
                val on = switch(own) ?: switch(style) ?: true
                new[ZONE_DETAIL] = JsonPrimitive(if (on) METER else NONE)
            }
            if (new != old) moved[key] = JsonObject(new).toString()
        }
        if (style != null && ZONE_METER in style) {
            moved[SettingsCodec.STYLE_KEY] = JsonObject(style - ZONE_METER).toString()
        }
        if (moved.isNotEmpty()) kv.write(moved)
    }

    /**
     * Schema 6 to 7: what stood beside a zone's number was a choice of each Blend and of each card
     * of a specialty field, `zoneDetail`. It is now a setting of the style, Zone look (KE-206):
     * none is Text, tenths stay Tenths, meter and both are the Zone bar. Both loses its tenths, in
     * Baseline too, where there was no room for its bars. All Blends take the look most fields with
     * a zone have, and every other field with one keeps its look as its own. With as many of each
     * it is the bar, then Tenths ([LOOKS]). A specialty field counts as one, and has the look of
     * its first card with a zone for all its cards. So a rider without any zone gets the bar, as a
     * new install does (KE-214): no field of theirs changes by it. The old keys go in the same
     * write, and are never reused.
     *
     * An empty file is a new install: it stays empty, and Zone look starts at its default. In any
     * other the style gets the look also where it is the default, as it says that the step has run:
     * a file of an older schema goes through [zoneDetailStep] once more when the process died in
     * between, and what that writes must not count again. A style that is no JSON object is the
     * codec's to report, so only the old keys go then; any other record that is none stays too.
     */
    internal fun zoneLookStep(kv: KeyValue) {
        if (kv.keys().isEmpty()) return
        fun record(key: String): JsonObject? = kv.string(key)?.let { text ->
            runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        }

        val style = record(SettingsCodec.STYLE_KEY)
        val due = when {
            style != null -> ZONE_LOOK !in style
            else -> SettingsCodec.STYLE_KEY !in kv.keys()
        }
        val places = SettingsCodec.slots.map { SettingsCodec.fieldKey(it) } +
            SettingsCodec.specialSlots.map { SettingsCodec.specialKey(it) }
        val records = places.mapNotNull { key -> record(key)?.let { key to it } }
        val looks = records.mapNotNull { (_, old) -> lookOf(old) }
        val most = LOOKS.maxBy { look -> looks.count { it == look } }

        val moved = LinkedHashMap<String, String>()
        for ((key, old) in records) {
            val new = LinkedHashMap(old)
            CARDS.forEach { new.remove(ZONE_DETAIL + it) }
            val look = lookOf(old)
            if (due && look != null && look != most) {
                val own = old[STYLE] as? JsonObject ?: JsonObject(emptyMap())
                if (ZONE_LOOK !in own) {
                    new[STYLE] = JsonObject(own + (ZONE_LOOK to JsonPrimitive(look)))
                }
            }
            if (new != old) moved[key] = JsonObject(new).toString()
        }
        if (due) {
            val all = style.orEmpty() + (ZONE_LOOK to JsonPrimitive(most))
            moved[SettingsCodec.STYLE_KEY] = JsonObject(all).toString()
        }
        if (moved.isNotEmpty()) kv.write(moved)
    }

    /**
     * The look of the first card of [record] with a zone; a Blend is its own one card. `null`: it
     * has no zone, whatever choice is stored beside its values.
     */
    private fun lookOf(record: JsonObject): String? {
        fun text(key: String) = (record[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val card = CARDS.firstOrNull { text(SECOND + it) in ZONES } ?: return null
        return when (text(ZONE_DETAIL + card)) {
            TENTHS -> TENTHS
            METER, BOTH -> BAR
            else -> TEXT
        }
    }

    /** The two zones of schemas 5 and 6. */
    private val ZONES = setOf("HR_ZONE", "POWER_ZONE")

    /** What the keys of each card of a specialty field end in. A Blend's end in nothing. */
    private val CARDS = listOf("", "2", "3")

    /** The six house blends of schema 4, main and second, and what each became. */
    private val AUTO_PAIRS: Map<Pair<String?, String?>, Pair<String, String>> = mapOf(
        ("ELEVATION_REMAINING" to "ELEVATION_GAIN") to
            ("doppio:AUTO_CLIMB_LEFT" to "ELEVATION_GAIN"),
        ("ELEVATION_REMAINING" to "DISTANCE_TO_TOP") to
            ("doppio:AUTO_CLIMB_LEFT" to "DISTANCE_TO_TOP"),
        ("doppio:TO_POI" to "doppio:ASCENT_TO_POI") to
            ("doppio:TO_POI" to "doppio:AUTO_CLIMB_TO_POI"),
        ("doppio:ASCENT_TO_POI" to "ELEVATION_REMAINING") to
            ("doppio:AUTO_CLIMB_TO_POI" to "doppio:AUTO_CLIMB_LEFT"),
        ("TIME_OF_ARRIVAL" to "SUNSET") to ("TIME_OF_ARRIVAL" to "doppio:AUTO_SUN"),
        ("TIME_TO_SUNSET" to "TIME_TO_DESTINATION") to
            ("doppio:AUTO_TIME_TO_SUN" to "TIME_TO_DESTINATION"),
    )

    private const val MAIN = "main"
    private const val SECOND = "second"
    private const val SIZE = "secondarySize"
    private const val SIDE = "secondarySide"
    private const val LEFT = "left"
    private const val RIGHT = "right"
    private const val MARK_PLACE = "markPlace"
    private const val LAYOUT = "layout"
    private const val HEADER = "header"
    private const val STYLE = "style"
    private const val ZONE_METER = "zoneMeter"
    private const val ZONE_DETAIL = "zoneDetail"
    private const val METER = "meter"
    private const val NONE = "none"
    private const val BOTH = "both"
    private const val ZONE_LOOK = "zoneLook"
    private const val BAR = "bar"
    private const val TENTHS = "tenths"
    private const val TEXT = "text"

    /** The looks of a zone. With as many fields of each, the first of these is the riders'. */
    private val LOOKS = listOf(BAR, TENTHS, TEXT)
}
