package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.OwnStyle
import com.alex.karoo.doppio.app.core.model.PresetId
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.asSpecial
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.hasBars
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.core.model.withSharedStyle
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.core.values.StyleReach

// Whose style a page shows and writes (KE-199): with a Blend in its route that Blend's, its own
// settings over the style of all Blends; with a specialty field that field's, in the same way
// (KE-209); without either the style of all Blends. The app wears the colour of all Blends,
// `ui.style.colour`, but for the pages of a field with a colour of its own ([ownColour]).

/**
 * The colour of the field in [route] when it has one of its own, else `null`. Every page about that
 * field wears it, so that a ✓ is in the colour of the examples beside it (KE-221).
 */
fun UiState.ownColour(route: Route): ColourId? =
    (route.special?.let { specials[it.n - 1].style } ?: route.slot?.let { fields[it.n - 1].style })
        ?.colour

/** The style Blend [slot] draws, or with `null` the style of all Blends. */
fun BuildCtx.styleOf(slot: Slot?): StyleSettings =
    ui.style.withOwn(slot?.let { ui.fields[it.n - 1].style })

/** The style the specialty field of [slot] draws, before its kind has its say ([asSpecial]). */
fun BuildCtx.styleOf(slot: SpecialSlot): StyleSettings =
    ui.style.withOwn(ui.specials[slot.n - 1].style)

/** The style this page is about, for a page of a specialty field as its kind has it (KE-201). */
val BuildCtx.style: StyleSettings
    get() = route.special?.let { styleOf(it).asSpecial(ui.specials[it.n - 1], catalogue) }
        ?: styleOf(route.slot)

/**
 * The style of all Blends as the specialty field in [slot] follows it. Zone look is theirs also
 * where a Trio shows bars alone: so one of its own is kept for the day it shows again.
 */
private fun BuildCtx.sharedBy(slot: SpecialSlot): StyleSettings =
    ui.style.asSpecial(ui.specials[slot.n - 1].kind)

/**
 * Whether the zones of the field in the route are no part of its Style page: those of Heart rate
 * and of Power, whose settings are on the field's own page (KE-206).
 */
private val BuildCtx.zonesApart: Boolean
    get() = route.special?.let { ui.specials[it.n - 1].zoneKind } != null

/** Whether the field in the route is a Trio with a zone bar whatever Zone look says. */
private val BuildCtx.bars: Boolean
    get() = route.special?.let { ui.specials[it.n - 1].hasBars } == true

/** Writes [change] to the style this page is about: a field keeps only what is its own. */
fun BuildCtx.restyle(change: (StyleSettings) -> StyleSettings) =
    write(change) { shared, own -> OwnStyle.changed(shared, own, zonesApart, bars, change) }

/** Pours the preset [id] into the style this page is about. */
fun BuildCtx.pour(id: PresetId) =
    write({ Presets.apply(it, id) }) { shared, own ->
        OwnStyle.poured(shared, own, id, zonesApart, bars)
    }

/** The field in the route follows the style of all Blends again (KE-199). */
internal fun BuildCtx.useSharedStyle() {
    route.special?.let { place -> editor.special(place) { it.withSharedStyle() } }
        ?: route.slot?.let { slot -> editor.field(slot) { it.copy(style = null) } }
}

/**
 * The style of the field in the route becomes that of all Blends, and the field follows it: it is
 * drawn as before, and so is now every field without a setting of its own (KE-206). Under Main size
 * Same for all the one size is worked out again from the new style. What is saved is in
 * [OwnStyle.toShare].
 */
internal fun BuildCtx.saveAsSharedStyle() {
    val special = route.special
    val slot = route.slot
    val shared = when {
        special != null -> {
            val own = ui.specials[special.n - 1].style
            val shown = ui.style.asSpecial(ui.specials[special.n - 1], catalogue)
            OwnStyle.toShare(shown, own, reachOf(special))
        }
        slot != null -> OwnStyle.toShare(ui.style, ui.fields[slot.n - 1].style, reachOf(slot))
        else -> return
    }
    editor.style { it.withOwn(shared) }
    if (slot == null) return useSharedStyle()
    val left = OwnStyle.leftOf(ui.style, ui.fields[slot.n - 1].style, reachOf(slot))
    editor.field(slot) { it.copy(style = left) }
}

/**
 * The style this page would be about after [change]: what its card draws, so that a card always
 * shows what a press on it gives, a font the way back takes along included.
 */
