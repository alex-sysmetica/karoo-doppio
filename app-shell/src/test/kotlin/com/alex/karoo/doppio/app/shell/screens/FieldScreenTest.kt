package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.LinkButton
import com.alex.karoo.doppio.ui.LinkLook
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `field` against the fixture in every recorded state and language (the `filled` Blends 1
 * to 4 among them), its walk over the real screen, and what no fixture line holds: the row icons,
 * the field's scale on the panel, the tape's angle, Clear and a Blend whose value this build does
 * not know.
 */
class FieldScreenTest {
    private val en = Lang("en")

    /**
     * Blend 1 in five states and every language, `fields_en` in all but English, and the `filled`
     * Blends 1 to 4 in every language: a state or a Blend lost from all of them fails here too.
     */
    @Test
    fun everyLineOfFieldIsTheScreen() {
        val recorded = ScreenFixtures.lines().count { it.screen == ScreenId.FIELD }
        assertEquals(recorded, HomeFieldChecks.parity(ScreenId.FIELD, FieldScreen))
    }

    @Test
    fun theFieldStandsOnThePanelAtTheKaroosOwnSize() {
        val frame = build("field-1__filled")
        assertTrue(frame.onGrey)
        val panel = frame.at("ex") as Panel
        assertFalse(panel.border)
        // From the title bar to the line over the first row, 2 px high, and from side to side.
        assertEquals(RectPx(0.0, Dims.BAR_H.toDouble(), 480.0, 232.0), panel.rect)
        assertEquals(panel.rect.y + panel.rect.h + 2, frame.at("rBlend").rect.y, 0.0)
        val stage = panel.inner as FieldStage
        assertEquals("ex.inner", stage.id.id)
        assertEquals(panel.rect.copy(h = 196.0), stage.rect)
        assertFalse(panel.shadow)
        assertEquals(1.0, stage.scale, 0.0)
        assertEquals(PreviewCell.KEY, stage.shot.cellKey)
        assertTrue(stage.animated)
    }

    /**
     * A tap anywhere on the panel shows the same field in its next size, and after the last one
     * the first again. The size after the one shown travels along, to be planned ahead (KE-146).
     */
    @Test
    fun aTapOnThePanelStepsThroughTheSizes() {
        val line = ScreenFixtures.line(en, "field-1__filled")
        var view = line.view
        val shown = FieldSizes.keys.map {
            val ctx = line.ctx(view = view)
            val frame = FieldScreen.build(ctx)
            val stage = (frame.at("ex") as Panel).inner as FieldStage
            val target = frame.touch.single()
            assertEquals("ex", target.element.id)
            assertTrue(frame.stops.none { it.element == target.element })
            val outcome = checkNotNull(target.press(ctx))
            view = checkNotNull(outcome.view)
            assertEquals(Outcome(view = view), outcome)
            val next = (FieldScreen.build(line.ctx(view = view)).at("ex") as Panel).inner
            assertEquals((next as FieldStage).shot, stage.next)
            assertEquals(next.shot.copy(cellKey = stage.shot.cellKey), stage.shot)
            stage.shot.cellKey
        }
        assertEquals(FieldSizes.keys, shown)
        assertEquals(FieldSizes.keys.first(), view.example)
    }

    /**
     * The line at the panel's bottom that tells of the tap: one line in every language, clear of
     * the largest field.
     */
    @Test
    fun aLineOnThePanelTellsOfTheTap() {
        for (lang in ScreenFixtures.langs) {
            val frame = FieldScreen.build(ScreenFixtures.line(lang, "field-1__filled").ctx())
            val panel = frame.at("ex").rect
            val hint = frame.at("exHint") as Text
            assertEquals(lang.value, 1, hint.lines.size)
            assertEquals(TextStyle.SMALL, hint.style)
            assertEquals(panel.y + panel.h - 4, hint.rect.y + hint.rect.h, 0.0)
            val stage = checkNotNull((frame.at("ex") as Panel).inner).rect
            val largest = CellTableGen.all.maxOf { it.h * FieldSizes.scaleOf(it.key) }
            assertTrue(hint.rect.y >= stage.y + (stage.h + largest) / 2)
        }
    }

