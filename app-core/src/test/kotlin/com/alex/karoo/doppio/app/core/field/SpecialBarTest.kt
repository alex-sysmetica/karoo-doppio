package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the specialty fields alone have: the rider's zone as wide for power as for heart rate
 * ([FieldStyle.zonesAlike]), no icon of the second value beside a bar ([FieldStyle.secondIcon]),
 * and the numbers of a Trio in the middle of the room under its header.
 */
class SpecialBarTest {
    private val metrics = BoxRowsMetrics()
    private val engine = FieldFixtures.engine(metrics)

    /** One whose letters and digits have no foot, as in the app's font. */
    private val flat = object : FieldMetrics by FakeMetrics {
        override val id = "flat"
        override fun text(face: Face, sizePx: Double, text: String): TextBox =
            FakeMetrics.text(face, sizePx, text).let {
                if (text.all(Char::isLetterOrDigit)) it.copy(descent = 0.0) else it
            }
    }.let { FieldFixtures.engine(BoxRowsMetrics(it)) }

    private val header = baselineStyle.copy(
        layout = Layout.HEADER, zoneBar = true, averageBar = false, zonesAlike = true,
    )
    private val styles = Line.entries.flatMap { line ->
        listOf(-3, 0, 1, 2, 3).map { header.copy(line = line, secondarySize = it) }
    }
    private val full = CellTableGen.all.filter { it.w >= 400 }.map { it.key }

    private fun number(s: String) = MainText.Text(s, live = true)

    private fun zone(kind: ZoneKind, n: Int) = if (kind == ZoneKind.HR) {
        Second.Zone(n, 5, kind, "ZONE", IconIds.HR_HEART, live = true, tenth = 6)
    } else {
        Second.Zone(n, 7, kind, "ZONE", IconIds.BOLT, live = true, tenth = 6)
    }

    private fun card(name: String, main: String, second: Second?, widest: String? = null) =
        FieldContent.Values(
            FieldName(name, emptyList()), listOf(icon(name)), number(main), second,
            widest = widest,
        )

    private fun icon(name: String) = when (name) {
        "HR" -> IconIds.HR_HEART
        "POWER" -> IconIds.BOLT
        else -> IconIds.SPEED
    }

    private val speed =
        card("SPEED", "24.3", Second.Text("21.4", IconIds.AC_AVG_TIPS_SPEED, live = true))

    private fun trio(hr: String = "142", watts: String = "166", zones: Int = 3) =
        FieldContent.Cards(
            listOf(
                card("HR", hr, zone(ZoneKind.HR, zones), "000"),
                speed,
                card("POWER", watts, zone(ZoneKind.POWER, zones), "0000"),
            ),
        )

    private fun plan(key: String, content: FieldContent, style: FieldStyle): FieldPlan =
        engine.plan(FieldSpec(engine.cell(key), content, style, FieldEnv(cardsOff = false)))

    private fun own(plan: FieldPlan, n: Int) = ZoneBars.parts(plan)[n - 1].let { it.r - it.l }

    /** A px or two apart at most: the icon of power is a little wider, and so is its bar less. */
    @Test
    fun theRidersZoneOfPowerIsAsWideAsThatOfHeartRate() {
        for (key in full) for (style in styles) for (icon in listOf(true, false)) {
            val drawn = style.copy(secondIcon = icon)
            for (n in 1..5) {
                val (hr, _, power) = plan(key, trio(zones = n), drawn).cards.map { it.plan }
                val at = "$key $n icon=$icon"
                assertTrue(at, abs(own(hr, n) - own(power, n)) <= 1.5)
                val others = (1..7).filter { it != n }.map { own(power, it) }
                assertTrue(at, others.all { it < own(power, n) && it >= 7 })
                val (one, other) = listOf(hr, power).map { ZoneBars.number(it)?.size ?: 0.0 }
                assertTrue("$at: $one, $other", one > 0 && abs(one - other) <= 1.5)
            }
        }
    }

