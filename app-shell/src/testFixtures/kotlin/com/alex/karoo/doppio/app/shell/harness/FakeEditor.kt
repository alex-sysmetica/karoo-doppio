package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.shell.UiState

/** The stored records in memory. [ui] is the state now: a press through this editor changes it. */
class FakeEditor(start: UiState) : Editor {
    var ui: UiState = start
        private set

    override fun field(slot: Slot, f: (FieldConfig) -> FieldConfig) {
        require(slot.n in 1..ui.fields.size) { "There is no Blend ${slot.n}" }
        ui = ui.copy(
            fields = ui.fields.mapIndexed { i, field -> if (i == slot.n - 1) f(field) else field },
        )
    }

    override fun special(slot: SpecialSlot, f: (SpecialConfig) -> SpecialConfig) {
        require(slot.n in 1..ui.specials.size) { "There is no specialty field ${slot.n}" }
        ui = ui.copy(
            specials = ui.specials.mapIndexed { i, field ->
                if (i == slot.n - 1) f(field) else field
            },
        )
    }

    override fun style(f: (StyleSettings) -> StyleSettings) {
        ui = ui.copy(style = f(ui.style))
    }

    override fun app(f: (AppSettings) -> AppSettings) {
        ui = ui.copy(app = f(ui.app))
    }

    override fun state(f: (AppState) -> AppState) {
        ui = ui.copy(state = f(ui.state))
    }
}
