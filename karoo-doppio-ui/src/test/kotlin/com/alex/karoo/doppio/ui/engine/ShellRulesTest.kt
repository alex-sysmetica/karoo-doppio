package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Arrange
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Key.BACK
import com.alex.karoo.doppio.ui.Key.DOWN
import com.alex.karoo.doppio.ui.Key.SELECT
import com.alex.karoo.doppio.ui.Key.UP
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark.DOWN as TAB_DOWN
import com.alex.karoo.doppio.ui.TabMark.IDLE
import com.alex.karoo.doppio.ui.TabMark.LEFT
import com.alex.karoo.doppio.ui.TabMark.RIGHT
import com.alex.karoo.doppio.ui.TabMark.UP as TAB_UP
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.partOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The key and focus rules, a test or more each, on hand-made frames over a test context. Rules 1,
 * 22 and 23 have an Android half (the key table, the easing, the drag slop): these tests prove
 * what the engine sees of them.
 */
class ShellRulesTest {
    @Test
    fun rule01OnePressIsOneAction() {
        val rig = Rig("list" to { list(4) }).open("list", ring = true)
        assertEquals("a1", rig.press(DOWN).frame.focus?.id)
        assertEquals("a2", rig.press(DOWN).frame.focus?.id)
        rig.press(SELECT)
        assertEquals(listOf("a2"), rig.store.pressed)
        assertEquals("a1", rig.press(UP).frame.focus?.id)
        assertEquals(listOf("a2"), rig.store.pressed)
        assertEquals(listOf(Effect.Leave), rig.press(BACK).effects)
    }

    @Test
    fun rule02TheFocusOrderIsTheStopsWithLinksFirstAndNextLast() {
        val rig = Rig(
            "page" to {
                next()
                stop("a", 100.0)
                stop("b", 200.0, down = "d")
                stop("c", 300.0, up = "gone")
                stop("d", 400.0)
            },
        ).open("page", ring = true)
        val down = listOf(DOWN, DOWN, DOWN).map { rig.press(it).frame.focus?.id }
        assertEquals("the list order, a link first, Next last", listOf("b", "d", "next"), down)
        val up = listOf(UP, UP, UP).map { rig.press(it).frame.focus?.id }
        assertEquals("a link to no stop falls back to the order", listOf("d", "c", "b"), up)
    }

    @Test
    fun rule03AFreshEntryFocusesItsStartAndAMissingFocusFallsBack() {
        val rig = Rig(
            "home" to {
                stop("h0", 100.0) { Outcome(go = Place("list")) }
                stop("h1", 200.0) { Outcome(reset = Place("list")) }
            },
            "list" to {
                start = "a1"
                list(3)
            },
            "nostart" to {
                start = "none"
                next()
                list(2)
            },
        )
        rig.open("list", ring = true).send(ShellEvent.Refresh)
        assertEquals("a1", rig.focus)
        assertEquals("written back into the entry", StopId("a1"), rig.top.focus)
        assertFalse(rig.top.moved)
        assertNull("a fresh entry opens without the pill", rig.pill)

        rig.top { it.copy(focus = StopId("gone"), moved = true) }.send(ShellEvent.Refresh)
        assertEquals("a1", rig.focus)
        assertTrue("moved stays", rig.top.moved)
        assertEquals(PillWord.OPEN, rig.pill)

        rig.open("nostart").send(ShellEvent.Refresh)
        assertEquals("no start stop: the first stop of the focus order", "a0", rig.focus)

        rig.open("home", ring = true).press(DOWN, UP, SELECT)
        assertEquals("list", rig.screen)
        assertEquals("a1", rig.focus)
        assertFalse(rig.top.moved)
        assertTrue("a go builds the new top as no root", "list" to false in rig.built)
        assertFalse("list" to true in rig.built)

        rig.open("home", ring = true).top { it.copy(focus = StopId("h1"), moved = true) }
        rig.press(SELECT)
        assertEquals(1, rig.state.stack.size)
        assertFalse("a reset opens its entry with moved false", rig.top.moved)
        assertEquals("a reset builds the new top as the root", "list" to true, rig.built.last())
    }

    @Test
    fun rule04NoWrapAroundExceptByALink() {
        val rig = Rig("list" to { list(3) }).open("list", ring = true)
        assertEquals("a0", rig.press(UP).frame.focus?.id)
        assertEquals("a2", rig.press(DOWN, DOWN, DOWN, DOWN).frame.focus?.id)

        val picker = Rig(
            "picker" to {
                chip("c0", 30, up = "l0")
                chip("c1", 115)
                stop("l0", 200.0, up = "c0")
            },
        ).open("picker", ring = true)
        picker.press(UP)
        assertEquals("the strip's first stop goes down by its link", "l0", picker.focus)
    }

    @Test
    fun rule05OnlyStopsTakeTheFocusAndAnUnavailableOptionOnlySays() {
        val rig = Rig(
            "values" to {
                box("back", 683.0, h = 100.0, fixed = true)
                stop("v0", 100.0)
                box("greyed", 200.0)
                stop("v1", 300.0, pill = null) { Outcome(say = Note("unavailable")) }
            },
        ).open("values", ring = true)
        rig.press(DOWN)
        assertEquals("a control that does not apply is skipped", "v1", rig.focus)
        val said = rig.press(SELECT)
        assertEquals(listOf(Effect.Say(Note("unavailable"))), said.effects)
        assertEquals("v1", rig.focus)
        assertEquals(1, rig.state.stack.size)
        assertTrue(rig.state.ring)
        assertEquals("the back pill is never a stop", "v1", rig.press(DOWN).frame.focus?.id)

        val broken = Rig(
            "broken" to {
                stop("a", 100.0)
                strayStop("lost")
            },
        ).open("broken")
        val error = assertThrows(IllegalStateException::class.java) {
            broken.send(ShellEvent.Refresh)
        }
        assertTrue(error.message, "broken" in error.message!! && "lost" in error.message!!)
    }

    @Test
    fun rule06TheRingIsOneFlagThatCarriesOver() {
        val rig = Rig(
            "list" to { stop("a0", 100.0) { Outcome(go = Place("detail")) } },
            "detail" to { list(2) },
        ).open("list", ring = true)
        rig.press(SELECT)
        assertEquals("detail", rig.screen)
        assertTrue(rig.state.ring)
        rig.press(BACK)
        assertEquals("list", rig.screen)
        assertTrue(rig.state.ring)

        rig.send(ShellEvent.Tap(StopId("a0")))
        assertEquals("detail", rig.screen)
        assertFalse(rig.state.ring)
        rig.press(BACK)
        assertFalse(rig.state.ring)
    }

