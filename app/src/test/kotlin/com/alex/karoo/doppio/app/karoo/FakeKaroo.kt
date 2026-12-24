package com.alex.karoo.doppio.app.karoo

import android.content.ContextWrapper
import android.content.ServiceConnection
import android.os.Bundle
import android.os.DeadObjectException
import android.os.IBinder
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.aidl.IHandler
import io.hammerhead.karooext.aidl.IKarooSystem
import java.lang.reflect.Proxy

/**
 * The Karoo's own service under the SDK's [KarooSystemService]. Once [dead] it fails each call
 * that changes something, as a service does between its death and Android's word of it.
 */
internal class FakeKaroo(var dead: Boolean = false) : IKarooSystem {
    /** The consumers it has, by id. */
    val consumers = mutableListOf<String?>()

    /** What Android hands to the SDK: it finds this very object behind it. */
    val binder = Proxy.newProxyInstance(
        IBinder::class.java.classLoader, arrayOf(IBinder::class.java),
    ) { _, method, _ -> if (method.name == "queryLocalInterface") this else null } as IBinder

    override fun asBinder(): IBinder = binder

    override fun libVersion(): String = "1.1.9"

    override fun info(): Bundle? = null

    override fun dispatchEffect(bundle: Bundle?) = answer("dispatch") {}

    override fun addEventConsumer(id: String?, bundle: Bundle?, handler: IHandler?) =
        answer(ADD) { consumers += id }

    override fun removeEventConsumer(id: String?) = answer(REMOVE) { consumers -= id }

    private fun answer(call: String, work: () -> Unit) {
        if (dead) {
            throw object : DeadObjectException() {
                override val message = call
            }
        }
        work()
    }

    companion object {
        const val ADD = "add"
        const val REMOVE = "remove"
    }
}

/** The context the SDK binds with: it counts how often the Karoo's service was let go. */
internal class FakeBinding : ContextWrapper(null) {
    var unbound = 0
        private set

    override fun getPackageName(): String = "com.alex.karoo.doppio"

    override fun unbindService(conn: ServiceConnection) {
        unbound++
    }
}

/** What Android tells of the service. The SDK keeps it to itself. */
internal fun KarooSystemService.connection(): ServiceConnection =
    KarooSystemService::class.java.getDeclaredField("serviceConnection")
        .apply { isAccessible = true }.get(this) as ServiceConnection
