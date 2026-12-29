package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.WideFieldCard
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.shots
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pages of a specialty field (KE-201): the list of its five places, a place that asks which
 * field goes there, a Trio's page and the page of one of its cards. The parity tests compare them
 * with their fixture lines; the others need no fixture.
 */
class SpecialScreensTest {
    private val empty = RecordPlan.STATES.first { it.id == "fresh" }.ui
    private val trio = RecordPlan.STATES.first { it.id == "trio" }.ui
    private val first = SpecialSlot(1)

    private fun ctx(
        editor: FakeEditor,
        route: Route,
        root: Boolean = false,
        view: ViewState = ViewState(),
        lang: Lang = EN,
    ): BuildCtx = RecordCtx.build(lang, editor, route, view, root, Measure, { Probe }, "")

    private fun build(editor: FakeEditor, route: Route): ScreenFrame<BuildCtx> =
        ctx(editor, route).let { Screens.screen(route).build(it) }

    /** Presses ● on [id] of the page of [route]. */
    private fun press(editor: FakeEditor, route: Route, id: String): Outcome? {
        val ctx = ctx(editor, route)
        return Screens.screen(route).build(ctx).stops.single { it.id.id == id }.press(ctx)
    }

    private fun title(frame: ScreenFrame<BuildCtx>): String =
        frame.elements.filterIsInstance<TitleBar>().single().text

    private fun place(n: Int) = Route(ScreenId.SPECIAL, special = SpecialSlot(n))

    private fun card(i: Int, screen: ScreenId = ScreenId.SPECIAL_CARD, role: PickRole? = null) =
        Route(screen, role = role, special = first, card = i)

    /** Every value on a page: the texts of its rows' second lines, as one. */
    private fun ScreenFrame<BuildCtx>.sub(id: String): String =
        elements.filterIsInstance<WideFieldCard>().single { it.id.id == id }.sub.joinToString(" ")

    @Test
    fun everyLineOfThePagesIsTheScreen() {
        val lines = ScreenParity.check(ScreenId.SPECIALS) + ScreenParity.check(ScreenId.SPECIAL) +
            ScreenParity.check(ScreenId.SPECIAL_CARD)
        println("specials, special and specialCard: $lines fixture lines equal")
    }

    // The list.

    /** An empty place looks as an empty Blend does on Fields, with its own number and cup. */
    @Test
    fun anEmptyPlaceLooksAsAnEmptyBlend() {
        val list = Route(ScreenId.SPECIALS)
        val frame = build(FakeEditor(empty), list)
        val blends = build(FakeEditor(empty), Route(ScreenId.FIELDS))
        assertEquals("SPECIALTY FIELDS", title(frame))
        val places = frame.elements.filterIsInstance<FieldCard>()
        val cups = blends.elements.filterIsInstance<FieldCard>()
        assertEquals((0 until Specials.COUNT).map { "s$it" }, places.map { it.id.id })
        places.zip(cups) { place, cup ->
            assertEquals("Specialty cup", place.field.emptyWords)
            val field = place.field.copy(emptyWords = cup.field.emptyWords)
            val same = place.copy(id = cup.id, rect = cup.rect, sub = cup.sub, field = field)
            assertEquals(cup, same)
            assertEquals(cup.rect.h, place.rect.h, 0.0)
        }
        assertEquals(listOf("Specialty 1"), places.first().sub)
        assertEquals("s0", frame.start?.id)
        for (n in 1..Specials.COUNT) {
            assertEquals(Outcome(go = place(n)), press(FakeEditor(empty), list, "s${n - 1}"))
        }
    }

