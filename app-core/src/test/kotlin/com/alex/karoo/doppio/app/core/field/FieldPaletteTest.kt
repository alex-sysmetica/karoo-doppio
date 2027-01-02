package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.colour.BLACK
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.colour.WHITE
import com.alex.karoo.doppio.app.core.field.colour.ZoneChipColours
import com.alex.karoo.doppio.app.core.field.colour.argb
import com.alex.karoo.doppio.app.core.field.colour.contrast
import com.alex.karoo.doppio.app.core.field.colour.mix
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import java.lang.reflect.Modifier
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colour of every role, as hex, written by hand: both themes, both Highlights, the three ways
 * to colour zones, both Zone tints. The recorded colours are in [PlanHexTest]; they know no Zone
 * tint Always colour, no other number of zones than 5 and 7, and no colour that is not offered.
 */
class FieldPaletteTest {
    private fun palette(
        theme: Theme,
        colour: ColourId = ColourIds.KAROO,
        highlight: Highlight = Highlight.MAIN,
        zones: ZoneColours = ZoneColours.SHADES,
        tint: ZoneTint = ZoneTint.ALWAYS_COLOUR,
        tone: MainTone = MainTone.DEFAULT,
        lastZones: Boolean = true,
        ground: Ground = Ground.PAGE,
    ) = FieldPalette.of(
        PaletteSpec(theme, colour, highlight, zones, tint, tone, lastZones, ground),
        ColourTableGen,
        FieldTokensGen,
    )

    private fun FieldPalette.hex(role: ColourRole): String = hexOf(fill(role))

    /** The fill, the rim and the ink of every zone of [of], "fill rim ink" per zone. */
    private fun FieldPalette.zones(of: Int, kind: ZoneKind = ZoneKind.HR): List<String> =
        (1..of).map { n ->
            listOf(
                ColourRole.ZoneFill(n, of, kind),
                ColourRole.ZoneRim(n, of, kind),
                ColourRole.ZoneInk(n, of, kind),
            ).joinToString(" ") { hex(it) }
        }

    // The roles that are no zone's.

    private val plain = listOf(
        ColourRole.Text,
        ColourRole.MainIcon,
        ColourRole.SingleIcon,
        ColourRole.IdleIcon,
        ColourRole.Secondary,
        ColourRole.Cell,
        ColourRole.DialTrack,
        ColourRole.UnsetInk,
    )

    private fun plainHex(palette: FieldPalette) = plain.associateWith { palette.hex(it) }

    /**
     * Main name and icon: under Highlight Secondary, Muted gives a pair's name and main icons the
     * grey Highlight Main gives the second value; the digits keep the text colour. Default and
     * Highlight Main change nothing.
     */
    @Test
    fun mainNameAndIconGreysThePairsNameAndMainIconsUnderSecondary() {
        for (theme in Theme.entries) {
            val grey = palette(theme).hex(ColourRole.Secondary)
            val default = palette(theme, highlight = Highlight.SECONDARY)
            val muted = palette(theme, highlight = Highlight.SECONDARY, tone = MainTone.MUTED)
            val text = default.hex(ColourRole.Text)
            assertEquals(text, default.hex(ColourRole.Name))
            assertEquals(text, default.hex(ColourRole.MainIcon))
            assertEquals(grey, muted.hex(ColourRole.Name))
            assertEquals(grey, muted.hex(ColourRole.MainIcon))
            assertEquals(text, muted.hex(ColourRole.Text))
            val rest = plainHex(default) - ColourRole.MainIcon
            assertEquals(rest, plainHex(muted) - ColourRole.MainIcon)
            val main = palette(theme)
            val mainMuted = palette(theme, tone = MainTone.MUTED)
            assertEquals(plainHex(main), plainHex(mainMuted))
            assertEquals(main.hex(ColourRole.Text), mainMuted.hex(ColourRole.Name))
        }
    }

    @Test
    fun highlightMainPutsTheColourOnTheMainIcons() {
        assertEquals(
            mapOf(
                ColourRole.Text to "#000000",
                ColourRole.MainIcon to "#129A5E",
                ColourRole.SingleIcon to "#129A5E",
                ColourRole.IdleIcon to "#000000",
                ColourRole.Secondary to "#757575",
                ColourRole.Cell to "#FFFFFF",
                ColourRole.DialTrack to "#E0E0E0",
                ColourRole.UnsetInk to "#757575",
            ),
            plainHex(palette(Theme.LIGHT)),
        )
        assertEquals(
            mapOf(
                ColourRole.Text to "#FFFFFF",
                ColourRole.MainIcon to "#32E09A",
                ColourRole.SingleIcon to "#32E09A",
                ColourRole.IdleIcon to "#FFFFFF",
                ColourRole.Secondary to "#B0B0B0",
                ColourRole.Cell to "#000000",
                ColourRole.DialTrack to "#383838",
                ColourRole.UnsetInk to "#B0B0B0",
            ),
            plainHex(palette(Theme.DARK)),
        )
    }

