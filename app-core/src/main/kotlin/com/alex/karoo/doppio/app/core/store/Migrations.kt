package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondarySize
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Brings the settings file from a stored schema to this build's, before any record is read.
 *
 * A step reads and writes the [KeyValue] and nothing else, and touches only the keys it
 * migrates. The store writes the new number after the steps, so a step can meet a file it has
 * already changed when the process died in between: it must leave such a file as it is.
 *
 * A new key with a default needs no step and leaves [SCHEMA] alone.
 */
object Migrations {
    private const val FIRST = 1

    /** `steps[0]` leads from schema 1 to 2, `steps[1]` from 2 to 3. */
    private val steps: List<(KeyValue) -> Unit> = listOf(::secondarySizeSteps)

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

    private const val SIZE = "secondarySize"
    private const val LAYOUT = "layout"
    private const val HEADER = "header"
}