    /** So it is in the fields of one value, in both layouts and in every cell, at any width. */
    @Test
    fun inAFieldOfOneValueTheRidersZoneIsAsWideToo() {
        for (cell in CellTableGen.all.map { it.key }) for (layout in Layout.entries) {
            val drawn = header.copy(layout = layout, averageBar = true)
            fun bar(kind: ZoneKind, of: Int): List<Double>? {
                val average = Second.Text("136", icon("HR"), live = true)
                val spot = ZoneBar(kind, of, ZoneSpot(3, 6), ZoneSpot(2, 4))
                val one = card("HR", "142", average, "000").copy(bar = spot, mainRoom = "000")
                val parts = ZoneBars.parts(plan(cell, one, drawn))
                return parts.map { it.r - it.l }.ifEmpty { null }
            }
            val hr = bar(ZoneKind.HR, 5) ?: continue
            val power = checkNotNull(bar(ZoneKind.POWER, 7)) { "$cell $layout" }
            assertEquals("$cell $layout", hr[2], power[2], 1.5)
            val others = power.filterIndexed { i, _ -> i != 2 }
            assertTrue("$cell $layout $power", others.all { it < power[2] })
        }
    }

    /** A Trio whose middle card has a "/" in its second value, which lowers every name. */
    private val withSlash = trio().let { row ->
        val climbs = speed.copy(second = Second.Text("4/8", IconIds.SPEED, live = true))
        row.copy(cards = listOf(row.cards[0], climbs, row.cards[2]))
    }

    /**
     * Without the icon the bar starts under the main icons, or over them, and nothing else moves.
     * A large one is a little lower on their side.
     */
    @Test
    fun withoutItsIconABarTakesTheWholeLine() {
        for (key in full) for (style in styles) for (row in listOf(trio(), withSlash)) {
            val with = plan(key, row, style)
            val without = plan(key, row, style.copy(secondIcon = false))
            for ((i, pair) in with.cards.zip(without.cards).withIndex()) {
                val (a, b) = pair.first.plan to pair.second.plan
                val at = "$key ${style.line} ${style.secondarySize} card $i"
                if (i == 1) {
                    assertEquals("$at: an average keeps its icon", a, b)
                    continue
                }
                val rest = { p: FieldPlan ->
                    p.ops.filterNot { ZoneBars.role(it).isZone || it is DrawOp.Icon }
                }
                assertEquals(at, rest(a), rest(b))
                assertEquals(at, 2, a.ops.count { it is DrawOp.Icon })
                assertEquals(at, 1, b.ops.count { it is DrawOp.Icon })
                val (from, to) = checkNotNull(ZoneBars.box(a)) to checkNotNull(ZoneBars.box(b))
                assertEquals(at, engine.cell(key).m.rightInset.toDouble(), to[0], 0.0)
                assertEquals(at, from[2], to[2], 0.0)
                val (away, near) = if (style.line == Line.BELOW) 3 to 1 else 1 to 3
                assertEquals(at, from[away], to[away], 0.0)
                assertTrue("$at: $from $to", abs(from[near] - to[near]) <= 4)
                if (style.secondarySize <= 0) assertEquals(at, from[near], to[near], 0.0)
                assertTrue(at, to[0] < from[0] - 15)
            }
        }
    }

    /**
     * The bar over or under the main icon keeps 3 px from its ink, with the average as the title
     * too. The digits here have no foot, as in the app's font, so the lines stand at their closest.
     */
    @Test
    fun aBarOnTheWholeLineKeepsClearOfTheMainIcon() {
        val engine = flat
        val averages = trio().let { row ->
            val bar = ZoneBar(ZoneKind.POWER, 7, ZoneSpot(3, 6), ZoneSpot(2, 4))
            val watts = Second.Text("136", IconIds.BOLT, live = true)
            row.copy(cards = row.cards.map { it?.copy(second = watts, bar = bar) })
        }
        val looks = listOf(
            trio() to AverageTitle.OFF, averages to AverageTitle.BAR_BELOW,
            averages to AverageTitle.BAR_ABOVE,
        )
        for (key in full) for (style in styles) for ((row, title) in looks) {
            val drawn = style.copy(secondIcon = false, averageTitle = title)
            val cell = engine.cell(key)
            for (card in engine.plan(FieldSpec(cell, row, drawn, FieldEnv(false))).cards) {
                val (_, top, _, foot) = ZoneBars.box(card.plan) ?: continue
                val icon = card.plan.ops.filterIsInstance<DrawOp.Icon>().first()
                val twin = HeaderIconsGen.all.firstOrNull { it.id == icon.id }?.shape
                val ink = twin ?: checkNotNull(IconInkGen.shapeOf(icon.id))
                val k = icon.box / ICON_UNITS
                val (from, to) = icon.y + ink.top * k to icon.y + ink.bottom * k
                val clear = if (from > top) from - foot else top - to
                val at = "$key $title ${style.line} ${style.secondarySize} ${icon.id}"
                assertTrue("$at: $clear px", clear >= 3)
                assertTrue("$at: ${foot - top} px high", foot - top >= 14)
            }
        }
    }

