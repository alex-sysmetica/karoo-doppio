package com.alex.karoo.doppio.app.shell.harness

import kotlin.enums.enumEntries
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The keys of one JSON object of a fixture file, read strictly: an absent key, a value of another
 * kind and, in [done], a key nobody read all throw. So the harness cannot quietly skip what a
 * fixture says. [where] names the object in a message.
 *
 * `x(key)`: the key must be there with a value. `xOrNull(key)`: the key must be there, its value
 * may be `null`. `optional(key)`: the key may be absent.
 */
internal class JsonFields(json: JsonElement, val where: String) {
    private val all: JsonObject = json as? JsonObject ?: broken("is no JSON object")
    private val unread = LinkedHashSet(all.keys)

    fun has(key: String): Boolean = key in all

    fun optional(key: String): JsonElement? {
        unread -= key
        return all[key]?.takeUnless { it is JsonNull }
    }

    fun orNull(key: String): JsonElement? = if (has(key)) optional(key) else broken("has no $key")

    fun value(key: String): JsonElement = orNull(key) ?: broken("has null for $key")

    fun text(key: String): String = value(key).asText("$where.$key")
    fun textOrNull(key: String): String? = orNull(key)?.asText("$where.$key")
    fun int(key: String): Int = value(key).asInt("$where.$key")
    fun intOrNull(key: String): Int? = orNull(key)?.asInt("$where.$key")
    fun double(key: String): Double = value(key).asDouble("$where.$key")
    fun flag(key: String): Boolean = value(key).asFlag("$where.$key")
    fun list(key: String): List<JsonElement> = value(key).asList("$where.$key")
    fun texts(key: String): List<String> = list(key).map { it.asText("$where.$key") }

    inline fun <reified E : Enum<E>> enum(key: String): E = value(key).asEnum("$where.$key")

    inline fun <reified E : Enum<E>> enumOrNull(key: String): E? =
        orNull(key)?.asEnum<E>("$where.$key")

    fun done() {
        if (unread.isNotEmpty()) broken("has keys the harness does not know: $unread")
    }

    private fun broken(what: String): Nothing = error("$where $what")
}

/** Reads one object with [block], every key of it. */
internal inline fun <T> JsonElement.fields(where: String, block: JsonFields.() -> T): T {
    val fields = JsonFields(this, where)
    return fields.block().also { fields.done() }
}

internal fun JsonElement.asText(where: String): String =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content ?: error("$where is no text: $this")

private fun JsonElement.bare(where: String): String =
    (this as? JsonPrimitive)?.takeUnless { it.isString || it is JsonNull }?.content
        ?: error("$where is no number and no flag: $this")

internal fun JsonElement.asInt(where: String): Int =
    bare(where).toIntOrNull() ?: error("$where is no whole number: $this")

internal fun JsonElement.asDouble(where: String): Double =
    bare(where).toDoubleOrNull() ?: error("$where is no number: $this")

internal fun JsonElement.asFlag(where: String): Boolean =
    bare(where).toBooleanStrictOrNull() ?: error("$where is no flag: $this")

internal fun JsonElement.asList(where: String): List<JsonElement> =
    this as? JsonArray ?: error("$where is no list: $this")

/** An enum constant, written as `name.lowercase()`, as the stores write it. */
internal inline fun <reified E : Enum<E>> JsonElement.asEnum(where: String): E =
    asText(where).let { text ->
        enumEntries<E>().firstOrNull { it.name.lowercase() == text }
            ?: error("$where is no ${E::class.java.simpleName}: $text")
    }
