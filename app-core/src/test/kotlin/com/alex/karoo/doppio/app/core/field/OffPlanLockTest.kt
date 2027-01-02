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
 * Every plan the engine makes today, to the last bit. [HeaderLookTest] and [BaselineLookTest]
 * round to a thousandth and leave out the header band; this lock does neither. A change that
 * must leave the look as it is, such as a new setting at its old value, keeps every hash here.
 *
 * Each cell of the table plans, over [SlashMetrics], with [FieldEngine.plan] and
 * [FieldEngine.safePlan]:
 *
 * - every House blend and the field app's lap pairs, as [HeaderLookTest] has them;
 * - a single, a "--" main, words with and without a live second value, a held and a missing
 *   second value, a chip of 7 zones, a second value with the compact slash and the unset tile;
 * - a wind dial and a gear ladder beside their pairs;
 *
 * in Baseline (Per field and Same for all, Shorten; Per field, Wrap) and Header (below and above
 * the name, Shorten and Wrap), at Secondary size −3, Default and +3, in both Secondary fonts,
 * with cards on and off. [FieldEngine.zoneChip]'s plans hash under [CHIPS].
 *
 * The text that is hashed prints the fields of [FieldPlan], [FitInfo] and each [DrawOp] that
 * exist now, one by one, each number as [Double.toString] gives it, so a field added later with
 * a default of 0 does not change it. A glyph's stroke, a line's turn and a box's cut and outline,
 * added since, are printed only when they are set. A failure names the cells that changed.
 */
class OffPlanLockTest {
    @Test
    fun everyPlanIsAsPinned() {
        val got = CellTableGen.all.associate { m ->
            val out = StringBuilder()
            plansOf(m.key).forEach { out.plan(it) }
            m.key to hash(out)
        } + (CHIPS to hash(StringBuilder().apply { chips().forEach { plan(it) } }))
        val changed = got.filter { (key, hash) -> PINNED[key] != hash }.keys
        val message = "Plans changed in $changed; the hashes now:\n" + listing(got)
        assertEquals(message, PINNED, got)
    }

    /** At Off no glyph has a stroke, not even -0.0. */
    @Test
    fun noGlyphIsStrokedAtOff() {
        val plans = CellTableGen.all.flatMap { plansOf(it.key) } + chips()
        val stroked = plans.flatMap { it.ops }.filterIsInstance<DrawOp.Glyph>()
            .filter { it.stroke.toRawBits() != 0L }
        assertEquals(emptyList<DrawOp.Glyph>(), stroked)
    }

    /** The lock would prove little if its cases missed a kind of op or a part of the fit. */
    @Test
    fun theCasesReachEveryPart() {
        val plans = CellTableGen.all.flatMap { plansOf(it.key) } + chips()
        val ops = plans.flatMap { it.ops }
        val glyphs = ops.filterIsInstance<DrawOp.Glyph>()
        val seen = mapOf(
            "a squeezed glyph" to glyphs.any { it.scaleY != 1.0 },
            "a second value in the narrow face" to glyphs.any { it.face == Face.LABEL },
            "a held or missing '--' in Header" to glyphs.any {
                it.ch == '-' && it.role == ColourRole.Secondary
            },
            "the compact slash" to ops.any { it is DrawOp.Poly },
            "a dot" to ops.any { it is DrawOp.Box && it.role == ColourRole.Text },
            "a chip of 7 zones" to ops.any {
                it is DrawOp.Box && (it.role as? ColourRole.ZoneFill)?.of == 7
            },
            "a chip's outline" to ops.any { it is DrawOp.Line && it.outline > 0 },
            "the wind dial" to ops.any { it is DrawOp.Arc },
            "the gear ladder" to ops.any { it is DrawOp.Box && it.role == ColourRole.DialTrack },
            "the unset tile" to ops.any { (it as? DrawOp.Icon)?.id == IconIds.DP_GLYPH },
            "words" to ops.any { it is DrawOp.Line && it.text == "No Sensor" },
            "a header band" to plans.any { it.headerBandPx > 0 },
            "no header band" to plans.any { it.headerBandPx == 0 },
            "Same for all" to plans.any { it.fit.sameSize != null },
            "a shortened second value" to plans.any { it.fit.step > 0 },
            "a name on two lines" to plans.any { '\n' in it.fit.name },
        )
        assertEquals(emptyList<String>(), seen.filterValues { !it }.keys.toList())
    }

