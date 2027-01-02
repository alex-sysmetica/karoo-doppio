package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Trio's card of heart rate or power with its average in the place of its name ([AverageTitle]):
 * the bar of the zones under it or over it as wide as the card, on the lines of the next card, and
 * both icons, the main one and the average's, on the average's line. In
 * every full-width cell, at every Secondary size, on both lines of Header, bold and not.
 */
class AverageTitleTest {
    private val metrics = BoxRowsMetrics()
    private val engine = FieldFixtures.engine(metrics)

    private val full = CellTableGen.all.filter { it.w >= 400 }.map { it.key }
    private val titles = listOf(AverageTitle.BAR_BELOW, AverageTitle.BAR_ABOVE)

    private val styles = Line.entries.flatMap { line ->
        listOf(-3, 0, 3).flatMap { size ->
            listOf(0, 3).map { bold ->
                baselineStyle.copy(
                    layout = Layout.HEADER, line = line, secondarySize = size, zoneBar = true,
                    zonesAlike = true, mainBold = bold, secondBold = bold,
                )
            }
        }
    }

    private val average = Second.Text("136", IconIds.AC_AVG_TIPS_HEART, live = true)
    private val bar = ZoneBar(ZoneKind.HR, 5, ZoneSpot(3, 6), ZoneSpot(2, 4))

    private val heart = FieldContent.Values(
        name = FieldName("HR", emptyList()),
        icons = listOf(IconIds.HR_HEART),
        main = MainText.Text("142", live = true),
        second = average,
        nameProbe = NameProbe("142", "136"),
        widest = "000",
        bar = bar,
    )
    private val speed = heart.copy(
        name = FieldName("SPEED", emptyList()), icons = listOf(IconIds.SPEED),
        main = MainText.Text("24.3", live = true),
        second = Second.Text("21.4", IconIds.AC_AVG_TIPS_SPEED, live = true),
        nameProbe = NameProbe("27.8", "21.5"), widest = null, bar = null,
    )

    private fun row(card: FieldContent.Values) = FieldContent.Cards(listOf(card, speed, speed))

    private fun plan(key: String, content: FieldContent, style: FieldStyle): FieldPlan =
        engine.plan(FieldSpec(engine.cell(key), content, style, FieldEnv(cardsOff = false)))

    private fun everywhere(check: (at: String, key: String, style: FieldStyle) -> Unit) {
        for (key in full) for (style in styles) for (title in titles) {
            val at = "$key $title ${style.line} ${style.secondarySize} bold=${style.mainBold}"
            check(at, key, style.copy(averageTitle = title))
        }
    }

    private fun digits(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Glyph>()
        .filterNot { it.role.isMain }

    @Test
    fun theAverageStandsWhereTheNameWouldWithABarAsWideAsTheCard() = everywhere { at, key, style ->
        val card = plan(key, row(heart), style).cards.first().plan
        val names = card.ops.filterIsInstance<DrawOp.Line>().filter { it.face == Face.LABEL }
        assertEquals(at, emptyList<DrawOp>(), names)
        assertEquals(at, "136", digits(card).joinToString("") { "${it.ch}" })
        val (l, t, r, b) = checkNotNull(ZoneBars.box(card))
        val m = engine.cell(key).m
        assertEquals(at, m.rightInset.toDouble() to card.w - m.rightInset.toDouble(), l to r)
        assertTrue("$at: $t to $b", t >= 6 && b - t >= 14)
        // The two lines never meet, and the number stays clear of both.
        val line = digits(card).first().baseline
        val top = line - digits(card).first().size * 0.73
        if (style.averageTitle == AverageTitle.BAR_BELOW) assertTrue(at, line < t)
        else assertTrue("$at: $b, $top", b <= top + 1)
        val number = card.ops.filterIsInstance<DrawOp.Glyph>().first { it.role.isMain }
        assertTrue(at, number.baseline - number.size * 0.73 > maxOf(b, line))
    }

    /** At the usual size each is on a line of the next card: of its name and of its average. */
    @Test
    fun itsLinesAreThoseOfTheNextCard() {
        for (key in full) for (title in titles) {
            val style = styles.first { it.secondarySize == 0 && it.mainBold == 0 }
                .copy(line = Line.BELOW, averageTitle = title)
            val (card, next) = plan(key, row(heart), style).cards.map { it.plan }
            val name = next.ops.filterIsInstance<DrawOp.Line>().first().baseline
            val second = checkNotNull(next.fit.secondBaseline)
            val (_, _, _, foot) = checkNotNull(ZoneBars.box(card))
            val lines = digits(card).first().baseline to foot
            val expected = if (title == AverageTitle.BAR_BELOW) name to second else second to name
            assertEquals("$key $title", expected.first, lines.first, 1.0)
            assertEquals("$key $title", expected.second, lines.second, 1.0)
        }
    }

    /** Its number and its icon are in the colour of the name, or in that of a second value. */
    @Test
    fun theAverageIsAsTheNameOrAsASecondValue() = everywhere { at, key, style ->
        for (asName in listOf(true, false)) {
            val card = plan(key, row(heart), style.copy(averageAsName = asName)).cards.first().plan
            val role = if (asName) ColourRole.Name else ColourRole.Secondary
            assertEquals(at, setOf(role), digits(card).map { it.role }.toSet())
            val own = if (asName) ColourRole.NameIcon else ColourRole.Secondary
            val icons = listOf(ColourRole.MainIcon, own)
            assertEquals(at, icons, icons(card).map { it.role })
        }
    }

    /** Main value in zone colour is in the zone of the bar, and words are in the text colour. */
    @Test
    fun theNumberHasTheColourOfItsZone() = everywhere { at, key, style ->
        fun roles(main: MainText): Set<ColourRole> {
            val row = row(heart.copy(main = main))
            return plan(key, row, style.copy(zoneMain = true)).cards.first().plan.ops
                .filterIsInstance<DrawOp.Glyph>().map { it.role }.filter { it.isMain }.toSet()
        }
        assertEquals(at, setOf(ColourRole.ZoneMain(3, 5, ZoneKind.HR)), roles(heart.main))
        assertEquals(at, emptySet<ColourRole>(), roles(MainText.Words("No Sensor")))
        val plain = plan(key, row(heart), style).cards.first().plan
        val main = plain.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role.isMain }
        assertEquals(at, setOf(ColourRole.Text), main.map { it.role }.toSet())
    }