    /** A filled place shows its field, its name and its values, not its place. */
    @Test
    fun aFilledPlaceSaysItsValues() {
        val frame = build(FakeEditor(trio), Route(ScreenId.SPECIALS))
        val wide = frame.elements.filterIsInstance<WideFieldCard>()
        assertEquals(listOf("s0", "s2"), wide.map { it.id.id })
        assertEquals(listOf("Trio 1", "Trio 2"), wide.map { it.title.joinToString(" ") })
        val sub = frame.sub("s0").replace('\u00a0', ' ')
        assertEquals("Speed · Heart rate · Cadence", sub)
        assertFalse("Specialty 1" in frame.stops.first().spoken.toString())
        assertEquals("the empty place between", "s1", frame.stops[1].id.id)
    }

    @Test
    fun oneTrioHasNoNumber() {
        val editor = FakeEditor(trio)
        editor.special(SpecialSlot(3)) { SpecialConfig() }
        val wide = build(editor, Route(ScreenId.SPECIALS)).elements
            .filterIsInstance<WideFieldCard>()
        assertEquals(listOf(listOf("Trio")), wide.map { it.title })
        assertEquals("TRIO", title(build(editor, place(1))))
    }

    // A place without a field.

    @Test
    fun anEmptyPlaceAsksForAFieldAndAPickFillsIt() {
        val editor = FakeEditor(empty)
        val asks = build(editor, place(4))
        assertEquals("SPECIALTY 4", title(asks))
        assertEquals(KINDS, asks.stops.map { it.id.id })
        val picked = Outcome(focus = StopId("rCard0"), scroll = 0)
        assertEquals(picked, press(editor, place(4), "k-trio"))
        val made = editor.ui.specials[3]
        assertEquals(SpecialIds.TRIO, made.kind)
        assertEquals(CardNames.SHORT, made.names)
        assertTrue(made.pours(RecordCtx.catalogue))
        assertEquals(TapIds.NONE, made.cards.first().tap)
        val page = build(editor, place(4))
        assertEquals("TRIO", title(page))
        assertEquals("rCard0", page.start?.id)
    }

    /** The first three Trios come with values of their own, and each value can be picked. */
    @Test
    fun everyNewTrioIsReadyToRide() {
        val editor = FakeEditor(empty)
        for (n in 1..Specials.COUNT) press(editor, place(n), "k-trio")
        val made = editor.ui.specials
        assertTrue(made.all { it.pours(RecordCtx.catalogue) })
        assertEquals(3, made.take(3).toSet().size)
        fun offered(role: PickRole) = RecordCtx.catalogue.groups
            .flatMap { RecordCtx.catalogue.inGroup(it.id, role) }.map { it.id }.toSet()
        val (mains, seconds) = offered(PickRole.MAIN) to offered(PickRole.SECOND)
        for (card in made.flatMap { it.cards }) {
            assertTrue("$card", card.main in mains)
            assertTrue("$card", card.second == null || card.second in seconds)
        }
        for (card in made.flatMap { it.cards }) assertTrue("$card", card.main != card.second)
    }

    /** A kind of a later build: the place asks, and looking at it rewrites nothing. */
    @Test
    fun aKindThisBuildLacksAsksAsAnEmptyPlaceDoes() {
        val dial = trio.specials.first().copy(kind = SpecialId("dial"))
        val editor = FakeEditor(trio)
        editor.special(first) { dial }
        assertEquals(KINDS, build(editor, place(1)).stops.map { it.id.id })
        assertEquals(dial, editor.ui.specials.first())
    }

    // A Trio's page.

    @Test
    fun aTriosPageHasARowForEachCardStyleOnTapLongNamesAndClear() {
        val editor = FakeEditor(trio)
        val frame = build(editor, place(1))
        assertEquals("TRIO 1", title(frame))
        assertEquals(
            listOf("rCard0", "rCard1", "rCard2", "rStyle", "rTap") +
                listOf("names", "names-0", "names-1", "clear"),
            frame.stops.map { it.id.id },
        )
        for (i in 0..2) assertEquals(Outcome(go = card(i)), press(editor, place(1), "rCard$i"))
        assertEquals(
            Outcome(go = Route(ScreenId.ON_TAP, special = first, card = 0)),
            press(editor, place(1), "rTap"),
        )
    }

