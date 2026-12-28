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
            "478x148" to "58c64c3333920f5a",
            "238x148" to "3d6d041e57564811",
            "238x126" to "719e86ba5604db25",
            "238x126L" to "eadfe7f324c14ba6",
            "236x125" to "49e617033117fc77",
            "474x167" to "aec85923f3910e08",
            "474x125" to "f670648777651392",
            "478x126" to "54416f0235625163",
            "478x228" to "0b6e7fcd16ca9a6a",
            "478x216" to "eed0101d17d1409f",
            "478x168" to "f78132d03d68c186",
            "478x142" to "5d92c41a8620e07e",
            "238x168" to "d21ae3b1d4959841",
            "238x142" to "5d01c2f307897a53",
            "238x142L" to "9d63d5aa6e87195b",
            "236x141" to "ebd8a29bb08cc7c0",
            "474x188" to "09ceafd97f5893a0",
            "474x141" to "57595cd47bb99bb8",
        )
    }
}
