package com.alex.karoo.doppio.app.field

import android.graphics.Path
import androidx.core.graphics.PathParser

/**
 * DEBUG BUILDS ONLY (src/debug): the field app's own line glyphs, 24-unit SVG path data, as
 * paths. Only this module parses paths (module rule 7).
 */
object GlyphPaths {
    private val parsed = HashMap<String, Path>()

    /** [d] as a path, parsed once. Main thread only. */
    fun of(d: String): Path = parsed.getOrPut(d) { PathParser.createPathFromPathData(d) }
}
