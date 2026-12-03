package com.alex.karoo.doppio.app.core.field

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

// Reading the fields of a fixture's JSON objects. A missing key fails: no field has a default.

internal fun JsonObject.value(key: String): JsonPrimitive = getValue(key).jsonPrimitive

/** The field, or `null` where the file says `null`. The key itself must be there. */
internal fun JsonObject.orNull(key: String): JsonElement? =
    getValue(key).takeIf { it !is JsonNull }

internal fun JsonObject.text(key: String): String {
    val value = value(key)
    require(value.isString) { "$key is no text: $value" }
    return value.content
}

internal fun JsonObject.textOrNull(key: String): String? = orNull(key)?.let { text(key) }

internal fun JsonObject.int(key: String): Int = value(key).int

internal fun JsonObject.intOrNull(key: String): Int? = orNull(key)?.let { int(key) }

/** A number as it is written, with the nearest [Double]: a file of JavaScript numbers is exact. */
internal fun JsonObject.num(key: String): Double = value(key).double

internal fun JsonObject.numOrNull(key: String): Double? = orNull(key)?.let { num(key) }

internal fun JsonObject.bool(key: String): Boolean = value(key).boolean

internal fun JsonObject.nums(key: String): List<Double> =
    getValue(key).jsonArray.map { it.jsonPrimitive.double }

internal fun JsonObject.texts(key: String): List<String> =
    getValue(key).jsonArray.map { it.jsonPrimitive.content }

/** An enum is written as its name in lower case. */
internal inline fun <reified E : Enum<E>> JsonObject.enum(key: String): E =
    enumValueOf<E>(text(key).uppercase())
