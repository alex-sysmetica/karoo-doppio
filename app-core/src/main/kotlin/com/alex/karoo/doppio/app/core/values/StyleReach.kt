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
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.barOf
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.model.shown

/**
 * Which settings of a style one field can show (KE-199): the field's own Style page has these and
 * leaves the others out, as they would change nothing on it.
 *
 * - [layout]: it can be laid out as Baseline or as Header, so Presets, Layout and Icon order are
 *   there. A Blend with a second value can.
 * - [second]: it has a second value. Without one there is nothing to highlight, to place or to
 *   size, so Presets, Highlight, Main name and icon, Layout, Secondary line, Icon order and the
 *   second value's size, font and weight are left out. Of these only Layout shows on a single
 *   shot at all, and only in its header: the icon is Header's drawing or Baseline's, or stands
 *   2 px lower, and a long name shortens in another way. That is no choice worth a setting, so a
 *   single shot takes the layout of all Blends.
 * - [text]: it has a second value that is no zone. Only that has a font and a weight to pick: the
 *   chip of a zone has its own.
 * - [zones]: the kinds of zone its second values are of. With one the zone settings are there.
 * - [bar]: it always is a zone bar over its average (KE-206), a specialty field of one value. So it
 *   has no Zone look to pick, and it alone has an Average bar. Its layout and its zone settings
 *   are on the page of the field itself, not on its Style page.
 * - [bars]: a zone of it is a bar whatever Zone look says: of a Trio with an average as a title. So
 *   Zone number and Bar colour are always there.
 * - [barAlone]: all its zones are such bars. So it has no Zone look to pick.
 * - [line]: a second value of it stands on a line to pick, which an average as a title does not.
 * - [longNames]: its name is too long for a narrow field, so Long names decides how it is drawn.
 * - [lapAvgBar]: it has an icon of a lap average, the only ones with a bar.
 *
 * An auto-switch value counts with all its sides: any of them may be on the field.
 */
data class StyleReach(
    val layout: Boolean = false,
    val second: Boolean = false,
    val text: Boolean = false,
    val zones: Set<ZoneKind> = emptySet(),
    val bar: Boolean = false,
    val longNames: Boolean = false,
    val lapAvgBar: Boolean = false,
    val bars: Boolean = false,
    val barAlone: Boolean = false,
    val line: Boolean = false,
) {
    companion object {
        /**
         * Of a specialty field with these [cards] (KE-209): what any of them can show. Its cards
         * are always laid out as Header, and Long names is a setting of its own page.
         */
        fun ofCards(cards: List<StyleReach>): StyleReach = StyleReach(
            second = cards.any { it.second },
            line = cards.any { it.line },
            text = cards.any { it.text },
            zones = cards.flatMap { it.zones }.toSet(),
            lapAvgBar = cards.any { it.lapAvgBar },
            bars = cards.any { it.bars },
            barAlone = cards.filter { it.zones.isNotEmpty() }
                .let { zoned -> zoned.isNotEmpty() && zoned.all { it.barAlone } },
        )

        /**
         * What each card of the Trio [config] can show, [of] its two values. One with its average
         * as the title has the settings of its zones, which its values do not say.
         */
        fun perCard(config: SpecialConfig, of: (FieldConfig) -> StyleReach): List<StyleReach> =
            config.shown.mapIndexed { i, card ->
                val reach = of(card)
                val zones = config.barOf(i) ?: return@mapIndexed reach
                reach.copy(zones = setOf(zones), bars = true, barAlone = true, line = false)
            }

        /** Of a specialty field of one value, whose pair has this [reach], in the zones [kind]. */
        fun ofZones(reach: StyleReach, kind: ZoneKind): StyleReach =
            reach.copy(zones = setOf(kind), bar = true)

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
            val zone = (second?.source as? SourceDef.ZoneStream)?.kind
            return StyleReach(
                layout = second != null,
                second = second != null,
                line = second != null,
                text = second != null && zone == null,
                zones = setOfNotNull(zone),
                longNames = mains.any {
                    longNames(names.name(it.fieldName), it.icons.size + beside)
                },
                lapAvgBar = icons.any { choices.of(it) is IconChoice.Bar },
            )
        }

        /** The values the field may show: the sides of an auto-switch value, else itself. */
        private fun ValueDef.sides(catalogue: Catalogue): List<ValueDef> =
            catalogue.shownBy(id).mapNotNull(catalogue::byId)
    }
}
