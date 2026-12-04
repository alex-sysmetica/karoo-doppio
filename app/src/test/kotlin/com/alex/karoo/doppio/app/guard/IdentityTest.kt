package com.alex.karoo.doppio.app.guard

import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.core.model.Blends
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Android side's field count is the one `:app-core` knows: one type id per Blend. A probe
 * build registers its own ids, and it has three fields.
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

    private companion object {
        const val PROBE = "probe"
        const val PROBE_FIELDS = 3
    }
}