    @Test
    fun rule07ATapHidesTheRingClearsMovedAndPresses() {
        val rig = Rig(
            "home" to { stop("h0", 100.0) { Outcome(go = Place("list")) } },
            "list" to {
                stop("a0", 100.0)
                stop("sw", 200.0, pill = switch("sw")) { it.store.flags.toggle("sw"); null }
                stop("pop", 300.0) { Outcome(pop = 1) }
                target("greyed", 400.0) { Outcome(say = Note("why")) }
            },
        )
        fun moved(focus: String) = rig.also {
            it.state = ShellState(
                listOf(
                    Entry(Place("home"), focus = StopId("h0"), moved = true),
                    Entry(Place("list"), focus = StopId(focus), moved = true),
                ),
                ring = true,
            )
        }

        moved("sw").send(ShellEvent.Tap(StopId("a0")))
        assertFalse(rig.state.ring)
        assertEquals("a0", rig.focus)
        assertEquals(listOf("a0"), rig.store.pressed)
        assertTrue("on every entry", rig.state.stack.none { it.moved })
        assertNull(rig.pill)

        moved("a0").send(ShellEvent.Tap(StopId("pop")))
        assertEquals("home", rig.screen)
        assertFalse("cleared before the press popped", rig.top.moved)

        moved("sw").send(ShellEvent.TapPill)
        assertTrue("the pill is ●", "sw" in rig.store.flags)
        assertTrue(rig.state.ring)
        assertTrue(rig.top.moved)
        assertEquals(PillWord.TURN_OFF, rig.pill)

        moved("sw").send(ShellEvent.TapBack)
        assertEquals("home", rig.screen)
        assertFalse(rig.state.ring)
        assertFalse(rig.top.moved)

        moved("sw")
        val said = rig.send(ShellEvent.TapTarget(ElementId("greyed")))
        assertFalse(rig.state.ring)
        assertEquals("a touch target keeps the focus", "sw", rig.focus)
        assertEquals(listOf(Effect.Say(Note("why"))), said.effects)
        assertTrue(rig.state.stack.none { it.moved })

        val before = moved("sw").state
        rig.send(ShellEvent.Tap(StopId("gone")))
        assertEquals("a tap on no stop changes nothing", before, rig.state)
        rig.send(ShellEvent.TapTarget(ElementId("gone")))
        assertEquals("a tap on no target changes nothing", before, rig.state)
    }

    /** A part put elsewhere (KE-242) is a finger's as a tap is: the page's press gets both ends. */
    @Test
    fun rule07AFingerThatPutsAPartElsewhereHidesTheRing() {
        val rig = Rig(
            "row" to {
                box("parts", 60.0)
                stop("a0", 200.0)
                stop("a1", 300.0)
                arrange = Arrange(ElementId("parts")) { c, from, to ->
                    c.store.pressed += "$from to $to"
                    Outcome(view = c.view.copy(example = "$to"))
                }
            },
            "plain" to { stop("a0", 200.0) },
        )
        rig.open("row").press(Key.DOWN, Key.DOWN)
        assertTrue(rig.state.ring && rig.top.moved)
        rig.send(ShellEvent.Arrange(0, 2))
        assertEquals(listOf("0 to 2"), rig.store.pressed)
        assertFalse(rig.state.ring || rig.top.moved)
        assertEquals("the focus stays", "a1", rig.focus)
        assertEquals("2", rig.top.view.example)

        val before = rig.open("plain").press(Key.DOWN).state
        rig.send(ShellEvent.Arrange(0, 1))
        assertEquals("a page without parts stays as it is", before, rig.state)
    }

    /** A pick may say what the page under it is about from now on (KE-242). */
    @Test
    fun aPopMayChangeTheViewOfThePageItComesBackTo() {
        val rig = Rig(
            "under" to {
                stop("a0", 100.0)
                stop("a1", 200.0) { Outcome(go = Place("over")) }
            },
            "over" to {
                stop("b0", 100.0) { Outcome(pop = 1, under = ViewState(example = "2")) }
                stop("b1", 200.0) { Outcome(under = ViewState(example = "3")) }
            },
        )
        rig.open("under").press(Key.DOWN, Key.DOWN, Key.SELECT)
        rig.send(ShellEvent.Tap(StopId("b1")))
        assertNull("only with a pop", rig.top.view.example)
        rig.send(ShellEvent.Tap(StopId("b0")))
        assertEquals("under", rig.screen)
        assertEquals("2", rig.top.view.example)
        assertEquals("a1", rig.focus)
    }

    @Test
    fun rule08TheFirstArrowWithTheRingHiddenOnlyShowsIt() {
        val rig = Rig(
            "long" to {
                stop("a0", 100.0)
                stop("a1", 900.0)
            },
        )
        for (key in listOf(DOWN, UP)) {
            rig.open("long").top { it.copy(focus = StopId("a1")) }.press(key)
            assertTrue(rig.state.ring)
            assertEquals("$key does not move", "a1", rig.focus)
            assertEquals("$key scrolls the focus into view", 296, rig.top.scroll)
            assertTrue(rig.top.moved)
            assertEquals("the pill comes with the ring", PillWord.OPEN, rig.pill)
        }
    }

    @Test
    fun rule09TheFirstSelectWithTheRingHiddenOnlyShowsItOnAPageWithoutNext() {
        val rig = Rig(
            "page" to {
                stop("a0", 100.0)
                stop("a1", 900.0)
            },
        )
        rig.open("page").top { it.copy(focus = StopId("a1")) }.press(SELECT)
        assertTrue(rig.state.ring)
        assertEquals("a1", rig.focus)
        assertEquals(296, rig.top.scroll)
        assertTrue("nothing pressed", rig.store.pressed.isEmpty())
        assertFalse("moved does not change", rig.top.moved)
        assertNull(rig.pill)

        rig.open("page").top { it.copy(focus = StopId("a1")) }.send(ShellEvent.TapPill)
        assertTrue("the pill is ● while the ring is hidden too", rig.state.ring)
        assertEquals(296, rig.top.scroll)
        assertTrue("nothing pressed", rig.store.pressed.isEmpty())
    }

    @Test
    fun rule09WithTheRingHiddenSelectPressesNextWhereverTheFocusIs() {
        val rig = Rig(
            "page" to {
                stop("a0", 100.0)
                stop("a1", 200.0) { it.store.pressed += "a1"; Outcome(focus = StopId("next")) }
                next { Outcome(go = Place("then")) }
            },
            "then" to {
                start = "a1"
                list(2)
                next { Outcome(go = Place("end")) }
            },
            "end" to { list(1) },
        )
        for (focus in listOf("a0", "a1", "next")) {
            for (event in listOf(ShellEvent.Press(SELECT), ShellEvent.TapPill)) {
                rig.open("page").top { it.copy(focus = StopId(focus)) }.send(event)
                assertEquals("$event on $focus: Next is pressed", "then", rig.screen)
                assertFalse("it leaves no ring for the next page (rule 26)", rig.state.ring)
                assertNull(rig.pill)
            }
        }
        rig.press(SELECT)
        assertEquals("so ● alone goes on, page after page", "end", rig.screen)
        assertTrue("no other stop is pressed", rig.store.pressed.isEmpty())

        // ◀ comes back to the page with its focus where it was: ● goes on, ▼ starts there.
        rig.press(BACK)
        assertEquals("then", rig.screen)
        assertEquals("a1", rig.focus)
        assertFalse(rig.last.frame.ring)
        assertEquals("end", rig.press(SELECT).frame.screen.id)
        rig.press(BACK, DOWN)
        assertTrue(rig.last.frame.ring)
        assertEquals("▼ shows the ring on the page's own start", "a1", rig.focus)

        // With the ring showing ● presses the stop it is on.
        rig.open("page").press(DOWN, DOWN)
        assertEquals("a1", rig.focus)
        rig.press(SELECT)
        assertEquals(listOf("a1"), rig.store.pressed)
        assertEquals("page", rig.screen)
        assertEquals("its pick moves the ring to Next", "next", rig.focus)
        assertTrue(rig.last.frame.ring)
        assertEquals("then", rig.press(SELECT).frame.screen.id)

        // A tap hides the ring: ● does what Next says again, also where the tap left the focus.
        rig.open("page", ring = true).send(ShellEvent.Tap(StopId("a0")))
        assertEquals("a0", rig.focus)
        assertEquals("then", rig.press(SELECT).frame.screen.id)
    }

