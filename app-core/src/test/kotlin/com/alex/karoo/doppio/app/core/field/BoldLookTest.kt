package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import java.security.MessageDigest
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Bold main value and Bold second value as picked on the Karoo: the dots, the colon and the
 * compact slash grow with the digits, Baseline keeps its gap between the advance boxes, the
 * outline is a share of the size with no cap, Header balances on the outlined ink, and Baseline's
 * main ends its outlined ink at the inset.
 *
 * Each cell of the table plans, with [FieldEngine.plan] and [FieldEngine.safePlan], at Bold main
 * value and Bold second value 0/3, 3/0 and 3/3:
 *
 * - every House blend and the field app's lap pairs, as [HeaderLookTest] has them;
 * - a single, a "--" main, words beside a second value, a held second value and a held chip, a
 *   missing second value, a chip of 7 zones, a second value with the compact slash and a long
 *   one without an icon, which fills its room;
 * - a wind dial and a gear ladder beside their pairs;
 *
 * in Baseline (Per field and Same for all, Shorten; Per field, Wrap) over [SlashMetrics], and in
 * Header (below and above the name, Shorten and Wrap) over [BoxRowsMetrics] on the same font, so
 * Header's measured gaps follow the outlined ink. Both at Secondary size −3, Default and +3, in
 * both Secondary fonts, with cards on and off. Each engine is new for each cell, so a cell's
 * hash does not hang on what was planned before it.
 *
 * The text that is hashed prints [FieldPlan], [FitInfo] and each [DrawOp] field by field, each
 * number as [Double.toString] gives it, a glyph's stroke always. A change to the bold look fails
 * here and names the cells it changed; after an approved change, copy the new hashes from the
 * failure. [OffPlanLockTest] keeps the plans at Off.
 */
class BoldLookTest {
    @Test
    fun theBoldLookIsAsPinned() {
        val got = runs.mapValues { it.value.hash }
        val changed = got.filter { (key, hash) -> PINNED[key] != hash }.keys
        val message = "The bold look changed in $changed; the hashes now:\n" + listing(got)
        assertEquals(message, PINNED, got)
    }

    /** In every cell and both layouts, the hash covers outlined glyphs of both values. */
    @Test
    fun everyCellOutlinesBothValuesInBothLayouts() {
        val want = Layout.entries.flatMap { layout ->
            listOf(ColourRole.Text, ColourRole.Secondary).map { outlined(layout, it) }
        }
        val missing = runs.flatMap { (key, run) ->
            want.filter { it !in run.reached }.map { "$key: $it" }
        }
        assertEquals(emptyList<String>(), missing)
    }

    /** The pin would prove little if its cases missed a part the outline reaches. */
    @Test
    fun theCasesReachEveryPart() {
        val reached = runs.values.flatMap { it.reached }.toSet()
        val missing = PARTS.filter { it !in reached }
        assertEquals(emptyList<String>(), missing)
    }

    private fun listing(got: Map<String, String>) =
        got.entries.joinToString("\n") { (k, v) -> "            \"$k\" to \"$v\"," }

    /** One cell's hash, and the parts its plans reach. */
    private class CellRun(val hash: String, val reached: Set<String>)

