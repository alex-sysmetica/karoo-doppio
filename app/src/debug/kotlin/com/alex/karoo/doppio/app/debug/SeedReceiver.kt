package com.alex.karoo.doppio.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.store.ConfigStore

/**
 * Writes one field by `adb`, so a debug build gets its fields without the app UI:
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell am broadcast -n $APP/com.alex.karoo.doppio.app.debug.SeedReceiver \
 *   -a com.alex.karoo.doppio.debug.SEED --ei slot 1 --es main SPEED --es second AVERAGE_SPEED
 * ```
 *
 * `slot` from 1; no `second`: a single shot; no `main`: the Blend is cleared.
 *
 * With `--ei special 1` instead of `slot` it writes the specialty field of that place (KE-206):
 *
 * - `--es kind heart_rate`; `--es kind power`, over 3 seconds or with `--es main POWER` as now.
 * - `--es kind trio` with `main` and `second` of the first card, `main2` and `second2`, `main3` and
 *   `second3`.
 * - No `kind`: the place is cleared.
 *
 * It replaces the stored record without asking.
 */
class SeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val graph = (context.applicationContext as DoppioApp).graph
        if (intent.hasExtra(EXTRA_SPECIAL)) {
            val place = intent.getIntExtra(EXTRA_SPECIAL, 0)
            val cards = listOf("", "2", "3").map { n ->
                intent.getStringExtra(EXTRA_MAIN + n) to intent.getStringExtra(EXTRA_SECOND + n)
            }
            if (!Seed.special(graph.config, place, intent.getStringExtra(EXTRA_KIND), cards)) {
                graph.log.w("seed.bad special=$place")
            }
            return
        }
        val slot = intent.getIntExtra(EXTRA_SLOT, 0)
        val main = intent.getStringExtra(EXTRA_MAIN)
        val second = intent.getStringExtra(EXTRA_SECOND)
        if (!Seed.write(graph.config, slot, main, second)) {
            graph.log.w("seed.bad slot=$slot")
        }
    }

    private companion object {
        const val ACTION = "com.alex.karoo.doppio.debug.SEED"
        const val EXTRA_SLOT = "slot"
        const val EXTRA_SPECIAL = "special"
        const val EXTRA_KIND = "kind"
        const val EXTRA_MAIN = "main"
        const val EXTRA_SECOND = "second"
    }
}

/** The seeding, with no `Context`. */
internal object Seed {
    /**
     * Writes Blend [slot]: [main] and [second] as given, `null` [second] a single shot, `null`
     * [main] cleared. A value id the catalogue does not know is kept as given. Returns `false`
     * for a slot that does not exist.
     */
    fun write(config: ConfigStore, slot: Int, main: String?, second: String?): Boolean {
        if (slot !in 1..BuildConfig.FIELD_COUNT) return false
        config.edit {
            field(Slot(slot)) {
                if (main == null) {
                    FieldConfig()
                } else {
                    it.copy(main = ValueId(main), second = second?.let(::ValueId))
                }
            }
        }
        return true
    }

    /**
     * Writes the specialty field of [place]: of [kind], with a main and a second value for each of
     * [cards], in order. A field of one value has the average it needs, and the main it starts with
     * where the first card names none. `null` [kind]: cleared. As with [write], what this build
     * does not know is kept as given. Returns `false` for a place that does not exist.
     */
    fun special(
        config: ConfigStore,
        place: Int,
        kind: String?,
        cards: List<Pair<String?, String?>>,
    ): Boolean {
        if (place !in 1..BuildConfig.SPECIAL_COUNT) return false
        val given = List(Specials.CARDS) { i ->
            val (main, second) = cards.getOrNull(i) ?: (null to null)
            FieldConfig(main?.let(::ValueId), second?.let(::ValueId))
        }
        val field = SpecialConfig(kind?.let(::SpecialId), given)
        val start = when (field.zoneKind) {
            ZoneKind.HR -> FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
            ZoneKind.POWER ->
                FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)
            null -> null
        }
        val seeded = when {
            kind == null -> SpecialConfig()
            start == null -> field
            else -> SpecialConfig(field.kind).withCard(0) {
                start.copy(main = given[0].main ?: start.main)
            }
        }
        config.edit { special(SpecialSlot(place)) { seeded } }
        return true
    }
}
