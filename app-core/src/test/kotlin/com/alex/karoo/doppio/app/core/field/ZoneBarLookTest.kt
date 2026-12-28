package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.security.MessageDigest
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How a zone bar looks (KE-206), as [HeaderLookTest] and [BaselineLookTest] have it for the pairs:
 * one hash per cell, so that work on something else names the cells whose bar it moved.
 *
 * Heart rate and Power with their average, live and without a number, and a value beside a zone, a
 * missing one too, in both styles and on both lines of Header, at Secondary size −3, Default and
 * +3, with the bar's two settings on and off. After an approved change, copy the new hashes from
 * the failure.
 */
class ZoneBarLookTest {
    @Test
    fun theBarsLookAsApproved() {
        val engine = FieldFixtures.engine(BoxRowsMetrics())
        val got = CellTableGen.all.associate { m ->
            val cell = engine.cell(m.key)
            val digest = MessageDigest.getInstance("SHA-256")
            for (style in styles()) for (content in contents) {
                val plan = engine.plan(FieldSpec(cell, content, style, FieldEnv(cardsOff = false)))
                digest.update(line(plan).toByteArray())
            }
            m.key to digest.digest().joinToString("") { "%02x".format(it) }.take(HASH)
        }
        val changed = got.filter { (key, hash) -> APPROVED[key] != hash }.keys
        val listing = got.entries.joinToString("\n") { (k, v) -> "            \"$k\" to \"$v\"," }
        assertEquals("Bars changed in $changed; the hashes now:\n$listing", APPROVED, got)
    }

    private fun styles(): List<FieldStyle> = buildList {
        for (size in listOf(-3, 0, 3)) for (on in listOf(true, false)) {
            val style = baselineStyle.copy(
                secondarySize = size, zoneBar = true, zoneNumber = on, averageBar = on,
            )
            add(style)
            Line.entries.forEach { add(style.copy(layout = Layout.HEADER, line = it)) }
        }
    }

    /** The bar's ops alone, numbers to a thousandth. */
    private fun line(plan: FieldPlan): String {
        fun Double.r() = String.format(Locale.ROOT, "%.3f", this)
        return ZoneBars.ops(plan).joinToString(";", postfix = "\n") { op ->
            when (op) {
                is DrawOp.Box -> "B ${op.l.r()} ${op.t.r()} ${op.r.r()} ${op.b.r()} " +
                    "${op.radius.r()} ${op.upTo?.r()} ${op.line.r()} ${op.role}"
                is DrawOp.Line -> "L ${op.text} ${op.x.r()} ${op.baseline.r()} ${op.size.r()}"
                else -> op.toString()
            }
        }
    }

    private companion object {
        const val HASH = 16

        private fun values(kind: ZoneKind, main: MainText, second: Second, bar: ZoneBar? = null) =
            FieldContent.Values(
                name = FieldName(if (kind == ZoneKind.HR) "HR" else "3S POWER", listOf("3S PWR")),
                icons = listOf(if (kind == ZoneKind.HR) IconIds.HR_HEART else IconIds.BOLT),
                main = main,
                second = second,
                nameProbe = NameProbe("142", "136"),
                widest = if (kind == ZoneKind.HR) "000" else "0000",
                bar = bar,
            )

        val contents: List<FieldContent> = ZoneKind.entries.flatMap { kind ->
            val of = if (kind == ZoneKind.HR) 5 else 7
            val live = MainText.Text("142", live = true)
            val average = Second.Text("136", IconIds.AC_AVG_TIPS_HEART, live = true)
            val bar = ZoneBar(kind, of, ZoneSpot(3, 6), ZoneSpot(2, 4))
            val zone = Second.Zone(3, of, kind, "ZONE", IconIds.HR_HEART, live = true, tenth = 6)
            listOf(
                values(kind, live, average, bar),
                values(kind, MainText.Words("No Sensor"), average, bar.copy(now = null)),
                values(kind, live, zone),
                values(kind, live, Second.Missing(zone.icon, zone = true, chip = zone)),
            )
        }

        /** The hashes by cell, pinned with KE-206. */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "14f2167b7e047886",
            "478x190" to "2da37a875b361b74",
            "478x148" to "166c797147c97f5d",
            "238x148" to "782d50fdf5bd9fd0",
            "238x126" to "21f42539bef091f2",
            "238x126L" to "14ca8f84eae1035d",
            "236x125" to "1129f8ab105d1ed1",
            "474x167" to "1954bbacc3a4a09e",
            "474x125" to "a460effb5d0899cc",
            "478x126" to "2e9cbb8c9c4253db",
            "478x228" to "0b6e7fcd16ca9a6a",
            "478x216" to "eed0101d17d1409f",
            "478x168" to "50e51c0cbedac79d",
            "478x142" to "212633c0b21e2688",
            "238x168" to "f3bd2ec8472fef19",
            "238x142" to "5f552eebbd67a0e1",
            "238x142L" to "bc094a18724f6201",
            "236x141" to "25940d102a1cc351",
            "474x188" to "19c0d0a46f59f9fb",
            "474x141" to "32db6f890c13ce15",
        )
    }
}
