package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook

// A Blend with a style of its own (KE-199): the style of all Blends, StyleSettings, with the few
// settings the rider changed for this one Blend, StylePatch, over it. A specialty field has one in
// the same way (KE-209). Pure.

/** Whether the Blend has a setting of its own: the pages call its style custom then. */
val FieldConfig.hasOwnStyle: Boolean get() = style.isOwn

/**
 * The same of a specialty field. The zones of a field of one value are no part of its style here:
 * their settings are on the field's own page, not on its Style page (KE-206).
 */
val SpecialConfig.hasOwnStyle: Boolean
    get() = (if (zoneKind == null) style else style?.withZonesOf(StylePatch())).isOwn

/** Whether a field of one value has a setting of its zones that is its own ([hasOwnStyle]). */
val SpecialConfig.hasOwnZones: Boolean get() = ownZones() != null

/**
 * This field with the style of all Blends again: nothing its Style page has is its own any more. A
 * field of one value keeps the settings of its zones ([hasOwnStyle]).
 */
fun SpecialConfig.withSharedStyle(): SpecialConfig = copy(style = ownZones())

private fun SpecialConfig.ownZones(): StylePatch? =
    style?.takeIf { zoneKind != null }?.zonesAlone()

/** The settings of the zones alone; `null` when none is there. */
private fun StylePatch.zonesAlone(): StylePatch? =
    StylePatch().withZonesOf(this).takeIf { it.isOwn }

/** These settings with those of the zones as [other] has them. */
private fun StylePatch.withZonesOf(other: StylePatch): StylePatch = copy(
    zoneColours = other.zoneColours,
    zoneTint = other.zoneTint,
    zoneLook = other.zoneLook,
    zoneNumber = other.zoneNumber,
    averageBar = other.averageBar,
    over1000 = other.over1000,
)

private val StylePatch?.isOwn: Boolean get() = this != null && this != StylePatch()

/** This style with every setting [own] holds in its place: what a Blend with [own] draws. */
fun StyleSettings.withOwn(own: StylePatch?): StyleSettings = if (own == null) {
    this
} else {
    StyleSettings(
        layout = own.layout ?: layout,
        iconOrder = own.iconOrder ?: iconOrder,
        secondarySize = own.secondarySize ?: secondarySize,
        secondaryFont = own.secondaryFont ?: secondaryFont,
        secondaryLine = own.secondaryLine ?: secondaryLine,
        longNames = own.longNames ?: longNames,
        mainSize = own.mainSize ?: mainSize,
        colour = own.colour ?: colour,
        highlight = own.highlight ?: highlight,
        zoneColours = own.zoneColours ?: zoneColours,
        zoneTint = own.zoneTint ?: zoneTint,
        lapAvgBar = own.lapAvgBar ?: lapAvgBar,
        mainTone = own.mainTone ?: mainTone,
        mainBold = own.mainBold ?: mainBold,
        secondBold = own.secondBold ?: secondBold,
        headerLapAvgBar = own.headerLapAvgBar ?: headerLapAvgBar,
        zoneLook = own.zoneLook ?: zoneLook,
        zoneNumber = own.zoneNumber ?: zoneNumber,
        averageBar = own.averageBar ?: averageBar,
        over1000 = own.over1000 ?: over1000,
    )
}

/** How a change on a Blend's own Style page turns into the settings the Blend keeps. */
object OwnStyle {
    /**
     * [own] after [change], which takes the style the Blend draws and gives the one it is to draw:
     *
     * - Only a setting that [change] moves is written, so everything else goes on following
     *   [shared], and a press on the choice already made changes nothing.
     * - A setting moved to the value of [shared] is the Blend's own no more.
     * - Back at the layout of [shared], the Secondary font is that of [shared] too: a new layout
     *   starts a font, and the way back must not leave it behind.
     * - Once the Blend draws as [shared] does, nothing is its own: `null`.
     *
     * With [zonesApart], for a field whose zones are no part of its Style page (`hasOwnStyle`), the
     * last rule is about the rest of the style, and the zones stay as the rider set them.
     */
    fun changed(
        shared: StyleSettings,
        own: StylePatch?,
        zonesApart: Boolean = false,
        change: (StyleSettings) -> StyleSettings,
    ): StylePatch? {
        val before = shared.withOwn(own)
        val after = change(before)
        if (after == before) return own
        val was = own ?: StylePatch()
        fun <T> kept(mine: (StylePatch) -> T?, of: (StyleSettings) -> T): T? = when (of(after)) {
            of(before) -> mine(was)
            of(shared) -> null
            else -> of(after)
        }
        val now = StylePatch(
            layout = kept(StylePatch::layout, StyleSettings::layout),
            iconOrder = kept(StylePatch::iconOrder, StyleSettings::iconOrder),
            secondarySize = kept(StylePatch::secondarySize, StyleSettings::secondarySize),
            secondaryFont = kept(StylePatch::secondaryFont, StyleSettings::secondaryFont),
            secondaryLine = kept(StylePatch::secondaryLine, StyleSettings::secondaryLine),
            longNames = kept(StylePatch::longNames, StyleSettings::longNames),
            mainSize = kept(StylePatch::mainSize, StyleSettings::mainSize),
            colour = kept(StylePatch::colour, StyleSettings::colour),
            highlight = kept(StylePatch::highlight, StyleSettings::highlight),
            zoneColours = kept(StylePatch::zoneColours, StyleSettings::zoneColours),
            zoneTint = kept(StylePatch::zoneTint, StyleSettings::zoneTint),
            lapAvgBar = kept(StylePatch::lapAvgBar, StyleSettings::lapAvgBar),
            mainTone = kept(StylePatch::mainTone, StyleSettings::mainTone),
            mainBold = kept(StylePatch::mainBold, StyleSettings::mainBold),
            secondBold = kept(StylePatch::secondBold, StyleSettings::secondBold),
            headerLapAvgBar = kept(StylePatch::headerLapAvgBar, StyleSettings::headerLapAvgBar),
            zoneLook = kept(StylePatch::zoneLook, StyleSettings::zoneLook),
            zoneNumber = kept(StylePatch::zoneNumber, StyleSettings::zoneNumber),
            averageBar = kept(StylePatch::averageBar, StyleSettings::averageBar),
            over1000 = kept(StylePatch::over1000, StyleSettings::over1000),
        )
        return now.backFrom(before, after, shared).orNone(shared, zonesApart)
    }