    private companion object {
        const val HASH = 16

        /** Every cell's run, planned once for all the tests here. */
        val runs: Map<String, CellRun> by lazy {
            CellTableGen.all.associate { it.key to run(it.key) }
        }

        /** Bold main value and Bold second value, by step. */
        val BOLDS = listOf(0 to 3, 3 to 0, 3 to 3)

        val envs = listOf(FieldEnv(cardsOff = false), FieldEnv(cardsOff = true))

        private val base = FieldStyle(
            layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST, secondarySize = 0,
            line = Line.BELOW, longNames = LongNames.SHORTEN,
            mainSize = MainSize.PER_FIELD, zoneBar = false, dataIcons = true,
            lapAvgBar = false,
        )

        val baselineLooks = listOf(
            base,
            base.copy(mainSize = MainSize.SAME),
            base.copy(longNames = LongNames.WRAP),
        )

        val headerLooks = LongNames.entries.flatMap { names ->
            Line.entries.map {
                base.copy(layout = Layout.HEADER, line = it, longNames = names)
            }
        }

        /** [looks] at every Secondary size and font, and every bold pair. */
        fun styles(looks: List<FieldStyle>): List<FieldStyle> = buildList {
            for (look in looks) for (step in listOf(-3, 0, 3)) for (font in SecondaryFont.entries) {
                for ((main, second) in BOLDS) {
                    add(
                        look.copy(
                            secondarySize = step, secondaryFont = font, mainBold = main,
                            secondBold = second,
                        ),
                    )
                }
            }
        }

        /**
         * Every plan of the cell [key] in one order, Baseline's then Header's, printed into one
         * hash, and the parts they reach.
         */
        fun run(key: String): CellRun {
            val out = StringBuilder()
            val reached = HashSet<String>()
            val engines = listOf(
                FieldFixtures.engine(SlashMetrics) to styles(baselineLooks),
                FieldFixtures.engine(BoxRowsMetrics(SlashMetrics)) to styles(headerLooks),
            )
            for ((engine, styles) in engines) {
                val cell = engine.cell(key)
                for (style in styles) for (env in envs) {
                    val specs = contents.map { FieldSpec(cell, it, style, env) } +
                        extras.map { (content, extra) ->
                            FieldSpec(cell, content, style, env.copy(extra = extra))
                        }
                    for (spec in specs) {
                        for (plan in listOf(engine.plan(spec), engine.safePlan(spec))) {
                            out.plan(plan)
                            reached += parts(style.layout, plan)
                        }
                    }
                }
            }
            return CellRun(hash(out), reached)
        }

        fun hash(text: StringBuilder): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(text.toString().toByteArray())
            return digest.joinToString("") { "%02x".format(it) }.take(HASH)
        }

        // The parts the cases must reach.

        fun outlined(layout: Layout, role: ColourRole) = "${layout.name}: an outlined $role glyph"

        /** The parts [plan] reaches, planned under a style of [layout]. */
        fun parts(layout: Layout, plan: FieldPlan): List<String> {
            val ops = plan.ops
            val glyphs = ops.filterIsInstance<DrawOp.Glyph>()
            val bold = glyphs.filter { it.stroke > 0.0 }
            fun outlined(role: ColourRole) = bold.any { it.role == role }
            fun plain(role: ColourRole) = glyphs.any { it.role == role && it.stroke == 0.0 }
            val mainBold = outlined(ColourRole.Text)
            val secondBold = outlined(ColourRole.Secondary)
            val slash = ops.any { it is DrawOp.Poly }
            val dot = ops.any { it is DrawOp.Box && it.role == ColourRole.Text }
            val dial = ops.any { it is DrawOp.Arc }
            val ladder = ops.any { it is DrawOp.Box && it.role == ColourRole.DialTrack }
            val seen = mapOf(
                outlined(layout, ColourRole.Text) to mainBold,
                outlined(layout, ColourRole.Secondary) to secondBold,
                "an outlined main beside a plain second value" to
                    (mainBold && plain(ColourRole.Secondary)),
                "an outlined second value beside a plain main" to
                    (secondBold && plain(ColourRole.Text)),
                "an outlined squeezed glyph" to bold.any { it.scaleY != 1.0 },
                "an outlined glyph in the narrow face" to bold.any { it.face == Face.LABEL },
                "an outlined '--' main" to bold.any { it.ch == '-' && it.role == ColourRole.Text },
                "${layout.name}: an outlined held or missing '--'" to bold.any {
                    it.ch == '-' && it.role == ColourRole.Secondary
                },
                "the compact slash beside an outlined second value" to (secondBold && slash),
                "a dot beside an outlined main" to (mainBold && dot),
                "a chip of 7 zones" to ops.any {
                    it is DrawOp.Box && (it.role as? ColourRole.ZoneFill)?.of == 7
                },
                "a chip's outline" to ops.any { it is DrawOp.Line && it.outline > 0 },
                "the wind dial beside an outlined value" to (bold.isNotEmpty() && dial),
                "the gear ladder beside an outlined value" to (bold.isNotEmpty() && ladder),
                "words" to ops.any { it is DrawOp.Line && it.text == "No Sensor" },
                "${layout.name}: a header band" to (plan.headerBandPx > 0),
                "no header band" to (plan.headerBandPx == 0),
                "Same for all" to (plan.fit.sameSize != null),
                "a shortened second value" to (plan.fit.step > 0),
                "a second value stepped down" to (plan.fit.stepDown > 0),
                "${layout.name}: a name on two lines" to ('\n' in plan.fit.name),
            )
            return seen.filterValues { it }.keys.toList()
        }

