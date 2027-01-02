package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.UiPalette
import com.alex.karoo.doppio.ui.android.colourOf
import java.io.File
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every palette role has its decided value by day and at night, and the colour shown sets
 * `accent`, `onAccent` and what is drawn in them or on them, and nothing else.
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

    /** On a selected card a colour is as it is, or just deep enough for words in it (KE-242). */
    @Test
    fun wordsInTheColourReadOnASelectedCard() {
        val asTheyAre = setOf("forest", "cobalt", "lavender", "cherry", "doppio", "noir")
        for (colour in offered()) for (night in listOf(false, true)) {
            val palette = AppPalette.of(colour, night)
            val words = contrast(palette.accentOnGrey, palette.selectedFill)
            val at = "${colour.value} night $night"
            assertTrue("$at: $words", words >= SEEN)
            if (night || colour.value in asTheyAre) {
                assertEquals(at, hex(palette.accent), hex(palette.accentOnGrey))
            } else {
                assertTrue("$at is deeper than it has to be: $words", words < SEEN + 0.1)
            }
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

    @Test
    fun everyRoleHasItsDecidedValueAtNight() {
        assertRoles(ColourIds.DOPPIO, NIGHT_ROLES + NIGHT_DOPPIO_ROLES, night = true)
        val listed = (NIGHT_ROLES + NIGHT_DOPPIO_ROLES).map { it.first }
        assertEquals(rolesOfTheInterface(), listed.sorted())
        for (colour in offered()) assertRoles(colour, NIGHT_ROLES, night = true)
    }

    /**
     * The night is grey, red, green and blue the same, but in the rider's colour and in a warning,
     * which is as yellow as by day (KE-216).
     */
    @Test
    fun theNightHasNoColourButTheRidersAndAWarnings() {
        val palette = AppPalette.of(ColourIds.DOPPIO, night = true)
        assertEquals(AppPalette.of(ColourIds.DOPPIO).warning, palette.warning)
        for ((role, _) in NIGHT_ROLES.filter { it.first != "warning" }) {
            val (r, g, b) = channels(valueOf(palette, role))
            assertTrue("$role is ${hex(valueOf(palette, role))}", r == g && g == b)
        }
    }

    /** A selected card keeps the fill of the others at night: a line takes the fill's place. */
    @Test
    fun atNightALineAndNotAFillMarksTheSelected() {
        val day = AppPalette.of(ColourIds.DOPPIO)
        val night = AppPalette.of(ColourIds.DOPPIO, night = true)
        assertEquals(night.page, night.selectedFill)
        assertEquals(night.selectedLine, night.swatchLine)
        assertTrue(contrast(night.selectedLine, night.line) >= SEEN)
        // The focus has a grey of its own, so a focused card does not look like a selected one.
        assertNotEquals(night.selectedLine, night.ring)
        assertEquals("by day a swatch has no line", 0, day.swatchLine)
    }

    /** The main button stands out more than the back pill, by day and at night. */
    @Test
    fun theMainButtonStandsOutMost() {
        for (night in listOf(false, true)) {
            val palette = AppPalette.of(ColourIds.DOPPIO, night)
            for (ground in listOf(palette.page, palette.greyGround)) {
                val main = contrast(palette.action, ground)
                assertTrue("night $night", main > contrast(palette.pill, ground))
            }
        }
    }

    /** The rider's colour in its tone for black, and black on it, which reads better on each. */
    @Test
    fun atNightTheColourIsItsDarkTone() {
        for (colour in offered()) {
            val palette = AppPalette.of(colour, night = true)
            val dark = "#FF" + checkNotNull(ColourTableGen.byId(colour)).dark.removePrefix("#")
            assertEquals(colour.value, dark, hex(palette.accent))
            assertEquals(colour.value, dark, hex(palette.swatch(ColourRef(colour.value))))
            assertEquals(colour.value, palette.accent, palette.toggleOn)
            assertEquals(colour.value, "#FF000000", hex(palette.onAccent))
        }
    }

    /** What is read at night has 4.5 to 1 on every ground it stands on, a mark or an edge 3. */
    @Test
    fun atNightEveryTextIsReadAndEveryMarkIsSeen() {
        for (colour in offered()) {
            val palette = AppPalette.of(colour, night = true)
            fun weaker(pairs: List<Pair<String, List<String>>>, least: Double) =
                pairs.flatMap { (ink, grounds) -> grounds.map { ink to it } }
                    .filter { (a, b) ->
                        contrast(valueOf(palette, a), valueOf(palette, b)) < least
                    }
            val none = emptyList<Pair<String, String>>()
            assertEquals(none, weaker(NIGHT_TEXT, READ))
            assertEquals(none, weaker(NIGHT_MARKS, SEEN))
            // The names of the two columns of presets, in bold: Cobalt has a little less than 4.5.
            assertTrue(colour.value, contrast(palette.accent, palette.page) >= READ_BOLD)
            // The tape's words and a switch that is on, whatever the colour.
            assertTrue(colour.value, contrast(palette.tapeText, palette.tapeLabel) >= READ)
            assertTrue(colour.value, contrast(palette.toggleOn, palette.page) >= SEEN)
            // White on a light colour, as by day: its place tells more than its contrast.
            assertTrue(colour.value, contrast(palette.toggleKnob, palette.toggleOn) >= KNOB)
        }
    }

    /**
     * Where the app starts dark, the window the system draws meanwhile has the page's own colour.
     * While Automatic looks as the Karoo's ride pages do, it is the system's own ground.
     */
    @Test
    fun atNightTheStartingWindowIsTheNightsPage() {
        val styles = File("src/main/res/values/styles.xml").readText()
        val named = Regex("""<color name="night_page">(#[0-9A-F]{6})</color>""").find(styles)
        val page = hex(AppPalette.of(ColourIds.KAROO, night = true).page)
        assertEquals(page, "#FF" + named?.groupValues?.get(1)?.removePrefix("#"))
    }

    private fun contrast(a: Int, b: Int): Double {
        val (light, dark) = listOf(a, b).map(::luminance).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(argb: Int): Double {
        val (r, g, b) = channels(argb).map { channel ->
            val v = channel / 255.0
            if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun channels(argb: Int) = listOf(argb shr 16, argb shr 8, argb).map { it and 0xFF }

    private fun assertRoles(
        colour: ColourId,
        roles: List<Pair<String, String>>,
        night: Boolean = false,
    ) {
        val palette = AppPalette.of(colour, night)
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
            "warning" to "#FFFFC83D",
            "onWarning" to "#FF000000",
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
            "swatchLine" to "#00000000",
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
            "accentOnGrey" to "#FF9B5D31",
            "tapeDark" to "#FF9B5D31",
            "tapeText" to "#FF9B5D31",
            "tapeLabel" to "#FFF1E8E2",
            "toggleOn" to "#FF9B5D31",
        )

        /** The same roles at night, and the tape's label, which the colour does not set then. */
        val NIGHT_ROLES = listOf(
            "page" to "#FF1A1A1A",
            "greyGround" to "#FF000000",
            "text" to "#FFFFFFFF",
            "muted" to "#FFBCBCBC",
            "line" to "#FF484848",
            "fill" to "#FF2E2E2E",
            "fill2" to "#FF484848",
            "selectedFill" to "#FF1A1A1A",
            "selectedLine" to "#FFFFFFFF",
            "ring" to "#FFBCBCBC",
            "pill" to "#FF636363",
            "onPill" to "#FFFFFFFF",
            "action" to "#FFFFFFFF",
            "onAction" to "#FF000000",
            "divider" to "#FF363636",
            "focusFill" to "#FF636363",
            "panel" to "#FF1E1E1E",
            "panelLine" to "#FF333333",
            "panelLineFine" to "#FF282828",
            "panelBorder" to "#FF5E5E5E",
            "tapeLight" to "#00000000",
            "qrDark" to "#FF000000",
            "qrLight" to "#FFE4E4E4",
            "mutedOnGrey" to "#FFE0E0E0",
            "chevron" to "#FFBCBCBC",
            "rowIcon" to "#FFFFFFFF",
            "badge" to "#FFFFFFFF",
            "onBadge" to "#FF000000",
            "link" to "#FFFFFFFF",
            "version" to "#FFBCBCBC",
            "dot" to "#FF7F7F7F",
            "dotOn" to "#FFFFFFFF",
            "warning" to "#FFFFC83D",
            "onWarning" to "#FF000000",
            "calloutArrow" to "#FFBCBCBC",
            "chip" to "#FF636363",
            "chipPicked" to "#FFFFFFFF",
            "chipIcon" to "#FFFFFFFF",
            "onChipPicked" to "#FF000000",
            "sectionBand" to "#FF000000",
            "sectionIcon" to "#FFFFFFFF",
            "foldMark" to "#FFFFFFFF",
            "tickLine" to "#FF7D7D7D",
            "tickFill" to "#FF1A1A1A",
            "swatchLine" to "#FFFFFFFF",
            "swatchGap" to "#FF1A1A1A",
            "swatchRing" to "#FF7D7D7D",
            "sample" to "#FFBCBCBC",
            "unavailableSub" to "#FFBCBCBC",
            "cellShadow" to "#99000000",
            "segText" to "#FFE0E0E0",
            "segSelectedFill" to "#FFFFFFFF",
            "segSelectedText" to "#FF000000",
            "toggleOff" to "#FF7D7D7D",
            "toggleKnobShadow" to "#4D000000",
            "toggleLabel" to "#FFBCBCBC",
            "newsText" to "#FFE0E0E0",
            "tabText" to "#FFFFFFFF",
            "tabIdle" to "#FFE0E0E0",
            "pillPicture" to "#FFFFFFFF",
            "onPillPicture" to "#FF000000",
            "tapeLabel" to "#FF000000",
        )

        /** The roles the rider's colour sets at night, for the colour Doppio. */
        val NIGHT_DOPPIO_ROLES = listOf(
            "accent" to "#FFD89264",
            "onAccent" to "#FF000000",
            "accentOnGrey" to "#FFD89264",
            "tapeDark" to "#FFD89264",
            "tapeText" to "#FFD89264",
            "toggleOn" to "#FFD89264",
            "toggleKnob" to "#FFFFFFFF",
        )

        /**
         * What is read at night, on each ground it stands on, and what is only seen: the marks,
         * the ring, the main buttons, a picked segment and the lines of the controls. The back
         * pill and a chip have less than that on their ground: the mark on them is what is seen,
         * and it is among the texts or the marks here.
         */
        val NIGHT_TEXT = listOf(
            "text" to listOf("page", "greyGround", "selectedFill", "focusFill", "sectionBand"),
            "muted" to listOf("page", "greyGround", "panel", "panelLine", "fill"),
            "mutedOnGrey" to listOf("selectedFill", "focusFill", "sectionBand", "page"),
            "newsText" to listOf("page"),
            "sample" to listOf("page", "selectedFill"),
            "link" to listOf("page", "greyGround", "fill2"),
            "onBadge" to listOf("badge"),
            "onPill" to listOf("pill"),
            "onAction" to listOf("action"),
            "onPillPicture" to listOf("pillPicture"),
            "segText" to listOf("fill", "page"),
            "segSelectedText" to listOf("segSelectedFill"),
            "tabText" to listOf("pill"),
            "tabIdle" to listOf("pill"),
        )
        val NIGHT_MARKS = listOf(
            "ring" to listOf("page", "greyGround", "panel", "line", "selectedFill"),
            "chevron" to listOf("page", "selectedFill"),
            "rowIcon" to listOf("page", "selectedFill", "focusFill"),
            "chipIcon" to listOf("chip"),
            "onChipPicked" to listOf("chipPicked"),
            "calloutArrow" to listOf("page"),
            "dot" to listOf("page"),
            "action" to listOf("page", "greyGround"),
            "pillPicture" to listOf("page"),
            "tickLine" to listOf("page", "tickFill"),
            "segSelectedFill" to listOf("fill", "page"),
            "swatchLine" to listOf("greyGround", "page"),
            "swatchRing" to listOf("page", "greyGround"),
            "toggleOff" to listOf("page"),
            "toggleKnob" to listOf("toggleOff"),
            "selectedLine" to listOf("page", "greyGround", "selectedFill"),
            "badge" to listOf("page"),
            "qrDark" to listOf("qrLight"),
        )
        const val READ = 4.5
        const val READ_BOLD = 4.4
        const val SEEN = 3.0
        const val KNOB = 1.5
    }
}
