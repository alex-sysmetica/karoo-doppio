package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.LinkButton
import com.alex.karoo.doppio.ui.LinkLook
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.engine.EngineDims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `field` against the fixture in every exported state and five languages (the `filled` Blends 1
 * to 4 among them), its walk over the real screen, and what no fixture line holds: the row icons,
 * the field's scale on the panel, the tape's angle, Clear and a Blend whose value this build does
 * not know.
 */
class FieldScreenTest {
    private val en = Lang("en")

    /**
     * Blend 1 in five states and five languages, `fields_en` in four, and the `filled` Blends 1
     * to 4 in five: a state or a Blend lost from every language fails here too.
     */
    @Test
    fun everyLineOfFieldIsTheScreen() {
        assertEquals(FIELD_LINES, HomeFieldChecks.parity(ScreenId.FIELD, FieldScreen))
    }

    @Test
    fun theFieldStandsOnThePanelAtTheKaroosOwnSize() {
        val panel = build("field-1__filled").at("ex") as Panel
        val field = panel.inner as Field
        assertEquals("ex.inner", field.id.id)
        assertEquals(1.0, field.scale, 0.0)
        assertEquals(0.0, field.rotationDeg, 0.0)
        assertFalse(field.shadow)
        val w = PreviewCell.W.toDouble()
        val h = PreviewCell.H.toDouble()
        val centred = RectPx(
            panel.rect.x + (panel.rect.w - w) / 2, panel.rect.y + (panel.rect.h - h) / 2, w, h,
        )
        assertEquals(centred, field.rect)
    }

    @Test
    fun theRowsCarryTheirIcons() {
        val frame = build("field-1__filled")
        assertEquals(RowSlots.HOUSE_BLEND.ref(), (frame.at("rBlend") as Row).icon)
        assertEquals(RowSlots.MAIN_VALUE.ref(), (frame.at("rMain") as Row).icon)
        assertEquals(RowSlots.SECOND_VALUE.ref(), (frame.at("rSec") as Row).icon)
        assertEquals(RowSlots.ON_TAP.ref(), (frame.at("rTap") as Row).icon)
    }

    /** The rows open the house blends and the two pickers of this Blend. */
    @Test
    fun theRowsOpenThePickersOfTheBlend() {
        val line = ScreenFixtures.line(en, "field-3__filled")
        val ctx = line.ctx()
        val gone = FieldScreen.build(ctx).stops.associate { it.id.id to it.press(ctx)?.go }
        val slot = Slot(3)
        assertEquals(Route(ScreenId.BLENDS, slot = slot), gone["rBlend"])
        assertEquals(Route(ScreenId.PICK_VALUE, slot, PickRole.MAIN), gone["rMain"])
        assertEquals(Route(ScreenId.PICK_VALUE, slot, PickRole.SECOND), gone["rSec"])
    }

    /**
     * Clear empties the Blend, stays and says so. Built again, the page has no Clear, starts on
     * House blend and is [EMPTY_H] high.
     */
    @Test
    fun clearEmptiesTheBlendAndGoesAway() {
        val line = ScreenFixtures.line(en, "field-1__filled")
        val editor = FakeEditor(line.ui)
        val ctx = line.ctx(editor)
        val before = FieldScreen.build(ctx)
        assertEquals(FILLED_H, before.contentHeight)
        val clear = before.stops.single { it.id == StopId("clear") }
        assertEquals(PillWord.CLEAR, clear.pill)
        val outcome = clear.press(ctx)
        assertEquals(Said(StringIds.SAID_CLEARED), outcome?.say)
        assertNull(outcome?.go)
        assertEquals(FieldConfig(), editor.ui.fields.first())
        assertEquals(line.ui.fields.drop(1), editor.ui.fields.drop(1))
        val after = FieldScreen.build(line.ctx(editor))
        assertFalse(after.elements.any { it is Link })
        assertEquals(StopId("rBlend"), after.start)
        assertEquals(EMPTY_H, after.contentHeight)
    }

