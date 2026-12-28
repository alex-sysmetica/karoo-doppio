package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.os.Build
import android.os.SystemClock
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.shell.record.FixtureFormat
import com.alex.karoo.doppio.app.shell.record.ScreenRecorder
import com.alex.karoo.doppio.app.ui.AndroidFieldProbe
import com.alex.karoo.doppio.app.ui.AppFonts
import com.alex.karoo.doppio.ui.android.AndroidTextMeasure
import java.io.File
import java.security.MessageDigest

/**
 * DEBUG BUILDS ONLY: records the screen fixtures from the code on this device. `ScreenRecorder`
 * builds every screen of the record plan in five languages with the app's own text measure and
 * field probe (the device's fonts, the field engine on `AndroidFieldMetrics`), and the files go
 * into [DIR] under the app's `files/lab/`, with `DONE` (counts and time) or `FAILED` (the stack
 * trace). `scripts/record-fixtures.sh` starts it and pulls the files.
 *
 * The recording pins what comes from the Android side (`RecordCtx`), so it reads nothing of this
 * device's settings but its fonts. Its head names the device, the fonts' SHA-256 and the notices.
 */
object RecordLab {
    /** The folder under `files/lab/`. */
    const val DIR = "record/screens"

    /** Records into [dir], which it empties first. Returns the text of `DONE` or `FAILED`. */
    fun run(context: Context, dir: File): String {
        dir.mkdirs()
        listOf(DONE, FAILED).forEach { File(dir, it).delete() }
        return try {
            val started = SystemClock.elapsedRealtime()
            val fonts = FontBook(context)
            val measure = AndroidTextMeasure(AppFonts(fonts))
            val engine = FieldEngine(
                tokens = FieldTokensGen,
                cells = CellTableGen,
                iconInk = IconInkGen,
                iconChoices = IconChoicesGen,
                headerIcons = HeaderIconsGen,
                baselineIcons = BaselineIconsGen,
                metrics = AndroidFieldMetrics(fonts, FieldIconPaths),
            )
            val probe = AndroidFieldProbe(engine)
            val notices = context.assets.open(NOTICES).bufferedReader().use { it.readText() }
            val head = FixtureFormat.head(device(), fontHashes(context), notices)
            val runs = ScreenRecorder({ measure }, { probe }, notices, head).record()
            val counts = FixtureFormat.write(dir, head, runs)
            val seconds = (SystemClock.elapsedRealtime() - started) / MS_PER_S
            val text = counts.joinToString("\n") {
                "${it.lang.value}: ${it.lines} lines, ${it.walks} walks"
            } + "\n${device()}\nin $seconds s"
            File(dir, DONE).writeText(text + "\n")
            "$DONE\n$text"
        } catch (e: Throwable) {
            // An Error too (out of memory on a busy emulator): the script waits for FAILED.
            val text = e.stackTraceToString()
            File(dir, FAILED).writeText(text)
            "$FAILED\n$text"
        }
    }

    /** The device the measurements come from: model, Android release, API level. */
    internal fun device(): String =
        "${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    /** The SHA-256 of each font file the measurements were made in, by its file name. */
    internal fun fontHashes(context: Context): Map<String, String> = FONTS.associate { name ->
        val id = context.resources.getIdentifier(name, "font", context.packageName)
        check(id != 0) { "no font $name" }
        val digest = MessageDigest.getInstance("SHA-256")
        context.resources.openRawResource(id).use { input ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        "$name.ttf" to digest.digest().joinToString("") { "%02x".format(it) }
    }

    private const val DONE = "DONE"
    private const val FAILED = "FAILED"
    private const val NOTICES = "notices.txt"
    private const val MS_PER_S = 1000
    private const val BUFFER = 8192

    /** The nine font files of the app, as `res/font` holds them. */
    private val FONTS = listOf(
        "plex_mono_medium",
        "plex_sans_condensed_bold",
        "plex_sans_condensed_medium",
        "plex_sans_condensed_regular",
        "plex_sans_condensed_semibold",
        "plex_sans_jp_medium",
        "plex_sans_jp_regular",
        "plex_sans_jp_semibold",
        "plex_sans_variable",
    )
}
