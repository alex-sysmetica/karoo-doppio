package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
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

    /**
     * Open style settings on a field with a style of its own opens that Blend's page (KE-199), as
     * the shared one would not change it; on any other field, and from a card, the shared one.
     */
    @Test
    fun aTapOpensThePageThatChangesTheTappedField() {
        val own = FieldConfig(ValueId("SPEED"), style = StylePatch(layout = Layout.HEADER))
        val fields = List(Blends.COUNT) { if (it == 2) own else FieldConfig(ValueId("SPEED")) }
        fun PageLink.at(slot: Int) = route(slot, fields)
        assertEquals(Route(ScreenId.STYLE, Slot(3)), PageLink.STYLE.at(3))
        for (slot in listOf(0, 1, 4, Blends.COUNT + 1, -1)) {
            assertEquals("$slot", Route(ScreenId.STYLE), PageLink.STYLE.at(slot))
        }
        for (slot in listOf(0, 3)) assertEquals(Route(ScreenId.FIELDS), PageLink.FIELDS.at(slot))
        assertEquals(Route(ScreenId.FIELD, Slot(3)), PageLink.BLEND.at(3))
        for (slot in listOf(0, Blends.COUNT + 1)) assertNull(PageLink.BLEND.at(slot))
        val place = SpecialSlot(3)
        assertEquals(Route(ScreenId.SPECIAL, special = place), PageLink.SPECIAL.at(place.n))
        for (n in listOf(0, Specials.COUNT + 1)) assertNull(PageLink.SPECIAL.at(n))
        // Blend 3 has a style of its own, and a tap on specialty field 3 does not open it.
        val style = TapTarget(PageLink.STYLE, place)
        assertEquals(Route(ScreenId.STYLE), style.link.at(style.number))
    }

    /** The same for a specialty field with a style of its own (KE-209). */
    @Test
    fun aTapOnATrioOpensTheStyleThatChangesIt() {
        val fields = List(Blends.COUNT) {
            FieldConfig(ValueId("SPEED"), style = StylePatch(layout = Layout.HEADER))
        }
        val own = SpecialConfig(style = StylePatch(highlight = Highlight.SECONDARY))
        val specials = List(Specials.COUNT) { if (it == 1) own else SpecialConfig() }
        for (n in 1..Specials.COUNT) {
            val tap = TapTarget(PageLink.STYLE, SpecialSlot(n))
            assertEquals(
                Route(ScreenId.STYLE, special = SpecialSlot(n).takeIf { n == 2 }),
                tap.link.route(tap.number, fields, tap.special, specials),
            )
        }
        // No other tap carries a place, and a number that is none opens the shared page.
        assertEquals(0, TapTarget(PageLink.STYLE, Slot(2)).special)
        assertEquals(0, TapTarget(PageLink.SPECIAL, SpecialSlot(2)).special)
        assertEquals(0, TapTarget(PageLink.FIELDS, SpecialSlot(2)).special)
        for (n in listOf(-1, 0, Specials.COUNT + 1)) {
            assertEquals(Route(ScreenId.STYLE), PageLink.STYLE.route(0, fields, n, specials))
        }
    }

    /**
     * Zones of its own are no style of its own, and the shared Style page would not change them: a
     * tap opens the page of the field, which has their settings (KE-206).
     */
    @Test
    fun aTapOnAFieldWithZonesOfItsOwnOpensItsPage() {
        val zones = StylePatch(averageBar = false)
        val red = zones.copy(highlight = Highlight.SECONDARY)
        fun opens(kind: SpecialId, style: StylePatch?): Route? {
            val specials = List(Specials.COUNT) { SpecialConfig(kind, style = style) }
            val tap = TapTarget(PageLink.STYLE, SpecialSlot(2))
            return tap.link.route(tap.number, emptyList(), tap.special, specials)
        }
        val own = Route(ScreenId.STYLE, special = SpecialSlot(2))
        for (kind in listOf(SpecialIds.HEART_RATE, SpecialIds.POWER)) {
            assertEquals(Route(ScreenId.SPECIAL, special = SpecialSlot(2)), opens(kind, zones))
            assertEquals(own, opens(kind, red))
            assertEquals(Route(ScreenId.STYLE), opens(kind, null))
        }
        // A Trio has the settings of its zones on its Style page.
        assertEquals(own, opens(SpecialIds.TRIO, zones))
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