    @Test
    fun rule10BackActsAtOnceAndLeavesOnTheLastEntry() {
        val intro = setOf("welcome", "intro")
        val rig = Rig(
            "home" to {
                onBack = { Outcome(leave = true, say = Note("bye")) }
                stop("h0", 100.0)
            },
            "list" to { list(3) },
            "own" to {
                onBack = { Outcome(go = Place("list")) }
                list(1)
            },
            "welcome" to {
                start = "next"
                next { Outcome(go = Place("intro")) }
            },
            "intro" to {
                start = "next"
                next { Outcome(drop = { (it as Place).name in intro }, go = Place("lang")) }
            },
            "lang" to { list(2) },
        )
        rig.state = ShellState(
            listOf(
                Entry(Place("list"), focus = StopId("a2"), moved = true),
                Entry(Place("lang")),
            ),
        )
        rig.press(BACK)
        assertEquals("list", rig.screen)
        assertEquals("the entry under keeps its focus", "a2", rig.focus)
        assertTrue("and its moved", rig.top.moved)
        assertFalse("◀ does not touch the ring", rig.state.ring)

        rig.open("own", ring = true).press(BACK)
        assertEquals("the frame's own back action wins", listOf("own", "list"), rig.names())
        assertTrue(rig.state.ring)

        val before = rig.open("list").send(ShellEvent.Refresh).state
        val left = rig.press(BACK)
        assertEquals(listOf(Effect.Leave), left.effects)
        assertEquals("the state before the outcome", before, left.state)
        assertEquals("list", left.frame.screen.id)

        assertEquals(
            "said before it leaves",
            listOf(Effect.Say(Note("bye")), Effect.Leave),
            rig.open("home").press(BACK).effects,
        )

        rig.open("welcome").press(SELECT)
        assertEquals(listOf("welcome", "intro"), rig.names())
        rig.press(SELECT)
        assertEquals("drop, then go", listOf("lang"), rig.names())
        assertEquals("one entry left after the drop", listOf(Effect.Leave), rig.press(BACK).effects)
    }

    @Test
    fun rule11ArrowsScrollAPageWithoutStopsAndSelectDoesNothing() {
        val rig = Rig("text" to { box("p", 100.0, h = 1263.0) }).open("text")
        val scrolls = listOf(DOWN, DOWN, DOWN, UP).map { rig.press(it).frame.scroll }
        assertEquals(listOf(400, 699, 699, 299), scrolls)
        val before = rig.state
        rig.press(SELECT)
        assertEquals(before, rig.state)
        assertFalse("the ring stays hidden", rig.state.ring)
        assertFalse("moved does not change", rig.top.moved)
        assertNull(rig.focus)
        assertNull(rig.pill)
    }

    @Test
    fun rule12ArrowsPastTheEndsScrollToTheEndOfThePage() {
        val rig = Rig(
            "page" to {
                stop("a0", 100.0)
                stop("a1", 200.0)
                box("tail", 900.0, h = 163.0)
            },
        ).open("page", ring = true).top { it.copy(focus = StopId("a1")) }
        val down = listOf(DOWN, DOWN, DOWN).map { rig.press(it).frame.scroll }
        assertEquals(listOf(200, 399, 399), down)
        assertEquals("a1", rig.focus)
        assertEquals("the pill comes with the scroll", PillWord.OPEN, rig.pill)
        rig.top { it.copy(focus = StopId("a0")) }
        val up = listOf(UP, UP, UP).map { rig.press(it).frame.scroll }
        assertEquals(listOf(199, 0, 0), up)
    }

    @Test
    fun rule13TheFocusedElementIsKeptWhole() {
        fun rig(bar: Boolean = false, inset: Int? = null) = Rig(
            "page" to {
                hasBar = bar
                topInset = inset
                contentHeight = 1200
                stop("a0", 200.0)
                stop("a1", 700.5, h = 32.0)
                stop("a2", 1300.0)
                next()
            },
        ).open("page", ring = true)
        fun upFromA1(bar: Boolean = false, inset: Int? = null) =
            rig(bar, inset).top { it.copy(focus = StopId("a1"), scroll = 300) }.press(UP).frame

        assertEquals("no bar: 16 from the top", 184, upFromA1().scroll)
        assertEquals("a bar: 56 + 16", 128, upFromA1(bar = true).scroll)
        assertEquals("an inset: 150 + 16", 34, upFromA1(inset = 150).scroll)

        val page = rig()
        assertEquals("ends at 664, a half rounded up", 69, page.press(DOWN).frame.scroll)
        assertEquals("clamped to the frame's height", 400, page.press(DOWN).frame.scroll)
        val fixed = rig().top { it.copy(focus = StopId("a2"), scroll = 0) }.press(DOWN).frame
        assertEquals("next", fixed.focus?.id)
        assertEquals("a fixed element never scrolls, though it ends below 664", 0, fixed.scroll)

        val zones = Rig(
            "zones" to {
                contentHeight = 2000
                stop("a0", 100.0)
                segmented("z", 601.0, n = 2)
                stop("a1", 1000.0)
            },
        ).open("zones", ring = true)
        assertEquals("an option ends at 664, not its box", 8, zones.press(DOWN).frame.scroll)
        assertEquals("z-0", zones.focus)
        zones.top { it.copy(focus = StopId("a1"), scroll = 700) }
        assertEquals("an option's top on the limit, not the box", 590, zones.press(UP).frame.scroll)
        assertEquals("z-1", zones.focus)
    }

    @Test
    fun rule14AChipTakesTheFocusAndTheStripScrollsItWhole() {
        val rig = Rig(
            "picker" to {
                topInset = 150
                contentHeight = 1500
                (0..7).forEach { chip("c$it", 30 + 85 * it) }
                stop("l0", 200.0)
            },
        ).open("picker", ring = true).top { it.copy(focus = StopId("c4"), scroll = 100) }
        rig.press(DOWN)
        assertEquals("c5", rig.focus)
        assertEquals(71, rig.last.frame.stripScroll)
        assertEquals(71, rig.top.view.stripScroll)
        assertEquals("the chips are built at the new scroll", 384.0, rig.element("c5").rect.x, 0.0)
        assertEquals("the page does not scroll", 100, rig.top.scroll)
        assertEquals("whole already", 71, rig.press(UP).frame.stripScroll)

        rig.top { it.copy(focus = StopId("c2"), view = ViewState(stripScroll = 241)) }
        assertEquals("30 from the left", 85, rig.press(UP).frame.stripScroll)
        rig.top { it.copy(focus = StopId("c6"), view = ViewState()) }
        assertEquals("450 on the right, the largest", 241, rig.press(DOWN).frame.stripScroll)
    }

    @Test
    fun rule15SelectOnAChipAppliesItsFilterFromTheTopOfThePage() {
        val rig = Rig(
            "picker" to {
                topInset = 150
                contentHeight = 2000
                val filter = ctx.view.filter
                chip("c0", 30) { Outcome(view = it.view.copy(filter = "k0")) }
                chip("c1", 115, pill = if (filter == "k1") PillWord.SHOW_ALL else PillWord.FILTER) {
                    if (filter == "k1") {
                        Outcome(
                            view = it.view.copy(filter = null), scroll = 0, focus = StopId("c1"),
                        )
                    } else {
                        Outcome(
                            view = it.view.copy(filter = "k1"), scroll = 0,
                            focus = StopId("i0"), say = Note("Showing k1"),
                        )
                    }
                }
                if (filter == null) {
                    stop("x0", 200.0)
                    stop("i0", 1500.0)
                } else {
                    stop("i0", 900.0)
                    stop("i1", 1000.0)
                }
            },
        ).open("picker", ring = true).top { it.copy(focus = StopId("c1"), scroll = 600) }
        val said = rig.press(SELECT)
        assertEquals("k1", rig.top.view.filter)
        assertEquals("i0", rig.focus)
        assertEquals("scroll 0, then the focus kept whole", 296, rig.top.scroll)
        assertEquals(listOf(Effect.Say(Note("Showing k1"))), said.effects)
        assertEquals("built with the filter", listOf("c0", "c1", "i0", "i1"), rig.stops())

        rig.top { it.copy(focus = StopId("c1")) }.press(SELECT)
        assertNull("the picked chip shows all", rig.top.view.filter)
        assertEquals("c1", rig.focus)
        assertEquals(0, rig.top.scroll)

        rig.top { it.copy(focus = StopId("c0"), view = ViewState(stripScroll = 500)) }
        assertEquals(
            "the outcome's strip scroll is clamped: the strip fits, so 0",
            0, rig.press(SELECT).frame.stripScroll,
        )
    }

