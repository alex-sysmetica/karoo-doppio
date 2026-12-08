package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.model.AppState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The first read stores the newest release in a state that has seen none: no badge on a fresh
 * install. An update that brings a newer release note leaves the older one stored: a badge.
 */
class WhatsNewTest {
    @Test
    fun aFreshStoreHasSeenTheNewestRelease() {
        val kv = MemoryKeyValue()
        assertEquals(AppState(whatsNewSeen = "1.2.0"), ConfigStore(kv, "1.2.0").state.value)
        assertEquals("""{"whatsNewSeen":"1.2.0"}""", kv.values["state"])
    }

    @Test
    fun aStateTheRideSideWroteFirstGetsIt() {
        for (seen in listOf("", ""","whatsNewSeen":null""", ""","whatsNewSeen":2""")) {
            val kv = MemoryKeyValue("state" to """{"seenOnRide":true$seen}""")
            assertEquals(
                AppState(seenOnRide = true, whatsNewSeen = "1.2.0"),
                ConfigStore(kv, "1.2.0").state.value,
            )
            assertEquals("""{"seenOnRide":true,"whatsNewSeen":"1.2.0"}""", kv.values["state"])
        }
    }

    @Test
    fun theNextStartFindsItOnDisk() {
        val kv = MemoryKeyValue()
        ConfigStore(kv, "1.2.0").state
        assertEquals("1.2.0", ConfigStore(kv, "1.3.0").state.value.whatsNewSeen)
    }

    @Test
    fun anOlderReleaseStaysUntilTheRiderOpensTheNews() {
        val kv = MemoryKeyValue("schema" to 3, "state" to """{"whatsNewSeen":"1.0.0"}""")
        val store = ConfigStore(kv, "1.2.0")
        assertEquals("1.0.0", store.state.value.whatsNewSeen)
        assertEquals(emptyList<Any>(), kv.writes)
        store.edit { state { it.copy(whatsNewSeen = "1.2.0") } }
        assertEquals("""{"whatsNewSeen":"1.2.0"}""", kv.values["state"])
    }
}
