package com.alex.karoo.doppio.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page links (KE-113): each action reads back as its page, only under its own package, and
 * the manifest declares every one on `MainActivity`, so a card's Open reaches the app.
 */
class PageLinkTest {
    @Test
    fun eachActionReadsBackAsItsPage() {
        for (link in PageLink.entries) assertEquals(link, PageLink.of(link.action(PKG), PKG))
    }

    @Test
    fun anyOtherActionIsNoLink() {
        assertNull(PageLink.of(null, PKG))
        assertNull(PageLink.of("android.intent.action.MAIN", PKG))
        assertNull(PageLink.of("$PKG.UPDATE", PKG))
        assertNull(PageLink.of(PageLink.STYLE.action("com.example.other"), PKG))
    }

    @Test
    fun theManifestDeclaresEveryActionOnTheMainActivity() {
        // The test runs in the module's folder.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val activity = manifest.substringAfter("android:name=\".ui.MainActivity\"")
            .substringBefore("</activity>")
        for (link in PageLink.entries) {
            val line = "<action android:name=\"\${applicationId}.${link.suffix}\" />"
            assertTrue(line, line in activity)
        }
        assertTrue(
            "category DEFAULT",
            "<category android:name=\"android.intent.category.DEFAULT\" />" in activity,
        )
    }

    private companion object {
        const val PKG = "com.alex.karoo.doppio"
    }

    /** Before the first run is done a ride field's tap opens its page, and a card does not. */
    @Test
    fun aTapOpensItsPageBeforeTheFirstRunAndACardWaits() {
        assertEquals(true, PageLink.opensNow(tapped = true, introDone = false))
        assertEquals(false, PageLink.opensNow(tapped = false, introDone = false))
        for (tapped in listOf(true, false)) {
            assertEquals(true, PageLink.opensNow(tapped, introDone = true))
        }
    }
}