        val PARTS: List<String> = Layout.entries.flatMap { layout ->
            listOf(
                outlined(layout, ColourRole.Text),
                outlined(layout, ColourRole.Secondary),
                "${layout.name}: a header band",
                "${layout.name}: a name on two lines",
            )
        } + listOf(
            "an outlined main beside a plain second value",
            "an outlined second value beside a plain main",
            "an outlined squeezed glyph",
            "an outlined glyph in the narrow face",
            "an outlined '--' main",
            "HEADER: an outlined held or missing '--'",
            "the compact slash beside an outlined second value",
            "a dot beside an outlined main",
            "a chip of 7 zones",
            "a chip's outline",
            "the wind dial beside an outlined value",
            "the gear ladder beside an outlined value",
            "words",
            "no header band",
            "Same for all",
            "a shortened second value",
            "a second value stepped down",
        )

        // The printer: every field by name, never a data class's toString.

        fun StringBuilder.plan(plan: FieldPlan) {
            append("P ").n(plan.w).n(plan.h).n(plan.headerBandPx)
            fit(plan.fit)
            for (op in plan.ops) op(op)
            append('\n')
        }

        fun StringBuilder.fit(f: FitInfo) {
            append("F ").n(f.main).n(f.second).s(f.secondText).n(f.step).n(f.stepDown).s(f.name)
                .d(f.nameSize).n(f.sameSize).b(f.cellExact).d(f.secondBaseline).d(f.labelTop)
                .d(f.iconY)
        }

        fun StringBuilder.op(op: DrawOp) {
            when (op) {
                is DrawOp.Glyph -> append("|G ").s(op.ch.toString()).d(op.x).d(op.baseline)
                    .d(op.size).role(op.role).d(op.scaleY).s(op.face.name).d(op.stroke)
                is DrawOp.Line -> {
                    append("|L ").s(op.text).d(op.x).d(op.baseline).d(op.size)
                        .s(op.face.name).role(op.role).d(op.outline)
                    // Printed only when it is not 0, so every hash pinned before it still holds.
                    if (op.turnDeg != 0.0) append("t ").d(op.turnDeg)
                }
                is DrawOp.Box -> append("|B ").d(op.l).d(op.t).d(op.r).d(op.b).d(op.radius)
                    .role(op.role).d(op.alpha)
                is DrawOp.Poly -> append("|Y ").ds(op.pts).role(op.role)
                is DrawOp.Icon -> append("|I ").s(op.id.value).d(op.x).d(op.y).d(op.box)
                    .role(op.role)
                is DrawOp.Arc -> append("|A ").d(op.cx).d(op.cy).d(op.r).d(op.startDeg)
                    .d(op.sweepDeg).d(op.width).role(op.role)
                is DrawOp.Stroke -> append("|S ").ds(op.pts).d(op.width).role(op.role)
                    .b(op.round)
            }
        }

