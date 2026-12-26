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
        const val ACCEPTED_FOR = "1.0.0"

        /**
         * The values that ship in [ACCEPTED_FOR] with a unit that is only reported (KE-43). They
         * are to be measured on a Karoo for the version after it.
         */
        val ACCEPTED: Set<String> = setOf(
            ValueIds.SPEED, ValueIds.AVERAGE_SPEED, ValueIds.MAX_SPEED, ValueIds.POWER_ZONE,
            ValueIds.HR_ZONE, ValueIds.ELEVATION_GRADE, ValueIds.DOPPIO_GRADE_TO_TOP,
            ValueIds.DOPPIO_CLIMB_HEIGHT, ValueIds.DOPPIO_TIME_TO_TOP, ValueIds.DOPPIO_ETA_AT_TOP,
            ValueIds.PRESSURE_ELEVATION_CORRECTION, ValueIds.ELEVATION_GAIN,
            ValueIds.ELEVATION_REMAINING, ValueIds.DESCENT_REMAINING, ValueIds.DISTANCE_TO_TOP,
            ValueIds.ELEVATION_TO_TOP, ValueIds.DISTANCE, ValueIds.ELAPSED_TIME, ValueIds.RIDE_TIME,
            ValueIds.PAUSED_TIME, ValueIds.CLOCK_TIME, ValueIds.SUNRISE, ValueIds.SUNSET,
            ValueIds.TIME_TO_SUNRISE, ValueIds.TIME_TO_SUNSET, ValueIds.DISTANCE_TO_DESTINATION,
            ValueIds.TIME_TO_DESTINATION, ValueIds.TIME_OF_ARRIVAL, ValueIds.DOPPIO_TO_POI,
            ValueIds.DOPPIO_TIME_TO_POI, ValueIds.DOPPIO_ETA_AT_POI, ValueIds.DOPPIO_ASCENT_TO_POI,
            ValueIds.DOPPIO_DESCENT_TO_POI, ValueIds.BATTERY_PERCENT, ValueIds.DOPPIO_BATTERY_LEFT,
            ValueIds.DOPPIO_DRAIN, ValueIds.WORKOUT_REMAINING_INTERVAL_DURATION,
            ValueIds.AVERAGE_SPEED_LAP, ValueIds.MAX_SPEED_LAP, ValueIds.AVERAGE_SPEED_LAST_LAP,
            ValueIds.ELEVATION_GAIN_LAP, ValueIds.ELEVATION_LOSS_LAP, ValueIds.MIN_ELEVATION_LAP,
            ValueIds.MAX_ELEVATION_LAP, ValueIds.AVERAGE_ELEVATION_LAP,
            ValueIds.ELEVATION_GAIN_LAST_LAP, ValueIds.ELEVATION_LOSS_LAST_LAP,
            ValueIds.DISTANCE_LAP, ValueIds.DISTANCE_LAP_LAST_LAP, ValueIds.ELAPSED_TIME_LAP,
            ValueIds.ELAPSED_TIME_LAST_LAP,
        ).map { it.value }.toSet()
    }
}
