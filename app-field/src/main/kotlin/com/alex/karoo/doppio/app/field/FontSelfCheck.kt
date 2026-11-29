// STUB: owned by F1
package com.alex.karoo.doppio.app.field

/**
 * Says which face each role got, and how far the system family's advance of a probe string is
 * from the bundled Medium's. It feeds a debug screen and one ride-log line.
 *
 * The stub checks nothing: it reports stand-in faces, no face per role and no difference.
 */
object FontSelfCheck {
    @Suppress("UNUSED_PARAMETER")
    fun run(fonts: FontBook): FontReport = FontReport(standIn = true, emptyMap(), 0.0)
}

/**
 * What [FontSelfCheck.run] found. [faces]: each role or family, and the face it got.
 * [advanceDelta]: the probe string's advance on the system family minus on the bundled Medium,
 * in px. [line] is the text of the ride log's fonts line.
 */
data class FontReport(
    val standIn: Boolean,
    val faces: Map<String, String>,
    val advanceDelta: Double,
) {
    /** The stub's line is empty, and never throws. */
    fun line(): String = ""
}