    /**
     * A Blend that holds a value this build does not know is an empty cup here too: the panel
     * shows the empty cup and both value rows say Empty. Clear stays while a main is stored, so
     * the rider can empty it; the record stays until then.
     */
    @Test
    fun aBlendWithAnUnknownValueIsAnEmptyCupThatClearEmpties() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val unknown = FieldConfig(ValueId("NOT_IN_THIS_BUILD"), ValueId("AVERAGE_SPEED"))
        val editor = FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, unknown))
        val frame = FieldScreen.build(line.ctx(editor))
        val panel = frame.at("ex") as Panel
        assertNull((panel.inner as Field).shot.content)
        assertEquals("Example field: an empty cup", panel.spoken?.label)
        assertEquals(listOf("Pour a ready pair"), (frame.at("rBlend") as Row).sub)
        assertEquals(listOf("Empty"), (frame.at("rMain") as Row).sub)
        assertEquals(listOf("Empty"), (frame.at("rSec") as Row).sub)
        assertTrue(frame.elements.any { it.id.id == "clear" })
        assertEquals(StopId("rBlend"), frame.start)
        assertEquals(FILLED_H, frame.contentHeight)
        assertEquals(unknown, editor.ui.fields.first())
        val ctx = line.ctx(editor)
        frame.stops.single { it.id == StopId("clear") }.press(ctx)
        assertEquals(FieldConfig(), editor.ui.fields.first())
    }

    /**
     * The title bar is an app text, `BLEND {0}` in the app language, not the ride tile's name in
     * the field-names language; the value names follow Field names in English. No line holds a
     * filled Blend in that state, so the widths here are a stand-in: ten px a character.
     */
    @Test
    fun theTitleIsAnAppTextAndTheValueNamesFollowFieldNamesInEnglish() {
        val line = ScreenFixtures.line(Lang("ja"), "field-1__fields_en")
        val pair = FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED"))
        val ctx = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, pair)))
        val frame = FieldScreen.build(HomeFieldChecks.measuredByLength(ctx))
        assertEquals("ブレンド1", (frame.at("bar") as TitleBar).text)
        // The precondition: here the ride tile's name differs, so the bar tells ctx.t from it.
        assertEquals("BLEND 1", ctx.names.blend(1))
        assertEquals(listOf("メインの値"), (frame.at("rMain") as Row).title)
        assertEquals(listOf("Speed"), (frame.at("rMain") as Row).sub)
        assertEquals(listOf("Avg speed"), (frame.at("rSec") as Row).sub)
    }

    /** The walk `past_the_end` stays on One field: replayed over the real screen. */
    @Test
    fun theWalkPastTheEndPassesOverTheRealScreen() {
        assertEquals(5, HomeFieldChecks.replay("past_the_end"))
    }

    /**
     * The tape stays centred on More actions when the row grows: 31 px under its top on a row of
     * 103, half of what the row grows more. At 60 px a character More actions takes two title
     * lines and no second line: 143 high, the tape 51 px under its top.
     */
    @Test
    fun theTapeStaysCentredOnATallerMoreActionsRow() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val downs = listOf(10.0, 60.0).map { px ->
            val frame = FieldScreen.build(HomeFieldChecks.measuredByLength(line.ctx(), px))
            val row = frame.at("rMore")
            row.rect.h to frame.at("tape").rect.y - row.rect.y
        }
        assertEquals(TAPE_DOWNS, downs)
    }

    /** On tap is a live row: the choice stored as its line, and ● opens the picker (KE-38). */
    @Test
    fun onTapIsALiveRowThatOpensItsPicker() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) }
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor))
        val frame = FieldScreen.build(ctx)
        val tap = frame.at("rTap") as Row
        assertEquals(RowKind.NAV, tap.kind)
        assertEquals(listOf("On tap"), tap.title)
        assertEquals(listOf("Open Style"), tap.sub)
        assertEquals(RowSlots.ON_TAP.ref(), tap.icon)
        val stop = frame.stops.single { it.id == StopId("rTap") }
        assertEquals(Route(ScreenId.ON_TAP, slot = Slot(1)), stop.press(ctx)?.go)
    }

    /** More actions: greyed, no stop, under the tape that On tap carried until KE-38. */
    @Test
    fun moreActionsIsGreyedUnderTheTape() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val frame = FieldScreen.build(HomeFieldChecks.measuredByLength(line.ctx()))
        val more = frame.at("rMore") as Row
        assertEquals(RowKind.STATIC, more.kind)
        assertEquals(listOf("More actions"), more.title)
        assertTrue(more.sub.isEmpty())
        assertEquals(SpokenRole.TEXT, more.spoken?.role)
        assertTrue(frame.stops.none { it.element.id == "rMore" })
        val tap = frame.at("rTap")
        assertTrue(tap.rect.y + tap.rect.h <= more.rect.y)
        val tape = frame.at("tape") as Tape
        assertEquals(-4.0, tape.angleDeg, 0.0)
        assertEquals("COMING IN A LATER UPDATE", tape.text)
        assertTrue(tape.rect.y > more.rect.y && tape.rect.y < more.rect.y + more.rect.h)
    }

    /** Clear empties the Blend, its On tap too: a cleared field takes no tap. */
    @Test
    fun clearAlsoResetsOnTap() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) {
            it.copy(main = ValueId("SPEED"), tap = TapIds.OPEN_BLEND)
        }
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor))
        val clear = FieldScreen.build(ctx).stops.single { it.id == StopId("clear") }
        clear.press(ctx)
        assertEquals(FieldConfig(), editor.ui.fields.first())
    }

    /** Clear: a centred, outlined pill with the bin, as wide as its bin and word (owner). */
    @Test
    fun clearIsACentredPillWithTheBin() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(main = ValueId("SPEED")) }
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor))
        val clear = FieldScreen.build(ctx).at("clear") as Link
        assertEquals(LinkLook.BUTTON, clear.look)
        assertEquals(MarkIds.BIN, clear.mark)
        assertTrue(clear.outline)
        assertEquals("Clear this field", clear.text)
        val textW = ctx.measure.width(clear.text, TextStyle.SUB)
        assertEquals(LinkButton.width(textW), clear.rect.w, 0.0)
        assertEquals(480.0, 2 * clear.rect.x + clear.rect.w, 0.0)
    }

    /** Opened alone by a tap (Open this Blend), the back pill closes Doppio: the exit mark. */
    @Test
    fun aBlendOpenedAloneDrawsTheExitMark() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        fun back(root: Boolean): Pill {
            val ctx = HomeFieldChecks.measuredByLength(line.ctx(root = root))
            return FieldScreen.build(ctx).at("back") as Pill
        }
        assertEquals(MarkIds.EXIT, back(root = true).icon)
        assertEquals(MarkIds.BACK, back(root = false).icon)
    }

    private fun build(id: String): ScreenFrame<BuildCtx> =
        FieldScreen.build(ScreenFixtures.line(en, id).ctx())

    private fun ScreenFrame<BuildCtx>.at(id: String): Element = elements.single { it.id.id == id }

    private companion object {
        /** 5 × 5 for Blend 1, 4 for `fields_en`, 4 × 5 for the `filled` Blends 1 to 4. */
        const val FIELD_LINES = 49

        /** More actions' height and the tape's place under its top, at 10 and 60 px a character. */
        val TAPE_DOWNS = listOf(103.0 to 31.0, 143.0 to 51.0)
    }
}

/**
 * The page's content height: the lowest element's bottom, and the tail under it
 * ([EngineDims.TAIL]). Empty, 807: the panel to 276, 16 px, four rows of 103 (House blend, Main
 * value, Second value, On tap) and More actions. Filled, 883: 16 px and Clear's 60 more.
 */
private const val FILLED_H = 883 + EngineDims.TAIL
private const val EMPTY_H = 807 + EngineDims.TAIL