    /** The bar is about the number, not about the average, and has no line of the average. */
    @Test
    fun theBarIsInTheZoneOfTheNumber() = everywhere { at, key, style ->
        val card = plan(key, row(heart), style.copy(averageBar = true)).cards.first().plan
        assertEquals(at, "3", ZoneBars.number(card)?.text)
        assertEquals(at, null, ZoneBars.average(card))
    }

    private val watts = heart.copy(
        name = FieldName("POWER", emptyList()), icons = listOf(IconIds.BOLT),
        second = Second.Text("198", IconIds.AC_AVG_TIPS_BOLT, live = true),
        bar = ZoneBar(ZoneKind.POWER, 7, ZoneSpot(3, 6), ZoneSpot(2, 4)),
    )

    private fun icons(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Icon>()

    /**
     * The main icon and the average's stand on the average's line in every cell, at every size of
     * the average and its weight, at the same places in every card of a row: apart from each other
     * and from three digits.
     */
    @Test
    fun bothIconsStandBeforeTheAverage() = everywhere { at, key, style ->
        val cards = plan(key, FieldContent.Cards(listOf(heart, speed, watts)), style).cards
        val (hr, power) = listOf(0, 2).map { cards[it].plan }
        assertEquals(at, icons(hr).map { it.x }, icons(power).map { it.x })
        for (card in listOf(hr, power)) {
            val (main, own) = icons(card).also { assertEquals(at, 2, it.size) }
            val k = own.box / ICON_UNITS
            fun middle(icon: DrawOp.Icon): Double {
                val ink = checkNotNull(shapeOf(icon.id))
                return icon.y + k * (ink.top + ink.bottom) / 2
            }
            assertEquals(at, middle(main), middle(own), 0.1)
            val (_, top, _, foot) = checkNotNull(ZoneBars.box(card))
            val below = style.averageTitle == AverageTitle.BAR_BELOW
            assertTrue(at, if (below) middle(own) < top else middle(own) > foot)
            assertTrue(at, own.x - main.x >= 0.94 * main.box)
            val end = own.x + k * HeaderIconsGen.all.first { it.id == own.id }.width
            val clear = digits(card).minOf { it.x } - end
            val usual = style.secondarySize <= 0 && style.secondBold == 0
            assertTrue("$at: $clear px", clear >= if (usual) 8 else 3)
        }
    }

    /**
     * In the narrow face, whose digits are wide, and with four digits the number gets smaller
     * before it touches the icons. At the usual size three digits are as large as the next card's.
     */
    @Test
    fun aWideAverageGetsSmallerBeforeItTouchesItsIcon() = everywhere { at, key, style ->
        for (font in SecondaryFont.entries) for (text in listOf("136", "1084")) {
            val drawn = style.copy(secondaryFont = font)
            val long = heart.copy(second = average.copy(text = text))
            val three = plan(key, row(heart), drawn).cards.first().plan
            val card = plan(key, row(long), drawn).cards.first().plan
            val own = icons(card).last()
            val k = own.box / ICON_UNITS
            val end = own.x + k * HeaderIconsGen.all.first { it.id == own.id }.width
            val first = digits(card).first()
            val ink = metrics.text(first.face, first.size, "${first.ch}").inkLeft
            val clear = first.x - ink - first.stroke / 2 - end
            assertTrue("$at $font $text: $clear px", clear >= 3)
            assertEquals(text, digits(card).joinToString("") { "${it.ch}" })
            // It ends where the next card's second value does.
            val last = digits(card).last()
            val right = last.x + metrics.text(last.face, last.size, "${last.ch}").inkRight +
                last.stroke / 2
            val m = engine.cell(key).m
            assertEquals(at, (card.w - m.rightInset).toDouble(), right, 0.01)
            assertTrue(at, card.fit.second <= three.fit.second)
            val next = speed.copy(second = null)
            val usual = plan(key, FieldContent.Cards(listOf(next, speed, heart)), drawn)
            val size = usual.cards[1].plan.fit.second
            if (style.secondarySize <= 0 && text == "136") assertEquals(at, size, card.fit.second)
        }
    }

    /** The bars of heart rate and of power are as high, on the same rows, at every size. */
    @Test
    fun theBarsOfARowAreAlike() = everywhere { at, key, style ->
        for (size in -3..3) {
            val drawn = style.copy(secondarySize = size)
            val cards = plan(key, FieldContent.Cards(listOf(heart, speed, watts)), drawn).cards
            val (hr, power) = listOf(0, 2).map { checkNotNull(ZoneBars.box(cards[it].plan)) }
            assertEquals("$at $size", hr[1] to hr[3], power[1] to power[3])
        }
    }

    private fun shapeOf(id: IconId): InkBox? =
        HeaderIconsGen.all.firstOrNull { it.id == id }?.shape ?: IconInkGen.shapeOf(id)

    /** Beside heart rate the rider's zone of power is as wide, as with a zone as second value. */
    @Test
    fun inTheBarOfPowerTheRidersZoneIsAsWideAsInThatOfHeartRate() = everywhere { at, key, style ->
        val cards = plan(key, FieldContent.Cards(listOf(heart, speed, watts)), style).cards
        val (hr, power) = listOf(0, 2).map { ZoneBars.parts(cards[it].plan)[2] }
        assertEquals(at, hr.r - hr.l, power.r - power.l, 1.5)
    }

    /** No tick and no gap moves anything: another number, "--", or words in the main's place. */
    @Test
    fun nothingMovesAsItsNumbersComeAndGo() = everywhere { at, key, style ->
        fun lines(card: FieldContent.Values): List<Any?> {
            val plan = plan(key, row(card), style).cards.first().plan
            return listOf(
                digits(plan).map { it.baseline }.distinct(), ZoneBars.box(plan),
                plan.ops.filterIsInstance<DrawOp.Icon>().map { it.x to it.y },
            )
        }
        val still = lines(heart)
        val missing = Second.Missing(IconIds.AC_AVG_TIPS_HEART)
        for (card in listOf(
            heart.copy(main = MainText.Text("88", live = true)),
            heart.copy(main = MainText.Words("No Sensor")), heart.copy(main = MainText.Dashes),
            heart.copy(second = Second.Held(average)), heart.copy(second = missing),
            heart.copy(bar = bar.copy(now = null, average = null)),
        )) {
            assertEquals("$at ${card.main} ${card.second}", still, lines(card))
        }
    }

    /** A rider without zones has no bar, so the card has its name, and so has any other card. */
    @Test
    fun aCardWithoutABarKeepsItsName() = everywhere { at, key, style ->
        val plain = heart.copy(bar = null)
        val off = style.copy(averageTitle = AverageTitle.OFF)
        assertEquals(at, plan(key, row(plain), off), plan(key, row(plain), style))
        val (_, next) = plan(key, row(heart), style).cards
        assertEquals(at, plan(key, row(plain), off).cards[1], next)
    }

    /** One card under the other, or the first alone in a narrow cell: a field with its name. */
    @Test
    fun onlyCardsSideBySideHaveIt() {
        val view = ViewInfo(478, 642, 96, 60, 60, boundaries = true, Align.RIGHT, preview = false)
        val high = engine.cell(CellResolver.resolve(view, CellTableGen))
        for (style in styles) for (title in titles) {
            for (cell in listOf(high, engine.cell(PreviewCell.KEY))) {
                fun of(style: FieldStyle) = engine.plan(
                    FieldSpec(cell, row(heart), style.copy(inRows = style), FieldEnv(false)),
                )
                assertEquals(of(style), of(style.copy(averageTitle = title)))
            }
        }
    }
}