    /**
     * In the dark theme the grey reads through sunglasses, and still stands apart from the white
     * main value (KE-195).
     */
    @Test
    fun theDarkGreyIsBrightButNotWhite() {
        val grey = argb(FieldTokensGen.colors.dark.secondary)
        assertEquals(9.68, contrast(grey, argb(FieldTokensGen.colors.dark.cell)), 0.01)
        assertEquals(2.17, contrast(grey, argb(FieldTokensGen.colors.dark.text)), 0.01)
        assertEquals(argb(ColourTableGen.byId(ColourIds.MOKA_POT)!!.dark), grey)
    }

    /**
     * In the light theme it has the 4.5:1 that a text needs, and stands as far from the black main
     * icons of Noir (KE-234).
     */
    @Test
    fun theLightGreyReadsButIsNotBlack() {
        val grey = argb(FieldTokensGen.colors.light.secondary)
        assertEquals(4.61, contrast(grey, argb(FieldTokensGen.colors.light.cell)), 0.01)
        assertEquals(4.56, contrast(grey, argb(FieldTokensGen.colors.light.text)), 0.01)
        assertEquals(argb(ColourTableGen.byId(ColourIds.MOKA_POT)!!.light), grey)
    }

    // In a drawer of the ride page (KE-230).

    /**
     * Dark in both themes: by day a field has the colours of the night there. The grey alone has the
     * hue of the drawer. It reads there nearly as well as the night's on black, 9.7:1, and is still
     * a grey beside the white value. What is behind the field is the drawer's ground (KE-214).
     */
    @Test
    fun inADrawerAFieldHasTheColoursOfTheDarkTheme() {
        val greys = mapOf(Drawer.CLIMB to "#BFCAD2", Drawer.LAP to "#CDC1D3")
        for (colour in ColourTableGen.rows) for (highlight in Highlight.entries) {
            val dark = plainHex(palette(Theme.DARK, colour.id, highlight))
            for (theme in Theme.entries) for (ground in Ground.entries) {
                val drawer = ground.drawer ?: continue
                val drawn = palette(theme, colour.id, highlight, ground = ground)
                val grey = greys.getValue(drawer)
                val expected = dark.mapValues { (role, hex) ->
                    val isGrey = role == ColourRole.UnsetInk ||
                        role == ColourRole.Secondary && highlight == Highlight.MAIN
                    when {
                        isGrey -> grey
                        role == ColourRole.Cell -> drawer.ground
                        else -> hex
                    }
                }
                assertEquals("$theme $ground", expected, plainHex(drawn))
                assertEquals(9.1, contrast(argb(grey), argb(drawer.ground)), 0.3)
                assertEquals(1.7, contrast(argb(grey), argb(drawn.hex(ColourRole.Text))), 0.05)
                // Between the cards of a Trio stands the line the Karoo has round its own fields.
                assertEquals(drawer.line, drawn.hex(ColourRole.CardEdge))
            }
        }
    }

    /**
     * All that has no zone reads on the blue of the climb drawer and on the purple of the lap's.
     */
    @Test
    fun everyColourReadsInTheDrawers() {
        val roles = plain - ColourRole.Cell - ColourRole.DialTrack
        for (colour in ColourTableGen.rows) for (highlight in Highlight.entries) {
            for (role in roles) for (drawer in Drawer.entries) {
                val palette =
                    palette(Theme.LIGHT, colour.id, highlight, ground = Ground.of(drawer, true))
                val reads = contrast(argb(palette.hex(role)), argb(drawer.ground))
                assertTrue("${colour.id} $role $reads", reads >= 3.6)
            }
        }
    }

    /**
     * What is dimmed on black would sink into a drawer's ground. So a zone still to come stands out
     * from the ground, the rest of the rider's own zone from both, and the zone itself from all.
     */
    @Test
    fun theZonesStandOutInTheDrawersAsTheyDoOnBlack() {
        val at = ZoneColours.entries - ZoneColours.KAROO
        for (colour in ColourTableGen.rows) for (drawer in Drawer.entries) for (mode in at) {
            val drawn = palette(
                Theme.LIGHT, colour.id, zones = mode, ground = Ground.of(drawer, sure = true),
            )
            val ground = argb(drawer.ground)
            val off = argb(drawn.hex(ColourRole.ZoneOff))
            assertTrue(contrast(off, ground) >= 1.65)
            for (of in listOf(5, 7)) for (n in 1..of) {
                fun hex(role: ColourRole) = argb(drawn.hex(role))
                val fill = hex(ColourRole.ZoneFill(n, of, ZoneKind.HR))
                val rest = hex(ColourRole.ZoneRest(n, of, ZoneKind.HR))
                val main = hex(ColourRole.ZoneMain(n, of, ZoneKind.HR))
                val name = "${colour.id.value} $drawer $mode $n/$of"
                assertTrue("$name fill", brighter(fill, off) >= 1.45)
                assertTrue("$name rest", brighter(rest, off) >= 1.1)
                assertTrue("$name both", brighter(fill, rest) >= 1.25)
                assertTrue("$name ground", contrast(rest, ground) >= 1.9)
                assertTrue("$name main", contrast(main, ground) >= 2.5)
            }
        }
    }