    /**
     * The size lasts as long as the page: it stays while a picker is open over it, and is gone
     * once the rider went back to Fields and opens the Blend again.
     */
    @Test
    fun theSizeIsForgottenOnGoingBackToFields() {
        val line = ScreenFixtures.line(en, "field-1__filled")
        val page = Entry(Route(ScreenId.FIELD, slot = Slot(1)))
        var state = ShellState(listOf(Entry(Route(ScreenId.FIELDS)), page))
        val engine = ShellEngine(Screens)
        fun send(event: ShellEvent) {
            val next = engine.reduce(state, event, { entry, root ->
                val route = entry.route as Route
                HomeFieldChecks.measuredByLength(
                    line.ctx(route = route, view = entry.view, root = root),
                )
            })
            state = next.state
        }
        send(ShellEvent.TapTarget(ElementId("ex")))
        send(ShellEvent.TapTarget(ElementId("ex")))
        assertEquals("474x125", state.stack.last().view.example)
        send(ShellEvent.Tap(StopId("rMain")))
        assertEquals(3, state.stack.size)
        send(ShellEvent.TapBack)
        assertEquals("474x125", state.stack.last().view.example)
        send(ShellEvent.TapBack)
        send(ShellEvent.Tap(StopId("f0")))
        assertEquals(page.route, state.stack.last().route)
        assertNull(state.stack.last().view.example)
    }

    /**
     * A tap on a ride field opens the page at that field's size, also at one a tap never reaches,
     * such as those with the Karoo's Key Button Icons off; the next tap goes on to a larger one.
     * A size the engine does not have is the usual one.
     */
    @Test
    fun thePageOpensAtTheSizeOfTheRideField() {
        val line = ScreenFixtures.line(en, "field-1__filled")
        fun stage(example: String?) = line.ctx(view = line.view.copy(example = example)).let {
            (FieldScreen.build(it).at("ex") as Panel).inner as FieldStage
        }
        for (cell in CellTableGen.all) assertEquals(cell.key, stage(cell.key).shot.cellKey)
        assertEquals(PreviewCell.KEY, stage("1x1").shot.cellKey)
        assertEquals("238x148", FieldSizes.after("236x125"))
        assertEquals("478x190", FieldSizes.after("478x168"))
        assertEquals(PreviewCell.KEY, FieldSizes.after("478x228"))
    }

    /** Every size has 10 px at least round it over the hint; the full-width ones share a scale. */
    @Test
    fun everySizeFitsThePanel() {
        val stage = checkNotNull((build("field-1__filled").at("ex") as Panel).inner).rect
        CellTableGen.all.forEach {
            val scale = FieldSizes.scaleOf(it.key)
            assertTrue(it.key, it.w * scale <= stage.w - 20 && it.h * scale <= stage.h - 20)
        }
        val wide = FieldSizes.keys.filter { it.startsWith("47") }
        assertEquals(1, wide.map(FieldSizes::scaleOf).toSet().size)
    }

    @Test
    fun theRowsCarryTheirIcons() {
        val frame = build("field-1__filled")
        assertEquals(RowSlots.HOUSE_BLEND.ref(), (frame.at("rBlend") as Row).icon)
        assertEquals(RowSlots.MAIN_VALUE.ref(), (frame.at("rMain") as Row).icon)
        assertEquals(RowSlots.SECOND_VALUE.ref(), (frame.at("rSec") as Row).icon)
        assertEquals(RowSlots.STYLE.ref(), (frame.at("rStyle") as Row).icon)
        assertEquals(RowSlots.ON_TAP.ref(), (frame.at("rTap") as Row).icon)
    }

    /**
     * Style (KE-199), between Second value and On tap: the style of all fields until the Blend has
     * one of its own, then its layout and colour, with the tag. An empty cup has no such row.
     */
    @Test
    fun theStyleRowSaysWhetherTheStyleIsTheBlendsOwn() {
        val line = ScreenFixtures.line(en, "field-1__filled")
        fun page(change: (FieldConfig) -> FieldConfig): ScreenFrame<BuildCtx> {
            val editor = FakeEditor(line.ui)
            editor.field(Slot(1), change)
            return FieldScreen.build(HomeFieldChecks.measuredByLength(line.ctx(editor)))
        }
        val shared = page { it }
        val rows = listOf("rBlend", "rMain", "rSec", "rStyle", "rTap", "clear")
        assertEquals(rows, shared.stops.map { it.id.id })
        val plain = shared.at("rStyle") as Row
        assertEquals(listOf("Style"), plain.title)
        assertEquals("Default style", plain.sub.joinToString(" "))
        assertNull(plain.tag)
        assertEquals("Style. Default style", shared.said("rStyle"))

        val own = StylePatch(layout = Layout.HEADER, colour = ColourId("cherry"))
        val custom = page { it.copy(style = own) }
        val row = custom.at("rStyle") as Row
        assertEquals("Header · Cherry", row.sub.joinToString(" "))
        assertEquals("Custom style", row.tag?.text)
        assertEquals(MarkIds.PAINT, row.tag?.mark)
        assertEquals("Style, Custom style. Header · Cherry", custom.said("rStyle"))
        // A single shot has no layout to pick, so its line names the colour alone.
        val single = page { it.copy(second = null, style = own) }
        assertEquals("Cherry", (single.at("rStyle") as Row).sub.joinToString(" "))
        // The field on top wears it.
        val shot = ((custom.at("ex") as Panel).inner as FieldStage).shot
        assertEquals(Layout.HEADER, shot.style.layout)
        assertEquals(ColourId("cherry"), shot.palette.colour)

        assertTrue(page { FieldConfig() }.stops.none { it.id.id == "rStyle" })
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
        assertEquals(Route(ScreenId.STYLE, slot = slot), gone["rStyle"])
    }

