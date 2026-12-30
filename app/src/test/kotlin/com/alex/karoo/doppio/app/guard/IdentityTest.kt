package com.alex.karoo.doppio.app.guard

import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Specials
import java.io.File
import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Android side's field counts are the ones `:app-core` knows: one type id per Blend and per
 * specialty field. A probe build registers its own ids, and it has three fields, all Blends.
 *
 * And each build type is the app it should be: a rider's Doppio is the release alone.
 */
class IdentityTest {
    @Test
    fun theFieldCountIsTheBlendCountAndThreeInAProbeBuild() {
        if (BuildConfig.BUILD_TYPE == PROBE) {
            assertEquals("the field count of a probe build", PROBE_FIELDS, BuildConfig.FIELD_COUNT)
        } else {
            assertEquals("BuildConfig.FIELD_COUNT", Blends.COUNT, BuildConfig.FIELD_COUNT)
        }
    }

    @Test
    fun theSpecialCountIsThePlacesCountAndNoneInAProbeBuild() {
        val places = if (BuildConfig.BUILD_TYPE == PROBE) 0 else Specials.COUNT
        assertEquals("BuildConfig.SPECIAL_COUNT", places, BuildConfig.SPECIAL_COUNT)
    }

    /** The release's own `BuildConfig` is in no test that runs every time: its source is. */
    @Test
    fun theReleaseHasTheSameCounts() {
        val properties = Properties().apply { File("../gradle.properties").reader().use(::load) }
        assertEquals("${Blends.COUNT}", properties.getProperty("doppio.fieldCount"))
        assertEquals("${Specials.COUNT}", properties.getProperty("doppio.specialCount"))
    }

    @Test
    fun eachBuildTypeIsItsApp() {
        val (extension, prefix, suffix) = when (BuildConfig.BUILD_TYPE) {
            "release" -> Triple("doppio", "doppio-", "")
            "debug" -> Triple("doppiodev", "dev-", ".dev")
            else -> Triple("doppioprobe", "probe-", ".probe")
        }
        assertEquals(extension, BuildConfig.EXTENSION_ID)
        assertEquals(prefix, BuildConfig.TYPE_PREFIX)
        assertEquals("com.alex.karoo.doppio$suffix", BuildConfig.APPLICATION_ID)
        assertEquals(suffix == ".dev", BuildConfig.DEV)
    }

    /** What the Karoo reads of Doppio DEV: every name of Doppio's, each with DEV in it. */
    @Test
    fun everyNameOfDoppioDevSaysSo() {
        val names = names("main/res/values/strings_host.xml").filterKeys { "description" !in it }
        val expected = names.mapValues { (id, name) ->
            if (id == "host_app_name" || id == "host_extension_name") "$name DEV" else "DEV $name"
        }
        assertEquals(expected, names("debug/res/values/strings_dev_host.xml"))
    }

    private fun names(file: String): Map<String, String> =
        Regex("<string name=\"(\\w+)\">(.*)</string>").findAll(File("src/$file").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private companion object {
        const val PROBE = "probe"
        const val PROBE_FIELDS = 3
    }
}