    /** A Trio alone on its page has a row for each card: there too the bar starts at the inset. */
    @Test
    fun inRowsABarWithoutItsIconStartsAtTheInsetToo() {
        val view = ViewInfo(478, 642, 96, 60, 60, boundaries = true, Align.RIGHT, preview = false)
        val cell = engine.cell(CellResolver.resolve(view, CellTableGen))
        for (style in styles) {
            val drawn = style.copy(secondIcon = false)
            val cards = engine.plan(
                FieldSpec(cell, trio(), drawn.copy(inRows = drawn), FieldEnv(cardsOff = false)),
            ).cards
            assertEquals(listOf(0, 0, 0), cards.map { it.x })
            for (i in listOf(0, 2)) {
                val box = checkNotNull(ZoneBars.box(cards[i].plan))
                assertEquals(cell.m.rightInset.toDouble(), box[0], 0.0)
                assertTrue("$box", box[2] - box[0] >= 200)
            }
        }
    }

    /** Heart rate and Power have the icon of their average in any case: it is no zone's. */
    @Test
    fun aFieldOfOneValueKeepsTheIconOfItsAverage() {
        val average = Second.Text("136", IconIds.AC_AVG_TIPS_HEART, live = true)
        val content = card("HR", "142", average, "000")
            .copy(bar = ZoneBar(ZoneKind.HR, 5, ZoneSpot(2, 6), ZoneSpot(2, 4)))
        for (row in CellTableGen.all) {
            for (style in styles + header.copy(layout = Layout.BASELINE)) {
                assertEquals(
                    "${row.key} ${style.layout} ${style.line}",
                    plan(row.key, content, style),
                    plan(row.key, content, style.copy(secondIcon = false)),
                )
            }
        }
    }

    private val digit = FieldTokensGen.type.number.digitHeight