        fun StringBuilder.role(role: ColourRole): StringBuilder = when (role) {
            ColourRole.Text -> s("Text")
            ColourRole.Name -> s("Name")
            ColourRole.MainIcon -> s("MainIcon")
            ColourRole.SingleIcon -> s("SingleIcon")
            ColourRole.IdleIcon -> s("IdleIcon")
            ColourRole.NameIcon -> s("NameIcon")
            is ColourRole.TapIcon -> s("TapIcon").s(role.colour.name)
            ColourRole.RecordDot -> s("RecordDot")
            ColourRole.Warning -> s("Warning")
            ColourRole.WarningInk -> s("WarningInk")
            ColourRole.Secondary -> s("Secondary")
            ColourRole.Cell -> s("Cell")
            ColourRole.CardEdge -> s("CardEdge")
            ColourRole.Sign -> s("Sign")
            ColourRole.SignRim -> s("SignRim")
            ColourRole.SignInk -> s("SignInk")
            ColourRole.PiecePage -> s("PiecePage")
            ColourRole.PieceField -> s("PieceField")
            ColourRole.DialTrack -> s("DialTrack")
            ColourRole.UnsetInk -> s("UnsetInk")
            is ColourRole.ZoneMain -> s("ZoneMain").n(role.n).n(role.of).s(role.kind.name)
            is ColourRole.ZoneFill -> s("ZoneFill").n(role.n).n(role.of).s(role.kind.name)
            is ColourRole.ZoneRim -> s("ZoneRim").n(role.n).n(role.of).s(role.kind.name)
            is ColourRole.ZoneInk -> s("ZoneInk").n(role.n).n(role.of).s(role.kind.name)
            is ColourRole.ZoneRest -> s("ZoneRest").n(role.n).n(role.of).s(role.kind.name)
            ColourRole.ZoneOff -> s("ZoneOff")
            ColourRole.ZoneAverage -> s("ZoneAverage")
            is ColourRole.Faded -> s("Faded").n(role.percent).role(role.role)
        }

        /** A number to the last bit: `Double.toString` reads back to the same double, −0.0 too. */
        fun StringBuilder.d(x: Double?): StringBuilder = append(x?.toString() ?: "null")
            .append(' ')

        fun StringBuilder.ds(xs: List<Double>): StringBuilder {
            n(xs.size)
            xs.forEach { d(it) }
            return this
        }

        fun StringBuilder.n(x: Int?): StringBuilder = append(x?.toString() ?: "null")
            .append(' ')

        fun StringBuilder.b(x: Boolean): StringBuilder = append(x).append(' ')

        /** A text with its length first, so no text can pass for two. */
        fun StringBuilder.s(x: String?): StringBuilder =
            if (x == null) append("null ") else append(x.length).append(':').append(x).append(' ')

        // The cases.