internal fun BuildCtx.restyled(change: (StyleSettings) -> StyleSettings): StyleSettings =
    after(change) { shared, own -> OwnStyle.changed(shared, own, zonesApart, bars, change) }

/** The style this page would be about after a pick of the preset [id], for its card. */
internal fun BuildCtx.poured(id: PresetId): StyleSettings =
    after({ Presets.apply(it, id) }) { shared, own ->
        OwnStyle.poured(shared, own, id, zonesApart, bars)
    }

/**
 * Writes an edit to the style this page is about: [all] to that of all Blends, or for one field
 * [own], which takes the style the field follows and its own settings and gives its new ones. A
 * specialty field follows the style of all Blends as its kind has it ([asSpecial]). So a setting
 * of Header is a Trio's own also while all Blends are laid out as Baseline, and Zone number is
 * that of a field that is always a bar also while theirs show a zone as text (KE-206).
 */
private fun BuildCtx.write(
    all: (StyleSettings) -> StyleSettings,
    own: (StyleSettings, StylePatch?) -> StylePatch?,
) {
    val slot = route.slot
    val special = route.special
    when {
        special != null ->
            editor.special(special) { it.copy(style = own(sharedBy(special), it.style)) }
        slot != null -> editor.field(slot) { it.copy(style = own(ui.style, it.style)) }
        else -> editor.style(all)
    }
}

/** The style this page would be about after [write] with the same edit. */
private fun BuildCtx.after(
    all: (StyleSettings) -> StyleSettings,
    own: (StyleSettings, StylePatch?) -> StylePatch?,
): StyleSettings {
    val slot = route.slot
    val special = route.special
    val shared = if (special == null) ui.style else sharedBy(special)
    val mine = when {
        special != null -> ui.specials[special.n - 1].style
        slot != null -> ui.fields[slot.n - 1].style
        else -> return all(shared)
    }
    return shared.withOwn(own(shared, mine))
}

/** The settings Blend [slot] can show. An empty cup shows none of those a value decides. */
internal fun BuildCtx.reachOf(slot: Slot): StyleReach =
    reachOf(ui.fields[slot.n - 1], fieldProbe::longNamesShow)

/**
 * The settings the specialty field in [slot] can show: those of any of its cards, or those of a
 * field of one value (KE-206). An empty place shows none of those a value decides.
 */
internal fun BuildCtx.reachOf(slot: SpecialSlot): StyleReach {
    val config = ui.specials[slot.n - 1]
    val zones = config.zoneKind ?: return StyleReach.ofCards(cardsReach(slot))
    if (!config.pours(catalogue)) return StyleReach()
    return StyleReach.ofZones(reachOf(config.shown.single(), fieldProbe::longNamesShow), zones)
}

/**
 * The settings each card of the Trio in [slot] can show, the left one first. Long names is none of
 * them: the field's own page has it.
 */
internal fun BuildCtx.cardsReach(slot: SpecialSlot): List<StyleReach> =
    StyleReach.perCard(ui.specials[slot.n - 1]) { card -> reachOf(card) { _, _ -> false } }

private fun BuildCtx.reachOf(config: FieldConfig, longNames: (FieldName, Int) -> Boolean) =
    StyleReach.of(config, catalogue, names, IconChoicesGen, longNames) ?: StyleReach()

/** The title bar's text of a Style page: [page], with a field in the route its name first. */
internal fun BuildCtx.styleTitle(page: StringId): String {
    val special = route.special
    val slot = route.slot
    val name = when {
        special != null -> texts.upper(Specialty.name(this, special))
        slot != null -> t.format(StringIds.BAR_BLEND_N, slot.n)
        else -> return t[page]
    }
    return t.format(StringIds.JOIN_DOT, name, t[page])
}

/**
 * [style] in short, on one line: its layout, Baseline or Header, and the colour's name. The preset
 * it matches is the Style page's to name. A colour without a name (one only a later build offers)
 * leaves its name out. For a field with no layout to pick, a [single] shot or a Trio, the colour
 * alone.
 */
internal fun BuildCtx.inShort(style: StyleSettings, single: Boolean = false): String {
    val layout = t[
        when (style.layout) {
            Layout.BASELINE -> StringIds.BASELINE
            Layout.HEADER -> StringIds.HEADER
        },
    ]
    val colour = ColourTableGen.byId(style.colour)?.name?.let { t[it] }
    return when {
        colour == null -> layout
        single -> colour
        else -> t.format(StringIds.JOIN_DOT, layout, colour)
    }
}