    private fun main(plan: FieldPlan) =
        plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role.isMain }

    /** In a low row the numbers keep the line of the other fields; in a high one they go up. */
    @Test
    fun theNumbersOfAHighTrioStandInTheMiddleOfTheirRoom() {
        val lifted = mutableSetOf<String>()
        for (key in full) for (style in styles) {
            val cell = engine.cell(key)
            val cards = plan(key, trio(), style).cards.map { it.plan }
            val foot = cards.map { main(it).first().baseline }.distinct().single()
            val head = cards.maxOf {
                val name = it.ops.filterIsInstance<DrawOp.Line>().first().baseline
                maxOf(name, checkNotNull(it.fit.secondBaseline))
            }
            val over = foot - cards.first().fit.main * digit - head
            val under = cell.m.h - foot
            val at = "$key ${style.line}: $over over, $under under"
            if (foot < low(key, cards.first())) {
                lifted += key
                assertTrue(at, abs(over - under) <= 4)
            } else {
                assertTrue(at, over <= under + 4)
            }
        }
        assertTrue("$lifted", "478x200" in lifted && SpecialCell.KEY !in lifted)
    }

    /**
     * In a high row a number is as large as its card is wide, measured as three digits: so those
     * of one, two and three have one size, larger than the low row's, and stay inside their card.
     */
    @Test
    fun theNumbersOfAHighTrioFillTheWidthOfTheirCards() {
        var larger = 0
        for (key in full) for (style in styles) {
            val cells = plan(key, trio(), style).cards
            val own = engine.cell("238x148").m.valueSize
            for (row in listOf(trio(), trio("88", "0"), trio("7", "42"))) {
                val cards = plan(key, row, style).cards
                for (i in listOf(0, 2)) {
                    val at = "$key ${style.line} ${style.secondarySize} card $i"
                    val size = cards[i].plan.fit.main
                    assertEquals(at, cells[0].plan.fit.main, size)
                    val glyphs = main(cards[i].plan)
                    assertEquals(at, setOf(size.toDouble()), glyphs.map { it.size }.toSet())
                    assertTrue(at, glyphs.minOf { it.x } >= 0)
                    if (size > own) larger++
                }
            }
        }
        assertTrue("$larger", larger > 0)
    }

    /**
     * From 0 to 200, and with any first digit, a number of a high row has one size and one line.
     * Each digit has its one place, counted from the right, whatever stands beside it, and the ten
     * differ there only by their shapes. The first of three starts no further left than the icons
     * and the bar over it.
     */
    @Test
    fun noNumberOfAHighTrioMovesAsItCounts() {
        val numbers = (0..200) + (300..900 step 100) + 888
        for (key in full) for (style in styles) for (bold in listOf(0, 3)) {
            val drawn = style.copy(mainBold = bold)
            val first = plan(key, trio(), drawn).cards.first().plan
            val high = main(first).first().baseline < low(key, first)
            val places = mutableMapOf<Pair<Int, Char>, MutableSet<Double>>()
            val looks = mutableSetOf<Pair<Double, Double>>()
            val at = "$key ${style.line} ${style.secondarySize} bold=$bold"
            for (n in numbers) {
                val card = plan(key, trio(hr = "$n"), drawn).cards.first().plan
                val glyphs = main(card)
                glyphs.reversed().forEachIndexed { slot, digit ->
                    val wide = metrics.text(digit.face, digit.size, "${digit.ch}").advance
                    places.getOrPut(slot to digit.ch) { mutableSetOf() } += digit.x + wide / 2
                    looks += digit.size to digit.baseline
                }
                if (!high || glyphs.size < 3) continue
                val (face, size, ch) = glyphs.first().let { Triple(it.face, it.size, it.ch) }
                val ink = metrics.text(face, size, "$ch").inkLeft + glyphs.first().stroke / 2
                val left = glyphs.first().x - ink
                assertTrue("$at $n: $left px", left >= engine.cell(key).m.rightInset - 0.01)
            }
            assertEquals("$at: $looks", 1, looks.size)
            assertTrue("$at: $places", places.values.all { it.max() - it.min() < 0.01 })
            for (slot in 0..2) {
                val all = places.filterKeys { it.first == slot }.values.flatten()
                assertTrue("$at: $all", all.max() - all.min() < 0.03 * looks.single().first)
            }
        }
    }

    /**
     * A speed has one size in a high row from 0.0 on, that of two digits and a decimal: it does not
     * shrink as the rider passes 10. Beside it beats and watts keep theirs.
     */
    @Test
    fun aSpeedKeepsItsSizeInAHighTrio() {
        for (key in full) for (style in styles) for (bold in listOf(0, 3)) {
            val drawn = style.copy(mainBold = bold)
            val sizes = listOf("0.0", "9.9", "10.0", "24.3", "88.8").map { text ->
                val card = speed.copy(main = number(text), mainRoom = "00.0")
                val row = trio().let { it.copy(cards = listOf(it.cards[0], card, it.cards[2])) }
                plan(key, row, drawn).cards.map { it.plan.fit.main }
            }
            val high = main(plan(key, trio(), drawn).cards.first().plan).first().baseline <
                low(key, plan(key, trio(), drawn).cards.first().plan)
            if (high) assertEquals("$key ${style.secondarySize} $bold", 1, sizes.toSet().size)
        }
    }

    /** Secondary icon is about a bar: a zone as text keeps its icon, and everything its place. */
    @Test
    fun aZoneAsTextKeepsItsIcon() {
        for (key in full) for (style in styles) {
            val text = style.copy(zoneBar = false)
            val off = plan(key, trio(), text.copy(secondIcon = false))
            assertEquals(key, plan(key, trio(), text), off)
        }
    }

    /** Under a "/" the numbers of a high row stand in the middle of the room it leaves them. */
    @Test
    fun aSlashTakesItsFootFromTheRoomOfTheNumbers() {
        var high = 0
        for (key in full) for (style in styles) {
            val cell = engine.cell(key)
            val cards = plan(key, withSlash, style).cards.map { it.plan }
            if (main(cards.first()).first().baseline >= low(key, cards.first())) continue
            high++
            val slash = cards[1].fit.second.toDouble()
            val foot = metrics.text(Face.VALUE, slash, "/").descent
            val name = cards.first().ops.filterIsInstance<DrawOp.Line>().first().baseline
            val head = maxOf(name, checkNotNull(cards.first().fit.secondBaseline) + foot)
            val line = main(cards.first()).first().baseline
            val over = line - cards.first().fit.main * digit - head
            val under = cell.m.h - line
            assertTrue("$key ${style.line}: $over over, $under under", abs(over - under) <= 4)
        }
        assertTrue("$high", high > 0)
    }

    /** With no icon of its own the bar of power is as high as that of heart rate, on both lines. */
    @Test
    fun theBarsOfARowAreAlikeWithoutTheirIcons() {
        for (key in full) for (style in styles) {
            val drawn = style.copy(secondIcon = false)
            val spec = FieldSpec(flat.cell(key), trio(), drawn, FieldEnv(cardsOff = false))
            val cards = flat.plan(spec).cards
            val (hr, power) = listOf(0, 2).map { checkNotNull(ZoneBars.box(cards[it].plan)) }
            val at = "$key ${style.line} ${style.secondarySize}"
            assertEquals(at, hr[1] to hr[3], power[1] to power[3])
        }
    }

    /** A number longer than three digits is drawn smaller, so its first digit stays in the card. */
    @Test
    fun aLongNumberOfAHighTrioStaysInItsCard() {
        for (key in full) for (style in styles) for (long in listOf("1084", "102.4", "12:24:07")) {
            val row = FieldContent.Cards(List(3) { speed.copy(main = number(long)) })
            for (card in plan(key, row, style).cards) {
                assertTrue("$key $long", main(card.plan).minOf { it.x } >= 0)
            }
        }
    }

    /** The decimal point goes up with its digits. */
    @Test
    fun thePointOfASpeedStandsOnTheLineOfItsDigits() {
        fun under(key: String, style: FieldStyle): Double {
            val card = plan(key, trio(), style).cards[1].plan
            val point = card.ops.filterIsInstance<DrawOp.Box>().single { it.role.isMain }
            return (point.b - main(card).first().baseline) / card.fit.main
        }
        for (key in full) for (style in styles) {
            assertEquals(key, under(SpecialCell.KEY, style), under(key, style), 0.02)
        }
    }

    /** Bold main value holds for a number made larger too. */
    @Test
    fun aBoldNumberStaysBoldInAHighTrio() {
        for (key in full) for (style in styles) {
            for (card in plan(key, trio(), style.copy(mainBold = 3)).cards.map { it.plan }) {
                val stroke = BoldStroke.stroke(3, card.fit.main)
                assertEquals(key, setOf(stroke), main(card).map { it.stroke }.toSet())
            }
        }
    }

    /** The line the number of [card] would stand on without the lift: that of a card alone. */
    private fun low(key: String, card: FieldPlan): Double {
        val safe = engine.safePlan(
            FieldSpec(engine.cell(key), trio(), header, FieldEnv(cardsOff = false)),
        )
        check(safe.cards.first().plan.h == card.h)
        return main(safe.cards.first().plan).first().baseline
    }

    /** No tick moves a number up or down: not its digits, its zone, or the words in its place. */
    @Test
    fun noNumberMovesUpOrDownAsAnotherOneTicks() {
        for (key in full) for (style in styles) {
            fun lines(content: FieldContent) =
                plan(key, content, style).cards.map { main(it.plan).first().baseline }
            val still = lines(trio()).distinct().single()
            for (other in listOf(trio("88", "0"), trio("7", "1084"), trio(zones = 1))) {
                assertEquals("$key ${style.line}", listOf(still, still, still), lines(other))
            }
            val words = trio().cards.toMutableList()
            words[0] = checkNotNull(words[0]).copy(main = MainText.Words("No Sensor"))
            val some = plan(key, FieldContent.Cards(words), style).cards
            assertEquals(key, still, main(some[1].plan).first().baseline, 0.0)
        }
    }
}
