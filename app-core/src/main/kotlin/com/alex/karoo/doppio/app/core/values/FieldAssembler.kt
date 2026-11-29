// STUB: owned by C3
package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings

/** The one place where states become field content. Pure. */
object FieldAssembler {
    /** The live field. A `null` reading: no value configured. */
    fun content(
        slot: Slot,
        config: FieldConfig,
        main: Reading?,
        second: Reading?,
        ctx: AssembleCtx,
    ): FieldContent = TODO()

    /** The blend's samples for a house blend, else the catalogue samples. */
    fun sample(slot: Slot, config: FieldConfig, ctx: AssembleCtx): FieldContent = TODO()

    /** One example field of the app. */
    fun demo(d: DemoField, ctx: AssembleCtx): FieldContent = TODO()

    /** The global style, then the override on top. */
    fun style(style: StyleSettings, app: AppSettings, override: StylePatch? = null): FieldStyle =
        TODO()

    fun palette(style: StyleSettings, theme: Theme): PaletteSpec = TODO()
}

/**
 * Everything [FieldAssembler] needs beside the field's record and its readings. [names] and
 * [fieldStrings] are in the field-names language: never pass the app-language strings as
 * [fieldStrings]. [clock24h] `true`: clock values in 24 h.
 */
data class AssembleCtx(
    val units: UnitPrefs,
    val zones: ZoneCounts,
    val names: FieldNames,
    val fieldStrings: Strings,
    val catalogue: Catalogue,
    val app: AppSettings,
    val clock24h: Boolean,
)
