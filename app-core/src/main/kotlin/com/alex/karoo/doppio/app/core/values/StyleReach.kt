package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.IconChoice
import com.alex.karoo.doppio.app.core.field.IconChoices
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.known

/**
 * Which settings of a style one Blend can show (KE-199): the Blend's own Style page has these and
 * leaves the others out, as they would change nothing on it.
 *
 * - [second]: it has a second value. Without one there is nothing to highlight, to place or to
 *   size, so Presets, Highlight, Main name and icon, Layout, Secondary line, Icon order and the
 *   second value's size, font and weight are left out. Of these only Layout shows on a single
 *   shot at all, and only in its header: the icon is Header's drawing or Baseline's, or stands
 *   2 px lower, and a long name shortens in another way. That is no choice worth a setting, so a
 *   single shot takes the layout of all Blends.
 * - [zone]: its second value is a zone of this kind. Then the zone settings are there, and the
 *   second value's font and weight are not: a chip has its own.
 * - [longNames]: its name is too long for a narrow field, so Long names decides how it is drawn.
 * - [lapAvgBar]: it has an icon of a lap average, the only ones with a bar.
 *
 * An auto-switch value counts with both its sides: either may be on the field.
 */
data class StyleReach(
    val second: Boolean,
    val zone: ZoneKind?,
    val longNames: Boolean,
    val lapAvgBar: Boolean,
) {
    companion object {
        /**
         * `null` for an empty Blend, or one with a value this build does not know. [longNames]
         * says whether Long names changes how a name beside so many icons is drawn: only the
         * field engine knows, as it measures the name.
         */
        fun of(
            config: FieldConfig,
            catalogue: Catalogue,
            names: FieldNames,
            choices: IconChoices,
            longNames: (name: FieldName, icons: Int) -> Boolean,
        ): StyleReach? {
            if (!config.known(catalogue)) return null
            val main = config.main?.let(catalogue::byId) ?: return null
            val second = config.second?.let(catalogue::byId)
            val mains = main.sides(catalogue)
            val seconds = second?.sides(catalogue).orEmpty()
            val icons = mains.flatMap { it.icons } + seconds.mapNotNull { it.secondIcon }
            val beside = if (seconds.any { it.secondIcon != null }) 1 else 0
            return StyleReach(
                second = second != null,
                zone = (second?.source as? SourceDef.ZoneStream)?.kind,
                longNames = mains.any {
                    longNames(names.name(it.fieldName), it.icons.size + beside)
                },
                lapAvgBar = icons.any { choices.of(it) is IconChoice.Bar },
            )
        }

        /** The values the field may show: the two sides of an auto-switch value, else itself. */
        private fun ValueDef.sides(catalogue: Catalogue): List<ValueDef> =
            when (val from = source) {
                is SourceDef.Auto -> listOf(from.first, from.second).mapNotNull(catalogue::byId)
                else -> listOf(this)
            }
    }
}
