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
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Header's look as approved on the tablet and recorded as final: the second icon in its one place
 * per cell, the main icons' shapes centred on the name, the icons' ink at the right inset, the
 * second value on the right.
 *
 * Every House blend and the field app's lap pairs, in every cell of the table, at Secondary size
 * −3, Default and +3, in both fonts and both Secondary lines, is planned under the rider's rules
 * over [FakeMetrics]. Main size is Per field only: Header has no Same for all. Each cell's plans,
 * every op and the fit, hash to one value in [APPROVED]. A change to Header fails here and names
 * the cells it changed; after an approved change, copy the new hashes from the failure.
 * [BaselineLookTest] locks Baseline the same way.
 */
class HeaderLookTest {
    @Test
    fun headerPairsLookAsApproved() {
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
        val message = "Header changed in $changed; the hashes now:\n" + listing(got)
        assertEquals(message, APPROVED, got)
    }

    private fun styles(): List<FieldStyle> = buildList {
        for (step in listOf(-3, 0, 3)) for (font in SecondaryFont.entries) {
            for (line in Line.entries) {
                add(
                    FieldStyle(
                        layout = Layout.HEADER, iconOrder = IconOrder.MAIN_FIRST,
                        secondarySize = step, line = line,
                        longNames = LongNames.SHORTEN, mainSize = MainSize.PER_FIELD,
                        zoneMeter = true, dataIcons = true,
                        lapAvgBar = false, secondaryFont = font,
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
         * The approved hashes, by cell. Re-pinned with KE-105: one value looks alike in the three
         * Header presets, and the Baseline room is a tenth of the main. Re-pinned with KE-109 on
         * the same engine: Per field only, so Header has no Same for all here. No plan changed,
         * only the set of styles. 478x142 re-pinned by KE-144: its icons 1 px lower, where the
         * Karoo's own stand. Re-pinned by KE-145: cadence, W/KG and the legend marks are redrawn.
         * Re-pinned by KE-153: five house blends of two times have other texts, both in hours and
         * minutes. No rule of the look changed.
         * Re-pinned by KE-171: a name keeps 12 px from the icons, so the tight ones are smaller,
         * and Header's gaps follow.
         */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "7125108a6902b681",
            "478x190" to "33a8c0a2a4cf725a",
            "478x148" to "a4e26faa6362f9be",
            "238x148" to "7927783f876a2e14",
            "238x126" to "54e8b278216ac03a",
            "238x126L" to "cb9ac76e707623a1",
            "236x125" to "583717505486c428",
            "474x167" to "3acc7f2338c582ac",
            "474x125" to "695c8d5ce0b4be51",
            "478x228" to "7b54b4c21a017c2c",
            "478x216" to "af24a8a6504ce4be",
            "478x168" to "6c450873bdecccdb",
            "478x142" to "25e59db26e52e90c",
            "238x168" to "1c49ebf7643cdbe1",
            "238x142" to "03a667d6dcf3d3d1",
            "238x142L" to "57913f8695e6f077",
            "236x141" to "d1e77f1d69fcae94",
            "474x188" to "ba947a4c70b3d62b",
            "474x141" to "9daec474e93dbd4f",
        )
    }
}
