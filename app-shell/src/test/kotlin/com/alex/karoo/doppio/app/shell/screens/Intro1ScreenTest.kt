package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldShot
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
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `intro1` against its fixture lines: among them the state `pins`, whose rider's sizes, font, bold
 * and Long names must not reach the two examples.
 */
class Intro1ScreenTest {
    @Test
    fun everyLineOfIntro1EqualsThePage() {
        val lines = ScreenParity.check(ScreenId.INTRO1)
        assertRecordedStates(
            ScreenId.INTRO1,
            "fresh", "arrows_on", "text_on", "header", "pins", "intro_again",
        )
        println("intro1: $lines fixture lines equal")
    }

    /** What no line holds: the mark and tone of Next, and the side of each callout's arrow. */
    @Test
    fun nextIsAnArrowAndEachCalloutPointsAtItsExample() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO1 }
        assertTrue("no line of intro1", lines.isNotEmpty())
        lines.forEach { line ->
            val elements = Intro1Screen.build(line.ctx()).elements.associateBy { it.id.id }
            val next = elements.getValue("next") as Pill
            assertEquals(line.where, MarkIds.NEXT, next.icon)
            assertEquals(line.where, PillTone.ACTION, next.tone)
            assertEquals(line.where, ArrowDir.LEFT, (elements.getValue("ca") as Callout).arrow)
            assertEquals(line.where, ArrowDir.RIGHT, (elements.getValue("cb") as Callout).arrow)
        }
    }

    /**
     * Each callout is as high as its lines need, its sub split in small text beside the arrow, on
     * the middle of its example: at 8 and 20 px a character, so with few lines and with many.
     */
    @Test
    fun eachCalloutIsAsHighAsItsLinesOnTheMiddleOfItsExample() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO1 }
        assertTrue("no line of intro1", lines.isNotEmpty())
        var tall = 0
        lines.forEach { line ->
            listOf(8.0, 20.0).forEach { px ->
                val ctx = HomeFieldChecks.measuredByLength(line.ctx(), px)
                val elements = Intro1Screen.build(ctx).elements.associateBy { it.id.id }
                listOf("ca" to "fa", "cb" to "fb").forEach { (id, example) ->
                    val where = "${line.where} at $px px a character · $id"
                    val callout = elements.getValue(id) as Callout
                    val field = elements.getValue(example).rect
                    assertEquals(where, Heights.callout(callout.sub.size), callout.rect.h, 0.0)
                    val middle = callout.rect.y + callout.rect.h / 2
                    assertEquals(where, field.y + field.h / 2, middle, 1e-9)
                    if (callout.sub.size >= 3) tall++
                }
            }
        }
        assertTrue("no callout of three lines or more", tall > 0)
    }

    /**
     * The screen splits each callout's sub in [Callout.textRoom], the shared room `CalloutView`
     * draws it in: the callout's width less the arrow's advance and the gap (KE-37), at the
     * recorded widths and at 8 and 20 px a character. The callouts sit on whole px, so the view,
     * the rect rounded edge by edge, has the same room.
     */
    @Test
    fun eachCalloutsSubBreaksInTheSharedRoomOnWholePx() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO1 }
        assertTrue("no line of intro1", lines.isNotEmpty())
        lines.forEach { line ->
            val recorded = line.ctx()
            listOf(
                "recorded" to recorded,
                "8 px a character" to HomeFieldChecks.measuredByLength(recorded, 8.0),
                "20 px a character" to HomeFieldChecks.measuredByLength(recorded, 20.0),
            ).forEach { (measured, ctx) ->
                val elements = Intro1Screen.build(ctx).elements.associateBy { it.id.id }
                listOf(
                    "ca" to StringIds.INTRO1_BASELINE_SUB,
                    "cb" to StringIds.INTRO1_HEADER_SUB,
                ).forEach { (id, sub) ->
                    val where = "${line.where} at $measured · $id"
                    val callout = elements.getValue(id) as Callout
                    val rect = callout.rect
                    assertEquals("$where: whole x", Math.rint(rect.x), rect.x, 0.0)
                    assertEquals("$where: whole width", Math.rint(rect.w), rect.w, 0.0)
                    val room = Callout.textRoom(rect.w)
                    val split = Lines.split(ctx.t[sub], TextStyle.SMALL, room, ctx.measure)
                    assertEquals(where, split, callout.sub)
                }
            }
        }
    }

    /**
     * The examples are a new rider's fields: with every setting changed, only Highlight and the
     * colour follow the rider, and the rest draws as on the page of a new rider.
     */
    @Test
    fun theExamplesDrawANewRidersFieldInTheRidersHighlightAndColour() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO1 }
        assertTrue("no line of intro1", lines.isNotEmpty())
        val colours = StyleSettings(highlight = Highlight.SECONDARY, colour = ColourIds.COBALT)
        val changed = StyleSettings(
            layout = Layout.HEADER,
            iconOrder = IconOrder.SECONDARY_FIRST,
            secondarySize = SecondarySize.PLUS_3,
            secondaryFont = SecondaryFont.NARROW,
            secondaryLine = Line.ABOVE,
            longNames = LongNames.WRAP,
            mainSize = MainSize.SAME,
            colour = colours.colour,
            highlight = colours.highlight,
            zoneColours = ZoneColours.KAROO,
            zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
            zoneMeter = false,
            lapAvgBar = true,
            mainTone = MainTone.DEFAULT,
            mainBold = Bold.PLUS_2,
            secondBold = Bold.PLUS_1,
            headerLapAvgBar = false,
        )
        lines.forEach { line ->
            listOf("fa" to Layout.BASELINE, "fb" to Layout.HEADER).forEach { (id, layout) ->
                fun shot(style: StyleSettings): FieldShot {
                    val state = line.ui.state.copy(kitSeen = true)
                    val ctx = line.ctx(FakeEditor(line.ui.copy(style = style, state = state)))
                    val page = Intro1Screen.build(ctx)
                    return (page.elements.single { it.id.id == id } as Field).shot
                }
                val where = "${line.where} · $id"
                val shot = shot(changed)
                assertEquals(where, layout, shot.style.layout)
                assertEquals(where, 0, shot.style.secondarySize)
                assertEquals(where, MainSize.PER_FIELD, shot.style.mainSize)
                assertEquals(where, Highlight.SECONDARY, shot.palette.highlight)
                assertEquals(where, ColourIds.COBALT, shot.palette.colour)
                assertEquals(where, shot(colours), shot)
            }
        }
    }
}
