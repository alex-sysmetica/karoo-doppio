package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.core.values.StyleReach
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Blend's own style (KE-199): it holds only what the rider changed for the Blend, all else goes
 * on following the style of all Blends, and once it changes nothing the Blend has none.
 */
class OwnStyleTest {
    private val shared = StyleSettings()

    /** Every setting at another value than [shared]'s. */
    private val other = StyleSettings(
        layout = Layout.HEADER,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = SecondarySize.PLUS_2,
        secondaryFont = SecondaryFont.NARROW,
        secondaryLine = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.SAME,
        colour = CHERRY,
        highlight = Highlight.SECONDARY,
        zoneColours = ZoneColours.ONE,
        zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
        lapAvgBar = true,
        mainTone = MainTone.DEFAULT,
        mainBold = Bold.PLUS_1,
        secondBold = Bold.PLUS_3,
        headerLapAvgBar = false,
        zoneLook = ZoneLook.TENTHS,
        zoneNumber = false,
        averageBar = true,
        over1000 = true,
        lastZones = false,
        barOneColour = true,
        zoneMain = true,
    )

    @Test
    fun everySettingOfTheBlendWinsAndTheRestFollow() {
        // The two hold no value in common, so a setting forgotten anywhere fails here.
        StyleSettings::class.java.declaredFields.filterNot { it.isSynthetic }.forEach {
            it.isAccessible = true
            assertFalse(it.name, it.get(shared) == it.get(other))
        }
        val all = OwnStyle.changed(shared, null) { other }
        assertEquals(other, shared.withOwn(all))
        assertEquals(other, StyleSettings(colour = ColourId("mint")).withOwn(all))
        assertEquals(shared, shared.withOwn(null))
        assertEquals(other, other.withOwn(StylePatch()))
        val colour = StylePatch(colour = CHERRY)
        assertEquals(shared.copy(colour = CHERRY), shared.withOwn(colour))
        assertEquals(other.copy(lapAvgBar = false), other.withOwn(StylePatch(lapAvgBar = false)))
    }

    @Test
    fun onlyABlendWithASettingOfItsOwnHasAStyleOfItsOwn() {
        assertFalse(FieldConfig().hasOwnStyle)
        assertFalse(FieldConfig(style = StylePatch()).hasOwnStyle)
        assertTrue(FieldConfig(style = StylePatch(headerLapAvgBar = false)).hasOwnStyle)
    }

