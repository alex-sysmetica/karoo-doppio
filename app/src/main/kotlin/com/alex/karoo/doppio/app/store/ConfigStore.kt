package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.store.Migrations
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.core.store.Snapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * The store of the app's settings: the Blends, the specialty fields, the style, the app's settings
 * and its state.
 * It loads on first read. [edit] is the only way to write, one writer at a time.
 * [newestRelease] is the version of the newest release.
 *
 * Building the store reads nothing. The first access to any member, on any thread, runs the
 * first read once, inside the lock of [edit]. No record throws to a reader: a corrupt one is
 * copied to `<key>.bad` and reads as its defaults. A file of a newer schema is never written:
 * its edits stay in memory.
 *
 * The flows are set inside the lock, so a collector that runs in place, without a dispatch,
 * runs inside it too.
 */
class ConfigStore(private val kv: KeyValue, private val newestRelease: String) {
    private val codec = SettingsCodec(ColourTableGen)

    /** The stored schema is above this build's. Set by the first read, under the lock. */
    private var newer = false

    private val views by lazy(this) { Views(firstRead()) }

    /** One entry per Blend, in slot order. */
    val fields: StateFlow<List<FieldConfig>> get() = views.fields.flow

    fun field(slot: Slot): StateFlow<FieldConfig> = views.slots[slot.n - 1].flow

    /** One entry per place for a specialty field, in order. */
    val specials: StateFlow<List<SpecialConfig>> get() = views.specials.flow

    fun special(slot: SpecialSlot): StateFlow<SpecialConfig> = views.specialSlots[slot.n - 1].flow

    val style: StateFlow<StyleSettings> get() = views.style.flow
    val app: StateFlow<AppSettings> get() = views.app.flow
    val state: StateFlow<AppState> get() = views.state.flow

    /**
     * Changes records: memory first, then the file. [block] only calls the [Editor]: no I/O, no
     * waiting, no [edit]. A ride page may be waiting for the lock. When it throws, nothing
     * changes.
     */
    @Synchronized
    fun edit(block: Editor.() -> Unit) {
        val old = views.snapshot.value
        val merged = codec.merge(old, Draft(old).apply(block).snapshot)
        views.set(merged.snapshot)
        if (newer || merged.changed.isEmpty()) return
        // The latest texts: a collector that runs in place may have edited since.
        val latest = views.snapshot.value
        kv.write(merged.changed.associateWith(latest::text))
    }

    /** Migrates, decodes, copies corrupt texts aside and applies the what's-new rule. */
    private fun firstRead(): Snapshot {
        val schema = kv.int(SettingsCodec.SCHEMA_KEY)
        newer = schema != null && schema > Migrations.SCHEMA
        if (newer) {
            Timber.w("store.newer schema=%d", schema)
        } else {
            Migrations.run(schema ?: 1, kv)
        }
        val loaded = codec.read(kv)
        val changes = LinkedHashMap<String, Any?>()
        for (key in loaded.corrupt) {
            val text = kv.string(key)
            if (kv.string(badKey(key)) == text) continue
            changes[badKey(key)] = text
            Timber.w("store.bad key=%s", key)
        }
        val merged = codec.merge(loaded.snapshot, loaded.snapshot.withWhatsNewSeen())
        merged.changed.associateWithTo(changes, merged.snapshot::text)
        if (schema != Migrations.SCHEMA) changes[SettingsCodec.SCHEMA_KEY] = Migrations.SCHEMA
        if (!newer && changes.isNotEmpty()) kv.write(changes)
        return merged.snapshot
    }

    /** A state without `whatsNewSeen` has seen the newest release: a fresh install, no badge. */
    private fun Snapshot.withWhatsNewSeen(): Snapshot =
        if (state.whatsNewSeen != null) {
            this
        } else {
            copy(state = state.copy(whatsNewSeen = newestRelease))
        }

    private fun badKey(key: String) = "$key.bad"

    /** The snapshot and the views of its parts. A view emits only when its part changed. */
    private class Views(first: Snapshot) {
        val snapshot = MutableStateFlow(first)
        val fields = View(snapshot) { it.fields }
        val slots = first.fields.indices.map { i -> View(snapshot) { it.fields[i] } }
        val specials = View(snapshot) { it.specials }
        val specialSlots =
            first.specials.indices.map { i -> View(snapshot) { it.specials[i] } }
        val style = View(snapshot) { it.style }
        val app = View(snapshot) { it.app }
        val state = View(snapshot) { it.state }

        fun set(next: Snapshot) {
            snapshot.value = next
            (slots + specialSlots + listOf(fields, specials, style, app, state))
                .forEach { it.update() }
        }
    }

    /** One part of the snapshot as a flow of its own. */
    private class View<T>(
        private val snapshot: StateFlow<Snapshot>,
        private val part: (Snapshot) -> T,
    ) {
        private val current = MutableStateFlow(part(snapshot.value))
        val flow: StateFlow<T> = current.asStateFlow()

        /** Takes the part of the latest snapshot, so a nested edit is never put back. */
        fun update() {
            current.value = part(snapshot.value)
        }
    }

    /** The records of one [edit] while its block runs. */
    private class Draft(var snapshot: Snapshot) : Editor {
        override fun field(slot: Slot, f: (FieldConfig) -> FieldConfig) {
            val fields = snapshot.fields.toMutableList()
            fields[slot.n - 1] = f(fields[slot.n - 1])
            snapshot = snapshot.copy(fields = fields)
        }

        override fun special(slot: SpecialSlot, f: (SpecialConfig) -> SpecialConfig) {
            val specials = snapshot.specials.toMutableList()
            specials[slot.n - 1] = f(specials[slot.n - 1])
            snapshot = snapshot.copy(specials = specials)
        }

        override fun style(f: (StyleSettings) -> StyleSettings) {
            snapshot = snapshot.copy(style = f(snapshot.style))
        }

        override fun app(f: (AppSettings) -> AppSettings) {
            snapshot = snapshot.copy(app = f(snapshot.app))
        }

        override fun state(f: (AppState) -> AppState) {
            snapshot = snapshot.copy(state = f(snapshot.state))
        }
    }
}
