package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.UiPalette
import com.alex.karoo.doppio.ui.android.colourOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every palette role has its decided value, and the colour shown sets `accent`, `onAccent` and
 * what is drawn in them, and nothing else.
 */
class AppPaletteTest {

    @Test
    fun everyFixedRoleHasItsDecidedValue() {
        assertRoles(ColourIds.DOPPIO, FIXED_ROLES + DOPPIO_ROLES)
    }

    @Test
    fun theListOfRolesIsComplete() {
        val listed = (FIXED_ROLES + DOPPIO_ROLES).map { it.first }
        assertEquals(rolesOfTheInterface(), listed.sorted())
    }

    @Test
    fun aColourNeverChangesARoleThatIsNotItsOwn() {
        for (colour in offered()) assertRoles(colour, FIXED_ROLES)
    }

    @Test
    fun accentIsTheLightToneOfEveryOfferedColour() {
        assertEquals("offered colours", 12, offered().size)
        for (colour in offered()) {
            assertEquals(colour.value, lightTone(colour), hex(AppPalette.of(colour).accent))
        }
    }

    @Test
    fun whatIsDrawnInTheColourFollowsAccent() {
        for (colour in offered()) {
            val palette = AppPalette.of(colour)
            assertEquals(colour.value, palette.accent, palette.toggleOn)
            assertEquals(colour.value, palette.accent, palette.tapeDark)
            assertEquals(colour.value, palette.accent, palette.tapeText)
        }
    }

    @Test
    fun onAccentIsTheInkThatReadsBetter() {
        val white = setOf("forest", "cobalt", "lavender", "raspberry", "cherry", "doppio", "noir")
        for (colour in offered()) {
            val ink = if (colour.value in white) "#FFFFFFFF" else "#FF000000"
            assertEquals(colour.value, ink, hex(AppPalette.of(colour).onAccent))
        }
    }

    @Test
    fun theBandOnATapeIsTheColourAt14PercentOnWhite() {
        assertEquals("#FFE4EAE2", hex(AppPalette.of(ColourIds.FOREST).tapeLabel))
        assertEquals("#FFF7F2DB", hex(AppPalette.of(ColourIds.HONEY).tapeLabel))
        assertEquals("#FFDBDBDB", hex(AppPalette.of(ColourIds.NOIR).tapeLabel))
    }

    @Test
    fun swatchGivesTheColourOfTheTable() {
        val palette = AppPalette.of(ColourIds.KAROO)
        for (colour in offered()) {
            val swatch = palette.swatch(ColourRef(colour.value))
            assertEquals(colour.value, lightTone(colour), hex(swatch))
        }
        assertEquals(palette.fill2, palette.swatch(ColourRef("not_a_colour")))
    }

    @Test
    fun theRingStaysTheKarooRidesGreyForEveryColour() {
        for (colour in offered()) {
            assertEquals(colour.value, "#FF617F8F", hex(AppPalette.of(colour).ring))
        }
    }

    @Test
    fun anUnknownColourGivesTheDefaultOne() {
        assertEquals(
            AppPalette.of(ColourIds.KAROO).accent,
            AppPalette.of(ColourId("not_a_colour")).accent,
        )
    }

    @Test
    fun aTextStyleIsDrawnInItsRole() {
        val palette = AppPalette.of(ColourIds.HONEY)
        val text = setOf(
            TextStyle.H1,
            TextStyle.H2,
            TextStyle.LABEL,
            TextStyle.LEAD,
            TextStyle.TITLE,
            TextStyle.CAPTION,
        )
        for (style in TextStyle.entries) {
            val role = when (style) {
                in text -> palette.text
                TextStyle.MONO -> palette.version
                else -> palette.muted
            }
            assertEquals(style.name, role, palette.colourOf(style))
        }
        assertNotEquals("a title takes the colour", palette.accent, palette.colourOf(TextStyle.H1))
    }

    private fun assertRoles(colour: ColourId, roles: List<Pair<String, String>>) {
        val palette = AppPalette.of(colour)
        for ((role, value) in roles) {
            assertEquals("$role in ${colour.value}", value, hex(valueOf(palette, role)))
        }
    }