    @Test
    fun rule16TheLinksBetweenTheStripAndTheList() {
        val rig = Rig(
            "picker" to {
                topInset = 150
                chip("c0", 30, up = "l0")
                chip("c1", 115)
                chip("c2", 200)
                stop("l0", 200.0, up = "c1")
                stop("l1", 300.0)
            },
        ).open("picker", ring = true)
        fun from(stop: String, key: Key) =
            rig.top { it.copy(focus = StopId(stop)) }.press(key).frame.focus?.id

        assertEquals("▲ from the list goes to the picked chip", "c1", from("l0", UP))
        assertEquals("▲ on the strip's first stop goes down", "l0", from("c0", UP))
        assertEquals("▼ on the last chip goes into the list", "l0", from("c2", DOWN))
        assertEquals("l0", from("l1", UP))
    }

    @Test
    fun rule17SelectOnAHeaderFoldsItsSection() {
        val rig = Rig(
            "picker" to {
                val open = "k0" !in ctx.view.folded
                stop("h0", 200.0, pill = if (open) PillWord.COLLAPSE else PillWord.EXPAND) {
                    val folded = if (open) it.view.folded + "k0" else it.view.folded - "k0"
                    val said = Note(if (open) "folded" else "open")
                    Outcome(view = it.view.copy(folded = folded), say = said)
                }
                if (open) {
                    stop("i0", 264.0)
                    stop("i1", 364.0)
                }
                stop("h1", if (open) 468.0 else 264.0)
            },
        ).open("picker", ring = true).top { it.copy(moved = true) }
        val folded = rig.press(SELECT)
        assertEquals(setOf("k0"), rig.top.view.folded)
        assertEquals("h0", rig.focus)
        assertEquals(PillWord.EXPAND, rig.pill)
        assertEquals(listOf(Effect.Say(Note("folded"))), folded.effects)
        assertEquals("a folded section's items are no stops", listOf("h0", "h1"), rig.stops())
        assertEquals("h1", rig.press(DOWN).frame.focus?.id)
        rig.press(UP, SELECT)
        assertEquals(emptySet<String>(), rig.top.view.folded)
        assertEquals(PillWord.COLLAPSE, rig.pill)
    }

    @Test
    fun rule18AChoiceMovesTheFocusPopsOrStaysAsItsOutcomeSays() {
        val rig = Rig(
            "setup" to {
                contentHeight = 1200
                choice("o0", 100.0) { Outcome(focus = StopId("next")) }
                choice("o1", 200.0) { Outcome(focus = StopId("next")) }
                next()
            },
            "zones" to {
                val picked = ctx.store.flags.firstOrNull { it.startsWith("z") }
                listOf("z0", "z1").forEachIndexed { i, id ->
                    choice(id, 100.0 + 100 * i) {
                        if (picked == id) Outcome(focus = StopId("next")) else null
                    }
                }
                next()
            },
            "field" to { stop("rMain", 100.0) { Outcome(go = Place("blends")) } },
            "blends" to {
                stop("b0", 100.0, pill = PillWord.SELECT) { Outcome(pop = 1) }
                stop("b1", 200.0, pill = PillWord.SELECT) { Outcome(pop = 1) }
            },
            "style" to {
                choice("s0", 100.0) { null }
                choice("s1", 200.0) { null }
            },
        )
        rig.open("setup", ring = true).top { it.copy(focus = StopId("o1"), scroll = 100) }
        rig.press(SELECT)
        assertTrue("o1" in rig.store.flags)
        assertEquals("the focus moves to Next", "next", rig.focus)
        assertEquals("Next is fixed: the page stays", 100, rig.top.scroll)

        rig.open("zones", ring = true).top { it.copy(focus = StopId("z1")) }.press(SELECT)
        assertEquals("a new choice keeps the focus", "z1", rig.focus)
        rig.press(SELECT)
        assertEquals("● on the picked one moves it to Next", "next", rig.focus)

        rig.open("field", ring = true).press(SELECT, DOWN, SELECT)
        assertEquals("a picker pops on a choice", "field", rig.screen)
        assertEquals("rMain", rig.focus)
        rig.open("blends", ring = true).press(SELECT)
        assertEquals("a pop never removes the last entry", listOf("blends"), rig.names())
        assertTrue(rig.last.effects.isEmpty())

        rig.open("style", ring = true).top { it.copy(focus = StopId("s1"), moved = true) }
        rig.press(SELECT)
        assertEquals("the choice stays", "s1", rig.focus)
        assertNull("the current choice has no pill", rig.pill)
    }

    @Test
    fun rule19TheTabsShowWhatTheTopButtonsDo() {
        val rig = Rig(
            "list" to { list(3) },
            "long" to {
                list(2)
                box("tail", 1000.0, h = 63.0)
            },
            "picker" to {
                chip("c0", 30, up = "l0")
                chip("c1", 115)
                chip("c2", 200)
                stop("l0", 200.0, up = "c0")
            },
            "text" to { box("p", 100.0, h = 1263.0) },
        )
        rig.store.arrows = true
        fun tabs(screen: String, focus: String? = null, ring: Boolean = true) =
            rig.open(screen, ring = ring).top { it.copy(focus = focus?.let(::StopId)) }
                .send(ShellEvent.Refresh).frame.tabs

        assertEquals("the ring hidden: ▲ ▼", Tabs(TAB_UP, TAB_DOWN), tabs("list", ring = false))
        assertEquals(Tabs(IDLE, TAB_DOWN), tabs("list", "a0"))
        assertEquals(Tabs(TAB_UP, TAB_DOWN), tabs("list", "a1"))
        assertEquals(Tabs(TAB_UP, IDLE), tabs("list", "a2"))

        assertEquals("the page can still scroll", Tabs(TAB_UP, TAB_DOWN), tabs("long", "a1"))
        rig.press(DOWN, DOWN)
        assertEquals(Tabs(TAB_UP, IDLE), rig.last.frame.tabs)

        assertEquals(Tabs(LEFT, RIGHT), tabs("picker", "c1"))
        assertEquals("the first chip leads down", Tabs(TAB_DOWN, RIGHT), tabs("picker", "c0"))
        assertEquals("the last chip goes down", Tabs(LEFT, TAB_DOWN), tabs("picker", "c2"))

        assertEquals("no stops: the real state", Tabs(IDLE, TAB_DOWN), tabs("text", ring = false))
        rig.press(DOWN, DOWN)
        assertEquals(Tabs(TAB_UP, IDLE), rig.last.frame.tabs)
    }

