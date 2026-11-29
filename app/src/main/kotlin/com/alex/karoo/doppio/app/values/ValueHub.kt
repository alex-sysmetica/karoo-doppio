// STUB: owned by R1
package com.alex.karoo.doppio.app.values

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.store.RuntimeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * Turns a value id into a flow of readings, from the link's streams. [memory] keeps the ride
 * memory of the derived values. [now] is wall-clock time.
 */
@Suppress("UNUSED_PARAMETER")
class ValueHub(
    link: KarooLink,
    catalogue: Catalogue,
    memory: RuntimeStore,
    now: () -> Long,
    scope: CoroutineScope,
) {
    /** Emits "no data yet" at once, then the stream's readings. */
    fun reading(id: ValueId): Flow<Reading> = TODO()

    /**
     * [ids]: the value ids of every stored Blend. Keeps open the inputs of each pinned derived
     * value whose calculation keeps a memory; an empty set closes them.
     */
    fun pin(ids: Set<ValueId>): Unit = TODO()
}