    /** The field is as wide as the screen on a page: here the paper shows on every side of it. */
    @Test
    fun thePaperShowsAllRoundTheField() {
        val editor = FakeEditor(trio)
        for (cell in listOf(null) + CellTableGen.all.map { it.key }) {
            val ctx = ctx(editor, place(1), view = ViewState(example = cell))
            aroundIt(SpecialScreen.build(ctx), cell)
        }
        for (i in 0 until Specials.CARDS) aroundIt(build(editor, card(i)), "card $i")
    }

    private fun aroundIt(frame: ScreenFrame<BuildCtx>, message: String?) {
        val stage = (frame.elements.single { it.id.id == "ex" } as Panel).inner as FieldStage
        val cell = CellTableGen.all.single { it.key == stage.shot.cellKey }
        val beside = (stage.rect.w - cell.w * stage.scale) / 2
        val over = (stage.rect.h - cell.h * stage.scale) / 2
        assertTrue("$message: $beside beside it, $over over it", beside >= 24 && over >= 10)
    }

    /** Both options show one card, the same one, each in its own way with a long name. */
    @Test
    fun longNamesIsAChoiceOfTheField() {
        val editor = FakeEditor(trio)
        press(editor, place(1), "names-1")
        assertEquals(CardNames.SMALLER, editor.ui.specials[0].names)
        assertEquals("the other field keeps its own", trio.specials[2], editor.ui.specials[2])
        press(editor, place(1), "names-0")
        assertEquals(CardNames.SHORT, editor.ui.specials[0].names)
        val shots = build(editor, place(1)).elements.flatMap { it.shots() }
            .filterIsInstance<FieldShot>()
            .filter { it.card != null }
        assertEquals(2, shots.size)
        assertEquals(1, shots.map { it.card }.toSet().size)
        val names = shots.map { (it.content as FieldContent.Cards).cards[it.card!!].name }
        assertEquals(1, names.map { it.full }.toSet().size)
        assertTrue(names[0].shorts.isNotEmpty() && names[1].shorts.isEmpty())
    }

