package com.alex.karoo.doppio.buildlogic

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Which app a build type is, and with which ids: only the release has the permanent ones. */
class AppKindTest {
    private val properties = mapOf(
        "doppio.extensionId" to "doppio",
        "doppio.typePrefix" to "doppio-",
        "doppio.fieldCount" to "15",
        "doppio.specialCount" to "5",
        "doppio.dev.extensionId" to "doppiodev",
        "doppio.dev.typePrefix" to "dev-",
        "doppio.probe.extensionId" to "doppioprobe",
        "doppio.probe.typePrefix" to "probe-",
        "doppio.probe.fieldCount" to "3",
        "doppio.probe.specialCount" to "0",
    )

    @Test
    fun onlyTheReleaseIsTheRidersApp() {
        val kinds = listOf("release", "debug", "probe").associateWith(AppKind::of)
        assertEquals(
            mapOf(
                "release" to AppKind.RIDER,
                "debug" to AppKind.DEV,
                "probe" to AppKind.PROBE,
            ),
            kinds,
        )
    }

    @Test
    fun aBuildTypeNobodyListedIsRefused() {
        for (type in listOf("dev", "", null)) {
            assertThrows(IllegalArgumentException::class.java) { AppKind.of(type) }
        }
    }

    @Test
    fun eachAppHasItsOwnIds() {
        assertEquals(
            ExtensionIds("doppio", "doppio-", 15, 5),
            idsOf(AppKind.RIDER, properties::get),
        )
        assertEquals(
            ExtensionIds("doppioprobe", "probe-", 3, 0),
            idsOf(AppKind.PROBE, properties::get),
        )
    }

    /** One pair of counts for both, so Doppio DEV cannot fall behind. */
    @Test
    fun doppioDevHasAsManyFieldsAsTheRidersApp() {
        assertEquals(
            ExtensionIds("doppiodev", "dev-", 15, 5),
            idsOf(AppKind.DEV, properties::get),
        )
    }

    /** Never the permanent id in place of a missing one. */
    @Test
    fun aMissingIdStopsTheBuild() {
        assertThrows(GradleException::class.java) {
            idsOf(AppKind.DEV, (properties - "doppio.dev.extensionId")::get)
        }
    }
}
