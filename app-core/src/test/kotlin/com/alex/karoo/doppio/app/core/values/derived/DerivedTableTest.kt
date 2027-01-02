package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.model.DerivedId
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every id of [DerivedIds] has a calculation of its own in [DerivedTable]. */
class DerivedTableTest {
    /** Every constant of DerivedIds. A value class constant is a static String field on the JVM. */
    private val ids: List<DerivedId> = DerivedIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            DerivedId(field.get(null) as String)
        }

    @Test
    fun theTableHoldsFifteenIds() {
        assertEquals(15, ids.size)
        assertEquals(15, ids.toSet().size)
    }

    @Test
    fun everyIdHasACalculationThatNoOtherIdShares() {
        val calcs = ids.associateWith { DerivedTable.of(it) }
        val shared = calcs.entries.groupBy({ it.value }, { it.key.value }).values
            .filter { it.size > 1 }
        assertEquals(emptyList<List<String>>(), shared)
    }

    @Test(expected = IllegalArgumentException::class)
    fun anUnknownIdThrows() {
        DerivedTable.of(DerivedId("altitude"))
    }
}