    /** The empty parts have the hue of the drawer: a plain grey would look brown there. */
    @Test
    fun aZoneStillToComeHasTheHueOfTheDrawer() {
        fun off(drawer: Drawer) =
            palette(Theme.LIGHT, ground = Ground.of(drawer, sure = true)).hex(ColourRole.ZoneOff)
        assertEquals("#354E62", off(Drawer.CLIMB))
        assertEquals("#563A63", off(Drawer.LAP))
    }

    /** By how much [a] is brighter than [b]: under 1 where it is darker. */
    private fun brighter(a: Int, b: Int): Double =
        if (contrast(a, BLACK) >= contrast(b, BLACK)) contrast(a, b) else 1 / contrast(a, b)

    /**
     * Where nobody can say what is behind it, the field brings a ground, and its text reads on it
     * and nowhere is it lost. At night the page is dark as well, so it needs none.
     */
    @Test
    fun aFieldThatMayBeInADrawerBringsItsGroundByDay() {
        fun ground(theme: Theme, ground: Ground) = palette(theme, ground = ground).ground
        assertEquals("#FFFFFF", hexOf(ground(Theme.LIGHT, Ground.EITHER)!!))
        assertEquals("#00294B", hexOf(ground(Theme.LIGHT, Ground.LIKELY_CLIMB_DRAWER)!!))
        assertEquals("#36084D", hexOf(ground(Theme.LIGHT, Ground.LIKELY_LAP_DRAWER)!!))
        assertEquals("#000000", palette(Theme.LIGHT, ground = Ground.EITHER).hex(ColourRole.Text))
        for (theme in Theme.entries) {
            Ground.entries.filter { it.sure }.forEach { assertNull(ground(theme, it)) }
        }
        for (ground in Ground.entries) assertNull(ground(Theme.DARK, ground))
    }

    /**
     * The icon of an average as the name is in the name's colour, and never in that of the main
     * icon beside it: then it is as any second value's. So it is in every colour of the rider.
     */
    @Test
    fun theIconOfAnAverageAsTheNameIsNeverAsTheMainIcon() {
        for (row in ColourTableGen.rows) for (theme in Theme.entries) {
            for (highlight in Highlight.entries) for (tone in MainTone.entries) {
                val palette = palette(theme, row.id, highlight, tone = tone)
                val icon = palette.hex(ColourRole.NameIcon)
                val name = palette.hex(ColourRole.Name)
                val at = "${row.id.value} $theme $highlight $tone"
                if (highlight == Highlight.MAIN && row.id != ColourIds.NOIR) {
                    assertEquals(at, name, icon)
                } else {
                    assertEquals(at, palette.hex(ColourRole.Secondary), icon)
                }
                // Moka pot is the grey of a second value, in every field alike.
                val greys = row.id == ColourIds.MOKA_POT && highlight == Highlight.SECONDARY
                val noir = row.id == ColourIds.NOIR && highlight == Highlight.SECONDARY
                if (greys || noir) continue
                assertTrue(at, icon != palette.hex(ColourRole.MainIcon))
            }
        }
    }

    /** The bell's three colours (KE-167): the same under both Highlights and both tones. */
    @Test
    fun aTapIconKeepsItsColourUnderEverySetting() {
        for (highlight in Highlight.entries) for (tone in MainTone.entries) {
            fun colours(theme: Theme) = TapIconColour.entries.map {
                palette(theme, highlight = highlight, tone = tone).hex(ColourRole.TapIcon(it))
            }
            assertEquals(listOf("#000000", "#757575", "#129A5E"), colours(Theme.LIGHT))
            assertEquals(listOf("#FFFFFF", "#B0B0B0", "#32E09A"), colours(Theme.DARK))
        }
    }

    /** The dot of a recording (KE-216): red in every colour of the rider, and seen on its cell. */
    @Test
    fun theDotOfARecordingIsRedUnderEverySetting() {
        for ((theme, red) in listOf(Theme.LIGHT to "#E0202B", Theme.DARK to "#FF5A55")) {
            for (highlight in Highlight.entries) {
                val palette = palette(theme, highlight = highlight)
                assertEquals(red, palette.hex(ColourRole.RecordDot))
                val clear = contrast(argb(red), argb(palette.hex(ColourRole.Cell)))
                assertTrue("$theme $clear", clear >= 4.5)
            }
        }
    }

    /** The warning triangle (KE-216): yellow with a black line, by day and at night. */
    @Test
    fun aWarningIsYellowAndBlackUnderEverySetting() {
        for (theme in Theme.entries) for (highlight in Highlight.entries) {
            val palette = palette(theme, highlight = highlight)
            val hexes = listOf(ColourRole.Warning, ColourRole.WarningInk).map { palette.hex(it) }
            assertEquals(listOf("#FFC83D", "#000000"), hexes)
        }
    }

