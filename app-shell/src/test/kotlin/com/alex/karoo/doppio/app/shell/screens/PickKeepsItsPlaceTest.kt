package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first setting of a field's own style puts two rows on top of its page, and the last one takes
 * them away. The setting stays where the rider pressed it all the same, by a key and by a finger
 * (rule 29, KE-223), the row of a page that made it is whole on the way back, and Clear leaves the
 * page at its top. Over the app's own screens and engine, with stand-ins for the measurements.
 */
class PickKeepsItsPlaceTest {
    private val empty = RecordPlan.state("fresh").ui

    /** Doppio on [route] with the records [ui], in [lang]. */
    private class Run(ui: UiState, route: Route, private val lang: Lang = EN) {
        val editor = FakeEditor(ui)
        private val engine = ShellEngine(Screens)
        private var state = ShellState(listOf(Entry(Route(ScreenId.FIELDS)), Entry(route)))
        lateinit var frame: ShellFrame<BuildCtx>
            private set

        init {
            send(ShellEvent.Refresh)
        }

        fun send(event: ShellEvent) {
            val reduced = engine.reduce(state, event, { entry, root ->
                val at = entry.route as Route
                RecordCtx.build(lang, editor, at, entry.view, root, Measure, { Probe }, "")
            })
            state = reduced.state
            frame = reduced.frame
        }

        fun press(vararg keys: Key) = keys.forEach { send(ShellEvent.Press(it)) }

        /** ▼ until the focus is on [id], or another [key]. */
        fun downTo(id: String, key: Key = Key.DOWN) {
            repeat(MOST) { if (frame.focus?.id != id) press(key) }
            assertEquals(id, frame.focus?.id)
        }

        /** Where the rider sees the setting [id], a strip or a group of cards. */
        fun seen(id: String): RectPx {
            val stop = frame.screen.stops.single { it.id.id == id }
            val rect = frame.screen.elements.single { it.id == stop.element }.rect
            return rect.copy(y = rect.y - frame.scroll)
        }

        /** The settings of the page with their options. */
        val settings: Map<String, List<String>>
            get() = frame.screen.stops.filter { it.within != null }
                .groupBy({ checkNotNull(it.within).id }, { it.id.id })
    }

    private fun special(kind: SpecialId, vararg cards: FieldConfig) =
        cards.foldIndexed(SpecialConfig(kind)) { i, config, card -> config.withCard(i) { card } }

