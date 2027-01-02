package com.alex.karoo.doppio.kit.phone

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneAddressTest {
    private fun at(name: String, address: String) =
        PhoneAddress.Place(name, InetAddress.getByName(address))

    private fun best(vararg all: PhoneAddress.Place) =
        PhoneAddress.best(all.toList())?.let(PhoneAddress::host)

    @Test
    fun `the Wi-Fi's IPv4 address goes first`() {
        assertEquals(
            "192.168.1.7",
            best(
                at("lo", "127.0.0.1"),
                at("rmnet0", "10.20.30.40"),
                at("wlan0", "fe80::1"),
                at("wlan0", "2001:db8::7"),
                at("wlan0", "192.168.1.7"),
            ),
        )
    }

    @Test
    fun `a hotspot on IPv6 alone gives a link in brackets`() {
        assertEquals(
            "[2001:db8:0:0:0:0:0:7]",
            best(at("wlan0", "192.0.0.2"), at("wlan0", "2001:db8::7")),
        )
    }

    @Test
    fun `no Wi-Fi, no address`() {
        assertNull(best(at("lo", "127.0.0.1"), at("rmnet0", "10.20.30.40"), at("wlan0", "fe80::1")))
    }
}
