package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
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
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Baseline's look as the owner approved it on the tablet (2026-12-07: "all baseline pairs look
 * perfect right now, let's record this so we don't break it while working on header style").
 *
 * Every House blend and the field app's lap pairs, in every cell of the table, at Secondary size
 * −3, Default and +3, in both fonts and both main sizes, is planned under the rider's rules over
 * [FakeMetrics]. Each cell's plans, every op and the fit, hash to one value in [APPROVED]. A
 * change to Baseline fails here and names the cells it changed; after a change the owner
 * approved, copy the new hashes from the failure.
 */
class BaselineLookTest {
    @Test
    fun baselinePairsLookAsApproved() {
        val engine = FieldFixtures.engine(FakeMetrics)
        val got = CellTableGen.all.associate { m ->
            val cell = engine.cell(m.key)
            val digest = MessageDigest.getInstance("SHA-256")
            for (style in styles()) for (content in contents) {
                val plan = engine.plan(FieldSpec(cell, content, style, ENV))
                digest.update(line(plan).toByteArray())
            }
            m.key to digest.digest().joinToString("") { "%02x".format(it) }.take(HASH)
        }
        val changed = got.filter { (key, hash) -> APPROVED[key] != hash }.keys
        val message = "Baseline changed in $changed; the hashes now:\n" + listing(got)
        assertEquals(message, APPROVED, got)
    }

    /** A typical icon's ink starts as far in from the card's left edge as the name ends. */
    @Test
    fun theIconsInkStartsAsFarInAsTheNameEnds() {
        val engine = FieldFixtures.engine(FakeMetrics)
        val speed = contents.first()
        for (m in CellTableGen.all) {
            val plan = engine.plan(FieldSpec(engine.cell(m.key), speed, styles().first(), ENV))
            val first = plan.ops.filterIsInstance<DrawOp.Icon>().first()
            val inkLeft = first.x + FieldTokensGen.proposal.iconInkLeft * first.box / ICON_UNITS
            assertEquals(m.key, m.rightInset.toDouble(), inkLeft, EPS)
        }
    }

    private fun styles(): List<FieldStyle> = buildList {
        for (step in listOf(-3, 0, 3)) for (font in SecondaryFont.entries) {
            for (main in MainSize.entries) {
                add(
                    FieldStyle(
                        layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST,
                        secondarySize = step, side = Side.LEFT, line = Line.BELOW,
                        longNames = LongNames.SHORTEN, mainSize = main, zoneMeter = true,
                        dataIcons = true, markPlace = MarkPlace.PER_CATEGORY, lapAvgBar = false,
                        secondaryFont = font,
                    ),
                )
            }
        }
    }

    /** One plan as text: the fit and every op, numbers to a thousandth. */
    private fun line(plan: FieldPlan): String {
        fun Double.r() = String.format(Locale.ROOT, "%.3f", this)
        val ops = plan.ops.joinToString(";") { op ->
            when (op) {
                is DrawOp.Icon ->
                    "I ${op.id.value} ${op.x.r()} ${op.y.r()} ${op.box.r()} ${op.role}"
                is DrawOp.Glyph ->
                    "G ${op.ch} ${op.x.r()} ${op.baseline.r()} ${op.size.r()} ${op.role}"
                is DrawOp.Line -> "L ${op.text} ${op.x.r()} ${op.baseline.r()} ${op.size.r()}"
                else -> op.toString()
            }
        }
        return "${plan.w}x${plan.h} ${plan.fit} $ops\n"
    }

    private fun listing(got: Map<String, String>) =
        got.entries.joinToString("\n") { (k, v) -> "            \"$k\" to \"$v\"," }

    private companion object {
        const val HASH = 16
        const val EPS = 1e-9
        const val ICON_UNITS = 38.0
        val ENV = FieldEnv(cardsOff = false)

        /** SPEED / AVG SPEED first, then every House blend and the field app's lap pairs. */
        val contents: List<FieldContent> = run {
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
            pairs.map { (main, second) ->
                FieldAssembler.sample(Slot(1), FieldConfig(main = main, second = second), ctx)
            }.also { check((it.first() as FieldContent.Values).icons.first() == IconIds.SPEED) }
        }

        /** The approved hashes, by cell. */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "405af7e1f779e143",
            "478x190" to "2d69119c5f8e8244",
            "478x148" to "a7e91811ca284176",
            "238x148" to "5afb4b7bc4af2d70",
            "238x126" to "8fedf20da234febf",
            "238x126L" to "b47bd69382f2a47a",
            "236x125" to "096bff8d9404f942",
            "474x167" to "62d249d0e49cfcd9",
            "474x125" to "7606c305ba8bac1b",
            "478x228" to "b4ee076b6ded63ee",
            "478x216" to "9e329e0083f42791",
            "478x168" to "f40dec7678252ea9",
            "478x142" to "c16ceed252c8a360",
            "238x168" to "3a235e59e6b0faab",
            "238x142" to "f7b8bf0b2cbf40a0",
            "238x142L" to "964ef3c6fc3c9428",
            "236x141" to "90f12026f58720fa",
            "474x188" to "340985fce7db0e31",
            "474x141" to "7859ca81bbf38778",
        )
    }
}
