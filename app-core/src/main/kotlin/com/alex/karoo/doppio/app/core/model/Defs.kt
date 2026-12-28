package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line

// The row types and table interfaces of the app's own data. The rows are in model/gen/. A
// colour is a "#RRGGBB" string.

/**
 * One colour of the Style colour list. [name] is `null` for a colour no list offers.
 * [dark] serves whatever stands on black: a ride field in the Karoo's dark appearance, and the
 * app's own pages in night mode (KE-176). A gradient row carries its first stop.
 */
data class ColourDef(
    val id: ColourId,
    val name: StringId?,
    val light: String,
    val dark: String,
    val offered: Boolean,
)

/** All colours, the offered ones and the reserved ones. */
interface ColourTable {
    val rows: List<ColourDef>
    fun byId(id: ColourId): ColourDef?
}

/**
 * One style preset. [kit] is its number in the field kit. [layout], [highlight], [iconOrder] and
 * [line] are the preset's own keys: a Baseline preset's `layout`, `highlight`, `iconOrder`; a
 * Header preset's `layout`, `highlight`, `line`. Header has no side: its second value always
 * stands on the right (KE-99, KE-114).
 */
data class PresetDef(
    val id: PresetId,
    val name: StringId,
    val spoken: StringId,
    val kit: Int,
    val layout: Layout,
    val highlight: Highlight,
    val iconOrder: IconOrder,
    val line: Line,
)

/** The style presets. */
interface PresetTable {
    val rows: List<PresetDef>
    fun byId(id: PresetId): PresetDef?
}

/**
 * One language of the app. [nativeName] is the language's own name and is never translated;
 * [name] is its name in the app language. [flagSlot] is an icon slot `flag_<lang>`.
 */
data class LanguageDef(
    val id: Lang,
    val nativeName: String,
    val name: StringId,
    val flagSlot: IconSlot,
    val script: Script,
)

/** The script of a language. Fonts do not read it: a text falls back per glyph. */
enum class Script { LATIN, CYRILLIC, JAPANESE }

/** The languages of the app, in list order. */
interface LanguageTable {
    val rows: List<LanguageDef>
}

/** The repository's address and its short form. */
interface AppInfo {
    val repoUrl: String
    val shortUrl: String
}
