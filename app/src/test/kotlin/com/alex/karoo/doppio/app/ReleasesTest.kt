package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * No release ships without its note: the newest release note carries the build's version name.
 * The What's new badge is keyed by that note, so an update that brings one shows the badge.
 */
class ReleasesTest {
    @Test
    fun theNewestReleaseNoteIsTheBuildsVersion() {
        assertFalse("Releases holds no release note", ReleasesGen.all.isEmpty())
        assertEquals(BuildConfig.VERSION_NAME, ReleasesGen.all.first().version)
    }
}
