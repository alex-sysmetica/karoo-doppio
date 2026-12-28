package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.OwnStyle
import com.alex.karoo.doppio.app.core.model.PresetId
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.onCards
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.core.values.StyleReach

// Whose style a page shows and writes (KE-199): with a Blend in its route that Blend's, its own
// settings over the style of all Blends; without one the style of all Blends. The app itself
// always wears the colour of all Blends, `ui.style.colour`.

/** The style Blend [slot] draws, or with `null` the style of all Blends. */
fun BuildCtx.styleOf(slot: Slot?): StyleSettings =
    ui.style.withOwn(slot?.let { ui.fields[it.n - 1].style })

/** The style this page is about, for a page of a specialty field that of its cards (KE-201). */
val BuildCtx.style: StyleSettings
    get() = if (route.special == null) styleOf(route.slot) else ui.style.onCards()

/** Writes [change] to the style this page is about: a Blend keeps only what is its own. */
fun BuildCtx.restyle(change: (StyleSettings) -> StyleSettings) {
    val slot = route.slot ?: return editor.style(change)
    editor.field(slot) { it.copy(style = OwnStyle.changed(ui.style, it.style, change)) }
}

/** Pours the preset [id] into the style this page is about. */
fun BuildCtx.pour(id: PresetId) {
    val slot = route.slot ?: return editor.style { Presets.apply(it, id) }
    editor.field(slot) { it.copy(style = OwnStyle.poured(ui.style, it.style, id)) }
}

/**
 * The style this page would be about after [change]: what its card draws, so that a card always
 * shows what a press on it gives, a font the way back takes along included.
 */
internal fun BuildCtx.restyled(change: (StyleSettings) -> StyleSettings): StyleSettings {
    val slot = route.slot ?: return change(ui.style)
    return ui.style.withOwn(OwnStyle.changed(ui.style, ui.fields[slot.n - 1].style, change))
}

/** The style this page would be about after a pick of the preset [id], for its card. */
internal fun BuildCtx.poured(id: PresetId): StyleSettings {
    val slot = route.slot ?: return Presets.apply(ui.style, id)
    return ui.style.withOwn(OwnStyle.poured(ui.style, ui.fields[slot.n - 1].style, id))
}

/** The settings Blend [slot] can show. An empty cup shows none of those a value decides. */
internal fun BuildCtx.reachOf(slot: Slot): StyleReach =
    StyleReach.of(
        ui.fields[slot.n - 1], catalogue, names, IconChoicesGen, fieldProbe::longNamesShow,
    )
        ?: StyleReach(second = false, zone = null, longNames = false, lapAvgBar = false)

/** The title bar's text of a Style page: [page], with a Blend in the route its number first. */
internal fun BuildCtx.styleTitle(page: StringId): String {
    val slot = route.slot ?: return t[page]
    return t.format(StringIds.JOIN_DOT, t.format(StringIds.BAR_BLEND_N, slot.n), t[page])
}

/**
 * [style] in short, on one line: its layout, Baseline or Header, and the colour's name. The preset
 * it matches is the Style page's to name. A colour without a name (one only a later build offers)
 * leaves its name out. For a [single] shot, which has no layout to pick, the colour alone.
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
