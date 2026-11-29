/*
 * Adapted from FieldGallery.kt, the debug source set of karoo-mountaineer 0.2.3 and
 * karoo-betterintervals 0.10.4.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import android.content.Context
import android.graphics.Bitmap
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream

/**
 * DEBUG BUILDS ONLY (src/debug): the loop of the field gallery. It renders each case with the
 * caller's own code, in light and dark, and writes PNGs, so pictures of a field need no Karoo.
 *
 * Files in [run]'s `outDir`: `<case>-light.png`, `<case>-dark.png`, `<case>.json` when a shot of
 * the case has JSON, then `DONE` (text: the case count) or `FAILED` (text: the first line of the
 * error). The harness paints no background: what the PNG shows is what `render` drew.
 */
object GalleryHarness {

    /**
     * Empties [outDir], then calls [render] for every case of [cases] in light and then dark
     * (`night`). When both shots of a case carry JSON, the first (light) one is written. The
     * [context] is the caller's; the harness itself reads nothing from it.
     */
    fun run(
        context: Context,
        outDir: File,
        cases: List<String>,
        render: (case: String, night: Boolean) -> GalleryShot,
    ) {
        try {
            outDir.mkdirs()
            outDir.listFiles()?.forEach { it.delete() }
            for (case in cases) {
                var jsonWritten = false
                for (night in listOf(false, true)) {
                    val shot = render(case, night)
                    val mode = if (night) "dark" else "light"
                    FileOutputStream(File(outDir, "$case-$mode.png")).use {
                        shot.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    val json = shot.json
                    if (json != null && !jsonWritten) {
                        File(outDir, "$case.json").writeText(json)
                        jsonWritten = true
                    }
                }
            }
            File(outDir, "DONE").writeText("${cases.size}")
        } catch (e: Throwable) {
            Timber.e(e, "Gallery failed")
            outDir.mkdirs()
            File(outDir, "FAILED").writeText(e.toString().lineSequence().first())
        }
    }
}

/** One rendered case: the field as drawn, and its plan as JSON (or `null`). */
data class GalleryShot(val bitmap: Bitmap, val json: String?)
