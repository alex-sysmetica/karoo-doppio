package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.IconChoice
import com.alex.karoo.doppio.app.core.field.IconChoices
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.util.Locale

/**
 * One line of an icon's caption on the Icons page: the [name] of a value that draws it, in
 * English, and [tag], the places of Style › Icons it was drawn in ("Per category and Top", "bar
 * off"), before each style had its own legend (KE-141, KE-145). The tag is empty when the value
 * draws it wherever its mark stands.
 * [inCatalogue]: a value of the catalogue draws it. `false` for a choice no value uses yet, and
 * for the words of a drawing that no value draws.
 */
data class IconUse(val name: String, val tag: String, val inCatalogue: Boolean)

/**
 * The captions of the Icons page: for each drawing, the values that draw it, in the order of
 * [values], and where. A value names its icon by a drawing id, drawn wherever its mark stands,
 * or by a choice id, whose drawings [choices] places by Style › Icons: Per category, Top and
 * Bottom for a mark, bar off and bar on for the lap average bar. The choices that no value uses
 * yet follow, each named by the words of its id. Immutable once built: any thread.
 */
class IconUses(
    values: List<ValueDef> = ValueTableGen.rows,
    choices: IconChoices = IconChoicesGen,
    names: FieldNames = FieldNamesEn,
) {
    /** A value's name on one drawing, with the places it draws it in. */
    private class Entry(val name: String, val inCatalogue: Boolean) {
        var everywhere = false
        val places = mutableListOf<String>()

        fun use(): IconUse {
            val tag = if (everywhere || places.isEmpty() || places.size == MARK_PLACES) {
                ""
            } else {
                places.joinToString(" and ")
            }
            return IconUse(name, tag, inCatalogue)
        }
    }

    private val uses: Map<IconId, List<IconUse>>

    init {
        val byDrawing = LinkedHashMap<IconId, LinkedHashMap<String, Entry>>()
        fun add(icon: IconId, name: String, inCatalogue: Boolean) {
            fun at(drawing: IconId): Entry = byDrawing.getOrPut(drawing) { LinkedHashMap() }
                .getOrPut(name) { Entry(name, inCatalogue) }
            when (val choice = choices.of(icon)) {
                null -> at(icon).everywhere = true
                is IconChoice.Marks -> {
                    at(choice.perCategory).places += PER_CATEGORY
                    at(choice.top).places += TOP
                    at(choice.bottom).places += BOTTOM
                }
                is IconChoice.Bar -> {
                    at(choice.off).places += BAR_OFF
                    at(choice.on).places += BAR_ON
                }
            }
        }
        val drawn = LinkedHashSet<IconId>()
        for (value in values) {
            val icons = (value.icons + listOfNotNull(value.secondIcon)).distinct()
            drawn += icons
            icons.forEach { add(it, names.name(value.fieldName).full, inCatalogue = true) }
        }
        CHOICES.filterNot { it in drawn }.forEach { add(it, words(it), inCatalogue = false) }
        uses = byDrawing.mapValues { (_, byName) -> byName.values.map { it.use() } }
    }

    /**
     * The caption of [id], one line per value. The placeholder drawing has its own words; a
     * drawing no value draws is named by its id, "used by no value".
     */
    fun of(id: IconId): List<IconUse> = when (id) {
        IconIds.DP_GLYPH -> listOf(IconUse(PLACEHOLDER, PLACEHOLDER_TAG, inCatalogue = false))
        else -> uses[id] ?: listOf(IconUse(id.value, NO_VALUE, inCatalogue = false))
    }

    /** The first name of [id]'s caption: the value an example icon stands for. */
    fun name(id: IconId): String = of(id).first().name

    /** [id]'s caption as one line of plain text, for a spoken description. */
    fun text(id: IconId): String =
        of(id).joinToString("; ") { if (it.tag.isEmpty()) it.name else "${it.name}, ${it.tag}" }

    companion object {
        /** Every choice id of the icon tables, in their order. */
        val CHOICES: List<IconId> = listOf(
            IconIds.MAX_SPEED, IconIds.MAX_POWER, IconIds.TIME_TO_SUNRISE, IconIds.TIME_TO_SUNSET,
            IconIds.TARGET_POWER, IconIds.LAP_AVG_SPEED, IconIds.LAP_AVG_POWER,
            IconIds.LAP_AVG_HR, IconIds.LAP_AVG_CADENCE, IconIds.LAP_AVG_ELEVATION,
            IconIds.MIN_SPEED, IconIds.MIN_POWER, IconIds.MAX_HR, IconIds.MIN_HR,
            IconIds.MAX_CADENCE, IconIds.MIN_CADENCE,
        )

        const val PER_CATEGORY = "Per category"
        const val TOP = "Top"
        const val BOTTOM = "Bottom"
        const val BAR_OFF = "bar off"
        const val BAR_ON = "bar on"

        const val PLACEHOLDER = "Doppio glyph"
        const val PLACEHOLDER_TAG = "a field with no value yet"
        const val NO_VALUE = "used by no value"

        /** A mark has three places; a value that draws one drawing in all three needs no tag. */
        private const val MARK_PLACES = 3

        /** A choice id's words, as a field writes a name: max_hr is MAX HR. */
        fun words(id: IconId): String = id.value.replace('_', ' ').uppercase(Locale.ROOT)
    }
}