    @Test
    fun rule20TheActionPillShowsWithTheRingAfterAnArrow() {
        val rig = Rig(
            "home" to {
                stop("h0", 100.0) { Outcome(go = Place("settings")) }
                stop("h1", 200.0)
            },
            "settings" to {
                stop("sw", 100.0, pill = switch("sw")) { it.store.flags.toggle("sw"); null }
                stop("cur", 200.0, pill = null)
                stop("row", 300.0)
            },
            "text" to { box("p", 100.0, h = 1263.0) },
            "intro" to {
                start = "next"
                stop("skip", 20.0, pill = PillWord.SETUP, fixed = true)
                next()
            },
        )
        for ((arrows, words) in listOf(false to false, true to true)) {
            rig.store.arrows = arrows
            rig.store.words = words
            val at = "switches $arrows, $words"
            rig.open("home", ring = true).press(DOWN, UP)
            assertEquals(at, PillWord.OPEN, rig.pill)
            rig.press(SELECT)
            assertNull("$at: none on a screen ● opened", rig.pill)
            assertNull("$at: none on a stop without a word", rig.press(DOWN).frame.pill)
            assertEquals(at, PillWord.TURN_ON, rig.press(UP).frame.pill?.word)
            assertEquals("$at: ● keeps it", PillWord.TURN_OFF, rig.press(SELECT).frame.pill?.word)
            rig.send(ShellEvent.TapPill)
            assertEquals("$at: so does the pill", PillWord.TURN_ON, rig.pill)
            rig.press(BACK)
            assertEquals("$at: back where it was", PillWord.OPEN, rig.pill)

            rig.send(ShellEvent.Tap(StopId("h1")))
            assertNull("$at: none after a tap", rig.pill)
            rig.press(SELECT)
            assertTrue(rig.state.ring)
            assertNull("$at: none when ● brings the ring back", rig.pill)
            rig.press(DOWN)
            assertEquals("$at: the arrow that only scrolls", PillWord.OPEN, rig.pill)
            rig.send(ShellEvent.Tap(StopId("h1")))
            rig.press(UP)
            assertEquals("$at: the arrow that brings the ring", PillWord.OPEN, rig.pill)
            assertEquals("h1", rig.focus)

            rig.open("text").press(DOWN)
            assertNull("$at: none without stops", rig.pill)

            rig.open("intro", ring = true).press(UP)
            assertEquals("$at: in the static pill's place", PillWord.SETUP, rig.pill)
            assertNotNull(rig.last.frame.screen.stops.single { it.isNext })
            assertNull("$at: none on Next itself", rig.press(DOWN).frame.pill)
        }
    }

    @Test
    fun rule21TheTwoSwitchesDecideTheTabsAndTheWordsOnly() {
        val words = PillWord.entries
        val rig = Rig(
            "all" to {
                words.forEachIndexed { i, word -> stop("w$i", 100.0 + 70 * i, pill = word) }
            },
            "settings" to {
                stop("sTabs", 100.0, pill = turn(ctx.topButtonArrows)) {
                    it.store.arrows = !it.store.arrows
                    null
                }
                stop("sText", 200.0, pill = turn(ctx.buttonText)) {
                    it.store.words = !it.store.words
                    null
                }
            },
        )
        for (on in listOf(false, true)) {
            rig.store.words = on
            rig.open("all", ring = true).press(DOWN, UP)
            assertNull("Top button arrows off", rig.last.frame.tabs)
            words.forEach { word ->
                val spec = PillSpec(word, word.mark, FixedTexts.pill(word), showWord = on)
                assertEquals(spec, rig.last.frame.pill)
                rig.press(DOWN)
            }
        }

        rig.store.arrows = false
        rig.store.words = false
        rig.open("settings", ring = true).press(DOWN, UP)
        assertNull(rig.last.frame.tabs)
        assertEquals("neither switch hides the pill", PillWord.TURN_ON, rig.pill)
        val tabs = rig.press(SELECT).frame
        assertEquals("the switch shows in the same step", Tabs(IDLE, TAB_DOWN), tabs.tabs)
        val off = PillWord.TURN_OFF
        assertEquals(PillSpec(off, off.mark, "Turn off", showWord = false), tabs.pill)
        val text = rig.press(DOWN, SELECT).frame
        assertEquals(PillSpec(off, off.mark, "Turn off", showWord = true), text.pill)
    }

    @Test
    fun rule22TheFrameCarriesTheTargetScrollTheHostEasesTo() {
        val rig = Rig(
            "long" to {
                stop("a0", 100.0)
                stop("a1", 900.0)
            },
            "text" to { box("p", 100.0, h = 1263.0) },
        ).open("long", ring = true)
        val moved = rig.press(DOWN)
        assertEquals("one step to the end value", 296, moved.frame.scroll)
        assertEquals(moved.state.stack.last().scroll, moved.frame.scroll)
        assertEquals(400, rig.open("text").press(DOWN).frame.scroll)
        assertEquals(300, EngineDims.SCROLL_MS)
    }

    @Test
    fun rule23ADragScrollsTheStripOrThePageAndPressesNothing() {
        val rig = Rig(
            "picker" to {
                (0..7).forEach { chip("c$it", 30 + 85 * it) }
                stop("l0", 200.0)
                box("tail", 900.0, h = 163.0)
            },
            "list" to { list(2) },
        ).open("picker", ring = true).top { it.copy(moved = true) }
        val dragged = rig.send(ShellEvent.StripDrag(start = 0, dx = -200))
        assertEquals(200, dragged.frame.stripScroll)
        assertEquals(200, rig.top.view.stripScroll)
        assertEquals("the chips are built at the new scroll", -170.0, rig.element("c0").rect.x, 0.0)
        assertTrue("it presses nothing", rig.store.pressed.isEmpty())
        assertEquals("c0", rig.focus)
        assertTrue(rig.state.ring)
        assertTrue(rig.top.moved)
        rig.send(ShellEvent.StripDrag(200, -900))
        assertEquals("clamped to the last chip", 241, rig.top.view.stripScroll)
        assertEquals(0, rig.send(ShellEvent.StripDrag(241, 300)).frame.stripScroll)
        rig.top { it.copy(view = ViewState(stripScroll = 100)) }
        assertEquals("from its start", 50, rig.send(ShellEvent.StripDrag(0, -50)).frame.stripScroll)
        assertEquals(6, EngineDims.DRAG_SLOP)

        val scrolls = listOf(-150, -500, 1000).map {
            rig.send(ShellEvent.PageDrag(it)).frame.scroll
        }
        assertEquals("against the finger, clamped", listOf(150, 399, 0), scrolls)
        assertTrue(rig.state.ring)
        assertTrue(rig.top.moved)
        assertTrue(rig.store.pressed.isEmpty())

        rig.open("list").send(ShellEvent.StripDrag(0, -200))
        assertEquals("no strip, nothing to drag", 0, rig.top.view.stripScroll)
        assertFalse(rig.state.ring)
    }

    @Test
    fun rule24AGoOpensACentredFrameWithItsStartHalfwayDown() {
        val rig = Rig(
            "field" to {
                stop("pick", 100.0) { Outcome(go = Place("picker")) }
                stop("reset", 200.0) { Outcome(reset = Place("picker")) }
                stop("plain", 300.0) { Outcome(go = Place("plain")) }
            },
            "picker" to {
                centreStart = true
                topInset = 150
                start = "s"
                chip("c0", 30) { Outcome(view = it.view.copy(filter = "k0")) }
                stop("a", 200.0)
                stop("s", 444.0, h = 64.0) { Outcome(go = Place("detail")) }
                box("tail", 2000.0)
            },
            "plain" to {
                start = "s"
                stop("a", 100.0)
                stop("s", 444.0, h = 64.0)
                box("tail", 2000.0)
            },
            "detail" to { list(1) },
        )
        rig.open("field", ring = true).press(SELECT)
        assertEquals("picker", rig.screen)
        assertEquals("s", rig.focus)
        assertEquals("476 − 407", 69, rig.top.scroll)

        rig.top { it.copy(scroll = 270) }.press(SELECT, BACK)
        assertEquals("picker", rig.screen)
        assertEquals("not again on a pop", 270, rig.top.scroll)
        rig.top { it.copy(focus = StopId("c0")) }.press(SELECT)
        assertEquals("k0", rig.top.view.filter)
        assertEquals("not on a filter change", 270, rig.top.scroll)

        rig.open("field", ring = true).top { it.copy(focus = StopId("reset")) }.press(SELECT)
        assertEquals("not on a reset", 0, rig.top.scroll)
        rig.open("field", ring = true).top { it.copy(focus = StopId("plain")) }.press(SELECT)
        assertEquals("only where the frame asks", 0, rig.top.scroll)
    }

