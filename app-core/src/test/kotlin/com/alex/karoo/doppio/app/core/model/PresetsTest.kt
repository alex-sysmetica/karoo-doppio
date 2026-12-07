package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A preset writes only its own keys, and the one in effect is the one whose own keys all match. */
class PresetsTest {
    private val presets = PresetTableGen.rows

    /** Every key away from its default, so a key a preset writes shows. */
    private val rider = StyleSettings(
        layout = Layout.HEADER,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = SecondarySize.PLUS_1,
        secondaryFont = SecondaryFont.NARROW,
        secondarySide = Side.RIGHT,
        secondaryLine = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.PER_FIELD,
        colour = ColourId("cherry"),
        highlight = Highlight.SECONDARY,
        zoneColours = ZoneColours.KAROO,
        zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
        zoneMeter = false,
        markPlace = MarkPlace.BOTTOM,
        lapAvgBar = true,
    )

    /** A spread of start styles: the defaults, the rider's, and each preset's own. */
    private val starts = listOf(StyleSettings(), rider) +
        presets.map { Presets.apply(StyleSettings(), it.id) } +
        presets.map { Presets.apply(rider, it.id) }

    /** Its own keys, and the Secondary font it starts. */
    @Test
    fun applyWritesExactlyThePresetsOwnKeys() {
        presets.forEach { p ->
            val own = if (p.layout == Layout.HEADER) {
                rider.copy(
                    layout = p.layout,
                    highlight = p.highlight,
                    secondarySide = p.side,
                    secondaryLine = p.line,
                    secondaryFont = SecondaryFont.NARROW,
                )
            } else {
                rider.copy(
                    layout = p.layout,
                    highlight = p.highlight,
                    iconOrder = p.iconOrder,
                    secondaryFont = SecondaryFont.VALUE,
                )
            }
            assertEquals(p.id.value, own, Presets.apply(rider, p.id))
        }
    }

    /** Icon marks and Lap average bar are Style › Icons' own: no preset writes them. */
    @Test
    fun applyNeverWritesTheIconSettings() {
        presets.forEach { p ->
            starts.forEach { s ->
                val after = Presets.apply(s, p.id)
                assertEquals(s.markPlace, after.markPlace)
                assertEquals(s.lapAvgBar, after.lapAvgBar)
                assertEquals(s.zoneTint, after.zoneTint)
                assertEquals(s.secondarySize, after.secondarySize)
            }
        }
    }

    /**
     * A Header preset starts the second value in the name's narrow face, Baseline's in the main's.
     * The rider may pick the other face: the preset stays in effect.
     */
    @Test
    fun aPresetStartsTheSecondaryFontByItsLayout() {
        presets.forEach { p ->
            val font = if (p.layout == Layout.HEADER) SecondaryFont.NARROW else SecondaryFont.VALUE
            starts.forEach {
                val applied = Presets.apply(it, p.id)
                assertEquals(p.id.value, font, applied.secondaryFont)
                SecondaryFont.entries.forEach { other ->
                    assertEquals(p.id, Presets.match(applied.copy(secondaryFont = other)))
                }
            }
        }
    }

    @Test
    fun aPresetJustAppliedIsTheOneInEffect() {
        presets.forEach { p ->
            starts.forEach { s -> assertEquals(p.id, Presets.match(Presets.apply(s, p.id))) }
        }
    }

    @Test
    fun aChangeOfOneOwnKeyLeavesNoPresetInEffectOrAnother() {
        presets.forEach { p ->
            val applied = Presets.apply(rider, p.id)
            val changed = listOfNotNull(
                applied.copy(highlight = Highlight.entries.first { it != p.highlight }),
                if (p.layout == Layout.HEADER) {
                    applied.copy(secondarySide = Side.entries.first { it != p.side })
                } else {
                    applied.copy(iconOrder = IconOrder.entries.first { it != p.iconOrder })
                },
            )
            changed.forEach { assertTrue(p.id.value, Presets.match(it) != p.id) }
        }
        // Baseline with its icon order turned matches none of the six.
        val turned =
            StyleSettings(highlight = Highlight.MAIN, iconOrder = IconOrder.SECONDARY_FIRST)
        assertNull(Presets.match(turned))
    }

    @Test
    fun theDefaultStyleIsBaseline() {
        assertEquals(PresetIds.BASELINE, Presets.match(StyleSettings()))
    }

    /** Over every value of the own keys, never two presets for one style. */
    @Test
    fun noTwoPresetsMatchOneStyle() {
        Layout.entries.forEach { layout ->
            Highlight.entries.forEach { highlight ->
                IconOrder.entries.forEach { order ->
                    Side.entries.forEach { side ->
                        Line.entries.forEach { line ->
                            SecondaryFont.entries.forEach { font ->
                                val s = StyleSettings(
                                    layout = layout, highlight = highlight, iconOrder = order,
                                    secondarySide = side, secondaryLine = line,
                                    secondaryFont = font,
                                )
                                val matching = presets.filter {
                                    Presets.apply(s, it.id).copy(secondaryFont = font) == s
                                }
                                val ids = matching.map { it.id.value }
                                assertTrue("$s matches $ids", matching.size <= 1)
                                assertEquals(matching.singleOrNull()?.id, Presets.match(s))
                            }
                        }
                    }
                }
            }
        }
    }
}