    /** The main icons take the text colour, never the grey. A single keeps the colour. */
    @Test
    fun highlightSecondaryPutsTheColourOnTheSecondValue() {
        assertEquals(
            mapOf(
                ColourRole.Text to "#000000",
                ColourRole.MainIcon to "#000000",
                ColourRole.SingleIcon to "#129A5E",
                ColourRole.IdleIcon to "#000000",
                ColourRole.Secondary to "#129A5E",
                ColourRole.Cell to "#FFFFFF",
                ColourRole.DialTrack to "#E0E0E0",
                ColourRole.UnsetInk to "#757575",
            ),
            plainHex(palette(Theme.LIGHT, highlight = Highlight.SECONDARY)),
        )
        assertEquals(
            mapOf(
                ColourRole.Text to "#FFFFFF",
                ColourRole.MainIcon to "#FFFFFF",
                ColourRole.SingleIcon to "#32E09A",
                ColourRole.IdleIcon to "#FFFFFF",
                ColourRole.Secondary to "#32E09A",
                ColourRole.Cell to "#000000",
                ColourRole.DialTrack to "#383838",
                ColourRole.UnsetInk to "#B0B0B0",
            ),
            plainHex(palette(Theme.DARK, highlight = Highlight.SECONDARY)),
        )
    }

    /** Each colour of the table, the grey and the gradient's first stop among them. */
    @Test
    fun everyColourOfTheTableIsDrawn() {
        for (def in ColourTableGen.rows) {
            for (highlight in Highlight.entries) {
                val light = palette(Theme.LIGHT, def.id, highlight)
                val dark = palette(Theme.DARK, def.id, highlight)
                val role =
                    if (highlight == Highlight.MAIN) ColourRole.MainIcon else ColourRole.Secondary
                for (coloured in listOf(role, ColourRole.SingleIcon)) {
                    assertEquals(def.id.value, def.light, light.hex(coloured))
                    assertEquals(def.id.value, def.dark, dark.hex(coloured))
                }
            }
        }
    }

    /** The sign of a Trio (KE-201) has the rider's colour in every style. */
    @Test
    fun aSignIsTheRidersColourAndItsNameCanBeRead() {
        for (def in ColourTableGen.rows) for (theme in Theme.entries) {
            val palettes = Highlight.entries.flatMap { highlight ->
                MainTone.entries.map { palette(theme, def.id, highlight, tone = it) }
            }
            val at = "${def.id.value} $theme"
            val rider = if (theme == Theme.LIGHT) def.light else def.dark
            assertEquals(at, listOf(rider), palettes.map { it.hex(ColourRole.Sign) }.distinct())
            for (palette in palettes) {
                val (sign, rim, ink) =
                    listOf(ColourRole.Sign, ColourRole.SignRim, ColourRole.SignInk)
                        .map { argb(palette.hex(it)) }
                assertTrue("$at ${contrast(sign, ink)}", contrast(sign, ink) >= 4.5)
                assertEquals(at, mix(sign, BLACK, 0.22), rim)
                assertTrue(at, ink == BLACK || ink == WHITE)
            }
        }
    }

    /** The page and the fields round a row in small are greys, not the row's ground (KE-221). */
    @Test
    fun thePageRoundARowInSmallIsGreyInEveryColour() {
        for (theme in Theme.entries) {
            val roles = listOf(ColourRole.PiecePage, ColourRole.PieceField, ColourRole.Cell)
            val seen = ColourTableGen.rows.map { def ->
                roles.map { palette(theme, def.id).hex(it) }
            }.distinct().single()
            val (page, field, cell) = seen.map(::argb)
            for (grey in listOf(page, field)) {
                val parts = (0..2).map { grey shr 8 * it and 0xFF }
                assertEquals("$theme $seen", 1, parts.distinct().size)
            }
            assertEquals("$theme $seen", 3, seen.distinct().size)
            // The row stands out most, then the fields: the page is the ground of both.
            assertTrue("$theme $seen", contrast(page, cell) > contrast(field, cell))
        }
    }

    /**
     * A stored colour this build does not know is read as Karoo, the colour of the hex values
     * above, before it gets here. The palette does the same, so no field fails over a colour.
     */
    @Test
    fun anUnknownColourIsKaroo() {
        val zoneRoles = (1..5).flatMap { n ->
            listOf(
                ColourRole.ZoneFill(n, 5, ZoneKind.HR),
                ColourRole.ZoneRim(n, 5, ZoneKind.HR),
                ColourRole.ZoneInk(n, 5, ZoneKind.HR),
            )
        }
        for (theme in Theme.entries) {
            for (highlight in Highlight.entries) {
                val unknown = palette(theme, ColourId("emerald"), highlight)
                val karoo = palette(theme, ColourIds.KAROO, highlight)
                for (role in plain + zoneRoles) assertEquals(karoo.hex(role), unknown.hex(role))
            }
        }
    }

    // The zones. A line is "fill rim ink".

    private val karooLight = listOf(
        "#BDE3D2 #93B1A4 #000000",
        "#92D1B5 #72A38D #000000",
        "#67BE98 #509477 #000000",
        "#3DAC7B #308660 #000000",
        "#129A5E #0E7849 #FFFFFF",
    )
    private val karooDark = listOf(
        "#1E845B #176747 #000000",
        "#219064 #1A704E #000000",
        "#239D6C #1B7A54 #000000",
        "#26A975 #1E845B #000000",
        "#29B57D #208D62 #FFFFFF",
    )
    private val greyLight = listOf(
        "#919191 #717171 #000000",
        "#8A8A8A #6C6C6C #000000",
        "#838383 #666666 #000000",
        "#7C7C7C #616161 #000000",
        "#757575 #5B5B5B #FFFFFF",
    )

