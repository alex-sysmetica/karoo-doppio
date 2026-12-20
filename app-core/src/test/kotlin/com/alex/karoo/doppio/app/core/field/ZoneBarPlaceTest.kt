package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.BarPlace
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.format.WidestText
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where a zone bar stands (KE-206): it never changes its place or its size while numbers change,
 * come or go, but for the small one of Power over 1000 watts, it costs the main value nothing, and
 * it keeps clear of everything else. In every
 * cell, in both styles and on both lines of Header, at every Secondary size, with the values bold
 * and not, with the Karoo's cards on and off.
 */
class ZoneBarPlaceTest {
    private val engine = FieldFixtures.engine(BoxRowsMetrics(NarrowOne))

    // What a field shows.

    private fun text(s: String) = MainText.Text(s, live = true)

    private fun icon(kind: ZoneKind) =
        if (kind == ZoneKind.HR) IconIds.HR_HEART else IconIds.BOLT

    private fun average(kind: ZoneKind, s: String) = Second.Text(s, averageIcon(kind), live = true)

    private fun averageIcon(kind: ZoneKind) =
        if (kind == ZoneKind.HR) IconIds.AC_AVG_TIPS_HEART else IconIds.AC_AVG_TIPS_BOLT

    private fun values(kind: ZoneKind, main: MainText, second: Second, bar: ZoneBar? = null) =
        FieldContent.Values(
            name = FieldName(if (kind == ZoneKind.HR) "HR" else "3S POWER", listOf("3S PWR")),
            icons = listOf(icon(kind)),
            main = main,
            second = second,
            nameProbe = PROBES.getValue(kind),
            widest = WIDEST.getValue(kind),
            bar = bar,
        )

    /** Heart rate or Power: a value, its average and the rider's zones. */
    private fun valueBar(
        kind: ZoneKind,
        main: MainText,
        second: Second,
        now: ZoneSpot? = ZoneSpot(2, 6),
        average: ZoneSpot? = ZoneSpot(2, 4),
    ) = values(kind, main, second, ZoneBar(kind, ZONES.getValue(kind), now, average))

    /** Every state of Heart rate or Power: the numbers, the zones, and each value without one. */
    private fun valueBars(kind: ZoneKind): List<FieldContent.Values> {
        val some = average(kind, "136")
        val none = Second.Missing(averageIcon(kind))
        val counting = MAINS.getValue(kind).flatMap { main ->
            listOf("0", "71", "111", "208").map { valueBar(kind, text(main), average(kind, it)) }
        }
        val spots = (1..ZONES.getValue(kind)).flatMap { n ->
            listOf(0, 9, 10).map { tenth ->
                val spot = ZoneSpot(n, tenth)
                valueBar(kind, text("142"), some, now = spot, average = spot)
            }
        }
        val without = (WORDS.map { MainText.Words(it) } + MainText.Dashes).flatMap { main ->
            listOf(some, none, Second.Held(some)).map { valueBar(kind, main, it, now = null) }
        }
        return counting + spots + without + listOf(none, Second.Held(some)).map {
            valueBar(kind, text("142"), it, average = null)
        }
    }

    private fun zone(kind: ZoneKind, n: Int = 2, tenth: Int? = 6, word: String = "ZONE") =
        Second.Zone(n, ZONES.getValue(kind), kind, word, icon(kind), live = true, tenth = tenth)

    /** Every state of a value beside a zone, but for words in place of the value. */
    private fun zoneBars(kind: ZoneKind): List<FieldContent.Values> {
        val zone = zone(kind)
        val counting = MAINS.getValue(kind).map { values(kind, text(it), zone) }
        val zones = (1..ZONES.getValue(kind)).flatMap { n ->
            listOf(0, 9, null).map { values(kind, text("142"), zone(kind, n, it)) }
        }
        val polish = listOf(zone(kind, word = "STREFA"), zone, missing(zone), Second.Held(zone))
        return counting + zones + polish.map { values(kind, text("142"), it) } +
            values(kind, MainText.Dashes, zone)
    }

    private fun missing(zone: Second.Zone, zones: Boolean = true) =
        Second.Missing(zone.icon, zone = true, chip = zone.copy(n = 1, tenth = null), zones = zones)

    /** The same with words in place of the value. */
    private fun zoneWords(kind: ZoneKind): List<FieldContent.Values> {
        val zone = zone(kind)
        return WORDS.flatMap { words ->
            listOf(zone, missing(zone), Second.Held(zone)).map {
                values(kind, MainText.Words(words), it)
            }
        }
    }

    // How it is drawn.

    private fun styles(size: Int): List<FieldStyle> {
        val baseline = baselineStyle.copy(secondarySize = size, zoneBar = true)
        val looks = listOf(baseline, baseline.copy(mainSize = MainSize.SAME)) + Line.entries.map {
            baseline.copy(layout = Layout.HEADER, line = it)
        }
        return looks + looks.map { it.copy(mainBold = 3, secondBold = 3) } +
            looks.map { it.copy(averageBar = false) } + baseline.copy(over1000 = true)
    }

    private fun plan(
        key: String,
        content: FieldContent,
        style: FieldStyle,
        cardsOff: Boolean = false,
    ): FieldPlan = engine.plan(FieldSpec(engine.cell(key), content, style, FieldEnv(cardsOff)))