        private val name = FieldName("LAP AVG SPEED", listOf("LAP SPEED"))
        private val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
        private val zone5 = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)
        private val zone7 =
            Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true)

        private fun pair(main: MainText, second: Second?) = FieldContent.Values(
            name = name,
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        private val live = MainText.Text("27.8", live = true)

        /** The House blends and the lap pairs, then the cases they leave out. */
        val contents: List<FieldContent> = houseAndLap() + listOf(
            pair(live, second = null),
            pair(MainText.Dashes, text),
            pair(MainText.Words("No Sensor"), text),
            pair(live, Second.Held(text)),
            pair(live, Second.Held(zone5)),
            pair(live, Second.Missing(IconIds.AC_AVG_TIPS_SPEED)),
            pair(live, zone7),
            pair(MainText.Text("64", live = true), Second.Text("−9%/h", null, live = true)),
            pair(live, Second.Text("1234.5", null, live = true)),
        )

        /** A wind dial and a gear ladder, each beside its own pair. */
        val extras: List<Pair<FieldContent, FieldExtra>> = listOf(
            FieldContent.Values(
                name = FieldName("WIND", emptyList()),
                icons = listOf(IconIds.WIND),
                main = MainText.Text("18.5", live = true),
                second = Second.Text("-12.5", IconIds.WIND, live = true),
            ) to FieldExtra.WindDial(200.0),
            FieldContent.Values(
                name = FieldName("GEAR RATIO", emptyList()),
                icons = emptyList(),
                main = MainText.Text("2.94", live = true),
                second = Second.Text("17", icon = null, live = true),
            ) to FieldExtra.GearLadder(cogs = 12, current = 6, mainPx = 60),
        )

        /** As [HeaderLookTest] has them: SPEED / AVG SPEED first. */
        private fun houseAndLap(): List<FieldContent> {
            val catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)
            val ctx = AssembleCtx(
                units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC),
                zones = ZoneCounts(hr = 5, power = 7),
                names = StringTables.fieldNames(LangIds.EN),
                fieldStrings = StringTables.strings(LangIds.EN),
                catalogue = catalogue,
                app = AppSettings(language = null),
                clock24h = true,
                zone = ZoneOffset.UTC,
            )
            val mains = catalogue.inGroup(GroupIds.LAP, PickRole.MAIN)
            val seconds = catalogue.inGroup(GroupIds.LAP, PickRole.SECOND)
            fun kind(v: ValueDef) = v.tags.firstOrNull() ?: v.group
            val lap = mains.mapNotNull { main ->
                val same = seconds.filter { kind(it) == kind(main) && it.id != main.id }
                val after = same.firstOrNull { seconds.indexOf(it) > seconds.indexOf(main) }
                (after ?: same.firstOrNull())?.let { main.id to it.id }
            }
            val pairs: List<Pair<ValueId, ValueId?>> =
                HouseBlendTableGen.rows.map { it.main to it.second } + lap
            return pairs.map { (main, second) ->
                FieldAssembler.sample(Slot(1), FieldConfig(main = main, second = second), ctx)
            }.also { check((it.first() as FieldContent.Values).icons.first() == IconIds.SPEED) }
        }

        /**
         * [FakeMetrics] with pixel rows for '/' and '1', as [OffPlanLockTest] has it, so the
         * compact slash has a shape: a stem a tenth of the size thick, leaning right by a quarter
         * px per px up. Over [FakeMetrics] alone the slash's numbers are NaN, and every second
         * value with a '/' is dropped.
         */
        object SlashMetrics : FieldMetrics by FakeMetrics {
            override val id: String = "fake/slash"

            override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> = when (ch) {
                '/' -> List(2 * sizePx) { y ->
                    RowInk(y, STEM * sizePx, LEAN * (2 * sizePx - y))
                }
                '1' -> List(2 * sizePx) { y -> RowInk(y, STEM * sizePx, sizePx / 2.0) }
                else -> FakeMetrics.glyphRows(face, sizePx, ch)
            }

            private const val STEM = 0.1
            private const val LEAN = 0.25
        }

        /**
         * The hashes by cell, pinned on the look picked on the Karoo. They change only with a
         * change to that look or to the cases here. Re-pinned by KE-114: Header under Long names
         * Wrap sets its second value on the right; every other style is as before. 478x142
         * re-pinned by KE-144: its icons 1 px lower, where the Karoo's own stand. Re-pinned by
         * KE-145: two icons side by side stand 3 px apart, cadence, W/KG and Header's legend
         * marks are redrawn, and Baseline draws its own legend icons, 2 px lower in the cells with
         * one header line. Re-pinned by KE-153: five house blends of two times have other texts,
         * both in hours and minutes. No rule of the look changed.
         * Re-pinned by KE-171: a name keeps 12 px from the icons, so the tight ones are smaller,
         * and Header's gaps follow. 478x126 is new with KE-188.
         * Re-pinned by KE-207: in the lower full-width cells a second value with a "/" gets
         * smaller where it was dropped.
         * Re-pinned by KE-206 on the same engine, with a zone chip as Text draws it: its small bars
         * go, and the chip stays as it is here.
         * Then again, as Same for all measures its zone with a tenth in place of the bars: a main
         * is as large as before or larger, by up to 8 px at Secondary size +3.
         * Re-pinned by KE-240: nine more house blends. Without them every hash is as it was.
         */
        val PINNED: Map<String, String> = mapOf(
            "478x200" to "96f5ab1f23a7e2a8",
            "478x190" to "75862693b1e282de",
            "478x148" to "8b34183d5c8bd59c",
            "238x148" to "a34ba67c5f405f6f",
            "238x126" to "ea1307058e61ad25",
            "238x126L" to "b7e3be4899668f50",
            "236x125" to "e500bb022b035746",
            "474x167" to "61f6cd6a79901dec",
            "474x125" to "0230f0b5fbbd470d",
            "478x126" to "92568ec5d2ac6b71",
            "478x228" to "9e500a3956c92474",
            "478x216" to "297281890c36417e",
            "478x168" to "e43e622308c0fbbe",
            "478x142" to "e01a49813e86aa5e",
            "238x168" to "4dbbe7edeb22ba95",
            "238x142" to "978f0955a1481462",
            "238x142L" to "db38f122e88cec46",
            "236x141" to "d69faa02bc00a7ed",
            "474x188" to "7630e6872106c01c",
            "474x141" to "2069704f0bee2681",
        )
    }
}

