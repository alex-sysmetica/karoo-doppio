package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.BoxRowsMetrics
import com.alex.karoo.doppio.app.core.field.CellResolver
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldFixtures
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.field.ZoneBars
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import kotlin.math.hypot
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What tells a Trio by its name where its row has no room (KE-201): the stripe over its first card
 * on a page, also on a ride, and the whole row in small in the Karoo's list of fields.
 */
class RowSignTest {
    private val metrics = BoxRowsMetrics()
    private val engine = FieldFixtures.engine(metrics)

    private val narrow = CellTableGen.all.filter { it.w < 400 }.map { it.key }
    private val full = CellTableGen.all.filter { it.w == SpecialCell.W }.map { it.key }

    private val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
    private val trio = trio(speed, FieldConfig(ValueIds.POWER), FieldConfig(ValueIds.CADENCE))

    private fun trio(vararg cards: FieldConfig, names: CardNames = CardNames.SHORT) =
        SpecialConfig(SpecialIds.TRIO, cards.toList(), names)

    private fun ctx(lang: String = "en") = Lang(lang).let {
        assembleCtx(names = StringTables.fieldNames(it), strings = StringTables.strings(it))
    }

    private fun content(
        config: SpecialConfig = trio,
        sign: RowSign.Look?,
        lang: String = "en",
        look: ZoneLook = ZoneLook.BAR,
    ): FieldContent.Cards {
        val content = FieldAssembler.specialSample(
            SpecialSlot(1), config, ctx(lang), sign = sign ?: RowSign.Look.STRIPE, look = look,
        ) as FieldContent.Cards
        return if (sign == null) content.copy(sign = null) else content
    }

    /** What a ride shows of [card], three times over, with these readings. */
    private fun live(
        card: FieldConfig,
        main: Reading?,
        second: Reading? = null,
        lang: String = "en",
        look: ZoneLook = ZoneLook.BAR,
    ) = FieldAssembler.special(
        SpecialSlot(1), trio(card, card, card), List(3) { card },
        List(3) { listOf(main, second) }.flatten(), ctx(lang), List(3) { PairUnit() },
        look = look,
    ) as FieldContent.Cards

    private fun spec(
        key: String,
        content: FieldContent,
        style: StyleSettings = StyleSettings(),
        cardsOff: Boolean = false,
    ) = FieldSpec(
        engine.cell(key), content, FieldAssembler.specialStyle(style, AppSettings()),
        FieldEnv(cardsOff = cardsOff),
        tapIcon = TapIcon(TapMark.BELL, TapIconColour.TEXT),
    )

    private val signRoles = setOf(ColourRole.Sign, ColourRole.SignRim, ColourRole.SignInk)

    private fun signs(plan: FieldPlan) = plan.ops.filter { role(it) in signRoles }

    private fun own(plan: FieldPlan) = plan.ops - signs(plan).toSet()

    private fun role(op: DrawOp): ColourRole = when (op) {
        is DrawOp.Glyph -> op.role
        is DrawOp.Line -> op.role
        is DrawOp.Box -> op.role
        is DrawOp.Poly -> op.role
        is DrawOp.Icon -> op.role
        is DrawOp.Arc -> op.role
        is DrawOp.Stroke -> op.role
    }

    /** A part of the main value. A name alone over it has the same role. */
    private fun isNumber(op: DrawOp) = role(op) == ColourRole.Text && op !is DrawOp.Line

    /** The x + y of the ink of [op] that is nearest to the top left corner. */
    private fun reach(op: DrawOp): Double = when (op) {
        is DrawOp.Line -> metrics.text(op.face, op.size, op.text).let {
            op.x - it.inkLeft + op.baseline - it.ascent
        }
        is DrawOp.Glyph -> metrics.text(op.face, op.size, op.ch.toString()).let {
            val outline = op.stroke * (1 + op.scaleY) / 2
            op.x - it.inkLeft + op.baseline - it.ascent * op.scaleY - outline
        }
        is DrawOp.Box -> op.l + op.t
        else -> error("$op beside a stripe")
    }