    private val greyDark = listOf(
        "#757575 #5B5B5B #000000",
        "#808080 #646464 #000000",
        "#8A8A8A #6C6C6C #000000",
        "#959595 #747474 #000000",
        "#A0A0A0 #7D7D7D #FFFFFF",
    )

    /** Zone 1 is the step nearest to the page, the top zone the colour or a darker one. */
    @Test
    fun shadesGoFromThePageToTheColour() {
        for (highlight in Highlight.entries) {
            for (kind in ZoneKind.entries) {
                val light = palette(Theme.LIGHT, highlight = highlight)
                val dark = palette(Theme.DARK, highlight = highlight)
                assertEquals(karooLight, light.zones(5, kind))
                assertEquals(karooDark, dark.zones(5, kind))
            }
        }
    }

    private val offered = ColourTableGen.rows.filter { it.offered }.map { it.id }

    /** Zone 1 of every colour on black, its fill as a share of the top zone (KE-206). */
    private val startsOnBlack = mapOf(
        ColourIds.KAROO to "#1E845B",
        ColourIds.NOIR to "#757575",
        ColourIds.MINT to "#048188",
        ColourIds.FOREST to "#617E43",
        ColourIds.BLUEBERRY to "#437AA6",
        ColourIds.COBALT to "#2750AB",
        ColourIds.LAVENDER to "#6F4BAB",
        ColourIds.RASPBERRY to "#AB376D",
        ColourIds.CHERRY to "#AB303A",
        ColourIds.PUMPKIN to "#B55F13",
        ColourIds.HONEY to "#937006",
        ColourIds.DOPPIO to "#9D6A49",
    )

    /**
     * On black zone 1 has 60 percent of the top zone, or as much as its black label needs. The four
     * colours that would need more than 75 have 67: their zones differ, their label is fainter.
     */
    @Test
    fun onBlackEveryColourStartsWhereItsLabelReads() {
        val fainter = setOf(
            ColourIds.COBALT,
            ColourIds.LAVENDER,
            ColourIds.RASPBERRY,
            ColourIds.CHERRY,
        )
        assertEquals(offered.toSet(), startsOnBlack.keys)
        for ((colour, first) in startsOnBlack) {
            val fill = palette(Theme.DARK, colour).hex(ColourRole.ZoneFill(1, 5, ZoneKind.HR))
            assertEquals(colour.value, first, fill)
            val reads = contrast(argb(fill), BLACK)
            assertEquals("$colour $reads", colour !in fainter, reads >= 4.5)
            assertTrue("$colour $reads", reads >= 2.8)
        }
    }

    /** The last zones of a rider with so many: those the Karoo has in red and purple. */
    private val lastZones = mapOf(
        1 to emptySet(),
        2 to setOf(2),
        3 to setOf(3),
        4 to setOf(4),
        5 to setOf(5),
        6 to setOf(5, 6),
        7 to setOf(6, 7),
        9 to setOf(6, 7, 8, 9),
    )

    /**
     * The label is white in the last zones and black in all others, whatever the colours and the
     * page, and reads on every one of them. On Highlight's grey as well.
     */
    @Test
    fun theLabelIsWhiteInTheLastZonesAlone() {
        val tints = offered.map { it to ZoneTint.ALWAYS_COLOUR } +
            (ColourIds.KAROO to ZoneTint.FOLLOW_HIGHLIGHT)
        for ((colour, tint) in tints) for (theme in Theme.entries) {
            for (mode in ZoneColours.entries) for ((of, last) in lastZones) for (n in 1..of) {
                val palette = palette(theme, colour, zones = mode, tint = tint)
                val at = "$colour $tint $theme $mode $n of $of"
                val ink = argb(palette.hex(ColourRole.ZoneInk(n, of, ZoneKind.POWER)))
                assertEquals(at, if (n in last) WHITE else BLACK, ink)
                val reads = contrast(
                    argb(palette.hex(ColourRole.ZoneFill(n, of, ZoneKind.POWER))), ink,
                )
                val least = if (n !in last) 2.8 else if (theme == Theme.LIGHT) 3.1 else 2.6
                assertTrue("$at reads $reads", reads >= least)
            }
        }
    }

