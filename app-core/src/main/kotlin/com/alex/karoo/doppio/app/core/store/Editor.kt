package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings

/** The only way to change a stored record. Each function takes a pure change, old to new. */
interface Editor {
    fun field(slot: Slot, f: (FieldConfig) -> FieldConfig)
    fun special(slot: SpecialSlot, f: (SpecialConfig) -> SpecialConfig)
    fun style(f: (StyleSettings) -> StyleSettings)
    fun app(f: (AppSettings) -> AppSettings)
    fun state(f: (AppState) -> AppState)
}
