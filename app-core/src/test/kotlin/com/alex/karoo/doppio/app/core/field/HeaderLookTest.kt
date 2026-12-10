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
 * Header's look as the owner approved it on the tablet (2026-12-08: "I'm pretty much happy where
 * we are right now. Let's record these final decisions"): the second icon in its one place per
 * cell, the main icons' shapes centred on the name, the icons' ink at the right inset, the
 * second value on the right.
 *
 * Every House blend and the field app's lap pairs, in every cell of the table, at Secondary size
 * −3, Default and +3, in both fonts and both Secondary lines, is planned under the rider's rules
 * over [FakeMetrics]. Main size is Per field only: Header has no Same for all. Each cell's plans,
 * every op and the fit, hash to one value in [APPROVED]. A change to Header fails here and names
 * the cells it changed; after a change the owner approved, copy the new hashes from the failure.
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
                        secondarySize = step, side = Side.RIGHT, line = line,
                        longNames = LongNames.SHORTEN, mainSize = MainSize.PER_FIELD,
                        zoneMeter = true, dataIcons = true, markPlace = MarkPlace.PER_CATEGORY,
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
         * The approved hashes, by cell. Re-pinned with KE-105 (owner, 2026-12-09): one value looks
         * alike in the three Header presets, and the Baseline room is a tenth of the main.
         * Re-pinned with KE-109 on the same engine: Per field only, so Header has no Same for
         * all here. No plan changed, only the set of styles.
         */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "f6c2b85e6c555c0e",
            "478x190" to "693c7bdceb81f234",
            "478x148" to "34c617a37a650456",
            "238x148" to "2798ef2c5332f955",
            "238x126" to "2978298767e1d44f",
            "238x126L" to "339796f3994fd495",
            "236x125" to "365ce2ec3917066e",
            "474x167" to "505f049deb800b71",
            "474x125" to "e033426030da5da7",
            "478x228" to "d690d9ac51304921",
            "478x216" to "6399aeebaf2f87c1",
            "478x168" to "ce2d87d5fb7fd6d2",
            "478x142" to "9439fae70417d21a",
            "238x168" to "4b7522884f6782a3",
            "238x142" to "dd94d38cd4fba8d9",
            "238x142L" to "75a9d375fd5be9d3",
            "236x141" to "749835df862f6113",
            "474x188" to "12a431e0f8168b15",
            "474x141" to "55c38c4ba33e1e6c",
        )
    }
}
