package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.Trust
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.util.Properties

/**
 * A release cannot ship a value whose raw unit nobody measured on a Karoo, unless [ACCEPTED] names
 * it for that one version. The values whose unit is only reported are listed on every run, and the
 * ones that nothing accepts fail with `doppio.strictTrust=true`.
 */
class UnitTrustTest {
    /** An auto-switch value has no unit of its own: its two sides are in the list. */
    private val reported =
        ValueTableGen.rows.filter { it.trust == Trust.REPORTED && !it.auto }

    @Test
    fun reportedRawUnitsAreListedAndFailWhenStrict() {
        val version = versionName()
        println("UnitTrustTest: ${reported.size} value(s) whose raw unit is only reported:")
        println(listOfUnits(reported.map { it.id.value }))
        val refused = refused(reported.map { it.id.value }, version)
        println("UnitTrustTest: ${reported.size - refused.size} of them accepted for $version")
        if (System.getProperty("doppio.strictTrust") == "true" && refused.isNotEmpty()) {
            fail(
                "doppio.strictTrust=true: no Karoo has confirmed the raw unit of\n" +
                    listOfUnits(refused),
            )
        }
    }

    /** What ships unmeasured in one release stops the next one. */
    @Test
    fun theExceptionHoldsForOneVersionOnly() {
        val ids = reported.map { it.id.value }
        assertEquals(emptyList<String>(), refused(ACCEPTED.toList(), ACCEPTED_FOR))
        assertEquals(ids, refused(ids, "1.0.1"))
        assertEquals(listOf("not_a_value"), refused(listOf("not_a_value"), ACCEPTED_FOR))
    }

    /** A value whose unit was measured since leaves the list. */
    @Test
    fun everyAcceptedValueIsStillOnlyReported() {
        val done = ACCEPTED - reported.map { it.id.value }.toSet()
        assertTrue("take these out of ACCEPTED: $done", done.isEmpty())
    }

    private fun refused(ids: List<String>, version: String): List<String> =
        if (version == ACCEPTED_FOR) ids.filter { it !in ACCEPTED } else ids

    private fun listOfUnits(ids: List<String>): String = ids.joinToString("\n") { id ->
        "  $id: ${RawUnits.of(ValueTableGen.rows.first { it.id.value == id }).name}"
    }

    /** `doppio.versionName`; the test runs in the module's folder. */
    private fun versionName(): String {
        val file = File(File("").absoluteFile.parentFile, "gradle.properties")
        val properties = Properties().apply { file.reader().use { load(it) } }
        return checkNotNull(properties.getProperty("doppio.versionName")) { "none in $file" }
    }

    private companion object {
        /** The only version that [ACCEPTED] holds for. */
        const val ACCEPTED_FOR = "1.1.1"

        /**
         * The values that ship in [ACCEPTED_FOR] with a unit that is only reported (KE-227), as
         * they did in 1.1.0: 1.1.1 repairs a text and changes none of them. They are to be
         * measured on a Karoo for the version after it. The climb's average speed is worked out
         * from the ride's distance and time, whose units are measured.
         */
        val ACCEPTED: Set<String> = setOf(
            ValueIds.POWER_ZONE, ValueIds.HR_ZONE, ValueIds.DOPPIO_CLIMB_HEIGHT,
            ValueIds.WORKOUT_REMAINING_INTERVAL_DURATION, ValueIds.MIN_ELEVATION_LAP,
            ValueIds.DOPPIO_CLIMB_AVG_SPEED,
        ).map { it.value }.toSet()
    }
}
