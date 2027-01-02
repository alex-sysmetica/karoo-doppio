package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cards of a Trio in another order (KE-242): by the keys on the page Position of a card, and by
 * a finger on the previews. Over the app's own screens and engine, with stand-ins for the
 * measurements; the parity test compares the page with its fixture lines.
 */
class TrioPlaceTest {
    private val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
    private val rate = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
    private val cadence = FieldConfig(ValueIds.CADENCE)

    /** Doppio on [screens] of the first specialty field, one over the other, [trio] in it. */
    private class Run(trio: SpecialConfig, vararg screens: Route) {
        val editor = FakeEditor(RecordPlan.state("fresh").ui)
        private val engine = ShellEngine(Screens)
        var state = ShellState(screens.map { Entry(it) })
            private set
        lateinit var frame: ShellFrame<BuildCtx>
            private set

        init {
            editor.special(FIRST) { trio }
            send(ShellEvent.Refresh)
        }

        fun send(event: ShellEvent) {
            val reduced = engine.reduce(state, event, { entry, root ->
                val at = entry.route as Route
                RecordCtx.build(EN, editor, at, entry.view, root, Measure, { Probe }, "")
            })
            state = reduced.state
            frame = reduced.frame
        }

        fun tap(id: String) = send(ShellEvent.Tap(StopId(id)))

        fun press(vararg keys: Key) = keys.forEach { send(ShellEvent.Press(it)) }

        val title: String
            get() = frame.screen.elements.filterIsInstance<TitleBar>().single().text

        /** The main values of the cards, as stored. */
        val order: List<ValueId?> get() = editor.ui.specials.first().cards.map { it.main }

        /** The card the preview shows in full. */
        val inFocus: Int?
            get() {
                val panel = frame.screen.elements.single { it.id.id == "ex" } as Panel
                return ((panel.inner as FieldStage).shot.content as FieldContent.Cards).focus
            }

        val stops: List<String> get() = frame.screen.stops.map { it.id.id }

        fun sub(id: String): String =
            when (val e = frame.screen.elements.single { it.id.id == id }) {
                is Row -> e.sub
                is FieldCard -> e.sub
                else -> error("no second line: $e")
            }.joinToString(" ").replace('\u00a0', ' ')
    }

    private val trio = SpecialConfig(
        SpecialIds.TRIO,
        listOf(speed.copy(tap = TapIds.RING_BELL, bellVolume = 3), rate, cadence),
    )

    private fun card(i: Int, screen: ScreenId = ScreenId.SPECIAL_CARD) =
        Route(screen, special = FIRST, card = i)

    private fun cardPage(i: Int, config: SpecialConfig = trio) = Run(config, PLACE, card(i))

    @Test
    fun everyLineOfThePageIsTheScreen() {
        println("specialPlace: ${ScreenParity.check(ScreenId.SPECIAL_PLACE)} fixture lines equal")
    }

    /** The row is the last of a card with a value, whichever rows that has, and says the place. */
    @Test
    fun positionIsTheLastRowOfACardWithAValue() {
        for ((i, place) in listOf("Left", "Middle", "Right").withIndex()) {
            val page = cardPage(i)
            assertEquals(listOf("rBlend", "rMain", "rSec", "rPlace", "clear"), page.stops)
            assertEquals(place, page.sub("rPlace"))
            page.tap("rPlace")
            assertEquals(card(i, ScreenId.SPECIAL_PLACE), page.state.stack.last().route)
            assertEquals("POSITION", page.title)
            assertEquals("it opens on the place of now", "p$i", page.frame.focus?.id)
        }
        val warm = trio.withCard(1) { FieldConfig(ValueIds.DOPPIO_AVG_TEMPERATURE) }
        assertEquals("rPlace", cardPage(1, warm).stops.filter { it.startsWith("r") }.last())
        val empty = trio.withCard(1) { FieldConfig() }
        assertEquals(listOf("rBlend", "rMain", "rSec"), cardPage(1, empty).stops)
    }

    /** Each choice shows the row as a pick of it makes it, with the card itself in full. */
    @Test
    fun thePageShowsTheOrderOfEachChoice() {
        val page = cardPage(0)
        page.tap("rPlace")
        assertEquals(listOf("p0", "p1", "p2"), page.stops)
        val subs = listOf(
            "Speed · Heart rate · Cadence", "Heart rate · Speed · Cadence",
            "Heart rate · Cadence · Speed",
        )
        assertEquals(subs, page.stops.map(page::sub))
        val choices = page.stops.map { id ->
            page.frame.screen.elements.single { it.id.id == id } as FieldCard
        }
        assertEquals(listOf(true, false, false), choices.map { it.selected })
        val rows = choices.map { it.field.content as FieldContent.Cards }
        assertEquals(listOf(0, 1, 2), rows.map { it.focus })
        for ((k, row) in rows.withIndex()) {
            assertEquals("the same card each time", rows[0].cards[0], row.cards[k])
        }
    }

