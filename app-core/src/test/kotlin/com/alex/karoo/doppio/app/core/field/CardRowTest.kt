package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.moved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A row of three cards in one full-width field (KE-201): where they stand, the lines between them,
 * and the cells without room for it, where the first card is the field.
 */
class CardRowTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val tokens = FieldTokensGen

    private val style = FieldStyle(
        layout = Layout.HEADER,
        iconOrder = IconOrder.MAIN_FIRST,
        secondarySize = 0,
        line = Line.BELOW,
        longNames = LongNames.SHORTEN,
        mainSize = MainSize.PER_FIELD,
        zoneBar = false,
        dataIcons = true,
        lapAvgBar = false,
    )

    private val left = values("SPEED", "28.4", "21.5")
    private val cards = listOf(left, values("POWER", "246", "214"), values("HR", "142", null))

    private fun values(name: String, main: String, second: String?) = FieldContent.Values(
        FieldName(name, emptyList()),
        listOf(IconIds.SPEED),
        MainText.Text(main, live = true),
        second?.let { Second.Text(it, IconIds.AC_AVG_TIPS_SPEED, live = true) },
    )

    private fun spec(
        key: String,
        content: FieldContent = FieldContent.Cards(cards),
        env: FieldEnv = FieldEnv(cardsOff = false),
        tapIcon: TapIcon? = null,
    ) = FieldSpec(engine.cell(key), content, style, env, tapIcon = tapIcon)

    /** The Karoo's cells of the page's full width. */
    private val full = CellTableGen.all.filter { it.w == SpecialCell.W }.map { it.key }

    /** Two neighbours share the line between them: it is the border of both. */
    @Test
    fun threeEqualCardsFillTheFieldAndShareTheirBorders() {
        val line = tokens.page.borderWidth
        assertTrue("$full", SpecialCell.KEY in full)
        for (key in full) {
            val plan = engine.plan(spec(key))
            assertEquals(key, 3, plan.cards.size)
            val (a, b, c) = plan.cards
            assertEquals(key, 0, a.x)
            assertEquals(key, a.x + a.plan.w - line, b.x)
            assertEquals(key, b.x + b.plan.w - line, c.x)
            assertEquals(key, plan.w, c.x + c.plan.w)
            assertEquals(key, a.plan.w, c.plan.w)
            assertTrue(key, kotlin.math.abs(a.plan.w - b.plan.w) <= 2)
            for (card in plan.cards) assertEquals(key, plan.h, card.plan.h)
        }
        assertEquals(SpecialCell.CARD_W, engine.plan(spec(SpecialCell.KEY)).cards[0].plan.w)
    }

    @Test
    fun eachCardIsAHeaderFieldOfItsOwnWithItsWholeNumber() {
        for (key in full) {
            val fits = engine.plan(spec(key)).cards.map { it.plan.fit }
            assertEquals(key, listOf("SPEED", "POWER", "HR"), fits.map { it.name })
            assertEquals(key, listOf("21.5", "214", null), fits.map { it.secondText })
        }
    }

    /**
     * A card looks the same in every place, so a preview can show the row in another order without
     * planning it again (KE-242): the cards change their left edges, and nothing else does. In the
     * cells of the map page, 474 px wide, the middle card is 1 px narrower than the others.
     */
    @Test
    fun aCardIsPlannedTheSameInEveryPlace() {
        for (key in full) {
            val row = engine.plan(spec(key))
            for (from in cards.indices) for (to in cards.indices) {
                val moved = engine.plan(spec(key, FieldContent.Cards(cards.moved(from, to))))
                val order = row.cards.moved(from, to)
                val placed = order.mapIndexed { i, card -> card.copy(x = row.cards[i].x) }
                assertEquals("$key: $from to $to", placed, moved.cards)
                assertEquals(key, row.ops, moved.ops)
            }
        }
    }

    /**
     * What the Karoo gives a field that is alone on its page, and the second one of two, seen on
     * KOS 1.674, and as wide a field of the map page.
     */
    private val high = listOf(478 to 642, 478 to 405, 474 to 500)

    private fun view(w: Int, h: Int, sp: Int = 96) =
        ViewInfo(w, h, sp, gridW = 60, gridH = 60, boundaries = true, Align.RIGHT, preview = false)

    private fun cell(view: ViewInfo) = engine.cell(CellResolver.resolve(view, CellTableGen))

    private val baseline = style.copy(layout = Layout.BASELINE)

    /** [content] in a field of [w] × [h], in Header side by side and in Baseline as rows. */
    private fun highSpec(
        w: Int,
        h: Int,
        content: FieldContent = FieldContent.Cards(cards),
        env: FieldEnv = FieldEnv(cardsOff = false),
    ) = FieldSpec(cell(view(w, h)), content, style.copy(inRows = baseline), env)

    @Test
    fun aHighFieldHasItsCardsOneUnderTheOther() {
        val line = tokens.page.borderWidth
        for ((w, h) in high) {
            val plan = engine.plan(highSpec(w, h))
            val at = "$w x $h"
            assertEquals(at, w to h, plan.w to plan.h)
            assertEquals(at, listOf(0, 0, 0), plan.cards.map { it.x })
            assertEquals(at, listOf(w, w, w), plan.cards.map { it.plan.w })
            val (a, b, c) = plan.cards
            assertEquals(at, 0, a.y)
            assertEquals(at, a.y + a.plan.h - line, b.y)
            assertEquals(at, b.y + b.plan.h - line, c.y)
            assertEquals(at, h, c.y + c.plan.h)
            assertEquals(at, a.plan.h, c.plan.h)
            assertTrue(at, kotlin.math.abs(a.plan.h - b.plan.h) <= 2)
            val lines = plan.ops.map { it as DrawOp.Box }
            assertEquals(at, List(2) { ColourRole.CardEdge }, lines.map { it.role })
            assertEquals(at, listOf(b, c).map { it.y.toDouble() }, lines.map { it.t })
            for (box in lines) {
                assertEquals(at, line.toDouble(), box.b - box.t, 0.0)
                assertEquals(at, 0.0 to w.toDouble(), box.l to box.r)
            }
            assertEquals(at, listOf("284", "246", "142"), plan.cards.map { digits(it.plan) })
        }
    }

    /** The digits of the main value as drawn. */
    private fun digits(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Glyph>()
        .filter { it.role == ColourRole.Text }.joinToString("") { it.ch.toString() }

    /** A row of a high field is a field of its size, in the style for rows, icons and all. */
    @Test
    fun aRowIsWhatAFieldOfItsSizeIs() {
        // The Karoo's own text size for a field as high as the row.
        val sizes = mapOf(642 to 90, 405 to 55, 500 to 76)
        for ((w, h) in high) for (inRows in listOf(baseline, null)) {
            val spec = highSpec(w, h)
            val rows = engine.plan(spec.copy(style = style.copy(inRows = inRows))).cards
            for ((row, content) in rows.zip(cards)) {
                val own = cell(view(w, row.plan.h, sizes.getValue(h)))
                val field = engine.plan(FieldSpec(own, content, inRows ?: style, spec.env))
                assertEquals("$w x $h ${content.name}", field.ops, row.plan.ops)
                assertTrue(row.plan.ops.any { it is DrawOp.Icon })
            }
        }
    }

    /** Rounding makes one row a pixel higher or lower, never its number larger or moved. */
    @Test
    fun theRowsOfAFieldAreAlikeAtEveryHeight() {
        val same = FieldContent.Cards(List(3) { cards.first() })
        for (w in listOf(474, 478)) for (h in 373..730) {
            val rows = engine.plan(highSpec(w, h, same)).cards.map { it.plan }
            val at = "$w x $h"
            assertEquals(at, 1, rows.distinctBy { it.fit.main to it.fit.second }.size)
            val digits = rows.map { row -> row.ops.first { it is DrawOp.Glyph } as DrawOp.Glyph }
            val toBottom = rows.zip(digits) { row, digit -> row.h - digit.baseline }
            assertTrue("$at $toBottom", toBottom.max() - toBottom.min() <= 1.0)
        }
    }

    /** Three rows are for a field as high as three fields of a page: a lower one keeps its row. */
    @Test
    fun theCardsStandSideBySideInALowerField() {
        fun plan(h: Int) = engine.plan(highSpec(478, h))
        val lowest = CellTableGen.all.filter { it.w > 400 }.minOf { it.h }
        val from = 3 * lowest - 2 * tokens.page.borderWidth
        for (h in listOf(126, 228, 300, from - 1)) {
            assertEquals("$h", listOf(0, 0, 0), plan(h).cards.map { it.y })
            assertEquals("$h", listOf(h, h, h), plan(h).cards.map { it.plan.h })
        }
        assertEquals(listOf(lowest, lowest, lowest), plan(from).cards.map { it.plan.h })
        for (key in full) {
            val rows = engine.plan(spec(key).copy(style = style.copy(inRows = baseline)))
            assertEquals(key, engine.plan(spec(key)), rows)
        }
    }

    @Test
    fun aHighFieldHasFaintRowsNoLinesAndASafePlanAsARowHas() {
        val (w, h) = high.first()
        val focused = engine.plan(highSpec(w, h, FieldContent.Cards(cards, focus = 1)))
        assertEquals(listOf(true, false, true), focused.cards.map { it.alpha < 1 })
        val off = engine.plan(highSpec(w, h, env = FieldEnv(cardsOff = true)))
        assertEquals(emptyList<DrawOp>(), off.ops)
        assertEquals(focused.cards.map { it.y }, off.cards.map { it.y })
        val safe = engine.safePlan(highSpec(w, h))
        assertEquals(focused.cards.map { it.y }, safe.cards.map { it.y })
        val zone = zone(5, ZoneKind.HR)
        val zones = highSpec(w, h, FieldContent.Cards(listOf(zone, zone, zone)))
        for (layout in Layout.entries) {
            val row = style.copy(layout = layout, zoneBar = true)
            val rows = withRows.plan(zones.copy(style = style.copy(inRows = row))).cards
            assertEquals(listOf(5, 5, 5), rows.map { parts(it.plan).size })
        }
        val chips = engine.plan(zones.copy(style = style.copy(zoneBar = true, inRows = style)))
        assertEquals(listOf(0, 0, 0), chips.cards.map { parts(it.plan).size })
    }

    /**
     * The Karoo may make a field lower between two frames. The picture of a row then gets lower
     * as one: a number that moved alone would leave its card.
     */
    @Test
    fun thePictureOfARowIsNeverCut() {
        val row = full.map { spec(it) } + high.map { (w, h) -> highSpec(w, h) }
        for (spec in row) {
            for (plan in listOf(engine.plan(spec), engine.safePlan(spec))) {
                assertEquals("${spec.cell.m.key}", plan.h, plan.headerBandPx)
                assertEquals(listOf(0, 0, 0), plan.cards.map { it.plan.headerBandPx })
            }
        }
    }

    /** What the field is asked for in any other cell, and what it then draws. */
    /** An empty card leaves its place blank, and the others are as beside a full one (KE-221). */
    @Test
    fun anEmptyCardIsBlankAndMovesNothing() {
        for (i in 0..2) {
            val some = FieldContent.Cards(cards.mapIndexed { n, card -> card.takeIf { n != i } })
            val plans = full.map { engine.plan(spec(it)) to engine.plan(spec(it, some)) } +
                high.map { (w, h) ->
                    engine.plan(highSpec(w, h)) to engine.plan(highSpec(w, h, some))
                }
            for ((whole, part) in plans) {
                val at = "card $i, ${whole.w} x ${whole.h}"
                assertEquals(at, whole.ops, part.ops)
                assertEquals(at, whole.headerBandPx, part.headerBandPx)
                for ((n, card) in part.cards.withIndex()) {
                    val same = whole.cards[n]
                    if (n == i) {
                        assertTrue(at, card.plan.ops.isEmpty())
                        assertEquals(at, listOf(same.x, same.y), listOf(card.x, card.y))
                        assertEquals(at, same.plan.w to same.plan.h, card.plan.w to card.plan.h)
                    } else {
                        assertEquals(at, same, card)
                    }
                }
                // The fit of the row is that of its first card with values.
                assertEquals(at, part.cards[if (i == 0) 1 else 0].plan.fit, part.fit)
            }
        }
    }

    /** Without room for the row the first card with values is the field, if there is one. */
    @Test
    fun theFirstCardWithValuesStandsAlone() {
        for (key in CellTableGen.all.map { it.key } - full.toSet()) {
            if (engine.cell(key).m.w >= 400) continue
            val some = FieldContent.Cards(listOf(null) + cards.drop(1))
            assertEquals(key, engine.plan(spec(key, cards[1])), engine.plan(spec(key, some)))
            val none = engine.plan(spec(key, FieldContent.Cards(List(3) { null })))
            assertTrue(key, none.ops.isEmpty() && none.cards.isEmpty())
        }
    }

    @Test
    fun aCellWithoutRoomShowsTheFirstCardAsAField() {
        val narrow = CellTableGen.all.filter { it.w < 400 }.map { it.key }
        assertTrue("$narrow", PreviewCell.KEY in narrow)
        val bell = TapIcon(TapMark.BELL, TapIconColour.TEXT)
        for (key in narrow) {
            assertEquals(key, engine.plan(spec(key, left)), engine.plan(spec(key)))
            assertEquals(key, engine.safePlan(spec(key, left)), engine.safePlan(spec(key)))
            assertEquals(
                key,
                engine.plan(spec(key, left, tapIcon = bell)),
                engine.plan(spec(key, tapIcon = bell)),
            )
        }
    }

    /** The field is one card to its host: the plan adds the lines, from border to border. */
    @Test
    fun aLineStandsBetweenTwoCardsAndNothingElseIsRoundThem() {
        for (key in full) {
            val plan = engine.plan(spec(key))
            val lines = plan.ops.map { it as DrawOp.Box }
            assertEquals(key, List(2) { ColourRole.CardEdge }, lines.map { it.role })
            assertEquals(key, plan.cards.drop(1).map { it.x.toDouble() }, lines.map { it.l })
            for (line in lines) {
                assertEquals(key, tokens.page.borderWidth.toDouble(), line.r - line.l, 0.0)
                assertEquals(key, 0.0 to plan.h.toDouble(), line.t to line.b)
            }
        }
    }

    /**
     * The words for a value that is missing get smaller where a card is too narrow for them, and
     * keep their size and their line everywhere else.
     */
    @Test
    fun wordsStayInsideTheirCard() {
        val engine = FieldFixtures.engine(BoxRowsMetrics())
        for (text in listOf("Ready", "No Route", "No Sensor", "Brak sygnału GPS")) {
            for (second in listOf(null, Second.Missing(IconIds.AC_AVG_TIPS_SPEED))) {
                val words = left.copy(main = MainText.Words(text), second = second)
                fun line(plan: FieldPlan) =
                    plan.ops.filterIsInstance<DrawOp.Line>().single { it.text == text }
                val half = line(engine.plan(spec(PreviewCell.KEY, words)))
                for (key in full) {
                    val row = engine.plan(spec(key, FieldContent.Cards(listOf(words, left, left))))
                    val card = row.cards.first().plan
                    val icon = CellTableGen.all.first { it.key == PreviewCell.KEY }.iconLeft
                    val line = line(card)
                    assertTrue("$key $text: ${line.x}", line.x >= icon - 0.01)
                    assertTrue("$key $text: ${line.size}", line.size <= half.size)
                    if (text == "Ready") assertEquals(key, half.size, line.size, 0.0)
                }
            }
        }
    }

    /** The rider's cards are off: no field on the page has a border, and the row has no line. */
    @Test
    fun withTheKaroosCardsOffThereIsNoLine() {
        val off = engine.plan(spec(SpecialCell.KEY, env = FieldEnv(cardsOff = true)))
        assertEquals(emptyList<DrawOp>(), off.ops)
        assertEquals(engine.plan(spec(SpecialCell.KEY)).cards.map { it.x }, off.cards.map { it.x })
    }

    /** The lines keep their colour: they are the field's, not a card's. */
    @Test
    fun theCardsAPageIsNotAboutAreFaint() {
        fun plan(focus: Int?) =
            engine.plan(spec(SpecialCell.KEY, FieldContent.Cards(cards, focus = focus)))
        fun faint(focus: Int?) = plan(focus).cards.map { it.alpha < 1 }
        assertEquals(listOf(false, false, false), faint(null))
        assertEquals(listOf(true, false, true), faint(1))
        assertEquals(plan(null).ops, plan(1).ops)
    }

    /** The safe plan has its own row: a failure in one card's layout costs the field no card. */
    @Test
    fun theSafePlanIsARowToo() {
        for (key in full) assertEquals(key, 3, engine.safePlan(spec(key)).cards.size)
    }

    @Test
    fun aCardHasNoTapIcon() {
        val bell = TapIcon(TapMark.BELL, TapIconColour.TEXT)
        assertEquals(
            engine.plan(spec(SpecialCell.KEY)),
            engine.plan(spec(SpecialCell.KEY, tapIcon = bell)),
        )
    }

    private fun zone(of: Int, kind: ZoneKind, word: String = "ZONE", tenth: Int? = null) =
        FieldContent.Values(
            FieldName("HR", emptyList()),
            listOf(IconIds.HR_HEART),
            MainText.Text("142", live = true),
            Second.Zone(2, of, kind, word, IconIds.HR_HEART, live = true, tenth = tenth),
        )

    private fun parts(plan: FieldPlan) = ZoneBars.parts(plan)

    /** Header's fit reads pixel rows, which [FakeMetrics] has none of. */
    private val withRows = FieldFixtures.engine(BoxRowsMetrics())

    /** The first card of a row of [values], at Secondary size [step] on [line]. */
    private fun card(
        key: String,
        values: FieldContent.Values,
        step: Int,
        line: Line,
        bar: Boolean = false,
        style: FieldStyle = this.style,
    ): FieldPlan {
        val row = spec(key, FieldContent.Cards(listOf(values, values, values)))
        val drawn =
            row.copy(style = style.copy(secondarySize = step, line = line, zoneBar = bar))
        return withRows.plan(drawn).cards.first().plan
    }

    /**
     * A card is narrower than every cell: a second value that has no room at the rider's size
     * gets smaller, down to the smallest there is, and is not dropped.
     */
    @Test
    fun aSecondValueIsNeverLost() {
        val zones = listOf("ZONE", "STREFA").flatMap { word ->
            listOf(null, 9).flatMap { tenth ->
                listOf(
                    zone(5, ZoneKind.HR, word, tenth), zone(7, ZoneKind.POWER, word, tenth),
                )
            }
        }
        val times = listOf("1:24:07", "12:24:07").map { values("TIME", "142", it) }
        for (key in full) for (line in Line.entries) for (step in -3..3) {
            for (content in zones + times) for (bar in listOf(false, true)) {
                val fit = card(key, content, step, line, bar).fit
                val at = "$key $line $step bar=$bar ${content.second}"
                assertTrue(at, fit.secondText != null)
                assertTrue(at, step - fit.stepDown >= -3)
            }
        }
    }

    /** Cards whose numbers have other widths, and icons other heights. */
    private val mixed = listOf(
        values("SPEED", "27.8", "21.5"),
        power("245", "198"),
        power("1084", "214"),
        values("TIME", "12:24:07", "9:41"),
        zone(5, ZoneKind.HR),
    )

    private fun power(main: String, second: String) = values("POWER", main, second).copy(
        icons = listOf(IconIds.BOLT),
        second = Second.Text(second, IconIds.AC_AVG_TIPS_BOLT, live = true),
    )

    /**
     * In a high row a number is as large as its digits have room, so each card has other room over
     * it: the names, the second values and their icons are level from card to card all the same.
     */
    @Test
    fun theHeadersOfARowAreLevel() {
        val styles = listOf(
            style, style.copy(longNames = LongNames.WRAP), style.copy(mainBold = 3, secondBold = 3),
        )
        for (style in styles) for (key in full) for (line in Line.entries) for (step in -3..3) {
            val fits = mixed.map { card(key, it, step, line, style = style).fit }
            for ((size, alike) in fits.groupBy { it.second }) {
                val at = "$key $line $step at $size in $style: $alike"
                assertEquals(at, 1, alike.map { it.secondBaseline }.distinct().size)
                assertEquals(at, 1, alike.map { it.labelTop }.distinct().size)
            }
        }
    }

    /**
     * So is a zone bar (KE-223). It stands on the line it has under a main of one digit, the
     * largest, which leaves the most room under the header: that line is the row's too.
     */
    @Test
    fun aBarIsOnTheLineOfTheOtherSecondValues() {
        val bars = listOf(zone(5, ZoneKind.HR), zone(7, ZoneKind.POWER, "STREFA"))
        val styles = listOf(style, style.copy(mainBold = 3, secondBold = 3))
        for (style in styles) for (key in full) for (line in Line.entries) for (step in -3..3) {
            val lines = mixed.map { card(key, it, step, line, style = style).fit }
                .groupBy({ it.second }, { it.secondBaseline })
            for (bar in bars) {
                val plan = card(key, bar, step, line, bar = true, style = style)
                val at = "$key $line $step in $style"
                assertEquals(at, lines[plan.fit.second]?.first(), plan.fit.secondBaseline)
                val icon = plan.ops.filterIsInstance<DrawOp.Icon>().last()
                val part = parts(plan).first()
                // A large second value stands a little under the middle of its icon, digits or bar.
                val least = if (step <= 0) 2.0 else 6.0
                assertEquals(at, icon.y + icon.box / 2, (part.t + part.b) / 2, least)
            }
        }
    }

    /**
     * A "/" reaches under the line, so the name under it comes down, and the names of the other
     * cards with it. While the value is held ("--") nothing moves, nor while it has no number yet:
     * the row makes room for the one that will come (KE-223).
     */
    @Test
    fun aSlashBringsEveryNameOfItsRowDown() {
        for (style in listOf(style, style.copy(mainBold = 3, secondBold = 3))) {
            for (key in full) for (step in -3..3) for (text in listOf("4/8", "-9%/h")) {
                val slash = power("245", text)
                val held = slash.copy(second = Second.Held(slash.second!!))
                val missing = slash.copy(
                    second = Second.Missing(IconIds.AC_AVG_TIPS_BOLT),
                    nameProbe = NameProbe("245", text),
                )
                for ((a, b) in mixed.zipWithNext()) {
                    fun fits(card: FieldContent.Values, line: Line = Line.ABOVE) = withRows.plan(
                        spec(key, FieldContent.Cards(listOf(a, card, b)))
                            .copy(style = style.copy(secondarySize = step, line = line)),
                    ).cards.map { it.plan.fit }
                    val row = fits(slash)
                    val at = "$key $step ${a.name} $text ${b.name}"
                    assertEquals(at, text, row[1].secondText)
                    for ((size, alike) in row.groupBy { it.second }) {
                        val tops = alike.map { it.labelTop }.distinct()
                        assertEquals("$at at $size", 1, tops.size)
                        // The fake font's "/" reaches 0.3 of its size down.
                        val foot = alike.first().secondBaseline!! + 0.3 * size
                        assertTrue("$at at $size", tops.single()!! > foot)
                    }
                    assertEquals(at, row.map { it.labelTop }, fits(held).map { it.labelTop })
                    for (line in Line.entries) {
                        fun places(card: FieldContent.Values) = fits(card, line)
                            .map { listOf(it.main, it.second, it.secondBaseline, it.labelTop) }
                        assertEquals("$at $line", places(slash), places(missing))
                    }
                }
            }
        }
    }

    /** The room a high row adds is over the number, not in the header (KE-201). */
    @Test
    fun theHeaderIsTheSameInEveryHighRow() {
        val low = CellTableGen.all.first { it.key == SpecialCell.KEY }
        val high = CellTableGen.all.filter { it.w > 400 && it.h > low.h }.map { it.key }
        assertTrue("$high", high.size > 2)
        for (line in Line.entries) for (step in -3..3) for (content in mixed) {
            val own = card(SpecialCell.KEY, content, step, line).fit
            for (key in high) {
                val fit = card(key, content, step, line).fit
                val at = "$key $line $step ${content.name}"
                assertEquals(at, own.secondBaseline!!, fit.secondBaseline!!, 1.0)
                assertEquals(at, own.iconY!!, fit.iconY!!, 1.0)
                assertEquals(at, own.labelTop ?: 0.0, fit.labelTop ?: 0.0, 1.0)
            }
        }
    }

    /**
     * A zone bar takes the whole line of its card, from the icon to where the name ends, at the
     * rider's own size: it has no word that could be too long (KE-206).
     */
    @Test
    fun aBarTakesTheWholeLineOfItsCardAtTheRidersSize() {
        for (key in full) for (line in Line.entries) for (step in -3..3) {
            for ((of, word) in listOf(5 to "ZONE", 7 to "STREFA")) {
                val content = zone(of, ZoneKind.POWER, word)
                val plan = card(key, content, step, line, bar = true)
                val at = "$key $line $step $of"
                val parts = parts(plan)
                assertEquals(at, of, parts.size)
                assertEquals(at, 0, plan.fit.stepDown)
                assertEquals(at, "$word 2", plan.fit.secondText)
                assertEquals(at, plan.w - 9.0, parts.last().r, 1e-9)
                val icon = plan.ops.filterIsInstance<DrawOp.Icon>().last()
                assertEquals(at, icon.x + icon.box + 8, parts.first().l, 10.0)
                assertTrue(at, parts.first().l >= icon.x + icon.box + 8)
            }
        }
    }

    /** One style is for every card, and for the first one alone in a cell without the row. */
    @Test
    fun everyCardHasTheLookOfTheField() {
        val zone = zone(5, ZoneKind.HR)
        val cards = FieldContent.Cards(listOf(zone, zone, zone))
        for (bar in listOf(false, true)) {
            fun plan(key: String) =
                withRows.plan(spec(key, cards).copy(style = style.copy(zoneBar = bar)))
            val want = if (bar) 5 else 0
            val row = plan(SpecialCell.KEY).cards.map { parts(it.plan).size }
            assertEquals(listOf(want, want, want), row)
            assertEquals(want, parts(plan(PreviewCell.KEY)).size)
        }
    }
}
