package com.alex.karoo.doppio.app.debug.fieldapp

import android.graphics.Bitmap
import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.IconChoice
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.model.IconId

/**
 * One pair of the preview, its [title] and each column's shot: today, then each variant that
 * draws something of its own; [icons]: its icons with a mark, whose settled marks it shows;
 * [group]: the section it stands in.
 */
class PreviewBlend(
    val title: String,
    val shots: List<Shot>,
    val icons: List<IconId>,
    val group: String,
)

/** One pair of the preview as the Icons page shows it: each column's label and 1:1 picture. */
class PreviewRow(
    val title: String,
    val cells: List<kotlin.Pair<String, Bitmap>>,
    val icons: List<IconId>,
    val group: String,
)

/**
 * DEBUG ONLY, a proof of concept ([HeaderLegend]): every value that draws a legend icon
 * ([GROUPS]), the second value under the name and above it, in today's Baseline and in Header
 * with each legend variant, in a small cell, at the top of the Icons page, as the engine places
 * them ([FieldPlanner.legendPreview]).
 * The engine still gives a legend icon a 38-unit square: its column stands in the room the
 * square leaves, between the icons and the text set on the right.
 */
object LegendPreview {
    /**
     * One example: its [pick], whether it is a house blend (`null`: not said), whether the lap
     * average bar is on (the lap average icon with the bar), and the lines it is shown in.
     */
    class Example(
        val pick: SlotPick,
        val house: Boolean?,
        val lapAvgBar: Boolean = false,
        val lines: List<Line> = Line.entries,
    )

    /** A section of the preview: its [title] and its examples, each under and above the name. */
    class Group(val title: String, val examples: List<Example>)

    /**
     * The preview's sections, in [HeaderLegend.GROUP_TITLES] order: every value that draws a
     * legend icon, as the second value, under the name and above it, after Speed (Heart rate
     * after a Speed value); a value with the lap average bar's choice twice, the bar off and on.
     * Each folds on the Icons page.
     */
    val GROUPS: List<Group> by lazy {
        val legends = HeaderLegend.IDS.toSet()
        val byGroup = LinkedHashMap<String, MutableList<Example>>()
        HeaderLegend.GROUP_TITLES.forEach { byGroup[it] = mutableListOf() }
        ValueTableGen.rows.forEach { value ->
            // The drawings the value can show, with the bar's state where a choice sets it.
            val drawings = (value.icons + listOfNotNull(value.secondIcon)).distinct()
                .flatMap { icon ->
                    when (val choice = IconChoicesGen.of(icon)) {
                        null -> listOf(icon to null)
                        is IconChoice.Marks ->
                            listOf(choice.perCategory, choice.top, choice.bottom).map { it to null }
                        is IconChoice.Bar -> listOf(choice.off to false, choice.on to true)
                    }
                }
                .filter { it.first in legends }
            drawings.groupBy { it.second }.forEach { (bar, shown) ->
                val drawing = shown.first().first
                val speed = IconFamilies.of(drawing) == IconFamily.SPEED
                val partner = if (speed) ValueIds.HEART_RATE else ValueIds.SPEED
                val pick = if (value.role == Role.MAIN_ONLY) {
                    SlotPick(value.id, partner)
                } else {
                    SlotPick(partner, value.id)
                }
                val title = HeaderLegend.groupTitle(drawing)
                byGroup.getOrPut(title) { mutableListOf() } +=
                    Example(pick, house = null, lapAvgBar = bar == true)
            }
        }
        byGroup.filterValues { it.isNotEmpty() }.map { (title, examples) -> Group(title, examples) }
    }

    /** The section of the other house blends with an icon still open. */
    const val OTHERS = "Other house blends"

    /** For now the preview shows [GROUPS] alone, the other house blends hidden. */
    const val FOCUS_ONLY = true

    /** The first column's label: the pair in today's Baseline, set against the POC's Header. */
    const val BASELINE = "Baseline today"

    /** The columns: today's icons, then each legend variant, with their labels. */
    val PROBES: List<kotlin.Pair<String, AvgBarProbe>> =
        listOf("Today" to AvgBarProbe.ABOVE) +
            HeaderLegend.Variant.entries.map { it.label to it.probe }

    /**
     * A legend column's label from the legend icons [ids] it draws: their variant's, Sun and
     * Speed's max and min saying bottom line; "mixed" where they differ; [fallback]
     * where none is a legend icon.
     */
    fun label(ids: List<IconId>, fallback: String): String {
        val used = ids.mapNotNull(HeaderLegend::of)
        if (used.isEmpty()) return fallback
        val variant = used.map { it.second }.distinct().singleOrNull()
            ?: return "Legend · mixed"
        return used.map { HeaderLegend.label(it.first, variant) }.distinct().singleOrNull()
            ?: variant.label
    }

    /** The smallest half-width cell of the Key Button Icons set [keyIcons] picks. */
    fun cell(keyIcons: Boolean): String = PageTable.sizes(keyIcons).last()
}
