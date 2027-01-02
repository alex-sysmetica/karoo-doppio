package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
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
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.harness.shots
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.Row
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
import org.junit.Assert.assertNotNull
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

    /** A Trio without any value, one with a value in the middle card alone, and a house Trio. */
    private val emptyCards = RecordPlan.STATES.first { it.id == "trio_empty" }.ui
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

    /** The second lines of the card or the row [id], as one text. */
    private fun ScreenFrame<BuildCtx>.sub(id: String): String =
        when (val e = elements.single { it.id.id == id }) {
            is FieldCard -> e.sub
            is Row -> e.sub
            else -> error("no second line: $e")
        }.joinToString(" ")

    /** The card of the place [id] on the list. */
    private fun ScreenFrame<BuildCtx>.card(id: String): FieldCard =
        elements.single { it.id.id == id } as FieldCard

    private fun ScreenFrame<BuildCtx>.ids(): List<String> = stops.map { it.id.id }

    private fun ScreenFrame<BuildCtx>.stage(): FieldStage =
        (elements.single { it.id.id == "ex" } as Panel).inner as FieldStage

    @Test
    fun everyLineOfThePagesIsTheScreen() {
        val lines = ScreenParity.check(ScreenId.SPECIALS) + ScreenParity.check(ScreenId.SPECIAL) +
            ScreenParity.check(ScreenId.SPECIAL_CARD) + ScreenParity.check(ScreenId.HOUSE_TRIOS)
        println("specials, special, specialCard and houseTrios: $lines fixture lines equal")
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
        val filled = listOf("s0", "s2").map { frame.card(it) }
        assertEquals(listOf("Trio 1", "Trio 2"), filled.map { it.title.joinToString(" ") })
        val sub = frame.sub("s0").replace('\u00a0', ' ')
        assertEquals("Speed · Heart rate · Cadence", sub)
        assertFalse("Specialty 1" in frame.stops.first().spoken.toString())
        assertEquals("the empty place between", "s1", frame.stops[1].id.id)
    }

    /**
     * A Trio is in small on the list, on the page that offers it and among the house Trios: as
     * wide as every other card's picture, its text beside it (KE-221).
     */
    @Test
    fun onEveryListATrioIsInSmallBesideItsText() {
        val blend = build(FakeEditor(trio), Route(ScreenId.FIELDS)).card("f0")
        val cards = listOf(
            build(FakeEditor(trio), Route(ScreenId.SPECIALS)).card("s0"),
            build(FakeEditor(trio), place(2)).card("k-trio"),
            build(FakeEditor(trio), houses).card("t0"),
        )
        for (card in cards) {
            val at = card.id.id
            assertEquals(at, PreviewCell.KEY, card.field.cellKey)
            assertEquals(at, blend.previewW, card.previewW)
            assertEquals(at, blend.rect.x to blend.rect.w, card.rect.x to card.rect.w)
            val content = card.field.content as FieldContent.Cards
            assertEquals(at, RowSign.Look.SMALL_ROW, content.sign?.look)
            assertTrue(at, content.cards.none { it == null })
        }
    }

    /** The mechanic says Empty where the café has an empty cup: a Blend, a place, a card. */
    @Test
    fun theMechanicsPlaceholderIsEmpty() {
        val ui = emptyCards.copy(app = emptyCards.app.copy(mechanicTexts = true))
        val list = build(FakeEditor(ui), Route(ScreenId.SPECIALS))
        val places = listOf("s0", "s3").map { list.card(it).field.emptyWords }
        assertEquals(listOf("Empty", "Empty"), places)
        assertEquals(listOf("Empty"), list.card("s3").title)
        val blend = build(FakeEditor(empty.copy(app = ui.app)), Route(ScreenId.FIELDS)).card("f0")
        assertEquals(listOf("Empty"), blend.title)
        assertEquals("Empty", blend.field.emptyWords)
    }

    /** Beside values an empty card is left out of the names; without any the card says Empty. */
    @Test
    fun aTrioWithEmptyCardsSaysTheValuesItHas() {
        val editor = FakeEditor(emptyCards)
        val list = build(editor, Route(ScreenId.SPECIALS))
        val titles = (0..2).map { list.card("s$it").title.joinToString(" ") }
        assertEquals(listOf("Trio 1", "Trio 2", "Trio 3"), titles)
        assertEquals("Empty", list.sub("s0"))
        assertEquals("Speed", list.sub("s1"))
        val blank = (0..1).map { i ->
            (list.card("s$i").field.content as FieldContent.Cards).cards.map { it == null }
        }
        assertEquals(listOf(listOf(true, true, true), listOf(true, false, true)), blank)
        val words = (0..2).map { list.card("s$it").field.emptyWords }
        assertEquals(listOf("Empty cup", "Empty cup", null), words)
        editor.special(SpecialSlot(2)) { it.withCard(2) { FieldConfig(ValueIds.CADENCE) } }
        val two = build(editor, Route(ScreenId.SPECIALS)).sub("s1")
        assertEquals("Speed\u00a0· Cadence", two)
    }

    @Test
    fun oneTrioHasNoNumber() {
        val editor = FakeEditor(trio)
        editor.special(SpecialSlot(3)) { SpecialConfig() }
        assertEquals(listOf("Trio"), build(editor, Route(ScreenId.SPECIALS)).card("s0").title)
        assertEquals("TRIO", title(build(editor, place(1))))
    }

    // A place without a field.

    @Test
    fun anEmptyPlaceAsksForAFieldAndAPickFillsIt() {
        val editor = FakeEditor(empty)
        val asks = build(editor, place(4))
        assertEquals("SPECIALTY 4", title(asks))
        assertEquals(KINDS, asks.stops.map { it.id.id })
        val picked = Outcome(focus = StopId("rTrio"), scroll = 0)
        assertEquals(picked, press(editor, place(4), "k-trio"))
        val made = editor.ui.specials[3]
        assertEquals(SpecialIds.TRIO, made.kind)
        assertEquals(CardNames.SHORT, made.names)
        assertEquals(TapIds.DEFAULT, made.cards.first().tap)
        val page = build(editor, place(4))
        assertEquals("TRIO", title(page))
        assertEquals("rTrio", page.start?.id)
    }

    /** Every new Trio starts with three empty cards, the example that offers it has values. */
    @Test
    fun aNewTrioIsEmpty() {
        val editor = FakeEditor(empty)
        for (n in 1..Specials.COUNT) {
            val offer = build(editor, place(n)).card("k-trio").field.content as FieldContent.Cards
            assertTrue(offer.cards.none { it == null })
            press(editor, place(n), "k-trio")
        }
        assertEquals(List(Specials.COUNT) { SpecialConfig(SpecialIds.TRIO) }, editor.ui.specials)
        val frame = build(editor, place(1))
        assertEquals(
            listOf("rTrio", "rCard0", "rCard1", "rCard2", "rTap") +
                listOf("names", "names-0", "names-1", "delete"),
            frame.ids(),
        )
        for (id in listOf("rCard0", "rCard1", "rCard2")) assertEquals("Empty", frame.sub(id))
        assertEquals("Pour three ready pairs", frame.sub("rTrio"))
        // One size, as the empty cup, and the word in each card.
        val stage = frame.stage()
        assertNull(stage.next)
        assertEquals("Empty cup", stage.shot.emptyWords)
        assertEquals(List(3) { null }, (stage.shot.content as FieldContent.Cards).cards)
        assertTrue(frame.touch.none { it.element.id == "ex" })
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
    fun aTriosPageHasItsRowsLongNamesClearAndDelete() {
        val editor = FakeEditor(trio)
        val frame = build(editor, place(1))
        assertEquals("TRIO 1", title(frame))
        assertEquals(
            listOf("rTrio", "rCard0", "rCard1", "rCard2", "rStyle", "rTap") +
                listOf("names", "names-0", "names-1", "at", "at-0", "at-1", "at-2") +
                listOf("si", "si-0", "si-1", "clear", "delete"),
            frame.ids(),
        )
        assertEquals("the cards come first once there are values", "rCard0", frame.start?.id)
        assertEquals(Outcome(go = houses), press(editor, place(1), "rTrio"))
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
        val shots = build(editor, place(1)).options("names")
        assertEquals(2, shots.size)
        assertEquals(1, shots.map { it.card }.toSet().size)
        val names = shots.map { (it.content as FieldContent.Cards).cards[it.card!!]!!.name }
        assertEquals(1, names.map { it.full }.toSet().size)
        assertTrue(names[0].shorts.isNotEmpty() && names[1].shorts.isEmpty())
    }

    /** What the options of the setting [key] draw, first to last. */
    private fun ScreenFrame<BuildCtx>.options(key: String): List<FieldShot> =
        elements.filter { it.id.id.startsWith("$key-") }.flatMap { it.shots() }
            .filterIsInstance<FieldShot>().filter { it.card != null }

    private fun zoned(vararg cards: FieldConfig) = trio.copy(
        specials = listOf(SpecialConfig(SpecialIds.TRIO, cards.toList())) + trio.specials.drop(1),
    )

    private val heart = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
    private val beats = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
    private val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)

    /**
     * Average as title is there for a card of heart rate or power with its zone or its average, and
     * its colour once it is on. A pick is this Trio's alone, and every option shows that card.
     */
    @Test
    fun theAverageAsTheTitleIsAChoiceOfTheField() {
        for (card in listOf(heart, beats)) {
            val before = zoned(speed, card, speed)
            val editor = FakeEditor(before)
            assertFalse("ac" in build(editor, place(1)).ids())
            val titles = build(editor, place(1)).options("at")
            assertEquals(listOf(1, 1, 1), titles.map { it.card })
            assertEquals(AverageTitle.entries, titles.map { it.style.averageTitle })
            val bars = titles.map { (it.content as FieldContent.Cards).cards[1]!!.bar != null }
            assertEquals(listOf(false, true, true), bars)
            press(editor, place(1), "at-2")
            val made = editor.ui.specials[0]
            assertEquals(AverageTitle.BAR_ABOVE, made.averageTitle)
            assertEquals(before.specials[0], made.copy(averageTitle = AverageTitle.OFF))
            assertEquals(before.specials.drop(1), editor.ui.specials.drop(1))
            fun colours() = build(editor, place(1)).elements
                .filter { it.id.id.startsWith("ac-") }.filterIsInstance<FieldOptionCard>()
            assertEquals(listOf("Title", "Secondary"), colours().map { it.caption.single() })
            val drawn = build(editor, place(1)).options("ac").map { it.style.averageAsName }
            assertEquals(listOf(true, false), drawn)
            // Over the average the bar leaves it the line of a second value, and so its colour.
            assertEquals(listOf(false, true), colours().map { it.selected })
            press(editor, place(1), "ac-1")
            assertEquals("no pick", AverageColour.AUTO, editor.ui.specials[0].averageColour)
            press(editor, place(1), "ac-0")
            assertEquals(AverageColour.NAME, editor.ui.specials[0].averageColour)
            assertEquals(listOf(true, false), colours().map { it.selected })
            press(editor, place(1), "at-0")
            assertEquals(AverageTitle.OFF, editor.ui.specials[0].averageTitle)
        }
        val none = build(FakeEditor(zoned(speed, speed, speed)), place(1)).ids()
        assertTrue("$none", none.none { it in listOf("at", "ac", "si") })
    }

    /** What is picked under Average colour until the rider does, by the place and Highlight. */
    @Test
    fun theColourOfAnAverageStartsByItsPlaceAndHighlight() {
        for (highlight in Highlight.entries) for (title in AverageTitle.entries.drop(1)) {
            val before = zoned(heart, speed, speed)
                .copy(style = StyleSettings(highlight = highlight))
            val trio = before.specials[0].copy(averageTitle = title)
            val editor = FakeEditor(before.copy(specials = listOf(trio) + before.specials.drop(1)))
            val cards = build(editor, place(1)).elements.filter { it.id.id.startsWith("ac-") }
                .filterIsInstance<FieldOptionCard>()
            val name = title == AverageTitle.BAR_BELOW && highlight == Highlight.MAIN
            assertEquals("$highlight $title", listOf(name, !name), cards.map { it.selected })
        }
    }

    /** No caption of the two settings is broken in the middle of a word, in any language. */
    @Test
    fun noCaptionOfAnAverageIsBroken() {
        for (lang in ScreenFixtures.langs) {
            val line = ScreenFixtures.line(lang, "special-1__trio_average")
            val frame = SpecialScreen.build(line.ctx())
            val captions = with(StringIds) {
                mapOf(
                    "at" to listOf(OFF, AVERAGE_BAR_BELOW, AVERAGE_BAR_ABOVE),
                    "ac" to listOf(AVERAGE_COLOUR_TITLE, SECONDARY),
                )
            }
            for ((key, words) in captions) words.forEachIndexed { k, id ->
                val card = frame.elements.single { it.id.id == "$key-$k" } as FieldOptionCard
                assertEquals(line.where, line.ctx().t[id], card.caption.joinToString(" "))
            }
        }
    }

    /** Secondary icon is there while a zone bar has an icon beside it to leave out. */
    @Test
    fun theSecondIconIsAChoiceWhileABarHasOne() {
        val editor = FakeEditor(zoned(heart, speed, speed))
        val drawn = build(editor, place(1)).options("si").map { it.style.secondIcon }
        assertEquals(listOf(true, false), drawn)
        press(editor, place(1), "si-1")
        assertFalse(editor.ui.specials[0].secondIcon)
        // The bar over or under an average has the whole line in any case.
        press(editor, place(1), "at-1")
        assertFalse("si" in build(editor, place(1)).ids())
        val text = zoned(heart, speed, speed)
            .copy(style = StyleSettings(zoneLook = ZoneLook.TEXT))
        assertFalse("si" in build(FakeEditor(text), place(1)).ids())
    }

    /** A Trio whose zones are all over or under an average has no Zone look to pick. */
    @Test
    fun theZonesOfAnAverageAreBarsWhateverTheLook() {
        for (look in ZoneLook.entries) {
            val before = zoned(heart, speed, speed).copy(style = StyleSettings(zoneLook = look))
            val editor = FakeEditor(before)
            val style = Route(ScreenId.STYLE, special = first)
            assertTrue("zl" in build(editor, style).ids())
            press(editor, place(1), "at-1")
            val ids = build(editor, style).ids()
            assertFalse("zl" in ids)
            assertTrue("$look $ids", "zn" in ids && "zc" in ids && "bc" in ids)
            val shot = build(editor, place(1)).stage().shot.content as FieldContent.Cards
            assertNotNull(shot.cards[0]?.bar)
        }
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
            val names = page.options("names")
                .map { (it.content as FieldContent.Cards).cards[it.card!!]!!.name }
            assertEquals(lang.value, 2, names.size)
            assertTrue(lang.value, names[0].shorts.isNotEmpty() && names[1].shorts.isEmpty())
        }
    }

    /** A card with its average as the title has no name to shorten: another one shows it. */
    @Test
    fun longNamesShowsACardThatHasItsName() {
        val power = FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.POWER_ZONE)
        fun names(title: AverageTitle): List<FieldContent.Values> {
            val cards = zoned(power, heart, FieldConfig(ValueIds.CADENCE))
            val first = cards.specials[0].copy(averageTitle = title)
            val ui = cards.copy(specials = listOf(first) + cards.specials.drop(1))
            return build(FakeEditor(ui), place(1)).options("names")
                .map { checkNotNull((it.content as FieldContent.Cards).cards[it.card!!]) }
        }
        val off = names(AverageTitle.OFF)
        val on = names(AverageTitle.BAR_BELOW)
        assertEquals(2, on.size)
        assertEquals(listOf(null, null), on.map { it.bar })
        assertTrue(on.map { it.name } != off.map { it.name })
        assertTrue(on[0].name.shorts.isNotEmpty() && on[1].name.shorts.isEmpty())
    }

    /** The example of Long names is a card that has values, never an empty one. */
    @Test
    fun longNamesShowsNoEmptyCard() {
        val editor = FakeEditor(emptyCards)
        for (n in 1..3) for (shot in build(editor, place(n)).elements.flatMap { it.shots() }) {
            val card = shot.card ?: continue
            assertNotNull("place $n", (shot.content as FieldContent.Cards).cards[card])
        }
    }

    /**
     * Clear works as on a Blend: the values go, and with them the style of its own, On tap and
     * Long names. The page stays, back at its top on House blend, and has no Clear any more.
     */
    @Test
    fun clearEmptiesTheCardsAndThePageStays() {
        val editor = FakeEditor(trio)
        val slot = SpecialSlot(3)
        editor.special(slot) { it.copy(style = StylePatch(colour = ColourId("cherry"))) }
        val before = editor.ui.specials
        val cleared = press(editor, place(3), "clear")
        val said = Said(StringIds.SAID_CLEARED)
        assertEquals(Outcome(focus = StopId("rTrio"), scroll = 0, say = said), cleared)
        assertEquals(SpecialConfig(SpecialIds.TRIO), editor.ui.specials[2])
        assertEquals(before.take(2), editor.ui.specials.take(2))
        val page = build(editor, place(3))
        assertEquals("TRIO 2", title(page))
        assertTrue("clear" !in page.ids() && "rStyle" !in page.ids())
        assertEquals("delete", page.ids().last())
    }

    /** Clear is there while any card holds something, also a value this build does not know. */
    @Test
    fun clearIsThereWhileThereIsSomethingToClear() {
        val editor = FakeEditor(emptyCards)
        assertFalse("clear" in build(editor, place(1)).ids())
        assertTrue("clear" in build(editor, place(2)).ids())
        editor.special(first) { it.withCard(2) { FieldConfig(ValueId("SPEED_OF_LIGHT")) } }
        val page = build(editor, place(1))
        assertTrue("clear" in page.ids())
        assertEquals("Empty", page.sub("rCard2"))
    }

    /** The two stand side by side in the middle of the page, 10 px apart, in every language. */
    @Test
    fun clearAndDeleteStandOnOneRow() {
        for (lang in ScreenFixtures.langs) {
            val page = Screens.screen(place(1)).build(ctx(FakeEditor(trio), place(1), lang = lang))
            val (clear, delete) = listOf("clear", "delete")
                .map { id -> page.elements.single { it.id.id == id } as Link }
            val at = lang.value
            assertEquals(at, listOf(MarkIds.CLEAR, MarkIds.BIN), listOf(clear.mark, delete.mark))
            assertEquals(at, clear.rect.y, delete.rect.y, 0.0)
            assertEquals(at, 10.0, delete.rect.x - (clear.rect.x + clear.rect.w), 1e-6)
            val right = Dims.SCREEN_W - (delete.rect.x + delete.rect.w)
            assertEquals(at, clear.rect.x, right, 1e-6)
            // The whole words where they have room, else both short, and never wider than a list.
            val whole = page.stops.filter { it.id.id in listOf("clear", "delete") }
                .map { it.spoken.label }
            val texts = listOf(clear.text, delete.text)
            val short = listOf(StringIds.CLEAR, StringIds.DELETE)
                .map { StringTables.strings(lang)[it] }
            assertTrue("$at $texts", texts == whole || texts == short)
            assertTrue(at, delete.rect.x + delete.rect.w - clear.rect.x <= Dims.LIST_W)
        }
    }

    /** Beside Clear it is a little shorter than alone, as Clear is on a Blend's page. */
    @Test
    fun deleteAloneSaysWhatItDeletes() {
        fun delete(page: ScreenFrame<BuildCtx>) =
            (page.elements.single { it.id.id == "delete" } as Link).text
        val editor = FakeEditor(trio)
        assertEquals("Delete field", delete(build(editor, place(1))))
        press(editor, place(1), "clear")
        assertEquals("Delete this field", delete(build(editor, place(1))))
        for (kind in listOf(SpecialIds.HEART_RATE, SpecialIds.POWER)) {
            editor.special(first) { Specialty.fresh(kind) }
            assertEquals("Delete this field", delete(build(editor, place(1))))
        }
    }

    /** Delete empties the place alone and goes back to the list; opened again, the page asks. */
    @Test
    fun deleteFreesThePlaceAndGoesBack() {
        val editor = FakeEditor(trio)
        val deleted = press(editor, place(1), "delete")
        assertEquals(Outcome(pop = 1, say = Said(StringIds.SAID_DELETED)), deleted)
        assertEquals(SpecialConfig(), editor.ui.specials[0])
        assertEquals(trio.specials.drop(1), editor.ui.specials.drop(1))
        assertEquals(KINDS, build(editor, place(1)).ids())
    }

    // The house blends of a Trio.

    @Test
    fun aHouseTrioFillsAllThreeCards() {
        val editor = FakeEditor(emptyCards)
        editor.special(first) { it.withCard(0) { FieldConfig(tap = TapIds.RING_BELL) } }
        val frame = build(editor, houses)
        assertEquals("HOUSE BLENDS", title(frame))
        assertEquals(HouseTrios.all.indices.map { "t$it" }, frame.ids())
        assertEquals("t0", frame.start?.id)
        assertTrue(frame.elements.filterIsInstance<FieldCard>().none { it.selected })
        val poured = press(editor, houses, "t7")
        val route = HouseTrios.all[7]
        val said = Said(StringIds.SAID_TRIOS_POURED, listOf(Arg.Str(route.name)))
        assertEquals(Outcome(pop = 1, say = said), poured)
        val made = editor.ui.specials[0]
        assertEquals(route, HouseTrios.of(made.cards))
        assertEquals("what a tap does stays", TapIds.RING_BELL, made.cards[0].tap)
        assertEquals("The route", build(editor, place(1)).sub("rTrio"))
        assertEquals(emptyCards.specials.drop(1), editor.ui.specials.drop(1))
    }

    /** The one the field holds is selected and the page opens on it; ● there changes nothing. */
    @Test
    fun theHouseTrioOfTheFieldIsSelected() {
        val editor = FakeEditor(emptyCards)
        HouseTrios.all.forEachIndexed { k, one ->
            editor.special(first) { one.pouredInto(it) }
            val before = editor.ui
            val frame = build(editor, houses)
            val selected = frame.elements.filterIsInstance<FieldCard>().filter { it.selected }
            assertEquals(listOf("t$k"), selected.map { it.id.id })
            assertEquals("t$k", frame.start?.id)
            val kept = Said(StringIds.SAID_TRIOS_KEPT, listOf(Arg.Str(one.name)))
            assertEquals(Outcome(pop = 1, say = kept), press(editor, houses, "t$k"))
            assertEquals(before, editor.ui)
        }
        // One value changed, and it is the rider's own.
        editor.special(first) { field -> field.withCard(0) { it.copy(second = null) } }
        val cards = build(editor, houses).elements.filterIsInstance<FieldCard>()
        assertTrue(cards.none { it.selected })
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

    /** The note is on the page of the card that does stand alone: the first one with a value. */
    @Test
    fun theNoteIsOnTheFirstCardWithAValue() {
        val editor = FakeEditor(emptyCards)
        fun notes(n: Int) = (0..2).filter { i ->
            val route = card(i).copy(special = SpecialSlot(n))
            build(editor, route).elements.any { it.id.id == "note" }
        }
        assertEquals("all empty", listOf(0), notes(1))
        assertEquals("the middle one alone", listOf(1), notes(2))
    }

    /** Clear on a card's page empties that card, but not what a tap on the field does. */
    @Test
    fun clearOnACardsPageEmptiesThatCard() {
        val editor = FakeEditor(trio)
        editor.special(first) { field -> field.withCard(0) { it.copy(tap = TapIds.RING_BELL) } }
        for (i in 0..2) {
            editor.special(first) { field -> field.withCard(i) { it.copy(trimPeaks = true) } }
        }
        val before = editor.ui.specials
        for (i in 0..2) {
            assertEquals("rMain", build(editor, card(i)).start?.id)
            val said = Said(StringIds.SAID_CLEARED)
            val cleared = Outcome(focus = StopId("rBlend"), scroll = 0, say = said)
            assertEquals(cleared, press(editor, card(i), "clear"))
            val page = build(editor, card(i))
            assertEquals(listOf("rBlend", "rMain", "rSec"), page.ids())
            assertEquals("rBlend", page.start?.id)
        }
        val cards = editor.ui.specials[0].cards
        val left = FieldConfig(tap = TapIds.RING_BELL)
        assertEquals(listOf(left, FieldConfig(), FieldConfig()), cards)
        assertEquals(before.drop(1), editor.ui.specials.drop(1))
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
        assertEquals(listOf(TapIds.RING_BELL, TapIds.DEFAULT, TapIds.DEFAULT), rings)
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
        // A Trio without any value is not ready, one with a value in one card is (KE-221).
        val some = row(FakeEditor(emptyCards)).spoken.toString()
        assertTrue(some, "2 of 5" in some)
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
        val cards = frame.elements.filterIsInstance<FieldCard>()
        val (switch, custom) = listOf("Auto-switch", "Custom style").map(::listOf)
        val expected = listOf(emptyList(), switch, custom, switch + custom, emptyList())
        assertEquals(expected, cards.map { card -> card.tags.map { it.text } })
        assertTrue(cards.flatMap { it.tags }.all { it.at == TagAt.BELOW })
        for ((card, tags) in cards.zip(expected)) {
            val height = Heights.card(card.title.size, card.sub.size, tags.size)
            assertEquals(height, card.rect.h, 0.0)
        }
        val said = frame.stops.take(fields.size).map { it.spoken.label }
        assertTrue(said[3], said[3].endsWith("Auto-switch, Custom style"))
        assertFalse(said[0], "Auto-switch" in said[0] || "Custom style" in said[0])
    }

    /** What is empty has no tag, as on Fields: no Trio without any value, and no empty card. */
    @Test
    fun anEmptyTrioHasNoTag() {
        val auto = ValueId("doppio:AUTO_SUN")
        val own = StylePatch(colour = ColourId("cherry"))
        val half = FieldConfig(second = auto)
        val speed = FieldConfig(ValueIds.SPEED)
        val fields = listOf(
            SpecialConfig(SpecialIds.TRIO, style = own),
            SpecialConfig(SpecialIds.TRIO, listOf(half, half, half), style = own),
            SpecialConfig(SpecialIds.TRIO, listOf(speed, half, half), style = own),
        )
        val ui = trio.copy(specials = fields + trio.specials.drop(fields.size))
        val frame = build(FakeEditor(ui), Route(ScreenId.SPECIALS))
        val tags = (0..2).map { frame.card("s$it").tags.map { tag -> tag.text } }
        assertEquals(listOf(emptyList(), emptyList(), listOf("Custom style")), tags)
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
        val routes = listOf(Route(ScreenId.SPECIALS), place(1), place(2), card(1), houses)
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

        /** The house Trios for the first place. */
        val houses = Route(ScreenId.HOUSE_TRIOS, special = SpecialSlot(1))

        /** The fields an empty place offers, the Trio last (KE-221). */
        val KINDS = listOf("k-heart_rate", "k-power", "k-trio")
    }
}
