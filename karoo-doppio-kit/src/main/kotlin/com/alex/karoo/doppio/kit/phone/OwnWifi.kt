package com.alex.karoo.doppio.kit.phone

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.annotation.RequiresApi
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException
import kotlin.coroutines.resume
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** A Wi-Fi that the Karoo makes itself, and what it needs for it. [OwnWifi] is the real one. */
interface PhoneWifi {
    /** The Karoo's own address in its Wi-Fi, and how many phones have joined. */
    data class Up(val address: InetAddress, val phones: Int)

    val name: String
    val password: String

    /** This Android can make one. */
    val exists: Boolean

    /** The rider has allowed it. */
    val allowed: Boolean

    /** Android's Location is on: off, Android 12 refuses the Wi-Fi as if it was not allowed. */
    val located: Boolean

    /** The Wi-Fi radio is on: the Karoo turns it off when a ride starts. */
    val radio: Boolean

    /**
     * Makes the Wi-Fi and holds it until the caller is cancelled. [tell] hears of it as soon as it
     * is up, and whenever a phone joins or leaves. Returns only when it cannot be made or is gone.
     */
    suspend fun hold(tell: (Up) -> Unit)
}

/**
 * A Wi-Fi that the Karoo makes itself, for a phone to join where there is no other (KE-238): the
 * group of Wi-Fi Direct, which a phone sees as any Wi-Fi with a password. It has no internet, and
 * the Karoo stays on the Wi-Fi it is on, if any.
 *
 * Its name and its password, which [secret] gives, are the same each time, so a phone that has
 * joined once knows it again. Each is asked for once, when it is first needed. The name has to
 * begin with `DIRECT-` and two letters or digits.
 *
 * Android before 13 wants the location permission for it, and Android 12 also its Location switched
 * on, though no location is read.
 */
class OwnWifi(
    context: Context,
    name: () -> String,
    secret: () -> String,
    private val log: (String) -> Unit,
) : PhoneWifi {
    private val app = context.applicationContext

    override val name: String by lazy(name)
    override val password: String by lazy(secret)

    /** Android has it, from version 10 on. */
    override val exists: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            app.getSystemService(WifiP2pManager::class.java) != null

    override val allowed: Boolean
        get() = app.checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED

    override val located: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.P ||
            app.getSystemService(LocationManager::class.java)?.isLocationEnabled == true

    override val radio: Boolean
        get() = app.getSystemService(WifiManager::class.java)?.isWifiEnabled == true

    override suspend fun hold(tell: (PhoneWifi.Up) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val manager = app.getSystemService(WifiP2pManager::class.java) ?: return
        val channel = manager.initialize(app, Looper.getMainLooper(), null) ?: return
        var made = true
        try {
            made = make(manager, channel)
            if (!made) return
            var last: PhoneWifi.Up? = null
            var missed = 0
            while (missed < MISSES) {
                val now = groupOf(manager, channel)?.takeIf(::isOurs)?.let(::up)
                if (now == null) missed++ else missed = 0
                if (now != null && now != last) {
                    last = now
                    tell(now)
                }
                delay(LOOK_MS)
            }
            log("own wifi is gone")
        } finally {
            withContext(NonCancellable) { remove(manager, channel, awaited = made) }
            channel.close()
        }
    }

    /** Asks for the group until Android is ready to make it: it wakes this radio only now. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun make(manager: WifiP2pManager, channel: WifiP2pManager.Channel): Boolean {
        val config = WifiP2pConfig.Builder()
            .setNetworkName(name)
            .setPassphrase(password)
            .build()
        repeat(TRIES) { n ->
            val failure = create(manager, channel, config) ?: return true
            log("own wifi try ${n + 1}: ${REASONS[failure] ?: failure}")
            if (failure == WifiP2pManager.P2P_UNSUPPORTED) return false
            // What a run before this one left, when the process ended without its end.
            remove(manager, channel, awaited = false)
            delay(LOOK_MS)
        }
        return false
    }

    /**
     * Ends the group if it is ours: there is one for the whole Karoo, and another app's may be in
     * use. While Android still forms it, it cannot be ended, so it is asked a few times, and with
     * [awaited] also while there is none yet.
     */
    private suspend fun remove(
        manager: WifiP2pManager,
        channel: WifiP2pManager.Channel,
        awaited: Boolean,
    ) {
        repeat(REMOVALS) {
            val group = groupOf(manager, channel)
            if (group == null && awaited) return@repeat delay(REMOVAL_MS)
            if (group == null || !isOurs(group)) return
            val done = suspendCancellableCoroutine { then ->
                manager.removeGroup(
                    channel,
                    object : WifiP2pManager.ActionListener {
                        override fun onSuccess() = then.resume(true)

                        override fun onFailure(reason: Int) = then.resume(false)
                    },
                )
            }
            if (done) return
            delay(REMOVAL_MS)
        }
    }

    private fun isOurs(group: WifiP2pGroup): Boolean = group.networkName == name

    /** `null`: done, else the reason of [WifiP2pManager.ActionListener.onFailure]. */
    @SuppressLint("MissingPermission")
    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun create(
        manager: WifiP2pManager,
        channel: WifiP2pManager.Channel,
        config: WifiP2pConfig,
    ): Int? = suspendCancellableCoroutine { then ->
        manager.createGroup(
            channel,
            config,
            object : WifiP2pManager.ActionListener {
                override fun onSuccess() = then.resume(null)

                override fun onFailure(reason: Int) = then.resume(reason)
            },
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun groupOf(
        manager: WifiP2pManager,
        channel: WifiP2pManager.Channel,
    ): WifiP2pGroup? = suspendCancellableCoroutine { then ->
        manager.requestGroupInfo(channel) { then.resume(it) }
    }

    /** `null` while the group has no address yet. */
    private fun up(group: WifiP2pGroup): PhoneWifi.Up? {
        val on = group.`interface` ?: return null
        val address = try {
            NetworkInterface.getByName(on)?.inetAddresses?.toList().orEmpty()
                .firstOrNull { it is Inet4Address }
        } catch (_: SocketException) {
            null
        }
        return address?.let { PhoneWifi.Up(it, group.clientList.size) }
    }

    companion object {
        /** The text of a QR code that joins a Wi-Fi. Neither text may hold `\ ; , : "`. */
        fun code(name: String, password: String): String = "WIFI:T:WPA;S:$name;P:$password;;"

        private const val LOOK_MS = 1_000L
        private const val TRIES = 4
        private const val MISSES = 5
        private const val REMOVALS = 4
        private const val REMOVAL_MS = 300L
        private val REASONS = mapOf(
            WifiP2pManager.ERROR to "error",
            WifiP2pManager.P2P_UNSUPPORTED to "unsupported",
            WifiP2pManager.BUSY to "busy",
        )
    }
}
