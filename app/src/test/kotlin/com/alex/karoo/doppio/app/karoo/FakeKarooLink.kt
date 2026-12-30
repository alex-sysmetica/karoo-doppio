package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A [KarooLink] for tests: the test sets the state flows and sends the samples. It starts as the
 * real link does before its first event: no profile, no page, the ride IDLE, no navigation.
 */
class FakeKarooLink : KarooLink {
    override val profile: MutableStateFlow<ProfileSnapshot?> = MutableStateFlow(null)
    override val ride: MutableStateFlow<RidePhase> = MutableStateFlow(RidePhase.IDLE)
    override val nav: MutableStateFlow<NavSnapshot> =
        MutableStateFlow(NavSnapshot(NavKind.IDLE, null, false, emptyList()))
    override val page: MutableStateFlow<PageSnapshot?> = MutableStateFlow(null)
    override var pageToldAt: Long? = null
    override val lapAt: MutableStateFlow<Long?> = MutableStateFlow(null)
    override val pages: MutableStateFlow<ToldPages?> = MutableStateFlow(null)

    private val streams = ConcurrentHashMap<String, MutableSharedFlow<StreamSample>>()

    /**
     * To every collector of [stream] of [typeId] at this moment: a sample nobody collects is
     * gone, and a later collector does not get it.
     */
    fun send(typeId: String, sample: StreamSample) {
        check(streamOf(typeId).tryEmit(sample)) { "FakeKarooLink: a collector of $typeId lags" }
    }

    /** The types of the streams somebody collects at this moment. */
    val open: Set<String>
        get() = streams.filterValues { it.subscriptionCount.value > 0 }.keys.toSet()

    /** [acquire] minus [release]. */
    @get:Synchronized
    var acquired: Int = 0
        private set

    @Synchronized
    override fun acquire() {
        acquired += 1
    }

    @Synchronized
    override fun release() {
        acquired -= 1
    }

    override fun stream(typeId: String): Flow<StreamSample> = streamOf(typeId)

    private fun streamOf(typeId: String): MutableSharedFlow<StreamSample> =
        streams.getOrPut(typeId) { MutableSharedFlow(extraBufferCapacity = BUFFER) }

    private companion object {
        /** Samples a collector may lag behind before [send] fails. */
        const val BUFFER = 1_024
    }
}