    private fun offered(): List<ColourId> = ColourTableGen.rows.filter { it.offered }.map { it.id }

    private fun lightTone(colour: ColourId): String =
        "#FF" + checkNotNull(ColourTableGen.byId(colour)).light.removePrefix("#")

    private fun hex(argb: Int): String = "#%08X".format(argb)

    private fun valueOf(palette: UiPalette, role: String): Int =
        UiPalette::class.java.getMethod(getter(role)).invoke(palette) as Int

    private fun rolesOfTheInterface(): List<String> {
        val getters = UiPalette::class.java.methods
            .filter { it.name.startsWith("get") && it.parameterCount == 0 }
        assertTrue("UiPalette has no getter", getters.isNotEmpty())
        return getters.map { it.name.removePrefix("get").replaceFirstChar(Char::lowercase) }
            .sorted()
    }

    private fun getter(role: String) = "get" + role.replaceFirstChar(Char::uppercase)

    private companion object {
        /** The roles that have one value, whatever the colour shown. */
        val FIXED_ROLES = listOf(
            "page" to "#FFFFFFFF",
            "greyGround" to "#FFF4F4F4",
            "text" to "#FF000000",
            "muted" to "#FF6A6A6A",
            "line" to "#FFDDDDDD",
            "fill" to "#FFEFEFEF",
            "fill2" to "#FFE3E3E3",
            "selectedFill" to "#FFC9C9C9",
            "selectedLine" to "#FF8F8F8F",
            "ring" to "#FF617F8F",
            "pill" to "#FFA0B4BE",
            "onPill" to "#FF000000",
            "action" to "#FF214559",
            "onAction" to "#FFFFFFFF",
            "divider" to "#FFDDDDDD",
            "focusFill" to "#FFB2B2B2",
            "panel" to "#FFF1F2F3",
            "panelLine" to "#FFD8DBDE",
            "panelLineFine" to "#FFE6E8EA",
            "panelBorder" to "#FF9AA3AB",
            "tapeLight" to "#00000000",
            "qrDark" to "#FF000000",
            "qrLight" to "#FFFFFFFF",
            "mutedOnGrey" to "#FF333333",
            "chevron" to "#FF888888",
            "rowIcon" to "#FF617F8F",
            "badge" to "#FF3A3A3A",
            "onBadge" to "#FFFFFFFF",
            "link" to "#FF555555",
            "version" to "#FF6A6A6A",
            "dot" to "#FF8F8F8F",
            "dotOn" to "#FF555555",
            "calloutArrow" to "#FF555555",
            "chip" to "#FFDCDCDC",
            "chipPicked" to "#FF000000",
            "chipIcon" to "#FF000000",
            "onChipPicked" to "#FFFFFFFF",
            "sectionBand" to "#FFF2F2F2",
            "sectionIcon" to "#FF000000",
            "foldMark" to "#FF000000",
            "tickLine" to "#FF8F8F8F",
            "tickFill" to "#FFFFFFFF",
            "swatchGap" to "#FFFFFFFF",
            "swatchRing" to "#FF8F8F8F",
            "sample" to "#FF444444",
            "unavailableSub" to "#FF555555",
            "cellShadow" to "#29000000",
            "segText" to "#FF333333",
            "segSelectedFill" to "#FFB9B9B9",
            "segSelectedText" to "#FF000000",
            "toggleOff" to "#FF8F8F8F",
            "toggleKnob" to "#FFFFFFFF",
            "toggleKnobShadow" to "#4D000000",
            "toggleLabel" to "#FF6A6A6A",
            "newsText" to "#FF444444",
            "tabText" to "#FF000000",
            "tabIdle" to "#FF4A4A4A",
            "pillPicture" to "#FFBEBDB8",
            "onPillPicture" to "#FF000000",
        )

        /** The roles the colour shown sets, for the colour Doppio. */
        val DOPPIO_ROLES = listOf(
            "accent" to "#FF9B5D31",
            "onAccent" to "#FFFFFFFF",
            "tapeDark" to "#FF9B5D31",
            "tapeText" to "#FF9B5D31",
            "tapeLabel" to "#FFF1E8E2",
            "toggleOn" to "#FF9B5D31",
        )
    }
}