    /**
     * Where white does not read on the last zones the whole colour is darker, and by no more than
     * that. Noir on white is a dark grey for its black labels instead.
     */
    @Test
    fun onlyTheColoursTooBrightForWhiteAreDarker() {
        val darker = Theme.entries.associateWith { theme ->
            offered.filter { colour ->
                val row = checkNotNull(ColourTableGen.byId(colour))
                val own = argb(if (theme == Theme.LIGHT) row.light else row.dark)
                val palette = palette(theme, colour)
                val top = argb(palette.hex(ColourRole.ZoneFill(7, 7, ZoneKind.POWER)))
                val hardest = if (theme == Theme.LIGHT) 6 else 7
                val fill = argb(palette.hex(ColourRole.ZoneFill(hardest, 7, ZoneKind.POWER)))
                val least = if (theme == Theme.LIGHT) 3.1 else 2.6
                val spare = contrast(fill, WHITE) - least
                if (top != own && colour != ColourIds.NOIR) {
                    assertTrue("$colour $theme $spare", spare < 0.08)
                }
                top != own
            }
        }
        assertEquals(
            listOf(ColourIds.KAROO, ColourIds.NOIR, ColourIds.HONEY), darker[Theme.LIGHT],
        )
        val bright = setOf(
            ColourIds.COBALT, ColourIds.LAVENDER, ColourIds.RASPBERRY, ColourIds.CHERRY,
        )
        assertEquals(offered.toSet() - bright, darker.getValue(Theme.DARK).toSet())
        // Under One colour the zone with the white label is the colour itself, not a paler shade.
        val one = palette(Theme.LIGHT, ColourIds.HONEY, zones = ZoneColours.ONE).zones(7)
        assertEquals(setOf("#B18E00"), one.map { it.take(7) }.toSet())
        fun ends(theme: Theme) = palette(theme, ColourIds.NOIR).zones(7).map { it.take(7) }
            .let { it.first() to it.last() }
        assertEquals("#B7B7B7" to "#5C5C5C", ends(Theme.LIGHT))
        assertEquals("#757575" to "#9E9E9E", ends(Theme.DARK))
        // A single zone has a black label: nothing makes its colour darker.
        assertEquals("#FFFFFF", palette(Theme.DARK, ColourIds.NOIR).zones(1).single().take(7))
    }

    /**
     * With Colour of numbers on Black every label is, and no colour is darker for it: the top zone
     * is the colour itself. Noir on white is a dark grey all the same, as black reads on it.
     */
    @Test
    fun withoutTheHighlightEveryLabelIsBlackAndNoColourIsDarker() {
        for (colour in offered) for (theme in Theme.entries) for (mode in ZoneColours.entries) {
            val palette = palette(theme, colour, zones = mode, lastZones = false)
            for (of in listOf(1, 3, 5, 7)) for (n in 1..of) {
                val at = "$colour $theme $mode $n of $of"
                val ink = argb(palette.hex(ColourRole.ZoneInk(n, of, ZoneKind.POWER)))
                assertEquals(at, BLACK, ink)
                val fill = argb(palette.hex(ColourRole.ZoneFill(n, of, ZoneKind.POWER)))
                assertTrue(at, contrast(fill, ink) >= 2.8)
            }
            if (mode == ZoneColours.KAROO) continue
            val row = checkNotNull(ColourTableGen.byId(colour))
            val noir = colour == ColourIds.NOIR && theme == Theme.LIGHT
            val own = if (noir) "#5C5C5C" else if (theme == Theme.LIGHT) row.light else row.dark
            val top = palette.hex(ColourRole.ZoneFill(7, 7, ZoneKind.POWER))
            assertEquals("$colour $theme $mode", argb(own), argb(top))
        }
    }

    /** Follow highlight: the second value's colour, so grey under Highlight Main only. */
    @Test
    fun theZoneTintSaysWhatTheZonesStartFrom() {
        fun zones(theme: Theme, highlight: Highlight, tint: ZoneTint, mode: ZoneColours) =
            palette(theme, highlight = highlight, zones = mode, tint = tint).zones(5)

        fun one(last: String) = List(4) { last.replace("#FFFFFF", "#000000") } + last

        val follow = ZoneTint.FOLLOW_HIGHLIGHT
        val shades = ZoneColours.SHADES
        assertEquals(greyLight, zones(Theme.LIGHT, Highlight.MAIN, follow, shades))
        assertEquals(greyDark, zones(Theme.DARK, Highlight.MAIN, follow, shades))
        assertEquals(karooLight, zones(Theme.LIGHT, Highlight.SECONDARY, follow, shades))
        assertEquals(karooDark, zones(Theme.DARK, Highlight.SECONDARY, follow, shades))

        val one = ZoneColours.ONE
        for (theme in Theme.entries) {
            val light = theme == Theme.LIGHT
            val colour = if (light) karooLight.last() else karooDark.last()
            val grey = if (light) greyLight.last() else greyDark.last()
            assertEquals(one(grey), zones(theme, Highlight.MAIN, follow, one))
            assertEquals(one(colour), zones(theme, Highlight.SECONDARY, follow, one))
            for (highlight in Highlight.entries) {
                val always = zones(theme, highlight, ZoneTint.ALWAYS_COLOUR, one)
                assertEquals(one(colour), always)
            }
        }
    }

    private val karooZones = listOf(
        "#60EEB2 #4BBA8B #000000",
        "#00B988 #00906A #000000",
        "#FFF500 #C7BF00 #000000",
        "#FB8C65 #C46D4F #000000",
        "#FE581F #C64518 #000000",
        "#D60404 #A70303 #FFFFFF",
        "#B700A2 #8F007E #FFFFFF",
    )

    /** Which of the seven a rider sees, by the number of zones. */
    private val karooPlaces = mapOf(
        1 to listOf(2),
        2 to listOf(1, 5),
        3 to listOf(1, 2, 5),
        4 to listOf(1, 2, 3, 5),
        5 to listOf(0, 1, 2, 3, 5),
        6 to listOf(0, 1, 2, 3, 5, 6),
        7 to listOf(0, 1, 2, 3, 4, 5, 6),
    )

