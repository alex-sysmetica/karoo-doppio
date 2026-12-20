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
 * Baseline's look as approved on the tablet, with every pair right, recorded so that work on
 * Header's style does not break it.
 *
 * Every House blend and the field app's lap pairs, in every cell of the table, at Secondary size
 * −3, Default and +3, in both fonts and both main sizes, is planned under the rider's rules over
 * [FakeMetrics]. Each cell's plans, every op and the fit, hash to one value in [APPROVED]. A
 * change to Baseline fails here and names the cells it changed; after an approved change, copy
 * the new hashes from the failure.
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
                        secondarySize = step, line = Line.BELOW,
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

        /**
         * The approved hashes, by cell. Re-pinned with KE-105: the Baseline room a tenth of the
         * main, 8 px at least, and Header alike in its three presets. 478x142 re-pinned by KE-144:
         * its icons 1 px lower, where the Karoo's own stand. Re-pinned by KE-145: two icons side
         * by side stand 3 px apart, W/KG is redrawn, and Baseline draws its own legend icons,
         * 2 px lower in the cells with one header line.
         */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "c3877d3fc7da8813",
            "478x190" to "a08d4fea247c38c0",
            "478x148" to "5598625949d3d058",
            "238x148" to "95893b0fa6bf3265",
            "238x126" to "28c016a9d6c65d4a",
            "238x126L" to "9f951c3c36f620ce",
            "236x125" to "ba931f9262d2e8fa",
            "474x167" to "3bbb3c19ed26e10d",
            "474x125" to "e3740642850189d8",
            "478x228" to "89211f2c2b353bb7",
            "478x216" to "e364d092d6e83e05",
            "478x168" to "2df202865dd7f6e7",
            "478x142" to "64e27abcd998d89a",
            "238x168" to "9bddb34d8d6bdbe5",
            "238x142" to "c4ed7e2fb65290cf",
            "238x142L" to "a1026cede319b6f3",
            "236x141" to "5f16ad8c70eebea2",
            "474x188" to "f28d1271edc62587",
            "474x141" to "23515ccf466dfd84",
        )
    }
}
