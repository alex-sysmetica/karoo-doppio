package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.values.StyleReach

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
    lastZones = other.lastZones,
    barOneColour = other.barOneColour,
    zoneMain = other.zoneMain,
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
        lastZones = own.lastZones ?: lastZones,
        barOneColour = own.barOneColour ?: barOneColour,
        zoneMain = own.zoneMain ?: zoneMain,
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
     * last rule is about the rest of the style, and the zones stay as the rider set them. [bars]: a
     * zone is a bar on it whatever Zone look says ([hasBars]), so the settings of a bar count.
     */
    fun changed(
        shared: StyleSettings,
        own: StylePatch?,
        zonesApart: Boolean = false,
        bars: Boolean = false,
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
            lastZones = kept(StylePatch::lastZones, StyleSettings::lastZones),
            // Not picked, it follows the zone colours, also those that are the field's own.
            barOneColour = when (val picked = after.barOneColour) {
                before.barOneColour -> was.barOneColour
                shared.copy(zoneColours = after.zoneColours).barInOneColour -> null
                else -> picked
            },
            zoneMain = kept(StylePatch::zoneMain, StyleSettings::zoneMain),
        )
        return now.backFrom(before, after, shared).orNone(shared, zonesApart, bars)
    }

    /**
     * [own] after a pick of the preset [id]. The Blend keeps all of the preset's own settings,
     * also those [shared] has the same value for: the preset stays the Blend's when the style of
     * all Blends changes. A pick of the preset [shared] itself matches gives them back. No preset
     * has a font, but the way back to the layout of [shared] takes it along, as in [changed], and
     * [zonesApart] and [bars] are as there.
     */
    fun poured(
        shared: StyleSettings,
        own: StylePatch?,
        id: PresetId,
        zonesApart: Boolean = false,
        bars: Boolean = false,
    ): StylePatch? {
        val before = shared.withOwn(own)
        val after = Presets.apply(before, id)
        if (after == before) return own
        val was = (own ?: StylePatch()).backFrom(before, after, shared)
        if (Presets.apply(shared, id) == shared) {
            return was
                .copy(layout = null, highlight = null, iconOrder = null, secondaryLine = null)
                .orNone(shared, zonesApart, bars)
        }
        val laid = was.copy(layout = after.layout, highlight = after.highlight)
        return when (after.layout) {
            Layout.HEADER -> laid.copy(secondaryLine = after.secondaryLine)
            Layout.BASELINE -> laid.copy(iconOrder = after.iconOrder)
        }.orNone(shared, zonesApart, bars)
    }

    /**
     * What of [own] becomes the style of all Blends when the rider saves it as the default: the
     * settings the field's Style page shows, by its [reach], and that change how it is drawn over
     * [shared]. A setting left from another value or another layout stays behind: the rider does
     * not see it there, so it must not reach the other fields. The zones of a field of one value
     * are on its own page and stay with it ([withSharedStyle]).
     *
     * A field whose page has no Layout can still have one from an earlier value, and is drawn in
     * it: its settings count as they show there, and [leftOf] keeps that layout.
     */
    fun toShare(shared: StyleSettings, own: StylePatch?, reach: StyleReach): StylePatch {
        var kept = own?.shownBy(reach) ?: return StylePatch()
        val base = if (reach.layout) shared else shared.copy(layout = own.layout ?: shared.layout)
        for (without in WITHOUT) {
            val less = without(kept)
            val same = base.withOwn(less).drawnAsPicked(reach.bars) ==
                base.withOwn(kept).drawnAsPicked(reach.bars)
            if (same) {
                kept = less
            }
        }
        return kept
    }

    /**
     * What stays the field's own once [toShare] went to all Blends: a layout its page does not
     * show, so that the field is drawn as before. `null`: nothing.
     */
    fun leftOf(shared: StyleSettings, own: StylePatch?, reach: StyleReach): StylePatch? =
        own?.layout?.takeIf { !reach.layout && it != shared.layout }
            ?.let { StylePatch(layout = it) }

    /**
     * As [drawn], but a Bar colour the rider picked is not the same as one that only follows the
     * zone colours, also where both draw alike now: the picked one stays under other zone colours.
     */
    private fun StyleSettings.drawnAsPicked(bars: Boolean): StyleSettings = drawn(bars)
        .let { if (it.barOneColour == null) it else it.copy(barOneColour = barOneColour) }

    /** The settings of this style that are on the Style page of a field with this [reach]. */
    private fun StylePatch.shownBy(reach: StyleReach): StylePatch {
        val zones = reach.zones.isNotEmpty() && !reach.bar
        return StylePatch(
            layout = layout.takeIf { reach.layout },
            iconOrder = iconOrder.takeIf { reach.second },
            secondarySize = secondarySize.takeIf { reach.second },
            // Without a second value to see it on, only with the layout that started it.
            secondaryFont = secondaryFont.takeIf { reach.text || reach.layout && layout != null },
            secondaryLine = secondaryLine.takeIf { reach.second },
            longNames = longNames.takeIf { reach.longNames },
            colour = colour,
            highlight = highlight.takeIf { reach.second },
            lapAvgBar = lapAvgBar.takeIf { reach.lapAvgBar },
            mainTone = mainTone.takeIf { reach.second },
            mainBold = mainBold,
            secondBold = secondBold.takeIf { reach.text },
            headerLapAvgBar = headerLapAvgBar.takeIf { reach.lapAvgBar },
        ).let { if (zones) it.withZonesOf(this) else it }
            .let { if (reach.barAlone) it.copy(zoneLook = null) else it }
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
     * are all that is left when the rest draws as [shared] does. [bars]: as in [changed].
     */
    private fun StylePatch.orNone(
        shared: StyleSettings,
        zonesApart: Boolean,
        bars: Boolean,
    ): StylePatch? {
        val asked = if (zonesApart) withZonesOf(StylePatch()) else this
        val differs = shared.withOwn(asked).drawn(bars) != shared.drawn(bars)
        return if (differs) this else takeIf { zonesApart }?.zonesAlone()
    }

    /**
     * This style with every setting the others leave without effect at its default: two styles
     * that are equal here draw every field alike. The Style page leaves the same settings out.
     * [bars]: the field has a zone bar whatever Zone look says, beside what that decides.
     */
    private fun StyleSettings.drawn(bars: Boolean): StyleSettings {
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
        // A bar in one colour in any case, and no bar at all, have no colours to pick; and a bar
        // without its number has none to highlight.
        val bar = zoneLook == ZoneLook.BAR
        return ofLayout.copy(
            lastZones = if (bar && !zoneNumber) FRESH.lastZones else lastZones,
            barOneColour = barInOneColour
                .takeIf { (bar || bars) && zoneColours != ZoneColours.ONE },
            mainTone = if (onMain) FRESH.mainTone else mainTone,
            zoneTint = if (tinted) zoneTint else FRESH.zoneTint,
            zoneNumber = if (bar || bars) zoneNumber else FRESH.zoneNumber,
        )
    }

    private val FRESH = StyleSettings()

    /** A style without one of its settings, for each of them that a field's page can have. */
    private val WITHOUT: List<(StylePatch) -> StylePatch> = listOf(
        { it.copy(layout = null) },
        { it.copy(iconOrder = null) },
        { it.copy(secondarySize = null) },
        { it.copy(secondaryFont = null) },
        { it.copy(secondaryLine = null) },
        { it.copy(longNames = null) },
        { it.copy(colour = null) },
        { it.copy(highlight = null) },
        { it.copy(zoneColours = null) },
        { it.copy(zoneTint = null) },
        { it.copy(lapAvgBar = null) },
        { it.copy(mainTone = null) },
        { it.copy(mainBold = null) },
        { it.copy(secondBold = null) },
        { it.copy(headerLapAvgBar = null) },
        { it.copy(zoneLook = null) },
        { it.copy(zoneNumber = null) },
        { it.copy(averageBar = null) },
        { it.copy(over1000 = null) },
        { it.copy(lastZones = null) },
        { it.copy(barOneColour = null) },
        { it.copy(zoneMain = null) },
    )
}
