package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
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
 * `intro1` against its fixture lines: among them the state `pins`, whose rider's Main size,
 * Secondary size and Long names must not reach the two examples.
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
     * What no line varies: Highlight, Icon order, the side and the line. A rider who changes all
     * four, and has a colour of their own, keeps the examples' pins (Right, the only side since
     * KE-99); Highlight and the colour follow the rider.
     */
    @Test
    fun theExamplesKeepTheirPinsAndTakeHighlightAndColourFromTheRider() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO1 }
        assertTrue("no line of intro1", lines.isNotEmpty())
        lines.forEach { line ->
            val rider = line.ui.copy(
                style = line.ui.style.copy(
                    highlight = Highlight.SECONDARY,
                    iconOrder = IconOrder.SECONDARY_FIRST,
                    secondaryLine = Line.ABOVE,
                    colour = ColourIds.COBALT,
                ),
                state = line.ui.state.copy(kitSeen = true),
            )
            val elements = Intro1Screen.build(line.ctx(FakeEditor(rider))).elements
                .associateBy { it.id.id }
            // Same for all for Baseline; Header is always Per field (KE-105).
            listOf(
                Triple("fa", Layout.BASELINE, MainSize.SAME),
                Triple("fb", Layout.HEADER, MainSize.PER_FIELD),
            ).forEach { (id, layout, size) ->
                val shot = (elements.getValue(id) as Field).shot
                val where = "${line.where} · $id"
                assertEquals(where, layout, shot.style.layout)
                assertEquals(where, Line.BELOW, shot.style.line)
                assertEquals(where, LongNames.SHORTEN, shot.style.longNames)
                assertEquals(where, size, shot.style.mainSize)
                assertEquals(where, Highlight.SECONDARY, shot.palette.highlight)
                assertEquals(where, ColourIds.COBALT, shot.palette.colour)
            }
            val fa = (elements.getValue("fa") as Field).shot
            assertEquals(line.where, IconOrder.MAIN_FIRST, fa.style.iconOrder)
        }
    }
}