    /** While no card has a long name the two options show an example that has one, everywhere. */
    @Test
    fun longNamesShowsTwoNamesInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            val cards = ctx(FakeEditor(trio), place(1), lang = lang).let { ctx ->
                val short = ctx.catalogue.values.first {
                    it.offered && ctx.names.card(it.fieldName).shorts.isEmpty()
                }
                List(Specials.CARDS) { FieldConfig(short.id) }
            }
            val short = SpecialConfig(SpecialIds.TRIO, cards)
            val editor = FakeEditor(trio.copy(specials = listOf(short) + trio.specials.drop(1)))
            val page = Screens.screen(place(1)).build(ctx(editor, place(1), lang = lang))
            val names = page.elements.flatMap { it.shots() }.filter { it.card != null }
                .map { (it.content as FieldContent.Cards).cards[it.card!!].name }
            assertEquals(lang.value, 2, names.size)
            assertTrue(lang.value, names[0].shorts.isNotEmpty() && names[1].shorts.isEmpty())
        }
    }

    /** Clear empties the place alone and goes back to the list; opened again, the page asks. */
    @Test
    fun clearEmptiesThePlaceAndGoesBack() {
        val editor = FakeEditor(trio)
        val cleared = press(editor, place(1), "clear")
        assertEquals(1, cleared?.pop)
        assertNull(cleared?.go)
        assertEquals(SpecialConfig(), editor.ui.specials[0])
        assertEquals(trio.specials.drop(1), editor.ui.specials.drop(1))
        assertEquals(KINDS, build(editor, place(1)).stops.map { it.id.id })
    }

    // A card's page and the pages it opens.

    @Test
    fun aCardsPageNamesItsSideAndTheOtherCardsAreFaint() {
        val editor = FakeEditor(trio)
        val titles = (0..2).map { title(build(editor, card(it))) }
        assertEquals(3, titles.toSet().size)
        assertTrue("$titles", titles.all { it.startsWith("TRIO 1") })
        for (i in 0..2) {
            val shot = build(editor, card(i)).elements.flatMap { it.shots() }.first()
                as FieldShot
            assertEquals(i, (shot.content as FieldContent.Cards).focus)
            val hasNote = build(editor, card(i)).elements.any { it.id.id == "note" }
            assertEquals("the left card stands alone", i == 0, hasNote)
        }
    }

    /** The value list and On tap of a card change that card and nothing else. */
    @Test
    fun thePagesOfACardChangeThatCardAlone() {
        val editor = FakeEditor(trio)
        val before = editor.ui
        val pick = card(1, ScreenId.PICK_VALUE, PickRole.MAIN)
        val other = build(editor, pick).stops.map { it.id.id }.first { it.startsWith("v-") }
        press(editor, pick, other)
        val changed = editor.ui.specials[0].cards
        assertTrue("${changed[1]}", changed[1].main != before.specials[0].cards[1].main)
        assertEquals(before.specials[0].cards[1].copy(main = changed[1].main), changed[1])
        assertEquals(before.specials[0].cards[0], changed[0])
        assertEquals(before.specials[0].cards[2], changed[2])
        assertEquals(before.fields, editor.ui.fields)
        assertEquals(before.specials.drop(1), editor.ui.specials.drop(1))

        press(editor, Route(ScreenId.ON_TAP, special = first, card = 0), "tap-ring_bell")
        val rings = editor.ui.specials[0].cards.map { it.tap }
        assertEquals(listOf(TapIds.RING_BELL, TapIds.NONE, TapIds.NONE), rings)
        assertEquals(before.fields, editor.ui.fields)
    }

    @Test
    fun aHouseBlendFillsBothValuesOfACard() {
        val editor = FakeEditor(trio)
        val route = card(2, ScreenId.BLENDS)
        val frame = build(editor, route)
        val shots = frame.elements.flatMap { it.shots() }
            .filterIsInstance<FieldShot>()
        assertTrue("in the cards' own layout", shots.all { it.style.layout == Layout.HEADER })
        val before = editor.ui.specials[0]
        val id = frame.stops.map { it.id.id }.last { it.startsWith("h") || it.startsWith("b") }
        press(editor, route, id)
        val after = editor.ui.specials[0]
        assertEquals(before.cards.take(2), after.cards.take(2))
        assertTrue(after.cards[2].main != null && after.cards[2].second != null)
        assertTrue(after.cards[2] != before.cards[2])
    }

    /** Off the pages of a Blend nothing changed: its route still names a Blend. */
    @Test
    fun aBlendsPageStillFillsItsBlend() {
        val editor = FakeEditor(trio)
        val route = Route(ScreenId.PICK_VALUE, Slot(15), PickRole.MAIN)
        val id = build(editor, route).stops.map { it.id.id }.first { it.startsWith("v-") }
        press(editor, route, id)
        assertTrue(editor.ui.fields[14] != FieldConfig())
        assertEquals(trio.specials, editor.ui.specials)
    }

    // Home, and a page opened by a tap on the field.

    @Test
    fun homeCountsTheFieldsThatAreReady() {
        fun row(editor: FakeEditor) = build(editor, Route(ScreenId.HOME)).stops
            .single { it.id.id == "rSpecials" }
        assertEquals(
            Outcome(go = Route(ScreenId.SPECIALS)),
            press(FakeEditor(trio), Route(ScreenId.HOME), "rSpecials"),
        )
        val said = row(FakeEditor(trio)).spoken.toString()
        assertTrue(said, "2 of 5" in said)
        assertFalse("0 of 5" in row(FakeEditor(empty)).spoken.toString())
    }

    /** Alone at the bottom of the stack the back pill closes Doppio, so it is the exit mark. */
    @Test
    fun openedAloneThePagesHaveTheExitMark() {
        for (route in listOf(Route(ScreenId.SPECIALS), place(1), place(2))) {
            val icons = listOf(true, false).map { root ->
                val ctx = ctx(FakeEditor(trio), route, root)
                val frame = Screens.screen(route).build(ctx)
                (frame.elements.single { it.id.id == "back" } as Pill).icon
            }
            assertEquals("$route", listOf(MarkIds.EXIT, MarkIds.BACK), icons)
        }
    }

    /**
     * The tags of a Trio (KE-211), as of a Blend on Fields: Auto-switch once, whichever card and
     * whichever of its two values switches by itself, and Custom style. The card grows by them.
     */
    @Test
    fun aTriosCardHasItsTags() {
        val auto = ValueId("doppio:AUTO_SUN")
        val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
        val own = StylePatch(colour = ColourId("cherry"))
        fun of(vararg cards: FieldConfig, style: StylePatch? = null) =
            SpecialConfig(SpecialIds.TRIO, cards.toList(), style = style)
        val fields = listOf(
            of(speed, speed, speed),
            of(speed, speed.copy(second = auto), FieldConfig(auto)),
            of(speed, speed, speed, style = own),
            of(FieldConfig(auto), speed, speed, style = own),
            of(speed, speed, speed, style = StylePatch()),
        )
        val frame = build(FakeEditor(trio.copy(specials = fields)), Route(ScreenId.SPECIALS))
        val cards = frame.elements.filterIsInstance<WideFieldCard>()
        val (switch, custom) = listOf("Auto-switch", "Custom style").map(::listOf)
        val expected = listOf(emptyList(), switch, custom, switch + custom, emptyList())
        assertEquals(expected, cards.map { card -> card.tags.map { it.text } })
        assertTrue(cards.flatMap { it.tags }.all { it.at == TagAt.BELOW })
        for ((card, tags) in cards.zip(expected)) {
            val height = WideFieldCard.height(card.title.size, card.sub.size, tags.size)
            assertEquals(height, card.rect.h, 0.0)
            assertEquals(cards[0].rect.h + Heights.tags(tags.size), card.rect.h, 1.0)
        }
        // At the scale of every other card's field, with the chevron beside it (KE-206).
        val scale = FieldCard.LIST_PREVIEW_W.toDouble() / PreviewCell.W
        assertEquals(scale, WideFieldCard.SCALE, 0.002)
        val beside = Dims.LIST_W - 2 * Dims.LIST_PAD - 12 - 16
        assertTrue(WideFieldCard.FIELD_W <= beside)
        val said = frame.stops.take(fields.size).map { it.spoken.label }
        assertTrue(said[3], said[3].endsWith("Auto-switch, Custom style"))
        assertFalse(said[0], "Auto-switch" in said[0] || "Custom style" in said[0])
    }

    @Test
    fun aValueKeepsItsNameInTheListWithANoBreakSpaceBeforeTheDot() {
        val sub = build(FakeEditor(trio), Route(ScreenId.SPECIALS)).sub("s0")
        assertEquals(2, sub.count { it == '·' })
        assertNull("a dot starts no line", Regex(" ·").find(sub))
    }

    /** Every example on these pages is in the theme of the page, the empty cup too (KE-176). */
    @Test
    fun theExamplesAreDarkOnAPageInNightColours() {
        val routes = listOf(Route(ScreenId.SPECIALS), place(1), place(2), card(1))
        val looks = mapOf(NightMode.LIGHT to Theme.LIGHT, NightMode.DARK to Theme.DARK)
        for ((mode, theme) in looks) for (route in routes) {
            val editor = FakeEditor(trio.copy(app = trio.app.copy(nightMode = mode)))
            val shots = build(editor, route).elements.flatMap { it.shots() }
            assertEquals("$route", setOf(theme), shots.map { it.palette.theme }.toSet())
        }
    }

    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * style.sizePx * .5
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

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = false
    }

    private companion object {
        val EN = Lang("en")

        /** The fields an empty place offers, the Trio first (KE-206). */
        val KINDS = listOf("k-trio", "k-heart_rate", "k-power")
    }
}