    /** As little as it takes: the picture over the choices stays in sight (KE-240). */
    @Test
    fun aGoOpensAWholeStartFrameNoFurtherDownThanItsStartNeeds() {
        fun page(pick: String): FrameBuilder.() -> Unit = {
            wholeStart = true
            start = pick
            stop("off", 500.0, h = 90.0)
            stop("on", 600.0, h = 90.0)
            box("tail", 900.0)
        }
        for ((pick, scroll) in listOf("off" to 0, "on" to 690 - Dims.BOTTOM)) {
            val rig = Rig(
                "field" to { stop("go", 100.0) { Outcome(go = Place("page")) } },
                "page" to page(pick),
            )
            rig.open("field", ring = true).press(SELECT)
            assertEquals(pick, rig.focus)
            assertEquals(pick, scroll, rig.top.scroll)
        }
    }

    @Test
    fun rule25AFrameWithoutTheRingScrollsOnArrowsAndPressesItsStartOnSelect() {
        val rig = Rig(
            "welcome" to {
                showsRing = false
                start = "next"
                box("picture", 0.0, h = 460.0)
                box("tail", 1200.0)
                next { Outcome(go = Place("intro1")) }
            },
            "intro1" to {
                list(2)
                next()
            },
        )
        rig.open("welcome").press(DOWN)
        assertFalse("▼ shows no ring", rig.last.frame.ring)
        assertFalse(rig.state.ring)
        assertEquals("▼ scrolls the page", EngineDims.STEP_PAGE, rig.top.scroll)
        assertEquals("the focus stays on the start", "next", rig.focus)
        assertNull("no contextual pill", rig.pill)
        rig.press(UP)
        assertEquals("▲ scrolls back", 0, rig.top.scroll)
        assertFalse(rig.last.frame.ring)
        rig.press(SELECT)
        assertEquals("● presses the start stop", "intro1", rig.screen)

        rig.open("welcome", ring = true).press(DOWN)
        assertFalse("a ring from another page never shows here", rig.last.frame.ring)
        assertNull(rig.pill)
        assertTrue("the state keeps it", rig.state.ring)
        rig.press(SELECT)
        assertEquals("intro1", rig.screen)
        assertFalse("Let's roll is a pill: none on the next page (rule 26)", rig.last.frame.ring)
    }

    @Test
    fun rule26APillPressedByItsKeyLeavesNoRingForThePageItOpens() {
        val rig = Rig(
            "setup" to {
                skip { Outcome(go = Place("home")) }
                stop("a0", 100.0)
                next { Outcome(go = Place("then")) }
            },
            "then" to {
                list(2)
                next()
            },
            "home" to { list(2) },
            "rows" to { stop("r0", 100.0) { Outcome(go = Place("then")) } },
        )
        rig.open("setup", ring = true).top { it.copy(focus = StopId("next")) }.press(SELECT)
        assertEquals("then", rig.screen)
        assertFalse("Next leaves no ring", rig.state.ring)
        assertFalse(rig.last.frame.ring)
        assertNull(rig.pill)
        rig.press(DOWN)
        assertTrue("▼ brings it back, on the start (rule 8)", rig.last.frame.ring)
        assertEquals("a0", rig.focus)

        rig.open("setup", ring = true).top { it.copy(focus = StopId("skip")) }.press(SELECT)
        assertEquals("home", rig.screen)
        assertFalse("Skip leaves no ring", rig.state.ring)

        rig.open("setup", ring = true).top { it.copy(focus = StopId("skip")) }
            .send(ShellEvent.TapPill)
        assertEquals("the contextual pill presses Skip as ● does", "home", rig.screen)
        assertFalse(rig.state.ring)

        rig.open("rows", ring = true).press(SELECT)
        assertEquals("then", rig.screen)
        assertTrue("any other stop keeps it", rig.state.ring)
    }

    @Test
    fun rule27AfterAFingerDragTheKeysLandOnWhatTheRiderSees() {
        val rig = Rig("list" to { list(20) })
        // At scroll 1010, a9 (y 1000) is cut by the screen's top; a10 shows whole at 90.
        rig.open("list").send(ShellEvent.PageDrag(-1010))
        assertTrue(rig.top.dragged)
        assertEquals("▼ lands, the page stays", "a10", rig.press(DOWN).frame.focus?.id)
        assertEquals(1010, rig.last.frame.scroll)
        assertTrue(rig.last.frame.ring)
        assertFalse(rig.top.dragged)
        assertEquals("then goes on", "a11", rig.press(DOWN).frame.focus?.id)

        rig.open("list", ring = true).send(ShellEvent.PageDrag(-1010))
        assertEquals("▲ lands there too", "a10", rig.press(UP).frame.focus?.id)

        rig.open("list", ring = true).send(ShellEvent.PageDrag(-1010))
        assertEquals("● lands there", "a10", rig.press(SELECT).frame.focus?.id)
        assertEquals("and presses nothing", emptyList<String>(), rig.store.pressed)
        assertEquals(1010, rig.last.frame.scroll)
    }

    /** A row above and one under a switch of four options that is one stop as a whole. */
    private fun switches() = Rig(
        "style" to {
            stop("over", 100.0)
            segmented("size", 200.0, n = 4, start = 1)
            stop("under", 300.0)
        },
    ).also { it.store.arrows = true }

    @Test
    fun rule28TheKeysPassASwitchInOneStep() {
        val rig = switches().open("style", ring = true)
        assertEquals("size", rig.press(DOWN).frame.focus?.id)
        assertEquals(PillWord.CHANGE, rig.pill)
        assertEquals(Tabs(TAB_UP, TAB_DOWN), rig.last.frame.tabs)
        assertEquals(WHOLE, rig.last.frame.screen.partOf(StopId("size")))
        assertEquals(0, rig.last.frame.screen.partOf(StopId("size-0")))
        assertEquals("under", rig.press(DOWN).frame.focus?.id)
        assertEquals("size", rig.press(UP).frame.focus?.id)
        assertEquals("over", rig.press(UP).frame.focus?.id)
    }

    @Test
    fun rule28SelectGoesInsideAndTheKeysStayThere() {
        val rig = switches().open("style", ring = true)
        assertEquals("on the option it has", "size-1", rig.press(DOWN, SELECT).frame.focus?.id)
        assertEquals(PillWord.SELECT, rig.pill)
        assertEquals(Tabs(LEFT, RIGHT), rig.last.frame.tabs)
        assertEquals("size-0", rig.press(UP).frame.focus?.id)
        assertEquals(Tabs(IDLE, RIGHT), rig.last.frame.tabs)
        assertEquals("▲ ends at the first", "size-0", rig.press(UP).frame.focus?.id)
        assertEquals("size-3", rig.press(DOWN, DOWN, DOWN).frame.focus?.id)
        assertEquals(Tabs(LEFT, IDLE), rig.last.frame.tabs)
        assertEquals("▼ ends at the last", "size-3", rig.press(DOWN).frame.focus?.id)
        assertEquals("nothing is picked", emptyList<String>(), rig.store.pressed)
        assertEquals("the pill goes inside as ● does", "size-1", switches().run {
            open("style", ring = true).press(DOWN)
            send(ShellEvent.TapPill).frame.focus?.id
        })
    }