    /**
     * Clear empties the Blend, stays and says so. Built again, the page has no Clear, starts on
     * House blend and is [EMPTY_H] high. Filled, House blend's second line names the blend and
     * may take two lines: the page grows by what the row grows.
     */
    @Test
    fun clearEmptiesTheBlendAndGoesAway() {
        val line = ScreenFixtures.line(en, "field-1__filled")
        val editor = FakeEditor(line.ui)
        val ctx = line.ctx(editor)
        val before = FieldScreen.build(ctx)
        val grown = before.elements.single { it.id.id == "rBlend" }.rect.h - ROW_H
        assertEquals(FILLED_H + grown.toInt(), before.contentHeight)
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
     * Clear is at the end of a page that scrolls, and the page without it hardly does: it starts
     * at its top again, where the empty cup is, and House blend, with the focus, shows whole
     * (KE-223).
     */
    @Test
    fun afterClearThePageStartsAtItsTop() {
        for (event in listOf(ShellEvent.Press(Key.SELECT), ShellEvent.Tap(StopId("clear")))) {
            val line = ScreenFixtures.line(en, "field-1__filled")
            val editor = FakeEditor(line.ui)
            val engine = ShellEngine<BuildCtx> { FieldScreen }
            val route = Route(ScreenId.FIELD, slot = Slot(1))
            val entry = Entry(route, focus = StopId("clear"), scroll = 255, moved = true)
            val after = engine.reduce(
                ShellState(listOf(Entry(Route(ScreenId.FIELDS)), entry), ring = true), event,
                { at, _ -> line.ctx(editor, at.route as Route) },
            ).frame
            assertEquals(FieldConfig(), editor.ui.fields.first())
            assertEquals(0, after.scroll)
            assertEquals(StopId("rBlend"), after.focus)
            val row = after.screen.at("rBlend").rect
            assertTrue("$row", row.y >= Dims.BAR_H && row.y + row.h <= Dims.BOTTOM)
        }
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
        val stage = panel.inner as FieldStage
        assertNull(stage.shot.content)
        // The empty cup has one size: no tap, and nothing to plan ahead.
        assertNull(stage.next)
        assertEquals(panel.rect, stage.rect)
        assertTrue(frame.touch.isEmpty())
        assertTrue(frame.elements.none { it.id.id == "exHint" })
        assertEquals("Example field: an empty cup", panel.spoken?.label)
        assertEquals(listOf("Pour a ready pair"), (frame.at("rBlend") as Row).sub)
        assertEquals(listOf("Empty"), (frame.at("rMain") as Row).sub)
        assertEquals(listOf("Empty"), (frame.at("rSec") as Row).sub)
        assertTrue(frame.elements.any { it.id.id == "clear" })
        assertEquals(StopId("rBlend"), frame.start)
        // No Style row without a field to style.
        assertEquals(FILLED_H - ROW_H.toInt(), frame.contentHeight)
        assertEquals(unknown, editor.ui.fields.first())
        val ctx = line.ctx(editor)
        frame.stops.single { it.id == StopId("clear") }.press(ctx)
        assertEquals(FieldConfig(), editor.ui.fields.first())
    }

    /**
     * A house blend the other way round is a pair of the rider's own: both value rows name their
     * value, House blend offers a ready pair, and no card of the house blends is the current one.
     */
    @Test
    fun aHouseBlendTheOtherWayRoundIsAPairOfTheRidersOwn() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val old = FieldConfig(ValueId("doppio:AUTO_SUN"), ValueId("TIME_OF_ARRIVAL"))
        val ctx = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, old)))
        assertNull(ctx.catalogue.blendOf(old.main, old.second))
        assertNotNull(ctx.catalogue.blendOf(old.second, old.main))
        val frame = FieldScreen.build(HomeFieldChecks.measuredByLength(ctx))
        assertEquals(listOf("Pour a ready pair"), (frame.at("rBlend") as Row).sub)
        assertEquals("Sunset\u00A0/ sunrise", (frame.at("rMain") as Row).sub.joinToString(" "))
        assertEquals(listOf("ETA"), (frame.at("rSec") as Row).sub)
        val route = Route(ScreenId.BLENDS, Slot(1))
        val list = line.ctx(FakeEditor(HomeFieldChecks.withBlend(line.ui, 1, old)), route)
        val blends = BlendsScreen.build(HomeFieldChecks.measuredByLength(list))
        assertTrue(blends.elements.filterIsInstance<FieldCard>().none { it.selected })
        assertEquals(StopId("b0"), blends.start)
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
        assertEquals(RecordPlan.LANGS.size, HomeFieldChecks.replay("past_the_end"))
    }

    /** On tap is a live row: the choice stored as its line, and ● opens the picker (KE-38). */
    @Test
    fun onTapIsALiveRowThatOpensItsPicker() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) }
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor))
        val frame = FieldScreen.build(ctx)
        assertTrue(frame.elements.none { it.id.id == "rMore" || it.id.id == "tape" })
        val tap = frame.at("rTap") as Row
        assertEquals(RowKind.NAV, tap.kind)
        assertEquals(listOf("On tap"), tap.title)
        assertEquals(listOf("Open style settings"), tap.sub)
        assertEquals(RowSlots.ON_TAP.ref(), tap.icon)
        val stop = frame.stops.single { it.id == StopId("rTap") }
        assertEquals(Route(ScreenId.ON_TAP, slot = Slot(1)), stop.press(ctx)?.go)
    }

    /**
     * A field that follows Settings says what that is, and that it is the default (KE-238). With
     * nothing set there, and with a None of its own, it says None alone.
     */
    @Test
    fun theOnTapRowSaysWhenItIsTheDefault() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        fun sub(own: TapId, forAll: TapId): List<String> {
            val editor = FakeEditor(line.ui)
            editor.field(Slot(1)) { it.copy(tap = own) }
            editor.app { it.copy(tap = forAll) }
            val frame = FieldScreen.build(HomeFieldChecks.measuredByLength(line.ctx(editor)))
            return (frame.at("rTap") as Row).sub
        }
        val open = TapIds.OPEN_BLEND
        assertEquals(listOf("None"), sub(TapIds.DEFAULT, TapIds.NONE))
        assertEquals(listOf("Default: Open this field"), sub(TapIds.DEFAULT, open))
        assertEquals(listOf("None"), sub(TapIds.NONE, open))
        assertEquals(listOf("Open style settings"), sub(TapIds.OPEN_STYLE, open))
    }

    /** Clear empties the Blend, its On tap and its style too: a cleared field follows Settings. */
    @Test
    fun clearAlsoResetsOnTapAndTheStyle() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) {
            it.copy(
                main = ValueId("SPEED"),
                tap = TapIds.OPEN_BLEND,
                style = StylePatch(layout = Layout.HEADER),
            )
        }
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor))
        val clear = FieldScreen.build(ctx).stops.single { it.id == StopId("clear") }
        clear.press(ctx)
        assertEquals(FieldConfig(), editor.ui.fields.first())
    }

    /** Clear: a centred, outlined pill with the bin, as wide as its bin and word. */
    @Test
    fun clearIsACentredPillWithTheBin() {
        val line = ScreenFixtures.line(en, "field-1__fresh")
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(main = ValueId("SPEED")) }
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor))
        val clear = FieldScreen.build(ctx).at("clear") as Link
        assertEquals(LinkLook.BUTTON, clear.look)
        assertEquals(MarkIds.CLEAR, clear.mark)
        assertTrue(clear.outline)
        assertEquals("Clear this field", clear.text)
        val textW = ctx.measure.width(clear.text, TextStyle.SUB)
        assertEquals(LinkButton.width(textW), clear.rect.w, 0.0)
        assertEquals(480.0, 2 * clear.rect.x + clear.rect.w, 0.0)
    }

    /** Opened alone by a tap (Open this field), the back pill closes Doppio: the exit mark. */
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

    private fun ScreenFrame<BuildCtx>.said(id: String): String =
        stops.single { it.id.id == id }.spoken.label

}

/**
 * The page's content height: the lowest element's bottom, and the tail under it
 * ([EngineDims.TAIL]). Empty, 702: the panel to 288, 2 px and four rows of 103 (House blend,
 * Main value, Second value, On tap). Filled, 889: the row Style, then 24 px and Clear's 60 more.
 */
private const val FILLED_H = 889 + EngineDims.TAIL

/** A row with one title line and one second line. */
private const val ROW_H = 103.0
private const val EMPTY_H = 702 + EngineDims.TAIL
