package com.alex.karoo.doppio.app.karoo

import android.content.ComponentName
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.aidl.IKarooSystem
import io.hammerhead.karooext.internal.KarooSystemListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * The two places where the SDK's own [KarooSystemService] calls the Karoo for every consumer in a
 * row, with a Karoo's service that dies meanwhile. The vendored copy is changed there.
 */
class DyingServiceTest {
    private val name = ComponentName("", "")
    private val binding = FakeBinding()
    private val service = KarooSystemService(binding)

    /**
     * Android tells of the connection on the main thread: what is thrown there ends the process,
     * and every field with it. The next connection has all the consumers again.
     */
    @Test
    fun aServiceThatDiesWhileItConnectsLeavesEveryConsumerForTheNextConnection() {
        val asked = mutableListOf<String>()
        for (id in IDS) service.addConsumer(consumer(id, asked))
        service.connection().onServiceConnected(name, FakeKaroo(dead = true).binder)
        assertEquals(IDS, asked.sorted())

        service.connection().onServiceDisconnected(name)
        val karoo = FakeKaroo()
        service.connection().onServiceConnected(name, karoo.binder)
        assertEquals(IDS, karoo.consumers.sortedBy { it })
    }

    /** A consumer that stays would be registered at the next connection, with nobody to hear it. */
    @Test
    fun aDisconnectFromADeadServiceForgetsEveryConsumerAndLetsTheServiceGo() {
        val karoo = FakeKaroo()
        service.connection().onServiceConnected(name, karoo.binder)
        for (id in IDS) service.addConsumer(consumer(id))
        assertEquals(IDS, karoo.consumers.sortedBy { it })

        karoo.dead = true
        service.disconnect()
        assertEquals(1, binding.unbound)
        assertFalse(service.connected)

        val next = FakeKaroo()
        service.connection().onServiceConnected(name, next.binder)
        assertEquals(emptyList<String>(), next.consumers)
    }

    /** As the port and the SDK make them. [asked] hears of each try to register with a service. */
    private fun consumer(id: String, asked: MutableList<String> = mutableListOf()) =
        object : KarooSystemListener(id) {
            override fun register(controller: IKarooSystem?) {
                if (controller != null) asked += id
                controller?.addEventConsumer(id, null, null)
            }

            override fun unregister(controller: IKarooSystem?) {
                controller?.removeEventConsumer(id)
            }
        }

    private companion object {
        val IDS = listOf("a", "b", "c")
    }
}