    @Test
    fun rule28SelectPicksAndComesOutAndBackOnlyComesOut() {
        val rig = switches().open("style", ring = true)
        assertEquals("size", rig.press(DOWN, SELECT, DOWN, SELECT).frame.focus?.id)
        assertEquals(listOf("size-2"), rig.store.pressed)
        assertTrue(rig.last.frame.ring)
        assertEquals(PillWord.CHANGE, rig.pill)
        assertEquals("under", rig.press(DOWN).frame.focus?.id)

        val out = switches().open("home", "style", ring = true)
        assertEquals("size", out.press(DOWN, SELECT, DOWN, BACK).frame.focus?.id)
        assertEquals("style", out.screen)
        assertEquals(emptyList<String>(), out.store.pressed)
        out.press(SELECT)
        assertEquals("the back pill too", "size", out.send(ShellEvent.TapBack).frame.focus?.id)
        assertEquals("style", out.screen)
    }

    @Test
    fun rule28AFingerPicksAnOptionAtOnce() {
        val rig = switches().open("style", ring = true)
        assertEquals("size", rig.send(ShellEvent.Tap(StopId("size-3"))).frame.focus?.id)
        assertEquals(listOf("size-3"), rig.store.pressed)
        assertFalse(rig.last.frame.ring)
        assertEquals("▼ shows the whole switch", "size", rig.press(DOWN).frame.focus?.id)
        assertTrue(rig.last.frame.ring)
    }

    /** Beside a static Next ◀ first lets go of a switch, and ● is Next again (KE-214). */
    @Test
    fun rule30BackLetsGoOfASwitchSoSelectGoesOn() {
        val rig = Rig(
            "first" to { stop("x", 100.0) },
            "page" to {
                group("a", 100.0, n = 2, start = 0)
                group("b", 300.0, n = 2, start = 0)
                stop("row", 500.0)
                next()
            },
        )
        rig.open("first", "page", ring = true)
        rig.press(DOWN)
        assertEquals("b", rig.focus)
        val let = rig.press(BACK).frame
        assertFalse(let.ring)
        assertEquals("page", rig.screen)
        rig.press(SELECT)
        assertEquals(listOf("next"), rig.store.pressed)
        assertTrue("▼ takes it up again", rig.press(DOWN).frame.ring)
        assertEquals("b", rig.focus)
        rig.press(BACK, BACK)
        assertEquals("the second one leaves", "first", rig.screen)
    }

    /** ▲ past the first stop lets go of the ring too, once the page is at its top (KE-214). */
    @Test
    fun rule30UpPastTheFirstStopLetsGoOfTheRing() {
        for (hasNext in listOf(true, false)) {
            val rig = Rig(
                "page" to {
                    stop("a", 100.0)
                    stop("b", 700.0)
                    stop("c", 1300.0)
                    if (hasNext) next()
                },
            )
            rig.open("page", ring = true).press(DOWN, DOWN, UP, UP)
            assertEquals("a", rig.focus)
            while (rig.top.scroll > 0) assertTrue(rig.press(UP).frame.ring)
            assertEquals(!hasNext, rig.press(UP).frame.ring)
            if (!hasNext) continue
            rig.press(SELECT)
            assertEquals(listOf("next"), rig.store.pressed)
            assertTrue("▼ takes it up again", rig.press(DOWN).frame.ring)
            assertEquals("a", rig.focus)
        }
    }

    /** A finger dragged the switch away: its ring does not show, so there is none to let go of. */
    @Test
    fun rule30ASwitchOutOfSightDoesNotHoldBack() {
        val rig = Rig(
            "first" to { stop("x", 100.0) },
            "page" to {
                group("a", 100.0, n = 2, start = 0)
                stop("row", 1500.0)
                next()
            },
        )
        rig.open("first", "page", ring = true)
        assertEquals("a", rig.send(ShellEvent.PageDrag(-600)).frame.focus?.id)
        assertEquals("out of sight", 600, rig.top.scroll)
        rig.press(BACK)
        assertEquals("first", rig.screen)
    }

    @Test
    fun rule30FromAnyOtherStopAndWithoutNextBackLeavesAtOnce() {
        for (hasNext in listOf(true, false)) {
            val rig = Rig(
                "first" to { stop("x", 100.0) },
                "page" to {
                    group("a", 100.0, n = 2, start = 0)
                    stop("row", 300.0)
                    if (hasNext) next()
                },
            )
            rig.open("first", "page", ring = true)
            rig.press(DOWN)
            assertEquals("row", rig.focus)
            rig.press(BACK)
            assertEquals("first", rig.screen)
            rig.open("first", "page", ring = true)
            rig.press(BACK)
            assertEquals(if (hasNext) "page" else "first", rig.screen)
        }
    }

    /** Options that are elements of their own, in a group round them (KE-147). */
    @Test
    fun rule28AGroupOfCardsIsOneStopToo() {
        val rig = Rig(
            "style" to {
                stop("over", 100.0)
                group("size", 200.0, n = 3, start = 1)
                stop("under", 460.0)
            },
        ).also { it.store.arrows = true }.open("style", ring = true)
        assertEquals("size", rig.press(DOWN).frame.focus?.id)
        val screen = rig.last.frame.screen
        assertEquals("no tap presses the whole", WHOLE, screen.partOf(StopId("size")))
        assertEquals(0, screen.partOf(StopId("size-2")))
        assertEquals("under", rig.press(DOWN).frame.focus?.id)

        assertEquals("size-1", rig.press(UP, SELECT).frame.focus?.id)
        assertEquals("one under the other", Tabs(TAB_UP, TAB_DOWN), rig.last.frame.tabs)
        assertEquals("size-2", rig.press(DOWN, DOWN).frame.focus?.id)
        assertEquals(Tabs(TAB_UP, IDLE), rig.last.frame.tabs)
        assertEquals("size", rig.press(SELECT).frame.focus?.id)
        assertEquals(listOf("size-2"), rig.store.pressed)
        assertEquals("size", rig.press(SELECT, UP, BACK).frame.focus?.id)
        assertEquals("a tap picks", "size", rig.send(ShellEvent.Tap(StopId("size-0"))).frame.focus?.id)
        assertEquals(listOf("size-2", "size-0"), rig.store.pressed)
    }

    @Test
    fun rule28AfterADragTheKeysLandOnTheWholeSwitch() {
        val rig = Rig(
            "style" to {
                list(8)
                segmented("size", 900.0, n = 4, start = 0)
                repeat(8) { stop("b$it", 1000.0 + 100 * it) }
            },
        )
        rig.open("style", ring = true).send(ShellEvent.PageDrag(-850))
        assertEquals("size", rig.press(DOWN).frame.focus?.id)
        assertEquals("size-0", rig.press(SELECT).frame.focus?.id)
        rig.send(ShellEvent.PageDrag(850))
        assertEquals("dragged away: it leaves the inside", "a0", rig.press(UP).frame.focus?.id)
    }

    /**
     * A page whose options, each a press on a flag of its own, put 206 px of rows over themselves
     * while a flag is set, as a field's own style does; and one that is always the same.
     */
    private fun own(open: () -> Outcome? = { null }) = Rig(
        "style" to {
            val rows = if (ctx.store.flags.isEmpty()) 0.0 else 206.0
            if (rows > 0) stop("shared", 100.0)
            repeat(12) { k ->
                stop("o$k", 100.0 + rows + 100 * k) {
                    it.store.flags.toggle("o$k")
                    open()
                }
            }
            chip("chip", 30) { it.store.flags.toggle("chip"); null }
            stop("fixed", 600.0, fixed = true) { it.store.flags.toggle("fixed"); null }
        },
    )

