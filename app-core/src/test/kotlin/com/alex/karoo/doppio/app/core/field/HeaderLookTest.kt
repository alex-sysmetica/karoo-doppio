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
                        zoneMeter = false, dataIcons = true,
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
                // As its toString was when the hashes were pinned: a field added since has none.
                is DrawOp.Box -> "Box(l=${op.l}, t=${op.t}, r=${op.r}, b=${op.b}, " +
                    "radius=${op.radius}, role=${op.role}, alpha=${op.alpha})"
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
         * and Header's gaps follow. 478x126 is new with KE-188.
         * Re-pinned by KE-207: in the lower full-width cells a second value with a "/" gets
         * smaller where it was dropped.
         * Re-pinned by KE-206 on the same engine, with a zone chip as Text draws it: its small bars
         * go, and the chip stays as it is here.
         */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "12aebc4c60c0068e",
            "478x190" to "44ca60373ab71c97",
            "478x148" to "2e59a2341c7a5f86",
            "238x148" to "87f0c799b3de3b0a",
            "238x126" to "92b150194dcf9c0c",
            "238x126L" to "46ffada7a44d6b93",
            "236x125" to "75432f15fbbb8288",
            "474x167" to "1183d91deecdf67b",
            "474x125" to "4badc93e185587d7",
            "478x126" to "b9ebe1e26a279d1c",
            "478x228" to "1d2e210ab30bb695",
            "478x216" to "e9376be322413e94",
            "478x168" to "29d487e13ce1e7f4",
            "478x142" to "9e6ed365c98ded66",
            "238x168" to "acebf0ff34140422",
            "238x142" to "a629483b4cc1a6f3",
            "238x142L" to "de60762d163155fa",
            "236x141" to "c1c2ee3500b63ea9",
            "474x188" to "a2613c23a5782b36",
            "474x141" to "549470e68e3562b5",
        )
    }
}
