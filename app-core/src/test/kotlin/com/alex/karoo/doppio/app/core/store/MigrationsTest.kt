package com.alex.karoo.doppio.app.core.store

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** The order of the migration steps. Schema 1 has none, so the steps here are the test's own. */
class MigrationsTest {
    @Test
    fun thisBuildReadsAndWritesSchemaOne() = assertEquals(1, Migrations.SCHEMA)

    @Test
    fun noStepTouchesAFileOfThisSchema() = Migrations.run(Migrations.SCHEMA, Untouchable)

    @Test
    fun theStepsRunInOrderFromTheStoredSchema() {
        assertEquals(listOf("1 to 2", "2 to 3"), stepsFrom(1))
        assertEquals(listOf("2 to 3"), stepsFrom(2))
        assertEquals(emptyList<String>(), stepsFrom(3))
    }

    @Test
    fun aNewerSchemaRunsNoStep() = assertEquals(emptyList<String>(), stepsFrom(9))

    @Test
    fun aNumberBelowTheFirstSchemaRunsEveryStep() {
        assertEquals(listOf("1 to 2", "2 to 3"), stepsFrom(0))
        assertEquals(listOf("1 to 2", "2 to 3"), stepsFrom(-4))
    }

    private fun stepsFrom(schema: Int): List<String> {
        val ran = mutableListOf<String>()
        val steps = listOf<(KeyValue) -> Unit>({ ran += "1 to 2" }, { ran += "2 to 3" })
        Migrations.run(schema, Untouchable, steps)
        return ran
    }

    private object Untouchable : KeyValue {
        override fun string(key: String): String? = touched()
        override fun int(key: String): Int? = touched()
        override fun keys(): Set<String> = touched()
        override fun write(changes: Map<String, Any?>) = touched()

        private fun touched(): Nothing {
            fail("no step may read or write this file")
            throw AssertionError()
        }
    }
}