    /** Runs [body] for every cell, style, kind and the cards on and off, at Secondary [sizes]. */
    private fun everywhere(
        sizes: IntRange = -3..3,
        body: (at: String, key: String, style: FieldStyle, off: Boolean, kind: ZoneKind) -> Unit,
    ) {
        for (size in sizes) for (style in styles(size)) for (key in KEYS) {
            for (off in listOf(false, true)) for (kind in ZoneKind.entries) {
                val how = "${style.layout} ${style.line} $size ${style.mainSize} " +
                    "bold=${style.mainBold} average=${style.averageBar} " +
                    "over1000=${style.over1000} off=$off"
                body("$key $kind $how", key, style, off, kind)
            }
        }
    }

    /**
     * The bar is too narrow for a number in each of its parts: that of power at half width. In the
     * two half cells with a lower main it nearly is not, but for the room of a fourth digit.
     */
    private fun narrow(key: String, style: FieldStyle, kind: ZoneKind): Boolean =
        small(key, style, kind) && style.mainSize == MainSize.PER_FIELD &&
            (style.over1000 || !key.endsWith("L"))

    /** The one bar with the setting Over 1000 W: that of Power in Baseline at half width. */
    private fun small(key: String, style: FieldStyle, kind: ZoneKind): Boolean =
        style.layout == Layout.BASELINE && key in HALF && kind == ZoneKind.POWER

    // The rules.

    /**
     * The rule of the ticket: one box for every number, for none, for every zone and average. The
     * small bar of Power has another one over 1000 watts, that of a rider who often goes there.
     */
    @Test
    fun theBarOfAValueNeverChangesItsPlaceOrItsSize() = everywhere { at, key, style, off, kind ->
        fun box(of: FieldContent.Values, style: FieldStyle) =
            ZoneBars.box(plan(key, of, style, off))
        val seldom = small(key, style, kind) && !style.over1000
        val (sprints, others) = valueBars(kind)
            .partition { seldom && ((it.main as? MainText.Text)?.text?.length ?: 0) > 3 }
        val boxes = others.map { box(it, style) }
        assertNotNull("$at: no bar", boxes.first())
        assertEquals(at, 1, boxes.distinct().size)
        assertEquals(at, seldom, sprints.isNotEmpty())
        val often = style.copy(over1000 = true)
        for (sprint in sprints) assertEquals(at, box(sprint, often), box(sprint, style))
    }

    /**
     * Over 1000 W: Rarely gives the bar of Power in a small Baseline field the length of the bar of
     * heart rate, Often keeps the room of a fourth digit. No other field changes with it.
     */
    @Test
    fun over1000ChangesTheSmallBarOfPowerAlone() = everywhere { at, key, style, off, kind ->
        fun bar(kind: ZoneKind, often: Boolean): FieldPlan {
            val content = valueBar(kind, text("142"), average(kind, "136"))
            return plan(key, content, style.copy(over1000 = often), off)
        }
        val (rarely, often) = bar(kind, often = false) to bar(kind, often = true)
        if (!small(key, style, kind)) return@everywhere assertEquals(at, often.ops, rarely.ops)
        val (l, t, r, b) = checkNotNull(ZoneBars.box(rarely))
        val (left, top, right, bottom) = checkNotNull(ZoneBars.box(often))
        val heart = checkNotNull(ZoneBars.box(bar(ZoneKind.HR, often = false)))
        assertEquals(at, heart[0] to heart[2], l to r)
        // Where the rider is, the two fields are alike: the zone as wide, its number as large.
        val beside = bar(ZoneKind.HR, often = false)
        if (b - t == heart[3] - heart[1]) {
            val (power, rate) = listOf(rarely, beside).map { ZoneBars.parts(it)[1] }
            assertEquals(at, rate.r - rate.l, power.r - power.l, 1e-9)
            assertEquals(at, ZoneBars.number(beside)?.size, ZoneBars.number(rarely)?.size)
        }
        assertTrue("$at $right $r", r - right > 10)
        assertEquals(at, listOf(left, top, bottom), listOf(l, t, b))
        fun others(plan: FieldPlan) = plan.ops.filterNot { ZoneBars.role(it).isZone }
        assertEquals(at, others(often), others(rarely))
    }

    /**
     * The same in place of a zone's chip. Words in the main's place leave it there at full width
     * and in Header. In Baseline at half width they need its room: then it is there or it is not,
     * but never another one.
     */
    @Test
    fun theBarOfAZoneNeverChangesItsPlaceOrItsSize() = everywhere { at, key, style, off, kind ->
        val boxes = zoneBars(kind).map { ZoneBars.box(plan(key, it, style, off)) }
        assertNotNull("$at: no bar", boxes.first())
        assertEquals(at, 1, boxes.distinct().size)
        val besideWords = zoneWords(kind).map { ZoneBars.box(plan(key, it, style, off)) }
        val mayGo = style.layout == Layout.BASELINE && key in HALF
        for (box in besideWords) if (box != null || !mayGo) assertEquals(at, boxes.first(), box)
    }