    /**
     * [own] after a pick of the preset [id]. The Blend keeps all of the preset's own settings,
     * also those [shared] has the same value for: the preset stays the Blend's when the style of
     * all Blends changes. A pick of the preset [shared] itself matches gives them back. No preset
     * has a font, but the way back to the layout of [shared] takes it along, as in [changed], and
     * [zonesApart] is as there.
     */
    fun poured(
        shared: StyleSettings,
        own: StylePatch?,
        id: PresetId,
        zonesApart: Boolean = false,
    ): StylePatch? {
        val before = shared.withOwn(own)
        val after = Presets.apply(before, id)
        if (after == before) return own
        val was = (own ?: StylePatch()).backFrom(before, after, shared)
        if (Presets.apply(shared, id) == shared) {
            return was
                .copy(layout = null, highlight = null, iconOrder = null, secondaryLine = null)
                .orNone(shared, zonesApart)
        }
        val laid = was.copy(layout = after.layout, highlight = after.highlight)
        return when (after.layout) {
            Layout.HEADER -> laid.copy(secondaryLine = after.secondaryLine)
            Layout.BASELINE -> laid.copy(iconOrder = after.iconOrder)
        }.orNone(shared, zonesApart)
    }

    /** Without the font a layout started, once [after] is back at the layout of [shared]. */
    private fun StylePatch.backFrom(
        before: StyleSettings,
        after: StyleSettings,
        shared: StyleSettings,
    ): StylePatch {
        val back = after.layout != before.layout && after.layout == shared.layout
        return if (back) copy(secondaryFont = null) else this
    }

    /**
     * `null` when a Blend with these settings draws as [shared] does. With [zonesApart] the zones
     * are all that is left when the rest draws as [shared] does.
     */
    private fun StylePatch.orNone(shared: StyleSettings, zonesApart: Boolean): StylePatch? {
        val asked = if (zonesApart) withZonesOf(StylePatch()) else this
        val differs = shared.withOwn(asked).drawn() != shared.drawn()
        return if (differs) this else takeIf { zonesApart }?.zonesAlone()
    }

    /**
     * This style with every setting the others leave without effect at its default: two styles
     * that are equal here draw every field alike. The Style page leaves the same settings out.
     */
    private fun StyleSettings.drawn(): StyleSettings {
        val header = layout == Layout.HEADER
        val onMain = highlight == Highlight.MAIN
        val ofLayout = if (header) {
            copy(
                iconOrder = FRESH.iconOrder,
                longNames = FRESH.longNames,
                mainSize = FRESH.mainSize,
                lapAvgBar = FRESH.lapAvgBar,
                over1000 = FRESH.over1000,
            )
        } else {
            copy(
                secondaryLine = FRESH.secondaryLine,
                secondaryFont = FRESH.secondaryFont,
                headerLapAvgBar = FRESH.headerLapAvgBar,
            )
        }
        val tinted = onMain && zoneColours != ZoneColours.KAROO
        return ofLayout.copy(
            mainTone = if (onMain) FRESH.mainTone else mainTone,
            zoneTint = if (tinted) zoneTint else FRESH.zoneTint,
            zoneNumber = if (zoneLook == ZoneLook.BAR) zoneNumber else FRESH.zoneNumber,
        )
    }

    private val FRESH = StyleSettings()
}