    /**
     * Every plan of the cell [key], in one order, from an engine of its own: a cell's hash does
     * not hang on what the engine planned before it.
     */
    private fun plansOf(key: String): List<FieldPlan> {
        val engine = FieldFixtures.engine(SlashMetrics)
        val cell = engine.cell(key)
        return buildList {
            for (style in styles) for (env in envs) {
                val specs = contents.map { FieldSpec(cell, it, style, env) } +
                    extras.map { (content, extra) ->
                        FieldSpec(cell, content, style, env.copy(extra = extra))
                    }
                for (spec in specs) {
                    add(engine.plan(spec))
                    add(engine.safePlan(spec))
                }
            }
        }
    }

    private fun chips(): List<FieldPlan> {
        val engine = FieldFixtures.engine(SlashMetrics)
        return buildList {
            for (zone in listOf(zone5, zone7)) for (size in listOf(18, 25, 40)) {
                add(engine.zoneChip(zone, size))
            }
        }
    }

    private fun hash(text: StringBuilder): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toString().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(HASH)
    }

    private fun listing(got: Map<String, String>) =
        got.entries.joinToString("\n") { (k, v) -> "            \"$k\" to \"$v\"," }

    // The printer: every field by name, never a data class's toString.

    private fun StringBuilder.plan(plan: FieldPlan) {
        append("P ").n(plan.w).n(plan.h).n(plan.headerBandPx)
        fit(plan.fit)
        for (op in plan.ops) op(op)
        append('\n')
    }

    private fun StringBuilder.fit(f: FitInfo) {
        append("F ").n(f.main).n(f.second).s(f.secondText).n(f.step).n(f.stepDown).s(f.name)
            .d(f.nameSize).n(f.sameSize).b(f.cellExact).d(f.secondBaseline).d(f.labelTop)
            .d(f.iconY)
    }

    private fun StringBuilder.op(op: DrawOp) {
        when (op) {
            is DrawOp.Glyph -> {
                append("|G ").s(op.ch.toString()).d(op.x).d(op.baseline).d(op.size)
                    .role(op.role).d(op.scaleY).s(op.face.name)
                // Printed only when it is not 0, so every hash pinned before it still holds.
                if (op.stroke.toRawBits() != 0L) append("w ").d(op.stroke)
            }
            is DrawOp.Line -> {
                append("|L ").s(op.text).d(op.x).d(op.baseline).d(op.size)
                    .s(op.face.name).role(op.role).d(op.outline)
                if (op.turnDeg != 0.0) append("t ").d(op.turnDeg)
            }
            is DrawOp.Box -> {
                append("|B ").d(op.l).d(op.t).d(op.r).d(op.b).d(op.radius)
                    .role(op.role).d(op.alpha)
                if (op.upTo != null) append("u ").d(op.upTo)
            }
            is DrawOp.Poly -> append("|Y ").ds(op.pts).role(op.role)
            is DrawOp.Icon -> append("|I ").s(op.id.value).d(op.x).d(op.y).d(op.box)
                .role(op.role)
            is DrawOp.Arc -> append("|A ").d(op.cx).d(op.cy).d(op.r).d(op.startDeg)
                .d(op.sweepDeg).d(op.width).role(op.role)
            is DrawOp.Stroke -> append("|S ").ds(op.pts).d(op.width).role(op.role).b(op.round)
        }
    }

    private fun StringBuilder.role(role: ColourRole): StringBuilder = when (role) {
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
    private fun StringBuilder.d(x: Double?): StringBuilder = append(x?.toString() ?: "null")
        .append(' ')

    private fun StringBuilder.ds(xs: List<Double>): StringBuilder {
        n(xs.size)
        xs.forEach { d(it) }
        return this
    }

    private fun StringBuilder.n(x: Int?): StringBuilder = append(x?.toString() ?: "null")
        .append(' ')

    private fun StringBuilder.b(x: Boolean): StringBuilder = append(x).append(' ')

    /** A text with its length first, so no text can pass for two. */
    private fun StringBuilder.s(x: String?): StringBuilder =
        if (x == null) append("null ") else append(x.length).append(':').append(x).append(' ')

    private companion object {
        const val HASH = 16

        /** The key of [FieldEngine.zoneChip]'s plans, which no cell changes. */
        const val CHIPS = "chips"

        val envs = listOf(FieldEnv(cardsOff = false), FieldEnv(cardsOff = true))

        val styles: List<FieldStyle> = buildList {
            val baseline = FieldStyle(
                layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST, secondarySize = 0,
                line = Line.BELOW, longNames = LongNames.SHORTEN,
                mainSize = MainSize.PER_FIELD, zoneBar = false, dataIcons = true,
                lapAvgBar = false,
            )
            val header = baseline.copy(layout = Layout.HEADER)
            val looks = listOf(
                baseline,
                baseline.copy(mainSize = MainSize.SAME),
                baseline.copy(longNames = LongNames.WRAP),
            ) + LongNames.entries.flatMap { names ->
                Line.entries.map { header.copy(line = it, longNames = names) }
            }
            for (look in looks) for (step in listOf(-3, 0, 3)) for (font in SecondaryFont.entries) {
                add(look.copy(secondarySize = step, secondaryFont = font))
            }
        }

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
            pair(MainText.Words("No Sensor"), second = null),
            pair(live, Second.Held(text)),
            pair(live, Second.Held(zone5)),
            pair(live, Second.Missing(IconIds.AC_AVG_TIPS_SPEED)),
            pair(live, zone7),
            pair(MainText.Text("64", live = true), Second.Text("\u22129%/h", null, live = true)),
            FieldContent.Unset(
                FieldName("BLEND 1", emptyList()), IconIds.DP_GLYPH,
                "Open Doppio to configure it", "Open Doppio",
            ),
        )

        /** A wind dial and a gear ladder, each beside its own pair. */
        val extras: List<Pair<FieldContent, FieldExtra>> = listOf(
            FieldContent.Values(
                name = FieldName("WIND", emptyList()),
                icons = listOf(IconIds.WIND),
                main = MainText.Text("18", live = true),
                second = Second.Text("-2", IconIds.WIND, live = true),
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
         * The hashes by cell, and [CHIPS], pinned on the engine before Bold main value and Bold
         * second value. They change only with a change the look tests take too. Re-pinned by
         * KE-114: Header under Long names Wrap sets its second value on the right, as under
         * Shorten; every other style's plans are as before (checked with Wrap left out). 478x142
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
            "478x200" to "c00c4ccfdca58139",
            "478x190" to "dfa9b9019a2af8d7",
            "478x148" to "2591830677fac039",
            "238x148" to "48f22dbdef01e6e5",
            "238x126" to "a9a47912844b17d7",
            "238x126L" to "0d50c637c25ac851",
            "236x125" to "f3ad856bb2aa2695",
            "474x167" to "109f2a72f217cfd2",
            "474x125" to "45a2555b2ba1502d",
            "478x126" to "c70fe22332650931",
            "478x228" to "de3c147dccc24c5d",
            "478x216" to "4655530024ee3db5",
            "478x168" to "57df396c913cbcfa",
            "478x142" to "5541ad5d96f8f57b",
            "238x168" to "fc00ae53385a63e2",
            "238x142" to "dc41ba016241f97d",
            "238x142L" to "89c6fb6e78758f2d",
            "236x141" to "472ec0376435bbf8",
            "474x188" to "f5625d9eb4c15117",
            "474x141" to "500ae312e8eefcba",
            "chips" to "87238e550432369e",
        )
    }
}

/**
 * [FakeMetrics] with pixel rows for '/' and '1', so the compact slash has a shape: a stem a tenth
 * of the size thick, leaning right by a quarter px per px up. Over [FakeMetrics] alone the
 * slash's numbers are NaN, and every second value with a '/' is dropped.
 */
private object SlashMetrics : FieldMetrics by FakeMetrics {
    override val id: String = "fake/slash"

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> = when (ch) {
        '/' -> List(2 * sizePx) { y -> RowInk(y, STEM * sizePx, LEAN * (2 * sizePx - y)) }
        '1' -> List(2 * sizePx) { y -> RowInk(y, STEM * sizePx, sizePx / 2.0) }
        else -> FakeMetrics.glyphRows(face, sizePx, ch)
    }

    private const val STEM = 0.1
    private const val LEAN = 0.25
}
