package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.IconInk
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.field.LegendInk
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import com.alex.karoo.doppio.app.field.IconPaths

/** The field app's probe of where Header's second icon stands, or a mark alone in its place. */
enum class SecondIconProbe { FIXED, MODIFIER }

/**
 * DEBUG ONLY, a probe: a toggle that draws the second value's icon as its mark alone, so the mark
 * can be aligned with the second value. The marks of the set at their size, centred on the
 * 38-unit box; two marks side by side, 3 apart.
 */
enum class ProbeMark(val label: String, val d: String, val ink: InkBox) {
        BAR(
            "average bar",
            "M13.5,15.5L10,19L13.5,22.5L13.5,20.5L24.5,20.5L24.5,22.5L28,19L24.5,15.5L24." +
            "5,17.5L13.5,17.5Z",
            InkBox(15.500, 22.500),
        ),
        MAX(
            "max triangle",
            "M19,15.5L13.5,22.5L24.5,22.5Z",
            InkBox(15.500, 22.500),
        ),
        MIN(
            "min triangle",
            "M13.5,15.5L19,22.5L24.5,15.5Z",
            InkBox(15.500, 22.500),
        ),
        BADGE(
            "lap badge",
            "M25.5,12.106L24.549,13.057L23.18,14.426C22.049,13.472,20.593,12.894,18.996,1" +
            "2.894C15.402,12.894,12.5,15.803,12.5,19.394C12.5,22.984,15.402,25.894,18.996" +
            ",25.894C21.566,25.894,23.895,24.38,24.937,22.031L25.285,21.248L22.441,21.248" +
            "L22.276,21.503C21.559,22.619,20.323,23.294,18.996,23.294C16.843,23.294,15.09" +
            "4,21.544,15.094,19.394C15.094,17.243,16.843,15.494,18.996,15.494C19.872,15.4" +
            "94,20.672,15.789,21.32,16.284L19.346,18.257L18.394,19.208L25.5,19.208L25.5,1" +
            "8.651L25.5,13.451Z",
            InkBox(12.106, 25.894),
        ),
        TARGET(
            "target bull's-eye",
            "M19,17.5C18.172,17.5,17.5,18.172,17.5,19C17.5,19.828,18.172,20.5,19,20.5C19." +
            "828,20.5,20.5,19.828,20.5,19C20.5,18.172,19.828,17.5,19,17.5ZM19,15.1C19.673" +
            ",15.1,20.347,15.274,20.95,15.622C22.157,16.319,22.9,17.607,22.9,19C22.9,20.3" +
            "93,22.157,21.681,20.95,22.377C20.347,22.726,19.673,22.9,19,22.9C18.327,22.9," +
            "17.653,22.726,17.05,22.377C15.843,21.681,15.1,20.393,15.1,19C15.1,17.607,15." +
            "843,16.319,17.05,15.622C17.653,15.274,18.327,15.1,19,15.1ZM19,12.5C15.41,12." +
            "5,12.5,15.41,12.5,19C12.5,22.59,15.41,25.5,19,25.5C22.59,25.5,25.5,22.59,25." +
            "5,19C25.5,15.41,22.59,12.5,19,12.5Z",
            InkBox(12.500, 25.500),
        ),
        LAST(
            "lap badge and check (last lap)",
            "M18.5,12.106L17.549,13.057L16.18,14.426C15.049,13.472,13.593,12.894,11.996,1" +
            "2.894C8.402,12.894,5.5,15.803,5.5,19.394C5.5,22.984,8.402,25.894,11.996,25.8" +
            "94C14.566,25.894,16.895,24.38,17.937,22.031L18.285,21.248L15.441,21.248L15.2" +
            "76,21.503C14.559,22.619,13.323,23.294,11.996,23.294C9.843,23.294,8.094,21.54" +
            "4,8.094,19.394C8.094,17.243,9.843,15.494,11.996,15.494C12.872,15.494,13.672," +
            "15.789,14.32,16.284L12.346,18.257L11.394,19.208L18.5,19.208L18.5,18.651L18.5" +
            ",13.451ZM30.794,15L25.681,19.447L23.338,17.104L21.5,18.943L25.557,23L32.5,16" +
            ".965Z",
            InkBox(12.106, 25.894),
        ),
        LAP_AVG(
            "lap badge and average bar",
            "M15,12.106L14.049,13.057L12.68,14.426C11.549,13.472,10.093,12.894,8.496,12.8" +
            "94C4.902,12.894,2,15.803,2,19.394C2,22.984,4.902,25.894,8.496,25.894C11.066," +
            "25.894,13.395,24.38,14.437,22.031L14.785,21.248L11.941,21.248L11.776,21.503C" +
            "11.059,22.619,9.823,23.294,8.496,23.294C6.343,23.294,4.594,21.544,4.594,19.3" +
            "94C4.594,17.243,6.343,15.494,8.496,15.494C9.372,15.494,10.172,15.789,10.82,1" +
            "6.284L8.846,18.257L7.894,19.208L15,19.208L15,18.651L15,13.451ZM21.5,15.5L18," +
            "19L21.5,22.5L21.5,20.5L32.5,20.5L32.5,22.5L36,19L32.5,15.5L32.5,17.5L21.5,17" +
            ".5Z",
            InkBox(12.106, 25.894),
        ),
        LAP_MAX(
            "lap badge and max triangle",
            "M18.5,12.106L17.549,13.057L16.18,14.426C15.049,13.472,13.593,12.894,11.996,1" +
            "2.894C8.402,12.894,5.5,15.803,5.5,19.394C5.5,22.984,8.402,25.894,11.996,25.8" +
            "94C14.566,25.894,16.895,24.38,17.937,22.031L18.285,21.248L15.441,21.248L15.2" +
            "76,21.503C14.559,22.619,13.323,23.294,11.996,23.294C9.843,23.294,8.094,21.54" +
            "4,8.094,19.394C8.094,17.243,9.843,15.494,11.996,15.494C12.872,15.494,13.672," +
            "15.789,14.32,16.284L12.346,18.257L11.394,19.208L18.5,19.208L18.5,18.651L18.5" +
            ",13.451ZM27,15.5L21.5,22.5L32.5,22.5Z",
            InkBox(12.106, 25.894),
        ),
        LAP_MIN(
            "lap badge and min triangle",
            "M18.5,12.106L17.549,13.057L16.18,14.426C15.049,13.472,13.593,12.894,11.996,1" +
            "2.894C8.402,12.894,5.5,15.803,5.5,19.394C5.5,22.984,8.402,25.894,11.996,25.8" +
            "94C14.566,25.894,16.895,24.38,17.937,22.031L18.285,21.248L15.441,21.248L15.2" +
            "76,21.503C14.559,22.619,13.323,23.294,11.996,23.294C9.843,23.294,8.094,21.54" +
            "4,8.094,19.394C8.094,17.243,9.843,15.494,11.996,15.494C12.872,15.494,13.672," +
            "15.789,14.32,16.284L12.346,18.257L11.394,19.208L18.5,19.208L18.5,18.651L18.5" +
            ",13.451ZM21.5,15.5L27,22.5L32.5,15.5Z",
            InkBox(12.106, 25.894),
        ),
    ;