    /**
     * A field of each kind on its Style page, none with a style of its own, in both layouts and in
     * looks of a zone whose pick takes settings away under it.
     */
    private fun pages(): List<() -> Run> {
        val blends = listOf(
            FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED),
            FieldConfig(ValueIds.HEART_RATE),
            FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE),
        )
        val average = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
        val power = FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)
        val specials = listOf(
            special(SpecialIds.TRIO, blends[0], blends[2], average),
            special(SpecialIds.HEART_RATE, average),
            special(SpecialIds.POWER, power),
        )
        val looks = listOf(
            StyleSettings(), StyleSettings(zoneLook = ZoneLook.TENTHS),
            StyleSettings(zoneNumber = false, highlight = Highlight.SECONDARY),
        )
        return looks.flatMap { look -> Layout.entries.map { look.copy(layout = it) } }.flatMap {
            val shared = empty.copy(style = it)
            blends.map { blend ->
                val ui = shared.copy(fields = listOf(blend) + shared.fields.drop(1))
                val route = Route(ScreenId.STYLE, slot = Slot(1))
                return@map { Run(ui, route) }
            } + specials.map { field ->
                val ui = shared.copy(specials = listOf(field) + shared.specials.drop(1))
                val route = Route(ScreenId.STYLE, special = SpecialSlot(1))
                return@map { Run(ui, route) }
            }
        }
    }

    private fun Run.isOwn(): Boolean =
        editor.ui.fields[0].hasOwnStyle || editor.ui.specials[0].hasOwnStyle

    /** The option of [setting] that is not picked, and the one that is. */
    private fun Run.otherAndPicked(setting: String): Pair<String, String> {
        press(Key.SELECT)
        val picked = checkNotNull(frame.focus).id
        press(Key.BACK)
        return settings.getValue(setting).first { it != picked } to picked
    }

    /** Presses [option] of the setting with the focus: ● inside, along to it, ●. */
    private fun Run.pick(setting: String, option: String) {
        press(Key.SELECT)
        val options = settings.getValue(setting)
        while (frame.focus?.id != option) {
            val at = options.indexOf(frame.focus?.id)
            press(if (options.indexOf(option) > at) Key.DOWN else Key.UP)
        }
        press(Key.SELECT)
        assertEquals("out again", setting, frame.focus?.id)
    }

    @Test
    fun byTheKeysTheSettingStaysUnderTheRing() {
        var settings = 0
        for (page in pages()) for (setting in page().settings.keys) {
            val run = page()
            run.downTo(setting)
            val (other, picked) = run.otherAndPicked(setting)
            val before = run.seen(setting)
            run.pick(setting, other)
            assertTrue(setting, run.isOwn())
            val at = "$setting of ${run.editor.ui.style.layout}"
            // What the pick brings may stand under the setting, so only its top is held.
            assertEquals(at, before.y, run.seen(setting).y, 0.0)
            assertTrue("the ring shows", run.frame.ring)
            assertTrue(at, before.y >= Dims.BAR_H && before.y + before.h <= Dims.BOTTOM)
            run.pick(setting, picked)
            assertFalse("$at: the last one goes", run.isOwn())
            assertEquals("$at, back", before.y, run.seen(setting).y, 0.0)
            settings++
        }
        assertTrue("$settings settings", settings > 60)
    }

    /** At every scroll at which the setting is on the screen. */
    @Test
    fun underAFingerItStaysToo() {
        for (page in pages()) for ((setting, options) in page().settings) {
            for (from in listOf(62, 100, 300, 560)) {
                val run = page()
                run.send(ShellEvent.PageDrag(from - run.seen(setting).y.toInt()))
                val before = run.seen(setting)
                if (before.y < Dims.BAR_H || before.y + before.h > Dims.SCREEN_H) continue
                for (option in options) {
                    val at = "$option at ${before.y} of ${run.editor.ui.style.layout}"
                    run.send(ShellEvent.Tap(StopId(option)))
                    assertEquals(at, before.y, run.seen(setting).y, 0.0)
                }
            }
        }
    }

    /** A pair, its Style page and [own], the setting that is its own; the focus is on [row]. */
    private fun pairOn(row: String, own: StylePatch? = null): Run {
        val pair = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED, style = own)
        val ui = empty.copy(fields = listOf(pair) + empty.fields.drop(1))
        return Run(ui, Route(ScreenId.STYLE, slot = Slot(1))).also { it.downTo(row) }
    }

    /** On the way back from Colour the ring is on its row, and the row on the screen. */
    @Test
    fun theColourRowIsWholeOnTheWayBack() {
        fun Run.assertWhole() {
            assertEquals("rCol", frame.focus?.id)
            assertTrue("the ring shows", frame.ring)
            val row = seen("rCol")
            assertTrue("$row", row.y >= Dims.BAR_H && row.y + row.h <= Dims.BOTTOM)
        }
        // From the colour of all Blends to the next one: the field has a style of its own.
        val first = pairOn("rCol")
        first.press(Key.SELECT, Key.DOWN, Key.SELECT, Key.BACK)
        assertTrue(first.isOwn())
        first.assertWhole()
        // And back, with the row at the top of the screen: the last own setting goes.
        val last = pairOn("rCol", checkNotNull(first.editor.ui.fields[0].style))
        val top = Dims.BAR_H + EngineDims.FOCUS_MARGIN
        last.send(ShellEvent.PageDrag(top - last.seen("rCol").y.toInt()))
        last.press(Key.SELECT, Key.UP, Key.SELECT, Key.BACK)
        assertFalse(last.isOwn())
        last.assertWhole()
    }

    /** Clear at the end of a page that scrolls: the emptied field is what the rider sees. */
    @Test
    fun afterClearAPageIsAtItsTop() {
        val pair = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
        val ui = empty.copy(fields = listOf(pair) + empty.fields.drop(1))
        for (event in listOf(ShellEvent.Press(Key.SELECT), ShellEvent.Tap(StopId("clear")))) {
            val run = Run(ui, Route(ScreenId.FIELD, slot = Slot(1)))
            run.downTo("clear")
            assertTrue("it scrolled", run.frame.scroll > 0)
            run.send(event)
            assertEquals(FieldConfig(), run.editor.ui.fields[0])
            assertEquals(0, run.frame.scroll)
        }
    }

    /**
     * On tap opens with its pick whole in sight: at the page's top, but with a pick in the middle
     * that is under the bottom pills there, as the last choice, Record a video.
     */
    @Test
    fun onTapOpensWithItsPickInSight() {
        for (tap in TapIds.OFFERED) {
            val pair = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED, tap = tap)
            val ui = empty.copy(fields = listOf(pair) + empty.fields.drop(1))
            val run = Run(ui, Route(ScreenId.FIELD, slot = Slot(1)))
            run.downTo("rTap")
            run.press(Key.SELECT)
            val pick = OnTapScreen.idOf(tap)
            assertEquals(pick, run.frame.focus?.id)
            val seen = run.seen(pick)
            assertTrue("${tap.value}: $seen", seen.y >= Dims.TEXT_TOP - Dims.CONTENT_GAP)
            assertTrue("${tap.value}: $seen", seen.y + seen.h <= Dims.BOTTOM)
            val covered = seen.y + run.frame.scroll + seen.h > Dims.BOTTOM
            assertEquals(tap.value, covered, run.frame.scroll > 0)
            if (tap == TapIds.RECORD_VIDEO) assertTrue(covered)
        }
    }

    /** House blends of a Trio opens with the card of the Trio the field holds whole in sight. */
    @Test
    fun houseBlendsOfATrioOpensWithItsPickInSight() {
        HouseTrios.all.forEachIndexed { k, trio ->
            val field = trio.pouredInto(SpecialConfig(SpecialIds.TRIO))
            val ui = empty.copy(specials = listOf(field) + empty.specials.drop(1))
            val run = Run(ui, Route(ScreenId.SPECIAL, special = SpecialSlot(1)))
            // The page's first row: a key press shows the ring, and ▲ goes back to the row.
            run.press(Key.DOWN, Key.UP)
            assertEquals("rTrio", run.frame.focus?.id)
            run.press(Key.SELECT)
            assertEquals("t$k", run.frame.focus?.id)
            val seen = run.seen("t$k")
            assertTrue("t$k: $seen", seen.y >= Dims.BAR_H && seen.y + seen.h <= Dims.BOTTOM)
            if (k == 0) assertEquals(0, run.frame.scroll)
        }
    }

    /**
     * Trim the peaks opens with its pick whole and clear of the blur at the foot (KE-240), whatever
     * the length of its texts: at the page's top where that is so, else no further down than that.
     */
    @Test
    fun trimThePeaksOpensWithItsPickInSight() {
        val scrolled = mutableSetOf<Boolean>()
        for (lang in RecordPlan.LANGS) for (mechanic in listOf(false, true)) {
            for (trims in listOf(false, true)) {
                val average = FieldConfig(ValueIds.DOPPIO_AVG_TEMPERATURE, trimPeaks = trims)
                val ui = empty.copy(
                    fields = listOf(average) + empty.fields.drop(1),
                    app = empty.app.copy(language = lang, mechanicTexts = mechanic),
                )
                val run = Run(ui, Route(ScreenId.FIELD, slot = Slot(1)), lang)
                // The page opens on Main value, and the row is the first of all.
                run.downTo("rTrim", Key.UP)
                run.press(Key.SELECT)
                val pick = if (trims) "trim-on" else "trim-off"
                val at = "${lang.value} mechanic $mechanic $pick"
                assertEquals(at, pick, run.frame.focus?.id)
                val seen = run.seen(pick)
                assertTrue("$at: $seen", seen.y >= Dims.TEXT_TOP - Dims.CONTENT_GAP)
                assertTrue("$at: $seen", seen.y + seen.h <= Dims.BOTTOM)
                val under = seen.y + run.frame.scroll + seen.h - Dims.BOTTOM
                assertEquals(at, under.coerceAtLeast(0.0), run.frame.scroll.toDouble(), 1.0)
                scrolled += run.frame.scroll > 0
            }
        }
        assertEquals("some pages are long and some are not", setOf(false, true), scrolled)
    }

    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * 10.0
    }

    private object Probe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int): Double =
            word.length * sizePx * .5

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = true
    }

    private companion object {
        val EN = Lang("en")

        /** More presses than any page has stops. */
        const val MOST = 60
    }
}