    /** The Karoo's colours: the same in both themes, whatever the colour, Highlight and tint. */
    @Test
    fun karooTakesTheKaroosZoneColours() {
        for (theme in Theme.entries) {
            for (highlight in Highlight.entries) {
                for (tint in ZoneTint.entries) {
                    val palette =
                        palette(theme, ColourIds.CHERRY, highlight, ZoneColours.KAROO, tint)
                    for ((of, places) in karooPlaces) {
                        for (kind in ZoneKind.entries) {
                            assertEquals(places.map { karooZones[it] }, palette.zones(of, kind))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun moreThanSevenZonesRepeatTheKaroosLastColour() {
        val palette = palette(Theme.LIGHT, zones = ZoneColours.KAROO)
        assertEquals(karooZones + karooZones[6] + karooZones[6], palette.zones(9))
        val shades = palette(Theme.LIGHT).zones(9)
        assertEquals("#A6CFBD #81A193 #000000", shades[1])
        assertEquals("#0F7E4D #0C623C #FFFFFF", shades[8])
    }

    /** One zone: the shade mixes by nothing and no label is white, so it is the colour. */
    @Test
    fun oneZoneIsTheColourItself() {
        val follow = ZoneTint.FOLLOW_HIGHLIGHT
        assertEquals(listOf("#129A5E #0E7849 #000000"), palette(Theme.LIGHT).zones(1))
        assertEquals(listOf("#32E09A #27AF78 #000000"), palette(Theme.DARK).zones(1))
        assertEquals(listOf("#757575 #5B5B5B #000000"), palette(Theme.LIGHT, tint = follow).zones(1))
        assertEquals(listOf("#B0B0B0 #898989 #000000"), palette(Theme.DARK, tint = follow).zones(1))
    }

    /** No live zone is out of range, but a colour must never be what fails a frame. */
    @Test
    fun aZoneOutOfRangeTakesTheNearestColour() {
        for (mode in ZoneColours.entries) {
            val palette = palette(Theme.LIGHT, zones = mode)
            fun fill(n: Int, of: Int) = palette.hex(ColourRole.ZoneFill(n, of, ZoneKind.HR))
            assertEquals(fill(1, 5), fill(0, 5))
            assertEquals(fill(5, 5), fill(9, 5))
            assertEquals(if (mode == ZoneColours.KAROO) "#60EEB2" else "#129A5E", fill(1, 0))
        }
    }

    // The zone bar (KE-206).

    /** What is still to come of each of [of] zones. */
    private fun FieldPalette.rests(of: Int = 5): List<String> =
        (1..of).map { hex(ColourRole.ZoneRest(it, of, ZoneKind.HR)) }

    @Test
    fun theRestOfTheRidersZoneIsItsColourDimmed() {
        val follow = ZoneTint.FOLLOW_HIGHLIGHT
        val light = mapOf(
            palette(Theme.LIGHT) to listOf("#F2F9F6", "#CBE9DB", "#BEE3D3", "#90D0B4", "#5BB990"),
            palette(Theme.LIGHT, ColourIds.NOIR) to
                listOf("#E6E6E6", "#CBCBCB", "#B1B1B1", "#969696", "#7D7D7D"),
            palette(Theme.LIGHT, ColourIds.COBALT) to
                listOf("#E5EDF9", "#CCDCF4", "#98B8E9", "#6697DE", "#3B78D5"),
            palette(Theme.LIGHT, tint = follow) to
                listOf("#B9B9B9", "#B1B1B1", "#A9A9A9", "#A1A1A1", "#8B8B8B"),
        )
        val dark = mapOf(
            palette(Theme.DARK) to listOf("#196C4B", "#186B4A", "#1B7752", "#1D8059", "#239A6A"),
            palette(Theme.DARK, ColourIds.NOIR) to
                listOf("#606060", "#5E5E5E", "#676767", "#707070", "#868686"),
            palette(Theme.DARK, ColourIds.COBALT) to
                listOf("#1F4089", "#244A9D", "#2751AD", "#2C5BC2", "#2B59BD"),
            palette(Theme.DARK, tint = follow) to
                listOf("#606060", "#5F5F5F", "#686868", "#717171", "#888888"),
        )
        for ((palette, rests) in light + dark) assertEquals(rests, palette.rests())
    }

    /** A colour on its way in or out is the same colour, as far as it is there. */
    @Test
    fun aFadedRoleHasLessOfTheSameColour() {
        for (theme in Theme.entries) {
            val palette = palette(theme, ColourIds.COBALT)
            val rest = ColourRole.ZoneRest(2, 5, ZoneKind.HR)
            val whole = (palette.fill(rest) as Fill.Solid).argb
            val half = (palette.fill(ColourRole.Faded(rest, 50)) as Fill.Solid).argb
            assertEquals(0xFF, whole ushr 24)
            assertEquals(0x7F, half ushr 24)
            assertEquals(whole and 0xFFFFFF, half and 0xFFFFFF)
        }
    }

    /** The empty zones and the line of the average are grey, whatever the rider picks. */
    @Test
    fun theEmptyZonesAndTheAverageAreGreyUnderEverySetting() {
        for (colour in offered) for (highlight in Highlight.entries) {
            for (mode in ZoneColours.entries) for (tint in ZoneTint.entries) {
                val light = palette(Theme.LIGHT, colour, highlight, mode, tint)
                val dark = palette(Theme.DARK, colour, highlight, mode, tint)
                assertEquals("#D2D2D2", light.hex(ColourRole.ZoneOff))
                assertEquals("#3D3D3D", dark.hex(ColourRole.ZoneOff))
                assertEquals("#757575", light.hex(ColourRole.ZoneAverage))
                assertEquals("#B0B0B0", dark.hex(ColourRole.ZoneAverage))
            }
        }
    }

    /**
     * In every colour the fill and the rest of a zone can be told apart, the number reads on both
     * and the rest is no part of the page. A white number on white is the least of it, then the
     * dark colours on black, whose number is faint on the fill already.
     */
    @Test
    fun theNumberReadsOnTheRestAndTheRestIsNotTheFill() {
        val tints = offered.map { it to ZoneTint.ALWAYS_COLOUR } +
            (ColourIds.KAROO to ZoneTint.FOLLOW_HIGHLIGHT)
        val ways = Theme.entries.flatMap { theme -> ZoneColours.entries.map { theme to it } }
        for ((colour, tint) in tints) for ((theme, mode) in ways) {
            val palette = palette(theme, colour, zones = mode, tint = tint)
            val page = if (theme == Theme.LIGHT) WHITE else BLACK
            for (of in 3..7) for (n in 1..of) {
                val (fill, rest, ink) = listOf(
                    ColourRole.ZoneFill(n, of, ZoneKind.HR),
                    ColourRole.ZoneRest(n, of, ZoneKind.HR),
                    ColourRole.ZoneInk(n, of, ZoneKind.HR),
                ).map { argb(palette.hex(it)) }
                val at = "$colour $tint $theme $mode $n of $of"
                val apart = contrast(fill, rest)
                assertTrue("$at apart $apart", apart >= if (page == WHITE) 1.1 else 1.3)
                val reads = contrast(ink, rest)
                // A white number on white is the faintest: the rest there is paler than the fill.
                val least = if (page == BLACK) 2.1 else if (ink == WHITE) 2.0 else 3.0
                assertTrue("$at reads $reads", reads >= least)
                assertTrue("$at page", contrast(rest, page) >= if (page == WHITE) 1.03 else 2.1)
            }
        }
    }

    // The arithmetic.

    /**
     * A palette keeps the last shades it searched for: what it was asked before never shows in the
     * next answer, for any zone of any number of zones (KE-224).
     */
    @Test
    fun aPaletteThatWasUsedAnswersAsANewOne() {
        val zones = (1..12).flatMap { of -> (1..of).map { it to of } }
        fun roles(n: Int, of: Int) = listOf(
            ColourRole.ZoneRest(n, of, ZoneKind.HR), ColourRole.ZoneFill(n, of, ZoneKind.HR),
        )
        for (theme in Theme.entries) for (mode in ZoneColours.entries) {
            for (last in listOf(true, false)) for (colour in listOf("karoo", "cobalt", "noir")) {
                fun new() = palette(theme, ColourId(colour), zones = mode, lastZones = last)
                val used = new()
                for ((n, of) in zones + zones.shuffled(Random(7))) for (role in roles(n, of)) {
                    repeat(2) { assertEquals("$theme $role", new().hex(role), used.hex(role)) }
                }
            }
        }
    }

    @Test
    fun coloursAreMixedChannelByChannel() {
        assertEquals(argb("#804000"), mix(argb("#FF8000"), BLACK, 0.5))
        assertEquals(argb("#12AB34"), mix(argb("#12AB34"), WHITE, 0.0))
        assertEquals(WHITE, mix(argb("#12AB34"), WHITE, 1.0))
        assertEquals(21.0, contrast(WHITE, BLACK), 1e-9)
        assertEquals(contrast(WHITE, argb("#129A5E")), contrast(argb("#129A5E"), WHITE), 0.0)
        assertEquals(3.69, contrast(WHITE, argb("#858585")), 0.01)
    }

    /** A palette goes from one thread to another inside a frame, with its zone colours. */
    @Test
    fun aPaletteIsImmutableAndMadeByOfOnly() {
        for (type in listOf(FieldPalette::class.java, ZoneChipColours::class.java)) {
            val instance = type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
            assertTrue(instance.isNotEmpty())
            assertTrue(instance.all { Modifier.isFinal(it.modifiers) })
        }
        val open = FieldPalette::class.java.declaredConstructors.filter { !it.isSynthetic }
        assertTrue(open.all { Modifier.isPrivate(it.modifiers) })
    }
}

/** A fill as the recording writes a colour: "#RRGGBB" in upper case, for an opaque one. */
internal fun hexOf(fill: Fill): String = when (fill) {
    is Fill.Solid -> {
        val hex = "%08X".format(fill.argb)
        "#" + if (hex.startsWith("FF")) hex.drop(2) else hex
    }
}