    /** The names of the card that moves, as they stand in colour in each choice's second lines. */
    private fun inColour(choices: List<FieldCard>): List<String> = choices.map { choice ->
        choice.sub.zip(choice.accent) { line, part -> line.substring(part) }
            .filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun Run.choices(): List<FieldCard> =
        frame.screen.elements.filterIsInstance<FieldCard>()

    /** In each choice the card's own name is in colour, wherever it stands and on two lines too. */
    @Test
    fun theNameOfTheCardThatMovesIsInColour() {
        for ((i, name) in listOf("Speed", "Heart rate", "Cadence").withIndex()) {
            val page = cardPage(i)
            page.tap("rPlace")
            assertEquals(List(3) { name }, inColour(page.choices()))
        }
        val twice = Run(trio.withCard(2) { speed }, PLACE, card(2))
        twice.tap("rPlace")
        val first = twice.choices().map { it.accent.indexOfFirst { part -> !part.isEmpty() } }
        assertEquals("the one that moves, not its twin", 0, first.first())
        assertTrue(twice.choices().last().accent.last().last > 0)
        val unknown = Run(trio.withCard(1) { FieldConfig(ValueId("GLOW")) }, PLACE, card(1))
        unknown.tap("rPlace")
        assertEquals(listOf("", "", ""), inColour(unknown.choices()))
    }

    /** In every language, with the widths of the Karoo's own fonts. */
    @Test
    fun theNameIsInColourInEveryLanguage() {
        for (lang in ScreenFixtures.langs) for (i in 0..2) {
            val ctx = ScreenFixtures.line(lang, "specialPlace-1-${i}__trio").ctx()
            val cards = SpecialPlaceScreen.build(ctx).elements.filterIsInstance<FieldCard>()
            val main = checkNotNull(ctx.ui.specials.first().cards[i].main)
            val name = ctx.valueNames[checkNotNull(ctx.catalogue.byId(main)).name]
            val spaced = lang.value != "ja"
            val shown = inColour(cards).map { if (spaced) it else it.replace(" ", "") }
            assertEquals(lang.value, List(3) { name }, shown)
        }
    }

    /**
     * The place is beside the picture on one line, the order under both on one line too, or on two
     * in a language with long words. The card ends as far under the last line in either case.
     */
    @Test
    fun eachChoiceHasItsOrderUnderThePicture() {
        for (lang in ScreenFixtures.langs) for (i in 0..2) {
            val ctx = ScreenFixtures.line(lang, "specialPlace-1-${i}__trio").ctx()
            for (card in SpecialPlaceScreen.build(ctx).elements.filterIsInstance<FieldCard>()) {
                val at = "${lang.value} ${card.title}"
                assertTrue(at, card.choice && !card.chevron)
                assertEquals(at, 1, card.title.size)
                assertTrue(at, card.sub.size <= if (lang == EN) 1 else 2)
                assertEquals(at, 90.0 + 30 * card.sub.size, card.rect.h, 0.0)
            }
        }
    }

    /** By the keys: the card goes, its page goes with it, and the focus is on the row again. */
    @Test
    fun aPickMovesTheCardAndItsPageFollows() {
        val page = cardPage(0)
        page.press(Key.DOWN, Key.DOWN, Key.DOWN)
        assertEquals("rPlace", page.frame.focus?.id)
        page.press(Key.SELECT, Key.DOWN, Key.DOWN, Key.SELECT)
        assertEquals(listOf(ValueIds.HEART_RATE, ValueIds.CADENCE, ValueIds.SPEED), page.order)
        assertEquals("TRIO · RIGHT", page.title)
        assertEquals(2, page.inFocus)
        assertEquals("Right", page.sub("rPlace"))
        assertEquals("Speed", page.sub("rMain"))
        assertEquals("rPlace" to true, page.frame.focus?.id to page.frame.ring)
        // On from there: the page under it is about the card, so its rows are too.
        page.press(Key.SELECT)
        assertEquals("p2", page.frame.focus?.id)
        page.press(Key.UP, Key.SELECT)
        assertEquals(listOf(ValueIds.HEART_RATE, ValueIds.SPEED, ValueIds.CADENCE), page.order)
        assertEquals("TRIO · MIDDLE", page.title)
        page.tap("rMain")
        assertEquals(1, (page.state.stack.last().route as Route).card)
        page.press(Key.BACK)
        page.tap("clear")
        assertEquals(listOf(ValueIds.HEART_RATE, null, ValueIds.CADENCE), page.order)
    }

    @Test
    fun aPickOfThePlaceOfNowChangesNothing() {
        val page = cardPage(1)
        page.tap("rPlace")
        page.tap("p1")
        assertEquals(trio, page.editor.ui.specials.first())
        assertEquals("TRIO · MIDDLE", page.title)
    }

    /** What a tap on the field does is the field's, whichever card is the left one. */
    @Test
    fun theTapStaysWithTheField() {
        val page = cardPage(0)
        page.tap("rPlace")
        page.tap("p2")
        val cards = page.editor.ui.specials.first().cards
        assertEquals(rate.copy(tap = TapIds.RING_BELL, bellVolume = 3), cards[0])
        assertEquals(speed, cards[2])
    }

    /** A finger on the Trio's own page: the order changes, and the page stays as it is. */
    @Test
    fun aFingerMovesACardOnTheTriosPage() {
        val page = Run(trio, PLACE)
        page.send(ShellEvent.TapTarget(page.frame.screen.touch.single().element))
        val size = page.state.stack.last().view.example
        assertNotNull(size)
        page.send(ShellEvent.Arrange(2, 0))
        assertEquals(listOf(ValueIds.CADENCE, ValueIds.SPEED, ValueIds.HEART_RATE), page.order)
        assertEquals("the size stays", size, page.state.stack.last().view.example)
        assertEquals("Cadence", page.sub("rCard0"))
    }

    /** On a card's page any card can be moved, and the page stays with its own. */
    @Test
    fun aFingerMovesAnyCardOnACardsPage() {
        for (own in 0..2) for (from in 0..2) for (to in 0..2) {
            if (from == to) continue
            val page = cardPage(own)
            val value = page.order[own]
            page.send(ShellEvent.Arrange(from, to))
            val at = "$own: $from to $to"
            assertEquals(at, value, page.order[checkNotNull(page.inFocus)])
            val place = listOf("LEFT", "MIDDLE", "RIGHT")[checkNotNull(page.inFocus)]
            assertEquals(at, "TRIO · $place", page.title)
        }
    }

    /** The line that tells of it is there while there is a card to hold, in room of its own. */
    @Test
    fun theHintStandsUnderTheOtherOne() {
        val page = Run(trio, PLACE)
        val hint = page.frame.screen.elements.single { it.id.id == "exHint" } as Text
        assertEquals(listOf("Tap field to preview sizes", "Hold a card to move it"), hint.lines)
        val panel = page.frame.screen.elements.single { it.id.id == "ex" } as Panel
        assertTrue(hint.rect.y + hint.rect.h <= panel.rect.y + panel.rect.h)
        val room = checkNotNull(panel.inner).rect
        assertTrue(room.y + room.h <= hint.rect.y)
        assertEquals("the field has the room it has on a Blend's page", 196.0, room.h, 0.0)

        // One card alone cannot be moved: the line goes, and nothing else moves.
        repeat(3) { page.send(ShellEvent.TapTarget(panel.id)) }
        val alone = page.frame.screen.elements
        assertEquals("238x148", page.state.stack.last().view.example)
        assertEquals(panel.rect, alone.single { it.id.id == "ex" }.rect)
        val first = alone.single { it.id.id == "exHint" } as Text
        assertEquals(listOf("Tap field to preview sizes"), first.lines)
        assertEquals(hint.rect.y, first.rect.y, 0.0)

        val empty = Run(SpecialConfig(SpecialIds.TRIO), PLACE)
        assertNull(empty.frame.screen.arrange)
        assertFalse(empty.frame.screen.elements.any { it.id.id == "exHint" })
    }

    /** In every language each of the two lines is one. */
    @Test
    fun theHintHasTwoLinesInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            val frame = SpecialScreen.build(ScreenFixtures.line(lang, "special-1__trio").ctx())
            val hint = frame.elements.single { it.id.id == "exHint" } as Text
            assertEquals(lang.value, 2, hint.lines.size)
        }
    }

    /** With the longest names the place of now is whole when the page opens. */
    @Test
    fun thePageOpensWithThePlaceOfNowInSight() {
        val long = FieldConfig(ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST)
        val page = cardPage(2, SpecialConfig(SpecialIds.TRIO, listOf(long, long, long)))
        page.tap("rPlace")
        val card = page.frame.screen.elements.single { it.id.id == "p2" }.rect
        assertTrue(page.frame.screen.wholeStart)
        assertTrue(card.y + card.h - page.frame.scroll <= Dims.BOTTOM)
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
        val FIRST = SpecialSlot(1)
        val PLACE = Route(ScreenId.SPECIAL, special = FIRST)
    }
}
