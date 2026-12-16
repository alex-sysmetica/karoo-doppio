package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recorder on the JVM, with stand-ins for the device's measurements: every state, screen and
 * walk of [RecordPlan] records in English, every element has a word, and every walk ends where
 * it says. So a change that makes a walk stale or adds an element without a word fails here,
 * before anyone records on the emulator.
 *
 * With the system property `doppio.record.out` set (`-Pdoppio.recordTo=<folder>`), it writes a
 * whole recording with the stand-ins into that folder: for working on the harness only, never
 * a fixture to keep.
 */
class ScreenRecorderTest {
    @Test
    fun everyStateScreenAndWalkRecordsInEnglish() {
        val run = recorder().record(Lang("en"))
        val screens = run.lines.map { it.getValue("screen").toString().trim('"') }.toSet()
        assertEquals(ScreenId.entries.map { it.id }.toSet(), screens)
        assertEquals(RecordPlan.WALKS.size, run.walks.size)
        val ids = run.lines.map { it.getValue("id").toString() }
        assertEquals("a line id twice", ids.size, ids.toSet().size)
    }

    @Test
    fun aWholeRecordingIsWrittenWhereAsked() {
        val out = System.getProperty(OUT)?.takeIf { it.isNotBlank() } ?: return
        val runs = recorder().record()
        FixtureFormat.write(File(out), head, runs)
        assertTrue(File(out, FixtureFormat.WALK_FILE).isFile)
    }

    private val head = FixtureFormat.head(STAND_IN, emptyMap(), NOTICES)

    private fun recorder() = ScreenRecorder({ StandInMeasure }, { StandInProbe }, NOTICES, head)

    /** About as wide as Plex Sans: a fixed share of the size per character. */
    private object StandInMeasure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double =
            text.codePointCount(0, text.length) * style.sizePx * SHARE
    }

    private object StandInProbe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
            word.length * sizePx * SHARE + of * 2

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String =
            (listOf(name.full) + name.shorts).firstOrNull { it.length * sizePx * SHARE <= maxW }
                ?: name.shorts.lastOrNull() ?: name.full
    }

    private companion object {
        const val OUT = "doppio.record.out"
        const val STAND_IN = "stand-in (JVM)"
        const val SHARE = 0.55
        const val NOTICES = "Notices\n\nIBM Plex, SIL Open Font License 1.1."
    }
}
