package com.alex.karoo.doppio.kit.phone

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException

/** The address a phone on the same Wi-Fi reaches the Karoo at. It needs no permission. */
object PhoneAddress {
    /** An address and the name of the network interface that has it, such as `wlan0`. */
    internal data class Place(val name: String, val address: InetAddress)

    /** `null`: the Karoo is on no Wi-Fi. It asks the system, so never on the main thread. */
    fun find(): InetAddress? = best(places())

    /**
     * The best of [all]: an address of the Wi-Fi alone, never of a mobile network. An IPv4 one
     * before an IPv6 one, but for the few that stand for no real IPv4 (RFC 7335): a phone's hotspot
     * can be on IPv6 alone.
     */
    internal fun best(all: List<Place>): InetAddress? {
        val near = all.filter { place ->
            WIFI.any(place.name::startsWith) && !place.address.isLoopbackAddress &&
                !place.address.isLinkLocalAddress && !place.address.isAnyLocalAddress
        }.map { it.address }
        return near.firstOrNull { it is Inet4Address && !it.standsForNone() }
            ?: near.firstOrNull { it is Inet6Address }
    }

    /** [address] as a link has it: an IPv6 one in brackets, without its interface. */
    fun host(address: InetAddress): String {
        val text = address.hostAddress.orEmpty().substringBefore('%')
        return if (address is Inet6Address) "[$text]" else text
    }

    private fun InetAddress.standsForNone(): Boolean =
        address.let { it[0] == 192.toByte() && it[1] == 0.toByte() && it[2] == 0.toByte() }

    private fun places(): List<Place> = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp }
            .flatMap { net -> net.inetAddresses.toList().map { Place(net.name, it) } }
    } catch (_: SocketException) {
        // An interface that went away while it was read: the next look finds what is left.
        emptyList()
    }

    /** The names of Wi-Fi interfaces, the Karoo's own hotspot among them. */
    private val WIFI = listOf("wlan", "swlan", "ap")
}
