package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPl
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPlMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUk
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUkMechanic
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Blend's On tap (KE-38): the page against every fixture line of it, each Blend of `filled`
 * and a Blend with a tap set included. The tests below build it with widths by length: the
 * choices, None first and ticked on a fresh Blend; ● stores one and goes back to the Blend; a
 * line under them says what a tap does.
 */
class OnTapScreenTest {
    private val line = ScreenFixtures.line(Lang("en"), "field-1__fresh")

    private fun ctx(editor: FakeEditor = FakeEditor(line.ui), root: Boolean = false): BuildCtx =
        HomeFieldChecks.measuredByLength(
            line.ctx(editor, route = Route(ScreenId.ON_TAP, slot = Slot(1)), root = root),
        )

    private fun options(frame: ScreenFrame<BuildCtx>) = frame.elements.filterIsInstance<Option>()

    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.ON_TAP)
        println("onTap: $lines fixture lines equal")
    }

    @Test
    fun theChoicesInTheirOrderWithTheDefaultTicked() {
        val frame = OnTapScreen.build(ctx())
        assertEquals("ON TAP", frame.elements.filterIsInstance<TitleBar>().single().text)
        val options = options(frame).filter { it.id.id != "more" }
        assertEquals(
            listOf(
                "Default action", "None", "Open this field", "Open all fields",
                "Open style settings", "Ring the bell", "Take a screenshot", "Record a video",
            ),
            options.map { it.title.joinToString(" ") },
        )
        assertEquals(listOf(0), options.indices.filter { options[it].selected })
        assertEquals("tap-none", frame.start?.id)
    }

    /** Default action says what it is now: what Settings have for all fields (KE-238). */
    @Test
    fun theDefaultSaysWhatSettingsHave() {
        for ((tap, name) in listOf(
            TapIds.NONE to "None",
            TapIds.OPEN_BLEND to "Open this field",
            TapIds.OPEN_STYLE to "Open style settings",
        )) {
            val editor = FakeEditor(line.ui)
            editor.app { it.copy(tap = tap) }
            val first = options(OnTapScreen.build(ctx(editor))).first()
            assertEquals(listOf(name), first.sub)
            assertTrue(first.selected)
        }
    }

    /** On grey, 12 px from the sides and from each other, as a value picker's cards (KE-146). */
    @Test
    fun theCardsStandOnGreyAsAValuePickers() {
        val frame = OnTapScreen.build(ctx())
        assertTrue(frame.onGrey)
        val options = options(frame)
        assertTrue(options.all { it.onGrey && it.rect.x == 12.0 && it.rect.w == 456.0 })
        options.zipWithNext { a, b -> assertEquals(12.0, b.rect.y - a.rect.y - a.rect.h, 0.0) }
    }

    @Test
    fun aPickIsStoredAndGoesBackToTheBlend() {
        for (tap in TapIds.OFFERED.drop(1)) {
            val editor = FakeEditor(line.ui)
            val frame = OnTapScreen.build(ctx(editor))
            val stop = frame.stops.single { it.id.id == OnTapScreen.idOf(tap) }
            // A new pick of one with an icon stays: its settings come under it.
            val back = if (tap in TapIds.WITH_ICON) null else Outcome(pop = 1)
            assertEquals(tap.value, back, stop.press(ctx(editor)))
            assertEquals(tap, editor.ui.fields[0].tap)
            assertEquals(tap.value, tap in TapIds.WITH_ICON, editor.ui.fields[0].tapIcon)
            val again = options(OnTapScreen.build(ctx(editor))).filter { it.id.id != "more" }
            assertEquals(tap.value, 1, again.count { it.selected })
            assertTrue(again.single { it.id.id == OnTapScreen.idOf(tap) }.selected)
        }
    }

    /**
     * A new pick of Ring the bell turns its icon on, one switched off before too. The pick that is
     * stored already changes nothing (KE-167).
     */
    @Test
    fun aNewPickOfRingTheBellTurnsItsIconOn() {
        val editor = FakeEditor(line.ui)
        fun press(id: String) =
            OnTapScreen.build(ctx(editor)).stops.single { it.id.id == id }.press(ctx(editor))
        press("tap-ring_bell")
        assertTrue(editor.ui.fields[0].tapIcon)
        press("bellIcon")
        press("tap-ring_bell")
        assertFalse("still off", editor.ui.fields[0].tapIcon)
        press("tap-open_style")
        assertFalse(editor.ui.fields[0].tapIcon)
        press("tap-ring_bell")
        assertTrue(editor.ui.fields[0].tapIcon)
    }

    private fun example(editor: FakeEditor): Field? =
        OnTapScreen.build(ctx(editor)).elements.filterIsInstance<Panel>().singleOrNull()
            ?.inner as Field?

    /** The example, KE-167: the Blend's own field, with the bell as the page sets it. */
    @Test
    fun theExampleShowsTheBlendWithItsBell() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) {
            it.copy(main = ValueIds.HEART_RATE, second = ValueIds.AVERAGE_HR)
        }
        assertEquals("only under Ring the bell", null, example(editor))
        editor.field(Slot(1)) { it.copy(tap = TapIds.RING_BELL) }
        assertEquals(Samples.ofSlot(ctx(editor), Slot(1)), example(editor)?.shot)
        assertEquals(null, example(editor)?.shot?.tapIcon)
        for (colour in TapIconColour.entries) {
            editor.field(Slot(1)) { it.copy(tapIcon = true, tapIconColour = colour) }
            assertEquals(TapIcon(TapMark.BELL, colour), example(editor)?.shot?.tapIcon)
        }
    }

    /** An empty cup has no bell: the page of an empty Blend shows Style's example with one. */
    @Test
    fun anEmptyBlendShowsTheBellOnStylesExample() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { FieldConfig(tap = TapIds.RING_BELL, tapIcon = true) }
        val shot = example(editor)?.shot
        assertEquals(TapIcon(TapMark.BELL), shot?.tapIcon)
        val demo = Samples.demo(ctx(editor), DemoFieldsGen.of("style_ex-sec"))
        assertEquals(demo, shot?.copy(tapIcon = null))
        val panel = OnTapScreen.build(ctx(editor)).elements.filterIsInstance<Panel>().single()
        assertTrue(panel.spoken.toString(), "27.8" in panel.spoken.toString())
    }

    /** The band stands between the last choice and the switch, and no option is hidden by it. */
    @Test
    fun theExampleStandsOverItsSwitch() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapIds.RING_BELL, tapIcon = true) }
        val frame = OnTapScreen.build(ctx(editor))
        val panel = frame.elements.filterIsInstance<Panel>().single().rect
        val option = options(frame).last { it.id.id != "more" }.rect
        val switch = frame.elements.filterIsInstance<Row>().single().rect
        assertEquals(12.0, panel.y - option.y - option.h, 0.0)
        assertEquals(2.0, switch.y - panel.y - panel.h, 0.0)
        assertTrue(frame.stops.none { it.element.id == "ex" })
    }

    /** Show the bell, KE-167: there while Ring the bell is the choice; ● turns it on and off. */
    @Test
    fun ringTheBellBringsTheSwitchOfItsIcon() {
        val editor = FakeEditor(line.ui)
        fun switch() = OnTapScreen.build(ctx(editor)).elements.filterIsInstance<Row>()
        assertEquals(emptyList<Row>(), switch())
        editor.field(Slot(1)) { it.copy(tap = TapIds.RING_BELL) }
        val row = switch().single()
        assertEquals(listOf("Show the bell"), row.title)
        assertEquals(false, row.on)
        val stops = OnTapScreen.build(ctx(editor)).stops
        assertEquals(null, stops.single { it.id.id == "bellIcon" }.press(ctx(editor)))
        assertTrue(editor.ui.fields[0].tapIcon)
        assertEquals(true, switch().single().on)
        val bell = OnTapScreen.build(ctx(editor)).stops.single { it.id.id == "tap-ring_bell" }
        assertEquals("picked already: back", Outcome(pop = 1), bell.press(ctx(editor)))
        editor.field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) }
        assertEquals("no switch under another choice", emptyList<Row>(), switch())
    }

    /**
     * Bell colour, KE-167: under the switch while it is on, Text colour first and picked at
     * first.
     */
    @Test
    fun theSwitchBringsTheBellsColours() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapIds.RING_BELL) }
        fun frame() = OnTapScreen.build(ctx(editor))
        fun strip() = frame().elements.filterIsInstance<Segmented>()
            .singleOrNull { it.id.id == "seg-bellColour" }
        assertEquals("no colour of a bell that does not show", null, strip())
        editor.field(Slot(1)) { it.copy(tapIcon = true) }
        assertEquals(listOf("Text colour", "Grey", "Theme colour"), strip()?.options)
        assertEquals(0, strip()?.selected)
        fun press(id: String) = frame().stops.single { it.id.id == id }.press(ctx(editor))
        for ((k, colour) in TapIconColour.entries.withIndex().reversed()) {
            assertEquals("the page stays", null, press("bellColour-$k"))
            assertEquals(colour, editor.ui.fields[0].tapIconColour)
            assertEquals(k, strip()?.selected)
            assertEquals(Outcome(focus = StopId("bellColour-$k")), press("bellColour"))
        }
    }

    /** Bell volume, KE-196: eight steps under Ring the bell alone, with the bell's icon off too. */
    @Test
    fun ringTheBellBringsItsVolume() {
        val editor = FakeEditor(line.ui)
        fun frame() = OnTapScreen.build(ctx(editor))
        fun strip() = frame().elements.filterIsInstance<Segmented>()
            .singleOrNull { it.id.id == "seg-bellVolume" }
        assertEquals("only under Ring the bell", null, strip())
        editor.field(Slot(1)) { it.copy(tap = TapIds.RING_BELL) }
        assertEquals((1..8).map { "$it" }, strip()?.options)
        assertEquals(BellVolume.DEFAULT - 1, strip()?.selected)
        fun press(id: String) = frame().stops.single { it.id.id == id }.press(ctx(editor))
        for (k in 7 downTo 0) {
            assertEquals("the page stays", null, press("bellVolume-$k"))
            assertEquals(k + 1, editor.ui.fields[0].bellVolume)
            assertEquals(k, strip()?.selected)
            assertEquals(Outcome(focus = StopId("bellVolume-$k")), press("bellVolume"))
        }
        editor.field(Slot(1)) { it.copy(tapIcon = true) }
        assertEquals("the same step with the icon on", 0, strip()?.selected)
    }

    /** Show the camera and its colour, KE-216: the same two settings the bell has. */
    @Test
    fun aCaptureBringsTheSwitchAndTheColoursOfItsCamera() {
        for (tap in TapIds.CAPTURES) {
            val editor = FakeEditor(line.ui)
            fun frame() = OnTapScreen.build(ctx(editor))
            fun press(id: String) = frame().stops.single { it.id.id == id }.press(ctx(editor))
            press(OnTapScreen.idOf(tap))
            val row = frame().elements.filterIsInstance<Row>().single { it.id.id == "cameraIcon" }
            assertEquals(listOf("Show the camera"), row.title)
            assertEquals(true, row.on)
            assertEquals(null, press("cameraColour-2"))
            assertEquals(TapIconColour.COLOUR, editor.ui.fields[0].tapIconColour)
            val icon = if (tap == TapIds.SCREENSHOT) TapMark.CAMERA else TapMark.VIDEO
            assertEquals(TapIcon(icon, TapIconColour.COLOUR), example(editor)?.shot?.tapIcon)
            press("cameraIcon")
            assertFalse(editor.ui.fields[0].tapIcon)
            assertTrue(frame().stops.none { it.id.id.startsWith("cameraColour") })
            assertTrue(frame().elements.none { it.id.id == "bellIcon" })
        }
    }

    /** Video length, KE-216: four lengths under Record a video alone; ● stores one and stays. */
    @Test
    fun onlyAVideoHasALength() {
        val editor = FakeEditor(line.ui)
        fun frame() = OnTapScreen.build(ctx(editor))
        fun strip() = frame().elements.filterIsInstance<Segmented>()
            .singleOrNull { it.id.id == "seg-videoLength" }
        for (tap in TapIds.OFFERED - TapIds.RECORD_VIDEO) {
            editor.field(Slot(1)) { it.copy(tap = tap) }
            assertEquals(tap.value, null, strip())
        }
        editor.field(Slot(1)) { it.copy(tap = TapIds.RECORD_VIDEO) }
        assertEquals(listOf("5 s", "15 s", "30 s", "60 s"), strip()?.options)
        assertEquals("15 seconds at first", 1, strip()?.selected)
        for ((k, seconds) in VideoLength.SECONDS.withIndex()) {
            val stop = frame().stops.single { it.id.id == "videoLength-$k" }
            assertEquals("the page stays", null, stop.press(ctx(editor)))
            assertEquals(seconds, editor.ui.fields[0].videoLength)
            assertEquals(k, strip()?.selected)
        }
    }

    /** Beep, KE-216: on at first, for both captures, with the line that says when it beeps. */
    @Test
    fun aCaptureHasASwitchForItsBeep() {
        val editor = FakeEditor(line.ui)
        fun frame() = OnTapScreen.build(ctx(editor))
        fun beep() = frame().elements.filterIsInstance<Row>()
            .singleOrNull { it.id.id == "captureBeep" }
        assertEquals("only under a capture", null, beep())
        editor.field(Slot(1)) { it.copy(tap = TapIds.SCREENSHOT) }
        assertEquals(true, beep()?.on)
        assertEquals("A short beep tells you it is saved.", beep()?.sub?.joinToString(" "))
        val stop = frame().stops.single { it.id.id == "captureBeep" }
        assertEquals("the page stays", null, stop.press(ctx(editor)))
        assertFalse(editor.ui.fields[0].captureBeep)
        editor.field(Slot(1)) { it.copy(tap = TapIds.RECORD_VIDEO) }
        assertEquals("the same switch", false, beep()?.on)
        val texts = frame().elements.filterIsInstance<Text>().map { it.lines.joinToString(" ") }
        assertTrue(texts.any { "Movies/Doppio" in it })
    }

    /**
     * What the first tap of a ride does stands over Beep, for both captures and nothing else. Beep
     * is the page's last stop: with the texts under it ▼ would scroll it off the screen.
     */
    @Test
    fun aCaptureSaysWhatTheFirstTapOfARideDoes() {
        val ids = listOf("l-firstTap", "firstTapAsks", "firstTapThen", "firstTapBefore")
        for (tap in TapIds.OFFERED) {
            val editor = FakeEditor(line.ui)
            editor.field(Slot(1)) { it.copy(tap = tap) }
            val frame = OnTapScreen.build(ctx(editor))
            val shown = frame.elements.map { it.id.id }.filter { it in ids || it == "captureBeep" }
            val wanted = if (tap in TapIds.CAPTURES) ids + "captureBeep" else emptyList()
            assertEquals(tap.value, wanted, shown)
            if (tap !in TapIds.CAPTURES) continue
            val asks = frame.elements.single { it.id.id == "firstTapAsks" } as Text
            assertTrue("names Android's button", "“Start now”" in asks.lines.joinToString(" "))
            assertEquals("the last stop", "captureBeep", frame.stops.last().id.id)
        }
    }

    /**
     * The Karoo has no Polish and no Ukrainian: a rider of either has it in English, and so is
     * Android's question. The texts name the buttons that are there.
     */
    @Test
    fun polishAndUkrainianNameTheEnglishButtons() {
        for (table in listOf(StringsPl, StringsPlMechanic, StringsUk, StringsUkMechanic)) {
            assertTrue("Start now" in table[StringIds.TAP_FIRST_ASKS])
            assertTrue("Cancel" in table[StringIds.TAP_NEEDS_OK_HELP])
        }
    }

    /** Back to None, or to the default: a field that opened a page takes no tap again. */
    @Test
    fun noneAndTheDefaultCanBePickedAgain() {
        for (tap in listOf(TapIds.NONE, TapIds.DEFAULT)) {
            val editor = FakeEditor(line.ui)
            editor.field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) }
            val stops = OnTapScreen.build(ctx(editor)).stops
            val stop = stops.single { it.id.id == OnTapScreen.idOf(tap) }
            assertEquals(Outcome(pop = 1), stop.press(ctx(editor)))
            assertEquals(tap, editor.ui.fields[0].tap)
        }
    }

    @Test
    fun anUnknownTapIsShownAsTheDefault() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapId("swap")) }
        val options = options(OnTapScreen.build(ctx(editor)))
        assertTrue(options.first().selected)
        assertEquals(1, options.count { it.selected })
    }

    @Test
    fun aLineUnderTheChoicesSaysWhatATapDoes() {
        val frame = OnTapScreen.build(ctx())
        val help = frame.elements.filterIsInstance<Text>().single { it.id.id == "help" }
        assertTrue(help.lines.joinToString(" ").startsWith("On a ride page, a tap on this field"))
        val last = options(frame).last()
        assertEquals("more", last.id.id)
        assertEquals(16.0, help.rect.y - (last.rect.y + last.rect.h), 0.0)
    }

    /** Under the help line, 12 px down, a line says a tap costs the long-press; None keeps it. */
    @Test
    fun aSecondLineSaysATapCostsTheLongPress() {
        val frame = OnTapScreen.build(ctx())
        val texts = frame.elements.filterIsInstance<Text>()
        val help = texts.single { it.id.id == "help" }
        val hold = texts.single { it.id.id == "helpHold" }
        val words = hold.lines.joinToString(" ")
        assertTrue(words.startsWith("A tap action replaces the long press"))
        assertTrue(words.endsWith("Choose None to keep it."))
        assertEquals(12.0, hold.rect.y - (help.rect.y + help.rect.h), 0.0)
        assertTrue(frame.stops.none { it.element.id == "helpHold" })
    }

    /** More actions comes later: a grey note with its icon, no tick, no stop, no tape. */
    @Test
    fun moreActionsIsAGreyNoteThatComesLater() {
        val frame = OnTapScreen.build(ctx())
        val more = options(frame).single { it.id.id == "more" }
        assertEquals(OptionVariant.NOTE, more.variant)
        assertEquals(listOf("More actions"), more.title)
        assertEquals(listOf("Coming in a later update"), more.sub)
        assertEquals(IconRef("tap_more"), more.icon)
        assertFalse(more.selected)
        assertEquals(SpokenRole.TEXT, more.spoken?.role)
        assertTrue(frame.stops.none { it.element.id == "more" })
        assertTrue(frame.elements.none { it is Tape })
        val choices = options(frame).filter { it.id.id != "more" }
        assertTrue(choices.all { it.rect.y + it.rect.h < more.rect.y })
    }

    /** Each choice has its icon; the two that open a page have that page's home icon. */
    @Test
    fun eachChoiceHasItsIcon() {
        val icons = options(OnTapScreen.build(ctx())).filter { it.id.id != "more" }.map { it.icon }
        assertEquals(
            listOf(
                "row_settings", "tap_none", "tap_open_field", "row_fields", "row_style",
                "tap_ring_bell", "tap_screenshot", "tap_record_video",
            ).map(::IconRef),
            icons,
        )
    }

    @Test
    fun aloneItsBackPillDrawsTheExitMark() {
        val frame = OnTapScreen.build(ctx(root = true))
        assertEquals(MarkIds.EXIT, (frame.elements.single { it.id.id == "back" } as Pill).icon)
    }
}