    /**
     * The zones of a field of one value are no part of its Style page (KE-206): alone they are no
     * style of its own, and the way back to the style of all Blends leaves them. A Trio has all its
     * settings there.
     */
    @Test
    fun theZonesOfAFieldOfOneValueAreNoStyleOfItsOwn() {
        val zones = StylePatch(
            zoneColours = ZoneColours.ONE, zoneTint = ZoneTint.ALWAYS_COLOUR, zoneNumber = false,
            averageBar = false, over1000 = true, lastZones = false, barOneColour = false,
            zoneMain = true,
        )
        val both = zones.copy(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        for (kind in SpecialIds.OFFERED) {
            fun field(style: StylePatch?) = SpecialConfig(kind, style = style)
            val alone = field(zones).zoneKind != null
            assertEquals(kind.value, !alone, field(zones).hasOwnStyle)
            assertTrue(kind.value, field(both).hasOwnStyle)
            assertFalse(kind.value, field(null).hasOwnStyle)
            val left = field(zones.takeIf { alone })
            assertEquals(kind.value, left, field(both).withSharedStyle())
            assertEquals(kind.value, left, left.withSharedStyle())
            val header = field(StylePatch(layout = Layout.HEADER))
            assertEquals(kind.value, field(null), header.withSharedStyle())
        }
    }

    /**
     * Saved as the default, a style passes on what the field's Style page shows and what changes how
     * it is drawn: nothing left from another value or another layout, no zones of a field of one
     * value.
     */
    @Test
    fun onlyWhatThePageShowsBecomesTheDefault() {
        val all = StyleReach(
            layout = true, second = true, line = true, text = true,
            zones = setOf(ZoneKind.HR), longNames = true, lapAvgBar = true,
        )
        val shared = StyleSettings(secondaryLine = Line.BELOW)
        fun saved(own: StylePatch, reach: StyleReach = all) = OwnStyle.toShare(shared, own, reach)
        val zones = StylePatch(zoneLook = ZoneLook.TEXT, zoneColours = ZoneColours.ONE)
        val both = zones.copy(mainBold = Bold.PLUS_1)
        assertEquals(both, saved(both))
        // The second value has no zone any more, or the zones are on another page.
        val bold = StylePatch(mainBold = Bold.PLUS_1)
        assertEquals(bold, saved(both, all.copy(zones = emptySet())))
        assertEquals(bold, saved(both, all.copy(bar = true)))
        assertEquals(bold, saved(both.copy(highlight = Highlight.SECONDARY), StyleReach()))
        // A setting of Header does nothing in a Baseline field, and one like the default neither.
        val away = StylePatch(secondaryLine = Line.ABOVE, colour = CHERRY)
        assertEquals(StylePatch(colour = CHERRY), saved(away))
        val header = away.copy(layout = Layout.HEADER)
        assertEquals(header, saved(header))
        assertEquals(StylePatch(), saved(StylePatch(lapAvgBar = false)))
        assertEquals(StylePatch(), OwnStyle.toShare(shared, null, all))
        // Every setting a page can have gets through, so none is forgotten in the lists there.
        val drawn = other.copy(
            zoneLook = ZoneLook.BAR, zoneNumber = true, zoneColours = ZoneColours.KAROO,
            highlight = Highlight.SECONDARY, mainSize = shared.mainSize,
        )
        val patch = checkNotNull(OwnStyle.changed(shared, null) { drawn })
        val after = shared.withOwn(OwnStyle.toShare(shared, patch, all))
        assertEquals(StylePatch(), OwnStyle.toShare(after, patch, all))
        assertEquals(drawn.colour to drawn.secondaryFont, after.colour to after.secondaryFont)
    }

    /**
     * A layout brings its font along, also from a field with a zone, which has no text to show it:
     * the others then look as after the same pick on their own page. A preset has no font.
     */
    @Test
    fun aSavedLayoutKeepsTheFontItStarted() {
        val zone = StyleReach(layout = true, second = true, zones = setOf(ZoneKind.HR))
        val header = StylePatch(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        assertEquals(header, OwnStyle.toShare(shared, header, zone))
        val preset = StylePatch(layout = Layout.HEADER)
        assertEquals(preset, OwnStyle.toShare(shared, preset, zone))
        // Left from an earlier value, without the layout.
        val left = StylePatch(secondaryFont = SecondaryFont.NARROW, colour = CHERRY)
        assertEquals(StylePatch(colour = CHERRY), OwnStyle.toShare(shared, left, zone))
    }

    /** A Bar colour the rider picked is saved as a pick, also where it is the automatic one now. */
    @Test
    fun aPickedBarColourIsSavedAsAPick() {
        val zone = StyleReach(layout = true, second = true, zones = setOf(ZoneKind.HR))
        fun colours(it: ZoneColours) = { s: StyleSettings -> s.copy(zoneColours = it) }
        for ((from, to) in listOf(ZoneColours.KAROO to ZoneColours.SHADES).flatMap {
            listOf(it, it.second to it.first)
        }) {
            val all = shared.copy(zoneColours = from)
            val pick = !all.barInOneColour
            val picked = OwnStyle.changed(all, null) { it.copy(barOneColour = pick) }
            val own = OwnStyle.changed(all, picked, change = colours(to))
            val after = all.withOwn(OwnStyle.toShare(all, own, zone))
            assertEquals("$from $to", pick, after.barOneColour)
            assertEquals(pick, after.copy(zoneColours = from).barInOneColour)
        }
        // One that nobody picked goes on following them.
        val unpicked = StylePatch(zoneColours = ZoneColours.KAROO)
        assertNull(shared.withOwn(OwnStyle.toShare(shared, unpicked, zone)).barOneColour)
    }

    @Test
    fun aChangeWritesOnlyWhatItMoves() {
        val red = change(null) { it.copy(colour = CHERRY) }
        assertEquals(StylePatch(colour = CHERRY), red)
        val both = change(red) { it.copy(mainBold = Bold.PLUS_1) }
        assertEquals(StylePatch(colour = CHERRY, mainBold = Bold.PLUS_1), both)
        // The style of all Blends changes: what is not the Blend's own follows it.
        val now = shared.copy(headerLapAvgBar = false, colour = ColourId("mint"))
        assertEquals(
            now.copy(colour = CHERRY, mainBold = Bold.PLUS_1),
            now.withOwn(both),
        )
    }

    /** Looking round never makes a style custom, nor takes a setting back. */
    @Test
    fun aPressOnTheChoiceAlreadyMadeChangesNothing() {
        assertNull(change(null) { it.copy(colour = shared.colour, layout = shared.layout) })
        val own = StylePatch(colour = CHERRY, layout = Layout.HEADER)
        assertEquals(own, change(own) { it.copy(colour = CHERRY) })
        assertEquals(own, change(own) { it })
        // Also where the style of all Blends has come to the same value since.
        val same = shared.copy(colour = CHERRY)
        assertEquals(own, OwnStyle.changed(same, own) { it.copy(colour = CHERRY) })
    }

    @Test
    fun theValueOfAllBlendsIsNoLongerTheBlendsOwn() {
        val own = StylePatch(colour = CHERRY, mainBold = Bold.PLUS_1)
        val back = change(own) { it.copy(colour = shared.colour) }
        assertEquals(StylePatch(mainBold = Bold.PLUS_1), back)
        assertNull(change(back) { it.copy(mainBold = Bold.OFF) })
    }

    /** Header starts its own font; the way back to the shared layout leaves none behind. */
    @Test
    fun theWayBackToTheSharedLayoutTakesTheFontAlong() {
        fun header(s: StyleSettings) =
            s.copy(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        fun baseline(s: StyleSettings) =
            s.copy(layout = Layout.BASELINE, secondaryFont = SecondaryFont.VALUE)
        val away = change(null, ::header)
        assertEquals(StylePatch(Layout.HEADER, secondaryFont = SecondaryFont.NARROW), away)
        assertNull(change(away, ::baseline))
        // From a Header whose font the rider set to Value, to Baseline and back.
        val mine = shared.copy(layout = Layout.HEADER, secondaryFont = SecondaryFont.VALUE)
        val plain = OwnStyle.changed(mine, null, change = ::baseline)
        assertEquals(StylePatch(layout = Layout.BASELINE), plain)
        assertNull(OwnStyle.changed(mine, plain, change = ::header))
    }

    /** A setting that the others leave without effect does not make a style custom by itself. */
    @Test
    fun aBlendThatDrawsAsAllBlendsDoHasNoStyleOfItsOwn() {
        val above = StylePatch(layout = Layout.HEADER, secondaryLine = Line.ABOVE)
        assertNull(change(above) { it.copy(layout = Layout.BASELINE) })
        val tone = StylePatch(highlight = Highlight.SECONDARY, mainTone = MainTone.DEFAULT)
        assertNull(change(tone) { it.copy(highlight = Highlight.MAIN) })
        val tint = StylePatch(
            zoneColours = ZoneColours.KAROO,
            zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
        )
        assertEquals(tint, change(StylePatch(zoneTint = ZoneTint.FOLLOW_HIGHLIGHT)) {
            it.copy(zoneColours = ZoneColours.KAROO)
        })
        val header = shared.copy(layout = Layout.HEADER)
        val wrap = StylePatch(layout = Layout.BASELINE, longNames = LongNames.WRAP)
        assertNull(OwnStyle.changed(header, wrap) { it.copy(layout = Layout.HEADER) })
        // With something else of its own it keeps the setting for the way back.
        val red = above.copy(colour = CHERRY)
        assertEquals(red.copy(layout = null), change(red) { it.copy(layout = Layout.BASELINE) })
    }

    /**
     * Zone number is a setting of the Zone bar alone (KE-206): it stays with something else of the
     * field's own, for the way back, and by itself it is no style. A field that is always a bar
     * keeps it under any Zone look of all Blends.
     */
    @Test
    fun aZoneNumberCountsOnlyInAZoneBar() {
        val off = change(null) { it.copy(zoneNumber = false) }
        assertEquals(StylePatch(zoneNumber = false), off)
        val text = change(off) { it.copy(zoneLook = ZoneLook.TEXT) }
        assertEquals(StylePatch(zoneLook = ZoneLook.TEXT, zoneNumber = false), text)

        val plain = shared.copy(zoneLook = ZoneLook.TEXT)
        val bar = OwnStyle.changed(plain, null) { it.copy(zoneLook = ZoneLook.BAR) }
        val bare = OwnStyle.changed(plain, bar) { it.copy(zoneNumber = false) }
        assertEquals(StylePatch(zoneLook = ZoneLook.BAR, zoneNumber = false), bare)
        assertNull(OwnStyle.changed(plain, bare) { it.copy(zoneLook = ZoneLook.TEXT) })

        for (kind in listOf(SpecialIds.HEART_RATE, SpecialIds.POWER)) {
            val own = OwnStyle.changed(plain.asSpecial(kind), null) { it.copy(zoneNumber = false) }
            assertEquals(StylePatch(zoneNumber = false), own)
        }
    }

    /** On a Trio with a bar over an average, Zone number and Bar colour count in every look. */
    @Test
    fun theSettingsOfABarCountWhereThereIsOneInEveryLook() {
        val picks = mapOf<StylePatch, (StyleSettings) -> StyleSettings>(
            StylePatch(zoneNumber = false) to { it.copy(zoneNumber = false) },
            StylePatch(barOneColour = true) to { it.copy(barOneColour = true) },
        )
        for (look in ZoneLook.entries) for ((own, pick) in picks) {
            val all = shared.copy(zoneLook = look, zoneColours = ZoneColours.SHADES)
            val reach = StyleReach(second = true, zones = setOf(ZoneKind.HR), bars = true)
            assertEquals("$look", own, OwnStyle.changed(all, null, bars = true, change = pick))
            assertEquals("$look", own, OwnStyle.toShare(all, own, reach))
            if (look == ZoneLook.BAR) continue
            assertNull(OwnStyle.changed(all, null, change = pick))
            // With bars alone the page has no Zone look, so one left from before stays behind.
            val left = own.copy(zoneLook = ZoneLook.entries.first { it != look })
            assertEquals(own, OwnStyle.toShare(all, left, reach.copy(barAlone = true)))
        }
    }

    /** Average bar is a setting of the fields of one value, under every look (KE-206). */
    @Test
    fun anAverageBarOfItsOwnCounts() {
        for (look in ZoneLook.entries) {
            val all = shared.copy(zoneLook = look).asSpecial(SpecialIds.POWER)
            val own = OwnStyle.changed(all, null) { it.copy(averageBar = true) }
            assertEquals(StylePatch(averageBar = true), own)
            assertNull(OwnStyle.changed(all, own) { it.copy(averageBar = false) })
        }
    }

    /**
     * Bar colour follows the zone colours until the rider picks one: one colour for the Karoo's,
     * each zone in its own else. A pick stays under any zone colours, for all fields and for one.
     */
    @Test
    fun barColourFollowsTheZoneColoursUntilItIsPicked() {
        for (colours in ZoneColours.entries) {
            val style = shared.copy(zoneColours = colours)
            assertEquals("$colours", colours == ZoneColours.KAROO, style.barInOneColour)
            for (pick in listOf(true, false)) {
                assertEquals(pick, style.copy(barOneColour = pick).barInOneColour)
            }
        }
        val karoo = OwnStyle.changed(shared, null) { it.copy(zoneColours = ZoneColours.KAROO) }
        assertEquals(StylePatch(zoneColours = ZoneColours.KAROO), karoo)
        assertTrue(shared.withOwn(karoo).barInOneColour)
        // Its own pick, and the way back to what it is without one.
        val each = OwnStyle.changed(shared, karoo) { it.copy(barOneColour = false) }
        assertEquals(karoo?.copy(barOneColour = false), each)
        assertEquals(karoo, OwnStyle.changed(shared, each) { it.copy(barOneColour = true) })
        val shades = OwnStyle.changed(shared, each) { it.copy(zoneColours = ZoneColours.SHADES) }
        assertNull("it draws as all others do", shades)
        // Under a pick for all fields the other one is the field's own.
        val all = shared.copy(barOneColour = true)
        val own = OwnStyle.changed(all, null) { it.copy(barOneColour = false) }
        assertEquals(StylePatch(barOneColour = false), own)
        assertNull(OwnStyle.changed(all, own) { it.copy(barOneColour = true) })
    }

    /** All of a preset's settings are the Blend's then, whatever the style of all Blends has. */
    @Test
    fun aPresetIsTheBlendsAsAWhole() {
        for (preset in PresetTableGen.rows) {
            val own = OwnStyle.poured(shared, null, preset.id)
            if (Presets.match(shared) == preset.id) {
                assertNull(preset.id.value, own)
                continue
            }
            val header = preset.layout == Layout.HEADER
            assertEquals(
                StylePatch(
                    layout = preset.layout,
                    highlight = preset.highlight,
                    iconOrder = preset.iconOrder.takeUnless { header },
                    secondaryLine = preset.line.takeIf { header },
                ),
                own,
            )
            // It stays that preset under any style of all Blends.
            for (style in listOf(shared, other)) {
                assertEquals(preset.id, Presets.match(style.withOwn(own)))
            }
            assertEquals(own, OwnStyle.poured(shared, own, preset.id))
        }
    }

    @Test
    fun thePresetOfAllBlendsGivesItsSettingsBack() {
        val usual = checkNotNull(Presets.match(shared))
        val another = PresetTableGen.rows.first { it.id != usual }.id
        val own = OwnStyle.poured(shared, null, another)
        assertNull(OwnStyle.poured(shared, own, usual))
        val red = OwnStyle.poured(shared, StylePatch(colour = CHERRY), another)
        assertEquals(StylePatch(colour = CHERRY), OwnStyle.poured(shared, red, usual))
    }

    /** As the way back through Layout does: the font a layout started goes with it (KE-199). */
    @Test
    fun aPresetOfTheSharedLayoutTakesTheFontAlong() {
        val header = StyleSettings(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        val away = StylePatch(layout = Layout.BASELINE, secondaryFont = SecondaryFont.VALUE)
        val presets = PresetTableGen.rows.filter { it.layout == Layout.HEADER }
        for (preset in presets) {
            val own = OwnStyle.poured(header, away, preset.id)
            assertNull(preset.id.value, own?.secondaryFont)
            assertEquals(preset.id == Presets.match(header), own == null)
        }
        val narrow = away.copy(
            layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW, colour = CHERRY,
        )
        val usual = checkNotNull(Presets.match(shared))
        assertEquals(StylePatch(colour = CHERRY), OwnStyle.poured(shared, narrow, usual))
        // Another preset of the layout the Blend has already leaves the font the rider picked.
        val picked = StylePatch(secondaryFont = SecondaryFont.VALUE)
        for (preset in presets.filter { it.id != Presets.match(header) }) {
            val own = OwnStyle.poured(header, picked, preset.id)
            assertEquals(SecondaryFont.VALUE, own?.secondaryFont)
        }
    }

    private fun change(own: StylePatch?, f: (StyleSettings) -> StyleSettings): StylePatch? =
        OwnStyle.changed(shared, own, change = f)

    private companion object {
        val CHERRY = ColourId("cherry")
    }
}
