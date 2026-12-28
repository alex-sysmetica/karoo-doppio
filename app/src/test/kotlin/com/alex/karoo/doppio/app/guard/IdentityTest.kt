package com.alex.karoo.doppio.app.guard

import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Specials
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Android side's field counts are the ones `:app-core` knows: one type id per Blend and per
 * specialty field. A probe build registers its own ids, and it has three fields, all Blends.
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

    private companion object {
        const val PROBE = "probe"
        const val PROBE_FIELDS = 3
    }
}
