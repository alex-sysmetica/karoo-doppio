package com.alex.karoo.doppio.app.core.store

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

    /** `steps[0]` leads from schema 1 to 2, `steps[1]` from 2 to 3. Schema 1 has none. */
    private val steps: List<(KeyValue) -> Unit> = emptyList()

    /** The schema this build reads and writes. */
    val SCHEMA: Int = FIRST + steps.size

    /** Runs the steps from the stored schema [from] on. A schema above [SCHEMA] runs none. */
    fun run(from: Int, kv: KeyValue) = run(from, kv, steps)

    internal fun run(from: Int, kv: KeyValue, steps: List<(KeyValue) -> Unit>) =
        steps.drop(maxOf(from, FIRST) - FIRST).forEach { step -> step(kv) }
}