    /** The one number that tells the two previews apart (KOS 1.674). */
    @Test
    fun theListOfFieldsIsTheViewOf240By128() {
        val view = PREVIEW
        assertEquals(RowSign.Look.PAGE_PIECE, RowSign.Look.of(view))
        for (other in listOf(236 to 125, 238 to 126, 238 to 148, 240 to 126, 238 to 128)) {
            val look = RowSign.Look.of(view.copy(w = other.first, h = other.second))
            assertEquals("$other", RowSign.Look.STRIPE, look)
        }
        // A page has its stripe, also in a cell as large as the list's.
        assertEquals(RowSign.Look.STRIPE, RowSign.Look.of(view.copy(preview = false)))
    }

    /** On a ride and in the app the stripe says that the row has no room there. */
    @Test
    fun aRideHasTheStripeOfTheEditor() {
        val sample = FieldAssembler.specialSample(SpecialSlot(1), trio, ctx())
            as FieldContent.Cards
        val live = live(speed, Reading.Live(7.9), Reading.Live(6.0))
        assertEquals(RowSign("TRIO", RowSign.Look.STRIPE), live.sign)
        assertEquals(live.sign, sample.sign)
        for (key in narrow) {
            val editor = signs(engine.plan(spec(key, content(sign = RowSign.Look.STRIPE))))
            assertEquals(3, editor.size)
            for (content in listOf(live, sample)) {
                assertEquals(key, editor, signs(engine.plan(spec(key, content))))
            }
        }
    }

