// STUB: owned by F2
package com.alex.karoo.doppio.app.debug

import android.content.Context
import java.io.File

/**
 * DEBUG BUILDS ONLY: the painter lab. It paints recorded display lists to PNG in both themes,
 * without an engine, and writes `DONE` or `FAILED` into its output folder.
 *
 * The stub paints nothing: it writes `FAILED` with the text `not built`.
 */
@Suppress("UNUSED_PARAMETER")
object PlanPaintLab {
    fun run(context: Context, outDir: File) {
        outDir.mkdirs()
        File(outDir, "FAILED").writeText("not built")
    }
}
