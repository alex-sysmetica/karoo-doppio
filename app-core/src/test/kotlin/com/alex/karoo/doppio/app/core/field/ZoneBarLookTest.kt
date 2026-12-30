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
                    "${op.radius.r()} ${op.upTo?.r()} ${op.role}"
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

        /** The hashes by cell, pinned with KE-206; the three low full-width cells with KE-223. */
        val APPROVED: Map<String, String> = mapOf(
            "478x200" to "c7e307f6bce264be",
            "478x190" to "6d63bf8a574a7e04",
            "478x148" to "e14a0fcbeb22aafb",
            "238x148" to "81846170b7d7fb50",
            "238x126" to "3b0dd5daea2d5bf4",
            "238x126L" to "d7dd6967333d0d5d",
            "236x125" to "a22c57f83eeec2af",
            "474x167" to "cc46c4f5054a610f",
            "474x125" to "c0965fe0be465763",
            "478x126" to "6d052962cef8ed88",
            "478x228" to "9adc01f2a58d8398",
            "478x216" to "7d068c76702a3c78",
            "478x168" to "1c59cb9f070c590b",
            "478x142" to "02832906453b51eb",
            "238x168" to "562f947a843d3da1",
            "238x142" to "9995c36db9638bba",
            "238x142L" to "fe1d879649396083",
            "236x141" to "e991744a1b557a88",
            "474x188" to "d5332f16c5194259",
            "474x141" to "30934077a0c6f291",
        )
    }
}
