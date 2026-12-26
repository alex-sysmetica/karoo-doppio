package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.util.Locale

/**
 * One line of an icon's caption on the Icons page: the [name] of a value that draws it, in
 * English, and [tag], "bar on" or "bar off" where the style's lap average bar decides it, else
 * empty. [inCatalogue]: a value of the catalogue draws it. `false` for an icon no value uses yet
 * and for the placeholder.
 */
data class IconUse(val name: String, val tag: String, val inCatalogue: Boolean)

/** The field that shows an icon: its values, and whether the style's lap average bar is on. */
data class IconExample(val pick: SlotPick, val lapAvgBar: Boolean) {
    /** The app's default style of [set]'s layout, with the lap average bar the icon needs. */
    fun style(set: IconSet): StyleSettings = StyleSettings(
        layout = set.layout,
        secondaryFont = Panel.startFont(set.layout),
        lapAvgBar = lapAvgBar,
        headerLapAvgBar = lapAvgBar,
    )
}

/**
 * The captions of one sub-page: for each icon of [set], the values that draw it, in the order of
 * [values], and a field that does ([example]). Both come from the drawing the engine's own rule
 * gives each value ([IconSet.place]). An auto-switch value draws the icons of its two sides, which
 * are there already. Immutable once built: any thread.
 */
class IconUses(
    private val set: IconSet,
    values: List<ValueDef> = ValueTableGen.rows.filterNot { it.auto },
    names: FieldNames = FieldNamesEn,
) {
    private val uses: Map<IconId, List<IconUse>>
    private val examples: Map<IconId, IconExample>

    init {
        // For each drawing, the values that draw it and whether with the bar off, on or both.
        val drawn = LinkedHashMap<IconId, LinkedHashMap<ValueDef, MutableSet<Boolean>>>()
        for (value in values) for (bar in listOf(false, true)) {
            for (drawing in drawings(value, bar)) {
                drawn.getOrPut(drawing) { LinkedHashMap() }
                    .getOrPut(value) { linkedSetOf() }.add(bar)
            }
        }
        val icons = IconFamilies.icons
        uses = icons.associateWith { icon ->
            drawn[set.drawing(icon)].orEmpty().map { (value, bars) ->
                val tag = when (bars.singleOrNull()) {
                    null -> ""
                    true -> BAR_ON
                    false -> BAR_OFF
                }
                IconUse(names.name(value.fieldName).full, tag, inCatalogue = true)
            }
        }
        examples = icons.mapNotNull { icon ->
            val (value, bars) = drawn[set.drawing(icon)]?.entries?.firstOrNull()
                ?: return@mapNotNull null
            val bar = bars.first()
            icon to IconExample(pick(icon, value, bar), bar)
        }.toMap() + (IconIds.DP_GLYPH to UNSET)
    }

    /** The drawings [value] shows in a field of the style, as a main and as a second value. */
    private fun drawings(value: ValueDef, bar: Boolean): Set<IconId> {
        val zone = value.sample is Sample.Zone
        val main = value.icons.map { set.place(it, bar) }
        val second = value.secondIcon?.let { set.place(it, bar, zone) }
        return when (value.role) {
            Role.MAIN_ONLY -> main
            Role.SECOND_ONLY -> listOfNotNull(second)
            Role.BOTH -> main + listOfNotNull(second)
        }.toSet()
    }

    /**
     * The field that shows [icon] on [value]: as its main value, with the value's name, where the
     * value's role and its main icon allow it, else as the second. Beside it stands SPEED, beside
     * an icon of the speed family HR.
     */
    private fun pick(icon: IconId, value: ValueDef, bar: Boolean): SlotPick {
        val speed = IconFamilies.of(icon) == IconFamily.SPEED
        val partner = if (speed) ValueIds.HEART_RATE else ValueIds.SPEED
        val main = value.role != Role.SECOND_ONLY &&
            value.icons.any { set.place(it, bar) == set.drawing(icon) }
        return if (main) SlotPick(value.id, partner) else SlotPick(partner, value.id)
    }

    /**
     * The caption of [icon], one line per value. The placeholder has its own words; an icon no
     * value uses yet is named by its choice id or its own id, "no value yet".
     */
    fun of(icon: IconId): List<IconUse> = when {
        icon == IconIds.DP_GLYPH -> listOf(IconUse(PLACEHOLDER, PLACEHOLDER_TAG, false))
        uses[icon].isNullOrEmpty() -> listOf(IconUse(words(icon), NO_VALUE, false))
        else -> uses.getValue(icon)
    }

    /** A field that draws [icon]; `null` where none does. */
    fun example(icon: IconId): IconExample? = examples[icon]

    /** [icon]'s caption as one line of plain text, for a spoken description. */
    fun text(icon: IconId): String =
        of(icon).joinToString("; ") { if (it.tag.isEmpty()) it.name else "${it.name}, ${it.tag}" }

    companion object {
        /** The choice ids of the icons no value uses yet: they name them. */
        val CHOICES: List<IconId> = listOf(
            IconIds.MIN_SPEED, IconIds.MIN_POWER, IconIds.MAX_HR, IconIds.MIN_HR,
            IconIds.MAX_CADENCE, IconIds.MIN_CADENCE,
        )

        const val BAR_OFF = "bar off"
        const val BAR_ON = "bar on"

        const val PLACEHOLDER = "Doppio glyph"
        const val PLACEHOLDER_TAG = "a field with no value yet"
        const val NO_VALUE = "no value yet"

        private val UNSET = IconExample(
            SlotPick(ValueIds.SPEED, null, mainState = MainState.UNSET), lapAvgBar = false,
        )

        /** The words of an icon no value uses: its choice's, as a field writes a name. */
        private fun words(icon: IconId): String {
            val id = CHOICES.firstOrNull { IconChoicesGen.place(it, lapAvgBar = false) == icon }
                ?: icon
            return id.value.replace('_', ' ').uppercase(Locale.ROOT)
        }
    }
}