    val id = IconId("probe_mark_" + name.lowercase())

    val path = IconPath(d, IconPaint.Fill(evenOdd = false), IconOrigin.OWN)

    companion object {
        /** The mark a second value's [icon] carries; `null` for a plain icon. */
        fun of(icon: IconId): ProbeMark? {
            val v = icon.value
            return when {
                v.startsWith("ac_avg_tips_") -> BAR
                v.startsWith("sp_") && "_max_" in v -> MAX
                v.startsWith("sp_") && "_min_" in v -> MIN
                v.startsWith("ls_past_check_") || v.startsWith("ls_last_") -> LAST
                v.startsWith("ls_badge_avg_") -> LAP_AVG
                v.startsWith("ls_badge_max_") || v.startsWith("ls_top_max_") -> LAP_MAX
                v.startsWith("ls_badge_min_") -> LAP_MIN
                v.startsWith("ls_badge_") || v == "ls_wkg_weight" || v == "ls_notch_timer" -> BADGE
                v.startsWith("wk_tgt_") -> TARGET
                else -> null
            }
        }

        private val byId = entries.associateBy { it.id }

        fun byId(id: IconId): ProbeMark? = byId[id]
    }
}

/**
 * DEBUG ONLY, a probe: the generated icon and ink tables with the marks drawn alone
 * ([ProbeMark]) added, and [marksOnly], a second value's icon as its mark alone. The standalone
 * last-lap icon tried on 2026-12-07 is dropped, with its toggle and all its settings: it was
 * tested, and the first version does not need it.
 */
object ProbeIcons {
    /** The generated icon table with the marks drawn alone. */
    val paths: IconPaths = object : IconPaths {
        override fun of(id: IconId): IconPath? = ProbeMark.byId(id)?.path ?: FieldIconPaths.of(id)
    }

    /** The ink of every drawing a field is painted with: both legends', then the plain icons'. */
    private val drawn: IconInk = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)

    /** [drawn] with the marks drawn alone: a mark is its own shape. */
    val ink: IconInk = object : IconInk {
        override fun of(id: IconId): InkBox? = ProbeMark.byId(id)?.ink ?: drawn.of(id)

        override fun shapeOf(id: IconId): InkBox? = ProbeMark.byId(id)?.ink ?: drawn.shapeOf(id)

        override fun widthOf(id: IconId): Double? = drawn.widthOf(id)
    }

    /** [content] with the second value's icon drawn as its mark alone ([ProbeMark]), or none. */
    fun marksOnly(content: FieldContent): FieldContent {
        if (content !is FieldContent.Values) return content
        fun mark(icon: IconId?) = icon?.let { ProbeMark.of(it)?.id }
        fun swap(second: Second): Second = when (second) {
            is Second.Text -> second.copy(icon = mark(second.icon))
            is Second.Zone -> second.copy(icon = mark(second.icon))
            is Second.Missing -> second.copy(icon = mark(second.icon))
            is Second.Held -> second.copy(last = swap(second.last))
        }
        return content.second?.let { content.copy(second = swap(it)) } ?: content
    }
}
