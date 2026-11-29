// STUB: owned by C1
package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.core.store.KeyValue
import kotlinx.coroutines.flow.StateFlow

/**
 * The store of the app's settings: the ten Blends, the style, the app's settings and its state.
 * It loads on first read. [edit] is the only way to write, one writer at a time.
 * [newestRelease] is the version of the newest release.
 */
@Suppress("UNUSED_PARAMETER")
class ConfigStore(kv: KeyValue, newestRelease: String) {
    /** One entry per Blend, in slot order. */
    val fields: StateFlow<List<FieldConfig>> get() = TODO()

    fun field(slot: Slot): StateFlow<FieldConfig> = TODO()

    val style: StateFlow<StyleSettings> get() = TODO()
    val app: StateFlow<AppSettings> get() = TODO()
    val state: StateFlow<AppState> get() = TODO()

    fun edit(block: Editor.() -> Unit): Unit = TODO()
}