    /**
     * Beside a value of any shape of the catalogue the bar has one place, which no number of the
     * value changes, and it is there wherever a chip has room. A main size that all fields share,
     * and cards that are off, leave a wide value no room for either.
     */
    @Test
    fun besideAValueOfAnyShapeTheBarHasOnePlace() {
        val units = listOf(UnitSystem.METRIC, UnitSystem.IMPERIAL).map { UnitPrefs(it, it) }
        val shapes = ValueTableGen.rows.filter { it.role != Role.SECOND_ONLY }
            .flatMap { def -> units.mapNotNull { WidestText.of(def, it) } }.toSet()
        assertTrue("$shapes", shapes.size > 10)
        for (size in listOf(-2, 0, 3)) everywhere(size..size) { at, key, style, off, kind ->
            if (kind != ZoneKind.HR || !style.averageBar) return@everywhere
            for (shape in shapes) {
                val numbers = shape.indices.map(shape::drop).filter { it.first() in "0-" }
                val boxes = numbers.map { number ->
                    val content = values(kind, text(number.replace('0', '8')), zone(kind))
                        .copy(widest = shape)
                    val bar = ZoneBars.box(plan(key, content, style, off))
                    val chip = content.copy(second = zone(kind, tenth = null))
                    val room = plan(key, chip, style.copy(zoneBar = false), off).fit.secondText
                    assertEquals("$at $number of $shape", room != null, bar != null)
                    bar
                }
                assertTrue("$at $shape: $boxes", boxes.filterNotNull().distinct().size <= 1)
            }
        }
    }

    /** The words that stand in the main's place are narrow enough for the bar at full width. */
    @Test
    fun theWordsOfEveryLanguageLeaveTheBarItsPlace() {
        val metrics = FieldFixtures.metrics()
        val size = EmptyLayout.wordsSize(FieldFixtures.layoutEnv())
        for (lang in LanguageTableGen.rows.map { it.id }) {
            val strings = StringTables.strings(lang)
            for (id in WORD_IDS) {
                val wide = metrics.text(Face.LABEL, size, strings[id]).advance
                assertTrue("$lang ${strings[id]}: $wide px", wide <= BarPlace.WORDS_W)
            }
        }
    }

    /** A chip with its tenth has room everywhere too, also with the longest word for a zone. */
    @Test
    fun aChipWithATenthIsNeverLost() = everywhere { at, key, style, off, kind ->
        for (word in listOf("ZONE", "STREFA")) {
            val chip = values(kind, text("142"), zone(kind, word = word))
            val plan = plan(key, chip, style.copy(zoneBar = false), off)
            val texts = plan.ops.filterIsInstance<DrawOp.Line>().map { it.text }
            assertTrue("$at $word", "$word 2.6" in texts)
        }
    }

    /**
     * Beside a wider main a chip gives up its tenth before its place: wherever the plain chip has
     * room there is one, with its tenth or as the plain one, at one size and in one place through
     * all tenths (KE-223).
     */
    @Test
    fun aChipGivesUpItsTenthBeforeItsPlace() {
        var gaveUp = 0
        everywhere { at, key, style, off, kind ->
            if (kind != ZoneKind.HR || !style.averageBar) return@everywhere
            val chips = style.copy(zoneBar = false)
            for (main in WIDE_MAINS) for (word in listOf("ZONE", "STREFA")) {
                fun of(tenth: Int?) = plan(
                    key, values(kind, text(main), zone(kind, tenth = tenth, word = word)), chips,
                    off,
                )
                val (plain, tenths) = of(null) to listOf(0, 6, 9).map(::of)
                val how = "$at $main $word"
                for ((plan, tenth) in tenths.zip(listOf(0, 6, 9))) {
                    val texts = plan.ops.filterIsInstance<DrawOp.Line>().map { it.text }
                    if (plain.fit.secondText == null) {
                        assertNull(how, plan.fit.secondText)
                    } else if (plan.fit.secondText == "$word 2") {
                        assertEquals(how, plain.ops, plan.ops)
                        gaveUp++
                    } else {
                        assertEquals(how, "$word 2.$tenth", plan.fit.secondText)
                        assertTrue(how, "$word 2.$tenth" in texts)
                    }
                }
                assertEquals(how, 1, tenths.map { it.fit.main to it.fit.second }.distinct().size)
            }
        }
        assertTrue("no chip gave up its tenth", gaveUp > 0)
    }

    /**
     * Words in the main's place keep the plain chip where the number has it, and leave a chip
     * wherever the plain one has room beside them: the tenth goes first there too (KE-223).
     */
    @Test
    fun besideWordsAChipGivesUpItsTenthToo() {
        var (asTheNumber, besideWordsAlone) = 0 to 0
        for (key in KEYS) for (main in WIDE_MAINS + "142") for (bold in listOf(0, 3)) {
            for (size in MainSize.entries) for (words in listOf("No", "No Lap", "No Sensor")) {
                val style = baselineStyle.copy(
                    zoneBar = false, mainSize = size, mainBold = bold, secondBold = bold,
                )
                val probe = NameProbe(main, "2.6")
                fun of(shown: MainText, tenth: Int?) = plan(
                    key,
                    values(ZoneKind.HR, shown, zone(ZoneKind.HR, tenth = tenth))
                        .copy(nameProbe = probe),
                    style,
                )
                val number = of(text(main), tenth = 6).fit.secondText
                val (chip, plain) = listOf(6, null).map { of(MainText.Words(words), it) }
                val at = "$key $main $bold $size $words"
                if (number == "ZONE 2") {
                    assertEquals(at, plain.ops, chip.ops)
                    if (plain.fit.secondText != null) asTheNumber++
                }
                assertEquals(at, plain.fit.secondText == null, chip.fit.secondText == null)
                if (number == "ZONE 2.6" && chip.fit.secondText == "ZONE 2") besideWordsAlone++
                val texts = chip.ops.filterIsInstance<DrawOp.Line>().map { it.text }
                assertTrue("$at $texts", chip.fit.secondText.let { it == null || it in texts })
            }
        }
        assertTrue("$asTheNumber, $besideWordsAlone", asTheNumber > 0 && besideWordsAlone > 0)
    }