    /** Digits as unlike as those of a real face: a 1 has less ink, and it starts further in. */
    private class UnlikeDigits(private val inner: FieldMetrics = BoxRowsMetrics()) :
        FieldMetrics by inner {
        override val id: String = "${inner.id}+unlike"

        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val box = inner.text(face, sizePx, text)
            if (text != "1") return box
            return box.copy(inkLeft = -0.15 * sizePx, inkRight = 0.4 * sizePx)
        }
    }

    /** The names, the second value and every size stay as they are while the digits count. */
    @Test
    fun nothingMovesWhileAValueCounts() {
        val engine = FieldFixtures.engine(UnlikeDigits())
        val styles = Line.entries.flatMap { line ->
            SecondarySize.entries.map { StyleSettings(secondaryLine = line, secondarySize = it) }
        }
        val number = Reading.Live(30.0)
        val seconds = listOf(
            ValueIds.AVERAGE_SPEED to number, ValueIds.DISTANCE to Reading.Live(1_042_700.0),
            ValueIds.ELAPSED_TIME to Reading.Live(44_647_000.0),
            // So wide that it gets smaller for the stripe: by its zeros, not by its digits.
            ValueIds.ELAPSED_TIME to Reading.Live(444_447_000_000.0),
        )
        var smaller = 0
        for (lang in listOf("en", "de")) for ((second, reading) in seconds) {
            val card = live(FieldConfig(ValueIds.SPEED, second), number, reading, lang)
            for (key in narrow) for (style in styles) {
                val seen = listOf("0", "1", "8", "10", "01", "47").map { digits ->
                    val plan = engine.plan(spec(key, card.counting(digits), style))
                    val names = plan.ops.filter { it is DrawOp.Line }
                    listOf(plan.fit.main, plan.fit.second, plan.fit.name, names)
                }
                assertEquals("$second $lang $key $style", 1, seen.distinct().size)
                val plain = engine.plan(spec(key, card.copy(sign = null), style)).fit.second
                if (engine.plan(spec(key, card, style)).fit.second < plain) smaller++
            }
        }
        assertTrue("$smaller", smaller > 0)
    }

    /** The first card with [digits], over and over, for those of its numbers. */
    private fun FieldContent.Cards.counting(digits: String): FieldContent.Cards {
        fun String.counted(): String {
            var next = 0
            return map { if (it.isDigit()) digits[next++ % digits.length] else it }.joinToString("")
        }
        val card = checkNotNull(cards[0])
        val main = card.main as MainText.Text
        val second = card.second as Second.Text
        val counted = card.copy(
            main = main.copy(text = main.text.counted()),
            second = second.copy(text = second.text.counted()),
        )
        return copy(cards = listOf(counted) + cards.drop(1))
    }

    /** A second value that is not there yet, or goes for a moment, keeps the place of its own. */
    @Test
    fun nothingMovesWhenTheSecondValueComesOrGoes() {
        val zone = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE)
        val there = Reading.Live(5.4)
        val states = listOf(there, Reading.Held(there, Reading.Searching, null), Reading.NoSensor)
        val looks = listOf(ZoneLook.TENTHS, ZoneLook.BAR)
        for (lang in listOf("en", "pl")) for (line in Line.entries) for (look in looks)
        for (key in narrow) {
            val style = StyleSettings(
                secondaryLine = line, secondarySize = SecondarySize.PLUS_3, zoneLook = look,
            )
            val seen = states.map { state ->
                val content = live(zone, Reading.Live(7.9), state, lang, look)
                val plan = engine.plan(spec(key, content, style))
                val names = own(plan).filter { it is DrawOp.Line && it.face == Face.LABEL }
                listOf(plan.fit.main, plan.fit.second, plan.fit.name, names)
            }
            assertEquals("$lang $line $look $key: $seen", 1, seen.distinct().size)
        }
    }

    /**
     * A zone bar starts so far right that its corner is as clear of the stripe as a name (KE-206):
     * at the rider's own size, and in one place whether the zone is there or not.
     */
    @Test
    fun aZoneBarStartsClearOfTheStripe() {
        val zone = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE)
        val there = Reading.Live(5.4)
        val states = listOf(there, Reading.Live(1.0), Reading.Held(there, Reading.Searching, null))
        for (key in narrow) for (line in Line.entries) for (size in SecondarySize.entries) {
            val style = StyleSettings(secondaryLine = line, secondarySize = size)
            val boxes = states.map { state ->
                val content = live(zone, Reading.Live(7.9), state, "pl")
                val spec = spec(key, content, style)
                val plan = engine.plan(spec)
                val at = "$key $line $size $state"
                val bar = checkNotNull(ZoneBars.box(plan)) { "$at: no bar" }
                assertTrue("$at $bar", bar[0] + bar[1] >= STRIPE_TO + CLEAR)
                assertEquals(at, 0, plan.fit.stepDown)
                val plain = engine.plan(spec.copy(content = content.copy(sign = null)))
                val free = checkNotNull(ZoneBars.box(plain))
                assertEquals("$at: it ends where it ends without the stripe", free[2], bar[2], 1e-9)
                assertTrue(at, bar[0] >= free[0])
                bar
            }
            assertEquals("$key $line $size", 1, boxes.distinct().size)
        }
    }

    /**
     * Alone under the stripe the first card is a field as any other: it has its icon back, and
     * with the average as the title its name, and its average with no bar that could touch it.
     */
    @Test
    fun aTriosOwnSettingsChangeNoCardAlone() {
        val zone = trio(FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE), speed, speed)
        val pair = trio(FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR), speed, speed)
        fun plan(key: String, config: SpecialConfig, style: StyleSettings): FieldPlan {
            val drawn = FieldAssembler.specialStyle(config, style, AppSettings())
            val content = content(config, RowSign.Look.STRIPE)
            return engine.plan(spec(key, content).copy(style = drawn))
        }
        for (key in narrow) for (line in Line.entries) for (size in SecondarySize.entries) {
            val style = StyleSettings(secondaryLine = line, secondarySize = size)
            val at = "$key $line $size"
            val bare = zone.copy(secondIcon = false)
            assertEquals(at, plan(key, zone, style), plan(key, bare, style))
            for (title in listOf(AverageTitle.BAR_BELOW, AverageTitle.BAR_ABOVE)) {
                val plan = plan(key, zone.copy(averageTitle = title), style)
                assertEquals("$at $title", plan(key, pair, style), plan)
                assertEquals("$at $title", null, ZoneBars.box(plan))
            }
            // The number in the colour of its zone is so here too, with every setting.
            val coloured = style.copy(zoneMain = true)
            val roles = listOf(zone, zone.copy(averageTitle = AverageTitle.BAR_BELOW)).map { one ->
                plan(key, one, coloured).ops.map(::role).filterIsInstance<ColourRole.ZoneMain>()
                    .toSet()
            }
            assertEquals(at, 1, roles[0].size)
            assertEquals(at, roles[0], roles[1])
        }
    }

    /**
     * The bar's line follows the largest main there can be, not the one there is: it stays when a
     * number gets longer and so smaller (KE-206), at every size of the second value.
     */
    @Test
    fun aZoneBarStandsStillWhileTheNumberGetsLonger() {
        val drain = FieldConfig(ValueIds.DOPPIO_DRAIN, ValueIds.HR_ZONE)
        val card = live(drain, Reading.Live(5.0), Reading.Live(3.4))
        var smaller = 0
        for (key in narrow) for (line in Line.entries) for (size in SecondarySize.entries) {
            val style = StyleSettings(secondaryLine = line, secondarySize = size)
            val plans = listOf("0%/h", "-5%/h", "-12%/h").map { text ->
                val main = MainText.Text(text, live = true)
                val cards = card.cards.map { it?.copy(main = main) }
                engine.plan(spec(key, card.copy(cards = cards), style))
            }
            val at = "$key $line $size"
            if (plans.first().fit.main > plans.last().fit.main) smaller++
            assertEquals(at, 1, plans.map { checkNotNull(ZoneBars.box(it)) }.distinct().size)
        }
        assertTrue("the number never got smaller", smaller > 0)
    }

    /**
     * The words in place of a number are drawn as they are without the stripe, and the name over
     * them is the one over a number. In a cell lower than any of the table's they do reach the
     * stripe.
     */
    @Test
    fun theWordsOfACardWithoutANumberAreNoName() {
        val low = engine.cell(CellResolver.resolve(PREVIEW.copy(w = 238, h = 100), CellTableGen))
        var near = 0
        for (reading in listOf(Reading.NoSensor, Reading.Searching)) {
            for (lang in LANGS) {
                val heart = FieldConfig(ValueIds.HEART_RATE)
                val content = live(heart, reading, lang = lang)
                val number = live(heart, Reading.Live(142.0), lang = lang)
                val words = (content.cards[0]?.main as MainText.Words).text
                for (cell in narrow.map(engine::cell) + low) {
                    fun lines(content: FieldContent) =
                        own(engine.plan(spec(PreviewCell.KEY, content).copy(cell = cell)))
                            .filterIsInstance<DrawOp.Line>()
                    val at = "$lang ${cell.m.h} $words"
                    val (said, names) = lines(content).partition { it.text == words }
                    val plain = lines(content.copy(sign = null)).filter { it.text == words }
                    assertEquals(at, 1, said.size)
                    assertEquals(at, plain, said)
                    assertEquals(at, lines(number), names)
                    if (reach(said.single()) < STRIPE_TO) near++
                }
            }
        }
        assertTrue("$near", near > 0)
    }

    @Test
    fun theSignSaysTheNameInTheFieldsLanguage() {
        val said = LANGS.map { lang ->
            RowSign.Look.entries.map { content(sign = it, lang = lang).sign?.name }.distinct()
        }
        val names = List(5) { "TRIO" } + "ТРІО" + "トリオ"
        assertEquals(names.map(::listOf), said)
    }

    /** Where the row has its room it says itself which field it is. */
    @Test
    fun aRowWithRoomHasNoSign() {
        for (key in full) for (look in RowSign.Look.entries) {
            val plain = engine.plan(spec(key, content(sign = null)))
            assertEquals(key, plain, engine.plan(spec(key, content(sign = look))))
        }
    }

    /**
     * No name and no second value touches the stripe, whatever the first card holds, and no second
     * value is lost to it. The number is not asked: the wide digits of [BoxRowsMetrics] fill the
     * cell, those of the real face stay clear of the corner up to 999.9.
     */
    @Test
    fun noNameAndNoSecondValueTouchesTheStripe() {
        val seconds = listOf(null, ValueIds.AVERAGE_SPEED, ValueIds.POWER_ZONE, ValueIds.RIDE_TIME)
        val styles = Line.entries.flatMap { line ->
            listOf(SecondarySize.MINUS_3, SecondarySize.DEFAULT, SecondarySize.PLUS_3)
                .map { StyleSettings(secondaryLine = line, secondarySize = it) }
        } + StyleSettings(secondarySize = SecondarySize.PLUS_3, secondBold = Bold.entries.last())
        val names = CardNames.entries.flatMap { how ->
            LANGS.map { how to it }
        }
        var plans = 0
        val mains = shipped.values.filter { it.role != Role.SECOND_ONLY }.map { it.id }
        val shown = seconds.map { it to ZoneLook.BAR } + (ValueIds.POWER_ZONE to ZoneLook.TENTHS)
        for ((how, lang) in names) for (main in mains) for ((second, look) in shown) {
            val card = FieldConfig(main, second)
            val trio = trio(card, card, card, names = how)
            val content = content(trio, RowSign.Look.STRIPE, lang, look)
            for (key in narrow) for (style in styles.map { it.copy(zoneLook = look) }) {
                val plan = engine.plan(spec(key, content, style))
                val at = "${main.value} + ${second?.value} $lang $how $key $style"
                assertEquals(at, 3, signs(plan).size)
                val plain = engine.plan(spec(key, content.copy(sign = null), style)).fit
                assertEquals(at, plain.secondText, plan.fit.secondText)
                val header = own(plan).filterNot(::isNumber)
                for (op in header) assertTrue("$at: $op", reach(op) >= STRIPE_TO + CLEAR)
                plans++
            }
        }
        assertTrue("$plans", plans > 10_000)
    }

    /** The stripe hides nothing: it is drawn first, and takes the icons' place. */
    @Test
    fun theStripeIsAcrossTheCornerInPlaceOfTheIcons() {
        for (key in narrow) {
            val plan = engine.plan(spec(key, content(sign = RowSign.Look.STRIPE)))
            val (rim, fill, name) = plan.ops.take(3)
            assertEquals(ColourRole.SignRim, (rim as DrawOp.Poly).role)
            assertEquals(ColourRole.Sign, (fill as DrawOp.Poly).role)
            for (band in listOf(rim, fill)) {
                val sums = band.pts.chunked(2).map { it.sum() }
                assertEquals("four corners on two slanted lines", 2, sums.distinct().size)
                assertTrue("$sums", sums.all { it in STRIPE_FROM..STRIPE_TO })
            }
            assertEquals(-45.0, (name as DrawOp.Line).turnDeg, 0.0)
            assertEquals("TRIO", name.text)
            assertEquals(ColourRole.SignInk, name.role)
            assertOnTheStripe(name)
            assertEquals(key, 0, plan.ops.count { it is DrawOp.Icon })
            assertEquals(emptyList<Any>(), plan.cards)
            assertEquals("the stripe is never cut", plan.h, plan.headerBandPx)
        }
    }

    /** The ink of [name], turned to read upwards, is on the stripe and in the field. */
    private fun assertOnTheStripe(name: DrawOp.Line) {
        val box = metrics.text(name.face, name.size, name.text)
        val turn = sqrt(0.5)
        val sum = name.x + name.baseline
        assertTrue("$name", sum - 2 * turn * box.ascent >= STRIPE_FROM)
        assertTrue("$name", sum + 2 * turn * box.descent <= STRIPE_TO)
        assertTrue("$name", name.x - turn * (box.inkLeft + box.ascent) >= 0)
        assertTrue("$name", name.baseline - turn * (box.inkRight + box.ascent) >= 0)
    }

    @Test
    fun theNameFitsTheStripeInEveryLanguage() {
        for (lang in LANGS) for (key in narrow) {
            val plan = engine.plan(spec(key, content(sign = RowSign.Look.STRIPE, lang = lang)))
            assertOnTheStripe(plan.ops[2] as DrawOp.Line)
        }
    }

    /** A name keeps the longest of its steps that is clear of the stripe. */
    @Test
    fun aNameIsNoShorterThanTheStripeAsks() {
        fun name(key: String, lang: String, sign: RowSign.Look?): String {
            val card = FieldConfig(ValueIds.CADENCE, ValueIds.AVERAGE_SPEED)
            return engine.plan(spec(key, content(trio(card, card, card), sign, lang))).fit.name
        }
        for (key in narrow) {
            assertEquals(key, "CADENCE", name(key, "en", sign = null))
            assertEquals(key, "CADENCE", name(key, "en", RowSign.Look.STRIPE))
        }
        assertEquals("TRITTFREQ.", name("238x148", "de", sign = null))
        assertEquals("TRITTFR.", name("238x148", "de", RowSign.Look.STRIPE))
    }

    /** The number is as large and stands where it does without the stripe. */
    @Test
    fun theNumberStandsWhereItStandsWithoutTheStripe() {
        fun number(plan: FieldPlan) = plan.ops.filter(::isNumber)
        for (key in narrow) {
            val plain = engine.plan(spec(key, content(sign = null)))
            val signed = engine.plan(spec(key, content(sign = RowSign.Look.STRIPE)))
            assertTrue(key, number(plain).isNotEmpty())
            assertEquals(key, number(plain), number(signed))
        }
    }

    /**
     * A name whose shortest form has no room gets smaller, and without a longer form it stands
     * lower: that would leave the number more room.
     */
    @Test
    fun theNumberKeepsItsSizeUnderASmallerName() {
        val sample = content(trio(speed, speed, speed), sign = RowSign.Look.STRIPE)
        val name = FieldName("AVERAGE HR LAST LAP", listOf("AVG HR LAST LAP"))
        val row = sample.copy(cards = List(3) { sample.cards.first()?.copy(name = name) })
        for (key in narrow) {
            val plain = engine.plan(spec(key, row.copy(sign = null))).fit
            val signed = engine.plan(spec(key, row)).fit
            assertEquals(key, plain.main, signed.main)
            assertEquals(key, name.shorts.last(), signed.name)
        }
    }

    /** A second value that gives way to the stripe gives the number no room to grow. */
    @Test
    fun theNumberKeepsItsSizeWhenTheSecondValueGetsSmaller() {
        val zone = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE)
        val style = StyleSettings(
            secondaryLine = Line.ABOVE, secondarySize = SecondarySize.PLUS_3,
            zoneLook = ZoneLook.TENTHS,
        )
        val trio = trio(zone, zone, zone)
        val smaller = narrow.filter { key ->
            fun fit(sign: RowSign.Look?) =
                engine.plan(spec(key, content(trio, sign, "pl", ZoneLook.TENTHS), style)).fit
            val plain = fit(sign = null)
            val signed = fit(RowSign.Look.STRIPE)
            assertEquals(key, plain.main, signed.main)
            signed.second < plain.second
        }
        assertTrue("$smaller", smaller.size > 1 && "238x148" in smaller)
    }

    @Test
    fun theKaroosListShowsTheWholeRowOnAPieceOfThePage() {
        val config = trio(speed, speed, speed, names = CardNames.SMALLER)
        val short = content(config.copy(names = CardNames.SHORT), sign = null)
        val whole = engine.plan(spec(SpecialCell.KEY, short))
        val cells = listOf(
            engine.cell(CellResolver.resolve(PREVIEW, CellTableGen)), engine.cell("238x126"),
        )
        for (cell in cells) for (cardsOff in listOf(false, true)) {
            val content = content(config, RowSign.Look.PAGE_PIECE)
            val plan = engine.plan(spec("238x126", content, cardsOff = cardsOff).copy(cell = cell))
            val (w, h) = cell.m.w to cell.m.h
            assertEquals(w to h, plan.w to plan.h)
            // The short names, whatever the rider's choice, and the cards of a field of its size.
            assertEquals(whole.cards.map { it.plan }, plan.cards.map { it.plan })
            val scale = w / whole.w.toDouble()
            for (card in plan.cards) assertEquals(scale, card.scale, 1e-9)
            val top = plan.cards.map { it.y }.distinct().single()
            val foot = h - top - whole.h * scale
            assertEquals("in the middle", top.toDouble(), foot, 1.0)
            val ends = plan.cards.drop(1).map { it.x } + w
            for ((card, end) in plan.cards.zip(ends)) {
                assertEquals("side by side", end.toDouble(), card.x + card.plan.w * card.scale, 1.0)
            }
            val lines = plan.ops.filterIsInstance<DrawOp.Box>()
            assertEquals(listOf(ColourRole.CardEdge), lines.map { it.role }.distinct())
            assertEquals(plan.cards.drop(1).map { it.x.toDouble() }, lines.map { it.l })
            assertTrue(lines.all { it.t == top.toDouble() })
            // It says nothing of its own: the list has the field's name beside it.
            assertTrue(plan.ops.none { it is DrawOp.Line })
        }
    }

    /** Over the row and under it: two fields each on the page, all of it inside the border. */
    @Test
    fun thePieceOfThePageIsRoundTheRow() {
        val cell = engine.cell(CellResolver.resolve(PREVIEW, CellTableGen))
        val content = content(sign = RowSign.Look.PAGE_PIECE)
        val plan = engine.plan(spec("238x126", content).copy(cell = cell))
        val top = plan.cards.first().y.toDouble()
        val shapes = plan.ops.filterIsInstance<DrawOp.Poly>()
        val one = listOf(ColourRole.PiecePage, ColourRole.PieceField, ColourRole.PieceField)
        assertEquals(one + one, shapes.map { it.role })
        val all = shapes.map { shape -> shape.pts.chunked(2).map { (x, y) -> x to y } }
        for (points in all) {
            for ((x, y) in points) {
                assertTrue("$x $y", x in 1.0..PREVIEW.w - 1.0 && y in 1.0..PREVIEW.h - 1.0)
                // Out of the round corners of the Karoo's card, whose border is 1 px.
                val dx = maxOf(ROUND - x, x - (PREVIEW.w - ROUND), 0.0)
                val dy = maxOf(ROUND - y, y - (PREVIEW.h - ROUND), 0.0)
                assertTrue("$x $y", hypot(dx, dy) <= ROUND - 1 + 1e-6)
            }
        }
        val (over, under) = all.chunked(3)
        assertTrue(over.drop(1).flatten().all { (_, y) -> y <= top - 6 + 1e-9 })
        // The lower side is the upper one, mirrored: the row is in the middle of 128 px.
        val mirrored = over.map { side -> side.map { (x, y) -> x to PREVIEW.h - y } }
        assertEquals(mirrored, under)
        val (left, right) = over.drop(1)
        assertTrue(left.maxOf { it.first } < right.minOf { it.first })
        assertEquals(left.map { it.second }, right.map { it.second })
    }

    /** In the app's lists the row in small is alone: the picture is as high as it (KE-221). */
    @Test
    fun theAppsListsShowTheRowInSmallAlone() {
        val whole = engine.plan(spec(SpecialCell.KEY, content(sign = null)))
        val plan = engine.plan(spec("238x126", content(sign = RowSign.Look.SMALL_ROW)))
        val scale = 238 / whole.w.toDouble()
        assertEquals(238 to 74, plan.w to plan.h)
        assertEquals(whole.h * scale, plan.h.toDouble(), 0.5)
        assertEquals(whole.cards.map { it.plan }, plan.cards.map { it.plan })
        assertTrue(plan.cards.all { it.y == 0 && it.scale == scale })
        val lines = plan.ops.map { it as DrawOp.Box }
        assertEquals(plan.cards.drop(1).map { it.x.toDouble() }, lines.map { it.l })
        assertTrue(lines.all { it.role == ColourRole.CardEdge && it.t == 0.0 && it.b == 74.0 })
        // The Karoo's list has the same row, in the middle of its page.
        val piece = engine.plan(spec("238x126", content(sign = RowSign.Look.PAGE_PIECE)))
        assertEquals(plan.cards, piece.cards.map { it.copy(y = 0) })
    }

    /** An empty card stays blank in the row in small too (KE-221). */
    @Test
    fun aRowInSmallMayHaveEmptyCards() {
        for (look in listOf(RowSign.Look.SMALL_ROW, RowSign.Look.PAGE_PIECE)) {
            val content = content(sign = look) as FieldContent.Cards
            val some = content.cards.mapIndexed { i, card -> card.takeIf { i == 1 } }
            val full = engine.plan(spec("238x126", content))
            val part = engine.plan(spec("238x126", content.copy(cards = some)))
            assertEquals(full.ops, part.ops)
            assertEquals(listOf(true, false, true), part.cards.map { it.plan.ops.isEmpty() })
            assertEquals(full.cards.map { it.x to it.y }, part.cards.map { it.x to it.y })
        }
    }

    /** The safe plan is for when a layout failed: it has the first card's values and no more. */
    @Test
    fun theSafePlanHasNoSign() {
        for (key in narrow) for (look in RowSign.Look.entries) {
            val plain = engine.safePlan(spec(key, content(sign = null)))
            assertEquals(key, plain, engine.safePlan(spec(key, content(sign = look))))
        }
    }

    private companion object {
        /** The languages of the tables. */
        val LANGS = StringTables.langs.map { it.value }

        /** The stripe lies between the lines x + y = these. */
        const val STRIPE_FROM = 46.0
        const val STRIPE_TO = 84.0

        /** What x + y grows by over 3 px away from the stripe, but for the last bit. */
        val CLEAR = 3 * sqrt(2.0) - 1e-6

        /** The radius of the Karoo's card. */
        val ROUND = FieldTokensGen.page.cornerRadius.toDouble()

        /** The Karoo's list of fields. */
        val PREVIEW = ViewInfo(
            w = 240,
            h = 128,
            textSizeSp = 46,
            gridW = 30,
            gridH = 12,
            boundaries = true,
            align = Align.RIGHT,
            preview = true,
        )
    }
}
