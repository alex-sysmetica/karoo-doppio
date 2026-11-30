package com.alex.karoo.doppio.app.field

import android.graphics.Typeface
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameChars
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import java.util.Locale

/**
 * Says which face each role got, and how far the system family's advance of a probe string is
 * from the bundled Medium's. It feeds a debug screen and one ride-log line.
 */
object FontSelfCheck {
    /** The size the probe string is measured at: a delta in px is also in hundredths of an em. */
    private const val PROBE_PX = 100f

    /** The probe string: every character an English field name draws. */
    private val probe: String get() = FieldNameChars.of(LangIds.EN)

    fun run(fonts: FontBook): FontReport {
        val system = fonts.systemCondensed
        val faces = linkedMapOf<String, String>()
        Face.entries.forEach { faces[it.name] = fonts.nameOf(it) }
        PlexFamily.entries.forEach { faces[it.name] = fonts.nameOf(it) }
        faces[FontBook.SYSTEM_CONDENSED] = if (system == null) "not found" else "found"
        return FontReport(
            standIn = fonts.standIn,
            faces = faces,
            advanceDelta = if (system == null) Double.NaN else advance(system) - medium(fonts),
        )
    }

    private fun medium(fonts: FontBook): Double =
        advance(fonts.plex(PlexFamily.CONDENSED, FieldTokensGen.type.label.weight))

    private fun advance(typeface: Typeface): Double =
        textPaint(typeface).apply { textSize = PROBE_PX }.advance(probe).toDouble()
}

/**
 * What [FontSelfCheck.run] found. [faces]: each role or family, and the face it got.
 * [advanceDelta]: the probe string's advance on the system family minus on the bundled Medium,
 * in px at 100 px; `NaN` where the system does not have that family. [line] is the text of the
 * ride log's fonts line.
 */
data class FontReport(
    val standIn: Boolean,
    val faces: Map<String, String>,
    val advanceDelta: Double,
) {
    /** One line, for example `standIn=false VALUE=[relative] … delta=-1.25px`. */
    fun line(): String = buildString {
        append("standIn=").append(standIn)
        faces.forEach { (role, face) -> append(" $role=[$face]") }
        append(" delta=").append(delta())
    }

    private fun delta(): String =
        if (advanceDelta.isNaN()) "none" else String.format(Locale.ROOT, "%.2fpx", advanceDelta)
}