    /** Where the rider sees the stop [id]. */
    private fun Rig.seen(id: String): Double = element(id).rect.y - top.scroll

    @Test
    fun rule29APressLeavesItsStopWhereItWas() {
        val byKey = { rig: Rig, id: String ->
            rig.top { it.copy(focus = StopId(id), moved = true) }.press(SELECT)
        }
        val byTap = { rig: Rig, id: String -> rig.send(ShellEvent.Tap(StopId(id))) }
        for (press in listOf(byKey, byTap)) for (say in listOf(null, Outcome(say = Note("done")))) {
            val rig = own { say }.open("style", ring = true)
            rig.send(ShellEvent.PageDrag(-300))
            rig.top { it.copy(dragged = false) }
            press(rig, "o6")
            assertEquals("the rows are over it", 906.0, rig.element("o6").rect.y, 0.0)
            assertEquals("and it stands where it was", 400.0, rig.seen("o6"), 0.0)
            assertEquals(506, rig.top.scroll)
            assertEquals(206, rig.last.frame.anchored)
            assertEquals("the page is built as often", listOf("style", "style"), rig.builds)
            press(rig, "o6")
            assertEquals("they go again", 400.0, rig.seen("o6"), 0.0)
            assertEquals(300, rig.top.scroll)
            assertEquals(-206, rig.last.frame.anchored)
            press(rig, "o6")
            press(rig, "o7")
            assertEquals("nothing moved", 0, rig.last.frame.anchored)
        }
    }

    /** The page goes no further than its top: what is missing there, the stop moves up. */
    @Test
    fun rule29AStopFollowsThePageAsFarAsItGoes() {
        val rig = own().open("style", ring = true)
        rig.send(ShellEvent.Tap(StopId("o1")))
        assertEquals("from the top too", 200.0, rig.seen("o1"), 0.0)
        rig.send(ShellEvent.PageDrag(150))
        assertEquals(350.0, rig.seen("o1"), 0.0)
        rig.send(ShellEvent.Tap(StopId("o1")))
        assertEquals(0, rig.top.scroll)
        assertEquals(-56, rig.last.frame.anchored)
        assertEquals(200.0, rig.seen("o1"), 0.0)
    }

    /** The page may end over the stop then: what went under it takes the stop nowhere. */
    @Test
    fun rule29AStopStaysWhereThePageGotShorterToo() {
        val rig = Rig(
            "style" to {
                val own = ctx.store.flags.isNotEmpty()
                stop("pick", if (own) 706.0 else 500.0) { it.store.flags += "own"; null }
                stop("low", if (own) 800.0 else 1400.0)
            },
        ).open("style", ring = true)
        rig.send(ShellEvent.PageDrag(-400))
        rig.send(ShellEvent.Tap(StopId("pick")))
        assertEquals(100.0, rig.seen("pick"), 0.0)
        assertEquals(606, rig.top.scroll)
        assertTrue("past the end", rig.top.scroll > rig.last.frame.screen.contentHeight - 800)
    }

    /**
     * What stays in place on the screen moves no page, and a press with a place of its own wins.
     */
    @Test
    fun rule29OnlyAStopThatScrollsWithThePageHoldsIt() {
        for (id in listOf("chip", "fixed")) {
            val rig = own().open("style", ring = true)
            rig.send(ShellEvent.PageDrag(-300))
            rig.send(ShellEvent.Tap(StopId(id)))
            assertEquals(id, 300, rig.top.scroll)
            assertEquals(id, 0, rig.last.frame.anchored)
        }
        val placed = own { Outcome(scroll = 0) }.open("style", ring = true)
        placed.send(ShellEvent.PageDrag(-300))
        placed.send(ShellEvent.Tap(StopId("o6")))
        assertEquals(0, placed.top.scroll)
        assertEquals(0, placed.last.frame.anchored)
    }

    /**
     * A page opened from the focus may move it, as the colour of one field does on its Style page:
     * on the way back by the keys it is whole again. By a finger the page stays where it was.
     */
    @Test
    fun rule13TheFocusIsWholeOnTheWayBackToo() {
        fun rig(ring: Boolean) = Rig(
            "style" to {
                val rows = if (ctx.store.flags.isEmpty()) 0.0 else 206.0
                repeat(12) { k ->
                    stop("o$k", 100.0 + rows + 100 * k) { Outcome(go = Place("colour")) }
                }
            },
            "colour" to { stop("red", 100.0) { it.store.flags.toggle("red"); null } },
        ).open("style", ring = ring)
        val rig = rig(ring = true).top { it.copy(focus = StopId("o4"), scroll = 0) }
        rig.press(SELECT, SELECT, BACK)
        assertEquals("pushed under the pills", 706.0, rig.element("o4").rect.y, 0.0)
        assertEquals("whole, over them", 664.0, rig.seen("o4") + 60, 0.0)
        rig.top { it.copy(scroll = 590) }.press(SELECT, SELECT, BACK)
        assertEquals("it went over the top", 500.0, rig.element("o4").rect.y, 0.0)
        assertEquals("whole under it", 16.0, rig.seen("o4"), 0.0)
        val touch = rig(ring = false)
        touch.send(ShellEvent.Tap(StopId("o4")))
        touch.send(ShellEvent.Tap(StopId("red")))
        touch.send(ShellEvent.TapBack)
        assertEquals(0, touch.top.scroll)
    }

    /** A stop that went with its press, as Clear does, has no place to keep. */
    @Test
    fun rule29AStopThatWentHoldsNothing() {
        val rig = Rig(
            "field" to {
                list(8)
                if (ctx.store.flags.isEmpty()) {
                    stop("clear", 1000.0) { it.store.flags += "gone"; null }
                }
            },
        ).open("field", ring = true)
        rig.send(ShellEvent.PageDrag(-200))
        rig.send(ShellEvent.Tap(StopId("clear")))
        assertEquals("a0", rig.focus)
        assertEquals(0, rig.last.frame.anchored)
        assertEquals(200, rig.top.scroll)
    }
}

/** [n] stops from y 100, 100 px apart: `a0` … `a<n−1>`. */
private fun FrameBuilder.list(n: Int) = repeat(n) { stop("a$it", 100.0 + 100 * it) }

/** An option: Select while not picked, no pill while picked; its press picks it, then [then]. */
private fun FrameBuilder.choice(id: String, y: Double, then: (TestCtx) -> Outcome?) {
    val group = id.take(1)
    val picked = id in ctx.store.flags
    stop(id, y, pill = if (picked) null else PillWord.SELECT) { c ->
        val outcome = then(c)
        c.store.flags.removeAll { it.startsWith(group) }
        c.store.flags += id
        outcome
    }
}

/** A switch's word: Turn off while it is on, else Turn on. */
private fun turn(on: Boolean): PillWord = if (on) PillWord.TURN_OFF else PillWord.TURN_ON

/** A switch's word: Turn off while the flag [id] is set, else Turn on. */
private fun FrameBuilder.switch(id: String): PillWord =
    if (id in ctx.store.flags) PillWord.TURN_OFF else PillWord.TURN_ON

private fun MutableSet<String>.toggle(flag: String) {
    if (!remove(flag)) add(flag)
}

private fun Rig.names(): List<String> = state.stack.map { (it.route as Place).name }

private fun Rig.stops(): List<String> = last.frame.screen.stops.map { it.id.id }
