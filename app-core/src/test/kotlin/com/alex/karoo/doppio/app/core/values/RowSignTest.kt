package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.BoxRowsMetrics
import com.alex.karoo.doppio.app.core.field.CellResolver
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldFixtures
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What tells a Trio by its name in the Karoo's previews (KE-201): the stripe over its first card
 * in the page editor, and the whole row in small in the list of fields.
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
    ) = FieldAssembler.specialSample(SpecialSlot(1), config, ctx(lang), sign = sign)
        as FieldContent.Cards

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

    private val signRoles = setOf(
        ColourRole.Sign, ColourRole.SignRim, ColourRole.SignInk, ColourRole.SignHills,
    )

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
            op.x - it.inkLeft + op.baseline - it.ascent * op.scaleY
        }
        is DrawOp.Box -> op.l + op.t
        else -> error("$op beside a stripe")
    }

    /** The one number that tells the two previews apart (KOS 1.674). */
    @Test
    fun theListOfFieldsIsTheViewOf240By128() {
        val view = PREVIEW
        assertEquals(RowSign.Look.SMALL_ROW, RowSign.Look.of(view))
        for (other in listOf(236 to 125, 238 to 126, 238 to 148, 240 to 126, 238 to 128)) {
            val look = RowSign.Look.of(view.copy(w = other.first, h = other.second))
            assertEquals("$other", RowSign.Look.STRIPE, look)
        }
    }

    /** On a ride page and in the app nothing marks the field. */
    @Test
    fun aFieldHasNoSignUnlessItIsAskedFor() {
        val live = FieldAssembler.special(
            SpecialSlot(1), trio, trio.cards, List(6) { null }, ctx(), List(3) { PairUnit() },
        ) as FieldContent.Cards
        assertNull(live.sign)
        assertNull(content(sign = null).sign)
        for (key in narrow) {
            assertEquals(key, emptyList<DrawOp>(), signs(engine.plan(spec(key, live))))
        }
    }

    @Test
    fun theSignSaysTheNameInTheFieldsLanguage() {
        val said = listOf("en", "de", "pl", "uk", "ja").map { lang ->
            RowSign.Look.entries.map { content(sign = it, lang = lang).sign?.name }.distinct()
        }
        assertEquals(listOf("TRIO", "TRIO", "TRIO", "ТРІО", "トリオ").map(::listOf), said)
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
     * cell, those of the real face stay clear of the corner.
     */
    @Test
    fun noNameAndNoSecondValueTouchesTheStripe() {
        val seconds = listOf(null, ValueIds.AVERAGE_SPEED, ValueIds.POWER_ZONE, ValueIds.RIDE_TIME)
        val styles = Line.entries.flatMap { line ->
            listOf(SecondarySize.MINUS_3, SecondarySize.DEFAULT, SecondarySize.PLUS_3)
                .map { StyleSettings(secondaryLine = line, secondarySize = it) }
        }
        val names = CardNames.entries.flatMap { how ->
            listOf("en", "de", "pl", "uk", "ja").map { how to it }
        }
        var plans = 0
        val mains = shipped.values.filter { it.role != Role.SECOND_ONLY }.map { it.id }
        for ((how, lang) in names) for (main in mains) for (second in seconds) {
            val card = FieldConfig(main, second, zoneDetail = ZoneDetail.METER)
            val content = content(trio(card, card, card, names = how), RowSign.Look.STRIPE, lang)
            for (key in narrow) for (style in styles) {
                val plan = engine.plan(spec(key, content, style))
                val at = "${main.value} + ${second?.value} $lang $how $key $style"
                assertEquals(at, 3, signs(plan).size)
                val plain = engine.plan(spec(key, content.copy(sign = null), style)).fit
                assertEquals(at, plain.secondText, plan.fit.secondText)
                val header = own(plan).filterNot(::isNumber)
                for (op in header) assertTrue("$at: $op", reach(op) >= STRIPE_TO)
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
        for (lang in listOf("en", "de", "pl", "uk", "ja")) for (key in narrow) {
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

    /** What the rider drops is what they saw: a field clear of the stripe is as it is without. */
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

    /** A second value that gives way to the stripe gives the number no room to grow. */
    @Test
    fun theNumberKeepsItsSizeWhenTheSecondValueGetsSmaller() {
        val zone = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE, zoneDetail = ZoneDetail.METER)
        val style = StyleSettings(
            secondaryLine = Line.ABOVE, secondarySize = SecondarySize.PLUS_3,
        )
        fun fit(sign: RowSign.Look?) =
            engine.plan(spec("238x148", content(trio(zone, zone, zone), sign), style)).fit
        val plain = fit(sign = null)
        val signed = fit(RowSign.Look.STRIPE)
        assertTrue("${signed.second} of ${plain.second}", signed.second < plain.second)
        assertEquals(plain.main, signed.main)
    }

    @Test
    fun theSmallRowIsTheWholeRowUnderTheBanner() {
        val config = trio(speed, speed, speed, names = CardNames.SMALLER)
        val short = content(config.copy(names = CardNames.SHORT), sign = null)
        val whole = engine.plan(spec(SpecialCell.KEY, short))
        for (cardsOff in listOf(false, true)) {
            val content = content(config, RowSign.Look.SMALL_ROW)
            val cell = engine.cell(CellResolver.resolve(PREVIEW, CellTableGen))
            val plan = engine.plan(spec("238x126", content, cardsOff = cardsOff).copy(cell = cell))
            assertEquals(PREVIEW.w to PREVIEW.h, plan.w to plan.h)
            // The short names, whatever the rider's choice, and the cards of a field of its size.
            assertEquals(whole.cards.map { it.plan }, plan.cards.map { it.plan })
            val (across, down) = plan.ops.filter { role(it) == ColourRole.CardEdge }
                .map { it as DrawOp.Box }.partition { it.r - it.l > it.b - it.t }
            val edge = across.single()
            assertEquals(0.0 to PREVIEW.w.toDouble(), edge.l to edge.r)
            for (card in plan.cards) {
                assertTrue("under the banner", card.y > edge.b)
                assertTrue("inside", card.y + card.plan.h * card.scale < PREVIEW.h)
                assertEquals(PREVIEW.w / whole.w.toDouble(), card.scale, 1e-9)
            }
            val ends = plan.cards.drop(1).map { it.x } + PREVIEW.w
            for ((card, end) in plan.cards.zip(ends)) {
                assertEquals("side by side", end.toDouble(), card.x + card.plan.w * card.scale, 1.0)
            }
            assertEquals(plan.cards.drop(1).map { it.x.toDouble() }, down.map { it.l })
            assertTrue(down.all { it.t == edge.t && it.b == PREVIEW.h.toDouble() })
            val banner = plan.ops.single { it is DrawOp.Box && it.role == ColourRole.Sign }
                as DrawOp.Box
            assertTrue("$banner", banner.t > 0 && banner.b < edge.t)
            val name = plan.ops.single { role(it) == ColourRole.SignInk } as DrawOp.Line
            val ink = metrics.text(name.face, name.size, name.text)
            assertEquals("TRIO", name.text)
            assertTrue("$name", name.x - ink.inkLeft > banner.l && name.x + ink.inkRight < banner.r)
            assertTrue("$name", name.baseline - ink.ascent > banner.t)
            assertTrue("$name", name.baseline + ink.descent < banner.b)
        }
    }

    /**
     * From side to side and down to the row, under the banner too, with the same 4 px between them
     * and it on every side. Its edges are on whole pixels.
     */
    @Test
    fun theHillsGoRoundTheBanner() {
        for (lang in listOf("en", "de", "pl", "uk", "ja")) {
            val content = content(sign = RowSign.Look.SMALL_ROW, lang = lang)
            val cell = engine.cell(CellResolver.resolve(PREVIEW, CellTableGen))
            val plan = engine.plan(spec("238x126", content).copy(cell = cell))
            val banner = plan.ops.single { it is DrawOp.Box && it.role == ColourRole.Sign }
                as DrawOp.Box
            val foot = plan.ops.first { role(it) == ColourRole.CardEdge } as DrawOp.Box
            val shapes = plan.ops.filterIsInstance<DrawOp.Poly>()
            assertEquals(lang, listOf(ColourRole.Sign, ColourRole.SignHills), shapes.map { it.role })
            val (l, r, b) = listOf(banner.l - 4, banner.r + 4, banner.b + 4)
            assertTrue("$banner", listOf(l, r, b, banner.t).all { it % 1 == 0.0 })
            assertTrue("hills under the banner", b <= foot.t - 4)
            for (shape in shapes.map { it.pts.chunked(2) }) {
                val sides = shape.minOf { it[0] } to shape.maxOf { it[0] }
                assertEquals(0.0 to PREVIEW.w.toDouble(), sides)
                for (side in sides.toList()) assertEquals(2, shape.count { it[0] == side })
                assertEquals(foot.t, shape.maxOf { it[1] }, 0.0)
                assertTrue("$shape", shape.all { it[1] > 0 })
                assertTrue("$shape", listOf(l, b) in shape && listOf(r, b) in shape)
                assertTrue("$shape", shape.none { it[0] > l && it[0] < r })
            }
            val (line, hills) = shapes.map { shape -> shape.pts.chunked(2).minOf { it[1] } }
            assertTrue(line < hills - 2.4)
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
        /** The stripe lies between the lines x + y = these. */
        const val STRIPE_FROM = 46.0
        const val STRIPE_TO = 84.0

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