    // Names with a tail (KE-223).

    /** The label face with letters that reach under their line, as a Q and an Ę do. */
    private object Tails : FieldMetrics by NarrowOne {
        override val id: String = "fake/tails"

        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val box = NarrowOne.text(face, sizePx, text)
            val tail = face == Face.LABEL && text.any { it in "QĘ" }
            return if (tail) box.copy(descent = 0.22 * sizePx) else box
        }
    }

    private val tails = FieldFixtures.engine(BoxRowsMetrics(Tails))

    private fun heart(name: String, main: String, average: String = "136") =
        valueBar(ZoneKind.HR, text(main), average(ZoneKind.HR, average))
            .copy(name = FieldName(name, emptyList()))

    private fun headers(): List<FieldStyle> = Line.entries.flatMap { line ->
        SecondaryFont.entries.flatMap { font ->
            (-3..3).flatMap { size ->
                (0..3).flatMap { main ->
                    listOf(0, 3).map { second ->
                        baselineStyle.copy(
                            layout = Layout.HEADER, line = line, zoneBar = true,
                            secondaryFont = font, secondarySize = size, mainBold = main,
                            secondBold = second,
                        )
                    }
                }
            }
        }
    }

    /**
     * The tail of a name takes room from the main over it, and under a second value that is too
     * much for the rider's size: the average gets smaller, and neither it nor the bar is lost.
     */
    @Test
    fun aNameWithATailCostsNoAverageAndNoBar() {
        var smaller = 0
        for (key in KEYS) for (style in headers()) for (name in listOf("TĘTNO", "HERZFREQUENZ")) {
            val spec = FieldSpec(tails.cell(key), heart(name, "142"), style, FieldEnv(false))
            val plan = tails.plan(spec)
            val at = "$key $name $style"
            assertEquals(at, "136", plan.fit.secondText)
            assertNotNull(at, ZoneBars.box(plan))
            if (plan.fit.stepDown > 0) smaller++
        }
        assertTrue("no average got smaller", smaller > 0)
    }

    /** The bar stands still while the pulse passes 10 and 100, whatever the name and the font. */
    @Test
    fun aNameWithATailMovesNoBar() {
        for (key in KEYS) for (style in headers()) {
            for (name in listOf("HR", "TĘTNO", "HERZFREQUENZ")) {
                val boxes = listOf("0", "8", "58", "111", "142", "188").map { main ->
                    val content = heart(name, main)
                    ZoneBars.box(
                        tails.plan(FieldSpec(tails.cell(key), content, style, FieldEnv(false))),
                    )
                }
                assertEquals("$key $name $style: $boxes", 1, boxes.distinct().size)
            }
        }
    }

    /** The ink of the name, line by line: the first lines of a plan. */
    private fun nameInk(plan: FieldPlan): List<Ink> {
        val lines = plan.fit.name.count { it == '\n' } + 1
        return plan.ops.filterIsInstance<DrawOp.Line>().take(lines).map { op ->
            val box = Tails.text(op.face, op.size, op.text)
            Ink(
                op.x - box.inkLeft, op.baseline - box.ascent, op.x + box.inkRight,
                op.baseline + box.descent,
            )
        }
    }

    private fun Ink.isUnder(bar: List<Double>): Boolean =
        l < bar[2] && r > bar[0] && t < bar[3] && b > bar[1]

    /**
     * A letter that reaches down ends over the bar under it: in Heart rate, in a Blend and in a
     * card of a Trio, where the bar is as high as the second value of the cards beside it (KE-224).
     */
    @Test
    fun noBarCoversTheTailOfAName() {
        var lower = 0
        for (key in KEYS) for (style in headers()) for (name in listOf("TĘTNO", "HERZFREQUENZ")) {
            val zone = values(ZoneKind.HR, text("142"), zone(ZoneKind.HR))
                .copy(name = FieldName(name, emptyList()))
            val contents = listOf(heart(name, "142"), zone) + if (key in HALF) emptyList() else {
                listOf(FieldContent.Cards(listOf(zone, zone, zone)))
            }
            for (content in contents) {
                val spec = FieldSpec(tails.cell(key), content, style, FieldEnv(false))
                val plan = tails.plan(spec).let { it.cards.firstOrNull()?.plan ?: it }
                // Without room for it the zone of a Blend is dropped, as a chip is.
                val bar = ZoneBars.box(plan) ?: continue
                val at = "$key $name $style $content"
                // A bar as low as its number allows has nothing to give.
                val high = bar[3] - bar[1]
                assertTrue("$at: $high", high == 14.0 || nameInk(plan).none { it.isUnder(bar) })
                assertTrue("$at: $high", high >= 14)
                val plain = engine.plan(spec.copy(cell = engine.cell(key)))
                    .let { it.cards.firstOrNull()?.plan ?: it }
                val whole = checkNotNull(ZoneBars.box(plain))
                if (high < whole[3] - whole[1]) lower++
            }
        }
        assertTrue("no bar gave way", lower > 0)
    }

    /**
     * Baseline with Wrap: the second line of a long name is over the bar too. The bar gives way,
     * stays there and has its number wherever that of a short name has (KE-224).
     */
    @Test
    fun noBarCoversTheSecondLineOfAName() {
        var moved = 0
        for (key in HALF) for (size in -3..3) for (bold in listOf(0, 3)) {
            for (same in MainSize.entries) for (average in listOf(true, false)) {
                val style = baselineStyle.copy(
                    longNames = LongNames.WRAP, zoneBar = true, secondarySize = size,
                    mainSize = same, mainBold = bold, secondBold = bold, averageBar = average,
                )
                for (bell in listOf(null, TapIcon(TapMark.BELL, TapIconColour.TEXT))) {
                    fun plan(name: String, main: String = "142") = tails.plan(
                        FieldSpec(
                            tails.cell(key), heart(name, main), style, FieldEnv(false),
                            tapIcon = bell,
                        ),
                    )
                    val short = plan("HR")
                    val long = plan("FREQUENZA CARDIACA")
                    val at = "$key $style $bell"
                    assertEquals(at, 1, long.fit.name.count { it == '\n' })
                    val (bar, usual) = listOf(long, short).map { ZoneBars.box(it) }
                    if (usual == null) {
                        assertNull(at, bar)
                        continue
                    }
                    assertNotNull(at, bar)
                    val high = bar!![3] - bar[1]
                    val least = minOf(14.0, usual[3] - usual[1])
                    assertTrue(at, high >= least)
                    assertTrue(at, high == least || nameInk(long).none { it.isUnder(bar) })
                    assertEquals(at, ZoneBars.number(short) != null, ZoneBars.number(long) != null)
                    for (main in listOf("88", "0")) {
                        val other = plan("FREQUENZA CARDIACA", main)
                        assertEquals(at, bar, ZoneBars.box(other))
                    }
                    if (bar != usual) moved++
                }
            }
        }
        assertTrue("no bar gave way", moved > 0)
    }

    private fun power(name: String, main: String) =
        valueBar(ZoneKind.POWER, text(main), average(ZoneKind.POWER, "198"))
            .copy(name = FieldName(name, emptyList()))

    private val wrapped = baselineStyle.copy(longNames = LongNames.WRAP, zoneBar = true)

    /**
     * A short second line stands at the right edge, beside the bar: that starts right under the end
     * of the line and keeps the most of its height. One that is over the bar has 3 px of air. Over
     * 1000 watts the bar only gets shorter, whatever line was over its end before.
     */
    @Test
    fun aSecondLineBesideTheBarTakesLittleOfIt() {
        var (beside, over) = 0 to 0
        for (key in HALF) for (size in -3..3) for (same in MainSize.entries) for (n in 5..13) {
            val style = wrapped.copy(secondarySize = size, mainSize = same)
            val name = "10S " + "POWERPOWERPOWER".take(n)
            fun of(name: String, main: String) = plan(key, power(name, main), style)
            fun box(plan: FieldPlan) = checkNotNull(ZoneBars.box(plan))
            val plan = of(name, "245")
            if ('\n' !in plan.fit.name) continue
            val at = "$key $size $same $name"
            val (l, t, r, b) = box(plan)
            val (left, top, right, bottom) = box(of(name, "1084"))
            assertEquals(at, listOf(l, t, b), listOf(left, top, bottom))
            assertTrue(at, right <= r)
            if (t <= box(of("HR", "245"))[1] || b - t <= 14) continue
            val line = plan.ops.filterIsInstance<DrawOp.Line>()[1]
            val ink = NarrowOne.text(line.face, line.size, line.text)
            val end = JsMath.ceil(line.baseline + ink.descent).toDouble()
            val gap = line.x - ink.inkLeft - r
            if (gap < 0) {
                over++
                assertTrue("$at: $t under $end", t <= end + 3)
            } else if (gap > 1) {
                beside++
                assertEquals(at, end, t, 0.0)
            }
        }
        assertTrue("$beside beside, $over over", beside > 0 && over > 0)
    }

    /** The bell takes room from the name, which wraps then: on one engine the bar follows it. */
    @Test
    fun theBarFollowsANameThatTheBellWraps() {
        var wraps = 0
        for (key in HALF) for (size in -3..3) {
            val content = power("3S POWER", "245")
            val style = wrapped.copy(secondarySize = size)
            val bell = TapIcon(TapMark.BELL, TapIconColour.TEXT)
            fun spec(of: FieldEngine, tapIcon: TapIcon?) =
                FieldSpec(of.cell(key), content, style, FieldEnv(false), tapIcon = tapIcon)
            val without = engine.plan(spec(engine, null))
            val with = engine.plan(spec(engine, bell))
            val new = FieldFixtures.engine(BoxRowsMetrics(NarrowOne))
            assertEquals("$key $size", new.plan(spec(new, bell)), with)
            assertEquals("$key $size", without, engine.plan(spec(engine, null)))
            if (ZoneBars.box(without) != ZoneBars.box(with)) wraps++
        }
        assertTrue("no bar moved for the bell", wraps > 0)
    }

    /** A Blend of the same two values has no bar to lose: its fit is its own, on one engine too. */
    @Test
    fun aPairWithoutABarIsFittedAsBefore() {
        for (key in KEYS) for (style in headers()) {
            val field = heart("TĘTNO", "142")
            fun plan(engine: FieldEngine, content: FieldContent) =
                engine.plan(FieldSpec(engine.cell(key), content, style, FieldEnv(false)))
            val alone = plan(FieldFixtures.engine(BoxRowsMetrics(Tails)), field.copy(bar = null))
            plan(tails, field)
            assertEquals("$key $style", alone, plan(tails, field.copy(bar = null)))
        }
    }

    /** At half width words have a chip or "--" beside them, as without the bar, or nothing. */
    @Test
    fun wordsAtHalfWidthHaveNoBarOfASecondSize() {
        val style = baselineStyle.copy(zoneBar = true)
        for (key in HALF) for (kind in ZoneKind.entries) for (words in WORDS) {
            val main = MainText.Words(words)
            for (second in listOf(zone(kind, tenth = null), missing(zone(kind)))) {
                val plan = plan(key, values(kind, main, second), style)
                val chip = plan(key, values(kind, main, second), style.copy(zoneBar = false))
                if (ZoneBars.box(plan) == null) assertEquals("$key $words", chip.ops, plan.ops)
            }
        }
    }

    /**
     * The parts of all zones are equally wide and equally far apart, inside the cell. In a narrow
     * bar the rider's own is wider, in every zone by as much, and the others are equal.
     */
    @Test
    fun everyPartButTheRidersIsAsWideAsTheOthers() = everywhere { at, key, style, off, kind ->
        val wider = (1..ZONES.getValue(kind)).map { zone ->
            val now = ZoneSpot(zone, 5)
            val content = valueBar(kind, text("142"), average(kind, "136"), now = now)
            val parts = ZoneBars.parts(plan(key, content, style, off)).map { it.r - it.l }
            val others = parts.filterIndexed { i, _ -> i != zone - 1 }
            for (part in others) assertEquals(at, others[0], part, 1e-9)
            parts[zone - 1] - others[0]
        }
        for (more in wider) assertEquals(at, wider[0], more, 1e-9)
        // A large second value leaves its bar room for a number in equal parts.
        if (small(key, style, kind) && !narrow(key, style, kind)) {
            assertTrue("$at $wider", wider[0] >= -1e-9)
        } else if (narrow(key, style, kind)) {
            assertTrue("$at $wider", wider[0] > if (style.secondarySize <= 0) 0.5 else -1e-9)
        } else {
            assertEquals(at, 0.0, wider[0], 1e-9)
        }
        for (content in listOf(valueBars(kind).first(), zoneBars(kind).first())) {
            val plan = plan(key, content, style, off)
            val parts = ZoneBars.parts(plan)
            assertEquals(at, ZONES.getValue(kind), parts.size)
            val least = parts.minOf { it.r - it.l }
            assertTrue("$at: a part of $least", least >= 4)
            val gaps = parts.zipWithNext { a, b -> b.l - a.r }
            for (gap in gaps) assertEquals(at, gaps.first(), gap, 1e-9)
            assertTrue(at, listOf(2.0, 3.0).any { abs(it - gaps.first()) < 1e-9 })
            assertTrue(at, parts.first().l >= 9 && parts.last().r <= plan.w - 9 + 1e-9)
        }
    }

    /**
     * Nothing comes closer than 3 px to the bar, or to the room of the line under it. At the
     * largest second value in Baseline the lowest full-width cells have no more room than that, and
     * a whole px may take a part of it.
     */
    @Test
    fun theBarKeepsClearOfEverythingElse() {
        val least = HashMap<Pair<Layout, Int>, Double>()
        everywhere { at, key, style, off, kind ->
            for (content in valueBars(kind) + zoneBars(kind) + zoneWords(kind)) {
                val plan = plan(key, content, style, off)
                val box = ZoneBars.box(plan) ?: continue
                val foot = if (content.bar != null && style.averageBar) 7 else 0
                val (l, t, r, b) = box
                val bar = Ink(l, t, r, b + foot)
                for (op in plan.ops) {
                    if (ZoneBars.role(op).isZone) continue
                    val gap = bar.gap(inkOf(op) ?: continue)
                    val tight = style.layout == Layout.BASELINE && style.secondarySize == 3
                    assertTrue("$at ${content.main} $gap to $op", gap >= if (tight) 2.5 else 3.0)
                    least.merge(style.layout to style.secondarySize, gap, ::minOf)
                }
            }
        }
        println("ZoneBarPlaceTest: the least px beside a bar $least")
    }

    /**
     * A value with its zones has every other part where the pair without them has it: the bar only
     * takes room that is free. The main is as large beside an average of one digit as beside one of
     * three, so that a long number never reaches the bar.
     */
    @Test
    fun theMainAndTheAverageStandAsWithoutTheBar() = everywhere { at, key, style, off, kind ->
        for (main in MAINS.getValue(kind).map(::text) + MainText.Words("No Sensor")) {
            val with = plan(key, valueBar(kind, main, average(kind, "136")), style, off)
            val without = plan(key, values(kind, main, average(kind, "136")), style, off)
            assertEquals(at, without.ops, with.ops.filterNot { ZoneBars.role(it).isZone })
            assertEquals(at, without.fit, with.fit)
            val short = plan(key, valueBar(kind, main, average(kind, "71")), style, off)
            assertEquals(at, without.fit.main, short.fit.main)
        }
    }

    /** An example that rides through the zones stands as the field does, and its bar as well. */
    @Test
    fun onTheWayTheBarKeepsItsPlace() = everywhere { at, key, style, off, kind ->
        for (main in MAINS.getValue(kind)) {
            val field = valueBar(kind, text(main), average(kind, "136"))
            val still = plan(key, field, style, off)
            for (through in listOf(0.0, 0.05, 0.5, 0.95, 1.0)) {
                val rides = field.copy(bar = field.bar?.copy(through = through))
                val moving = plan(key, rides, style, off)
                fun others(plan: FieldPlan) = plan.ops.filterNot { ZoneBars.role(it).isZone }
                assertEquals("$at $through", others(still), others(moving))
                assertEquals("$at $through", still.fit, moving.fit)
                assertEquals("$at $through", ZoneBars.box(still), ZoneBars.box(moving))
            }
        }
    }

    /** Beside a zone's bar the main is as large as beside the English chip, and stands there. */
    @Test
    fun theMainStandsAsBesideTheChipOfAZone() = everywhere { at, key, style, off, kind ->
        for (main in MAINS.getValue(kind).map(::text)) for (word in listOf("ZONE", "STREFA")) {
            val bar = plan(key, values(kind, main, zone(kind, word = word)), style, off)
            val chip = values(kind, main, zone(kind, tenth = null))
            val text = plan(key, chip, style.copy(zoneBar = false), off)
            fun others(plan: FieldPlan) = plan.ops.filterNot { ZoneBars.role(it).isZone }
            assertEquals("$at $main $word", others(text), others(bar))
            assertEquals("$word 2", bar.fit.secondText)
        }
    }

    /**
     * The number of the rider's zone is there in every cell, and as large in every zone. Power in
     * Baseline at half width has seven zones where heart rate has five: there the rider's zone is
     * wider for it, about as wide as one of heart rate, and the number as high as in any bar of
     * that height. So it is in a Blend with power zones.
     */
    @Test
    fun theNumberIsThereInEveryCell() = everywhere { at, key, style, off, kind ->
        val numbers = (1..ZONES.getValue(kind)).map {
            val content = valueBar(kind, text("142"), average(kind, "136"), now = ZoneSpot(it, 5))
            ZoneBars.number(plan(key, content, style, off))
        }
        val content = valueBar(kind, text("142"), average(kind, "136"))
        val (_, t, _, b) = checkNotNull(ZoneBars.box(plan(key, content, style, off)))
        // Over the largest second value the bar of the lowest full-width cells is under 14 px:
        // too low for a number, however wide it is.
        if (b - t < 14) return@everywhere assertEquals(at, 3, style.secondarySize)
        assertEquals(at, numbers.indices.map { "${it + 1}" }, numbers.map { it?.text })
        assertEquals(at, 1, numbers.map { it?.size to it?.baseline }.distinct().size)
        if (narrow(key, style, kind)) {
            val caps = checkNotNull(numbers[0]).size * FieldTokensGen.type.label.capsRatio
            val most = JsMath.round(0.74 * (b - t)).toDouble()
            // Beside a small second value the bar is so narrow that its number is lower too.
            assertTrue("$at: $caps of $most", caps >= 11 - 1e-9 && caps <= max(11.0, most) + 1e-9)
            if (style.secondarySize == 0) assertEquals("$at: as in any bar", most, caps, 1e-9)
        }
        assertNull(at, ZoneBars.number(plan(key, content, style.copy(zoneNumber = false), off)))
    }

    /**
     * A Blend with power zones at half width has the wider zone too, where equal ones leave no room
     * for its number: with its parts as far apart as in a longer bar. No zone of the rider is ever
     * narrower than the others.
     */
    @Test
    fun aBlendWithPowerZonesHasAWiderZoneAtHalfWidth() {
        val far = HashSet<String>()
        for (key in HALF) for (size in -3..3) for (n in 1..7) {
            val style = baselineStyle.copy(zoneBar = true, secondarySize = size)
            val content = values(ZoneKind.POWER, text("245"), zone(ZoneKind.POWER, n))
            val plan = plan(key, content, style)
            val parts = ZoneBars.parts(plan)
            val wide = parts.map { it.r - it.l }
            val more = wide[n - 1] - wide.filterIndexed { i, _ -> i != n - 1 }.max()
            assertTrue("$key $size $n $more", more >= -1e-9)
            if (more > 1 && parts[1].l - parts[0].r > 2.5) far += key
            assertEquals("$key $size", "$n", ZoneBars.number(plan)?.text)
        }
        assertTrue("$far", far.isNotEmpty())
    }

    /** The line up to the average takes its room from the bar, and is there with an average. */
    @Test
    fun theLineOfTheAverageHasRoomOfItsOwn() = everywhere(0..0) { at, key, style, off, kind ->
        val some = plan(key, valueBar(kind, text("142"), average(kind, "136")), style, off)
        val missing = Second.Missing(averageIcon(kind))
        val none = plan(key, valueBar(kind, text("142"), missing, average = null), style, off)
        assertNull(at, ZoneBars.average(none))
        val line = ZoneBars.average(some)
        if (!style.averageBar) {
            assertNull(at, line)
        } else {
            val (l, _, r, b) = checkNotNull(ZoneBars.box(some))
            assertEquals(at, listOf(l, b + 3, b + 7), listOf(line!!.l, line.t, line.b))
            assertTrue(at, line.r > l && line.r <= r)
        }
    }

    /** A rider without such zones has "--", in the bar's look as in the chip's. */
    @Test
    fun withoutZonesInTheProfileThereIsNoBar() = everywhere(0..0) { at, key, style, off, kind ->
        val content = values(kind, text("142"), missing(zone(kind), zones = false))
        val plan = plan(key, content, style, off)
        assertNull(at, ZoneBars.box(plan))
        assertEquals(at, plan(key, content, style.copy(zoneBar = false), off).ops, plan.ops)
        assertEquals("--", plan.fit.secondText)
    }

    /**
     * Header: the picture is cut under the bar where the field gets lower. In Baseline the bar
     * reaches below the top of the main digits, and the cut stays where it is without the bar.
     */
    @Test
    fun theHeaderBandHoldsTheBarInHeaderAlone() = everywhere { at, key, style, off, kind ->
        val pair = plan(key, values(kind, text("142"), average(kind, "136")), style, off)
        val value = plan(key, valueBar(kind, text("142"), average(kind, "136")), style, off)
        val zone = plan(key, values(kind, text("142"), zone(kind)), style, off)
        if (style.layout == Layout.BASELINE) {
            assertEquals(at, pair.headerBandPx, value.headerBandPx)
        } else {
            for (plan in listOf(value, zone)) {
                val zones = plan.ops.filterIsInstance<DrawOp.Box>().filter { it.role.isZone }
                if (plan.headerBandPx > 0) {
                    assertTrue(at, plan.headerBandPx >= zones.maxOf { it.b })
                }
            }
        }
    }

    /** The three cards of a row, one bar each: still, clear, and at the rider's own size. */
    @Test
    fun theBarsOfARowOfCardsKeepTheirPlaceToo() {
        for (key in KEYS - HALF.toSet()) for (size in -3..3) for (line in Line.entries) {
            val style = baselineStyle.copy(
                layout = Layout.HEADER, zoneBar = true, secondarySize = size, line = line,
            )
            for (kind in ZoneKind.entries) {
                val seen = (zoneBars(kind) + zoneWords(kind)).chunked(3).filter { it.size == 3 }
                    .flatMap { plan(key, FieldContent.Cards(it), style).cards }
                    .groupBy({ it.plan.w }, { ZoneBars.box(it.plan) })
                for ((w, boxes) in seen) {
                    assertEquals("$key $size $line $kind $w", 1, boxes.distinct().size)
                    assertNotNull("$key $size $line $kind $w", boxes.first())
                }
            }
        }
    }

    // The ink of an op, as far as the font of this test has one.

    private class Ink(val l: Double, val t: Double, val r: Double, val b: Double) {
        /** The px between the two, sideways or up and down, whichever is more. */
        fun gap(o: Ink): Double = max(max(o.l - r, l - o.r), max(o.t - b, t - o.b))
    }

    private fun inkOf(op: DrawOp): Ink? = when (op) {
        is DrawOp.Icon -> {
            val scale = op.box / ICON_UNITS
            val ink = checkNotNull(INK.of(op.id))
            Ink(
                l = op.x + ICON_INK_LEFT * scale,
                t = op.y + ink.top * scale,
                r = op.x + (INK.widthOf(op.id) ?: ICON_UNITS) * scale,
                b = op.y + ink.bottom * scale,
            )
        }
        is DrawOp.Glyph -> {
            val box = NarrowOne.text(op.face, op.size, op.ch.toString())
            val grow = op.stroke / 2
            Ink(
                op.x - box.inkLeft - grow, op.baseline - box.ascent - grow,
                op.x + box.inkRight + grow, op.baseline + box.descent + grow,
            )
        }
        is DrawOp.Line -> {
            val box = NarrowOne.text(op.face, op.size, op.text)
            Ink(
                op.x - box.inkLeft, op.baseline - box.ascent, op.x + box.inkRight,
                op.baseline + box.descent,
            )
        }
        is DrawOp.Box -> Ink(op.l, op.t, op.r, op.b)
        else -> null
    }

    /**
     * Characters as tall and as wide as the Karoo's own, and a 1 with less ink than the other
     * digits, as in every real face: what is placed by the ink of its digits would move here. A
     * "g" in a label reaches down, so the words of a cell stand higher than its number.
     */
    private object NarrowOne : FieldMetrics by FakeMetrics {
        override val id: String = "fake/narrow-one"

        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val em = if (face == Face.VALUE) 0.5 else 0.47
            val one = text.isNotEmpty() && text.all { it == '1' }
            return TextBox(
                advance = text.length * em * sizePx,
                inkLeft = (if (one) -0.1 else -0.03) * sizePx,
                inkRight = (text.length * em - if (one) 0.12 else 0.03) * sizePx,
                ascent = (if (face == Face.VALUE) 0.723 else 0.72) * sizePx,
                descent = (if (face == Face.LABEL && 'g' in text) 0.22 else 0.012) * sizePx,
            )
        }
    }

    private companion object {
        val KEYS = CellTableGen.all.map { it.key }
        val HALF = CellTableGen.all.filter { it.labelLines >= 2 }.map { it.key }
        val ZONES = mapOf(ZoneKind.HR to 5, ZoneKind.POWER to 7)
        val PROBES = mapOf(
            ZoneKind.HR to NameProbe("142", "136"), ZoneKind.POWER to NameProbe("245", "198"),
        )
        val WIDEST = mapOf(ZoneKind.HR to "000", ZoneKind.POWER to "0000")
        val MAINS = mapOf(
            ZoneKind.HR to listOf("0", "58", "111", "142", "188"),
            ZoneKind.POWER to listOf("0", "88", "111", "245", "1084", "1111", "2000"),
        )

        /** A lap time, a distance, a steep descent, a sprint. */
        val WIDE_MAINS = listOf("10:00", "100.0", "-10.0", "1084", "1:02:33")
        val WORDS = listOf("No Sensor", "Searching...")
        val WORD_IDS = listOf(
            StringIds.FIELD_NO_SENSOR, StringIds.FIELD_SEARCHING, StringIds.FIELD_NO_ROUTE,
            StringIds.FIELD_NO_GPS_SIGNAL, StringIds.FIELD_NO_LAPS_YET,
        )
        val INK = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        const val ICON_INK_LEFT = 4.0
    }
}
