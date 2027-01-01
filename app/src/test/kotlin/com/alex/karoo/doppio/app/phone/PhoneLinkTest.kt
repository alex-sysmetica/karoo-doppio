package com.alex.karoo.doppio.app.phone

import com.alex.karoo.doppio.app.ride.Counter
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.shell.PhoneRefusal
import com.alex.karoo.doppio.app.shell.PhoneState
import com.alex.karoo.doppio.app.shell.PhoneStep
import com.alex.karoo.doppio.kit.phone.PhoneAnswer
import com.alex.karoo.doppio.kit.phone.PhoneSite
import com.alex.karoo.doppio.kit.phone.PhoneWifi
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Socket
import java.net.URI
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The link over a real server on this machine, with a Wi-Fi and a clock of the test's own. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhoneLinkTest {
    private class FakeWifi : PhoneWifi {
        override val name = "DIRECT-K3-Test"
        override val password = "made-up"
        override var exists = true
        override var allowed = true
        override var located = true
        override var radio = true
        var works = true
        var held = false
        var tell: ((PhoneWifi.Up) -> Unit)? = null

        override suspend fun hold(tell: (PhoneWifi.Up) -> Unit) {
            if (!works) return
            held = true
            this.tell = tell
            try {
                phones(0)
                awaitCancellation()
            } finally {
                held = false
            }
        }

        fun phones(n: Int) = tell!!(PhoneWifi.Up(HERE, n))
    }

    private object Silent : RideLog {
        override fun i(msg: String) = Unit

        override fun w(msg: String) = Unit

        override fun e(msg: String, t: Throwable?) = Unit

        override fun count(slot: FieldPlace?, c: Counter) = Unit
    }

    private val wifi = FakeWifi()
    private var shared: InetAddress? = HERE

    private fun TestScope.link() = PhoneLink(
        sites = mapOf(
            "shots" to PhoneSite {
                when (it.path) {
                    "file" -> PhoneAnswer.bytes("image/png", ByteArray(3))
                    "film" -> PhoneAnswer("video/mp4", 1L shl 40) { Zeros }
                    else -> PhoneAnswer.page("all")
                }
            },
        ),
        wifi = wifi,
        goodbye = { "bye" },
        lost = { "lost" },
        scope = this,
        log = Silent,
        find = { shared },
        lane = StandardTestDispatcher(testScheduler),
        clock = { testScheduler.currentTime * 1_000_000 },
    )

    /** The server's threads end an answer in their own time, not in the test's. */
    private fun settle() = Thread.sleep(150)

    private val PhoneLink.up get() = state.value as PhoneState.Up

    private fun ask(address: String, method: String = "GET"): String =
        (URI(address).toURL().openConnection() as HttpURLConnection).run {
            requestMethod = method
            inputStream.use { it.readBytes().decodeToString() }
        }

    @Test
    fun `on a Wi-Fi there is one code, and none after the page is closed`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        assertEquals(PhoneStep.SCAN, link.up.step)
        assertEquals(null, link.up.join)
        val address = link.up.base + "shots"
        assertEquals("all", ask(address))
        link.close()
        runCurrent()
        assertEquals(PhoneState.Looking, link.state.value)
        assertThrows(IOException::class.java) { ask(address) }
    }

    @Test
    fun `a page that a phone gets makes it linked, a file does not`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        ask(link.up.base + "shots/file")
        assertEquals(PhoneStep.SCAN, link.up.step)
        ask(link.up.base + "shots")
        assertEquals(PhoneStep.LINKED, link.up.step)
        link.show(PhoneStep.ASK)
        assertEquals("it goes on while the rider is asked", "all", ask(link.up.base + "shots"))
        assertEquals("the question stays", PhoneStep.ASK, link.up.step)
        link.close()
        runCurrent()
    }

    @Test
    fun `the phone's button ends it on the Karoo, until the rider begins again`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        val stop = link.up.base + "stop"
        assertThrows("only by a post", IOException::class.java) { ask(stop) }
        val file = link.up.base + "shots/file"
        assertEquals("bye", ask(stop, "POST"))
        settle()
        advanceTimeBy(1_000)
        assertEquals("the Karoo says so at once", PhoneState.Ended, link.state.value)
        advanceTimeBy(2_000)
        ask(file)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(PhoneState.Ended, link.state.value)
        assertThrows(IOException::class.java) { ask(stop, "POST") }

        link.pause()
        link.open()
        runCurrent()
        assertEquals("the page coming back to the screen", PhoneState.Ended, link.state.value)
        link.again()
        runCurrent()
        assertEquals(PhoneStep.SCAN, link.up.step)
        assertThrows("the phone has stopped that one", IOException::class.java) { ask(file) }
        link.close()
        runCurrent()
    }

    @Test
    fun `without a Wi-Fi the Karoo waits a while, then makes its own`() = runTest {
        shared = null
        val link = link()
        link.open()
        advanceTimeBy(6_000)
        assertEquals(PhoneState.Looking, link.state.value)
        advanceTimeBy(4_000)
        assertEquals(PhoneStep.JOIN, link.up.step)
        assertEquals("WIFI:T:WPA;S:DIRECT-K3-Test;P:made-up;;", link.up.join)

        wifi.phones(1)
        assertEquals(PhoneStep.SCAN, link.up.step)
        link.show(PhoneStep.JOIN)
        assertTrue("the rider went back", link.up.joined && link.up.step == PhoneStep.JOIN)
        wifi.phones(2)
        assertEquals("a second phone joined", PhoneStep.SCAN, link.up.step)
        ask(link.up.base + "shots")
        wifi.phones(1)
        assertEquals("one is still there", PhoneStep.LINKED, link.up.step)
        wifi.phones(0)
        assertEquals(PhoneStep.JOIN, link.up.step)
        link.close()
        runCurrent()
        assertTrue(!wifi.held)
    }

    @Test
    fun `its own makes way for a Wi-Fi that comes late, but not under a phone`() = runTest {
        shared = null
        val link = link()
        link.open()
        advanceTimeBy(10_000)
        wifi.phones(1)
        shared = HERE
        advanceTimeBy(5_000)
        assertTrue(wifi.held)
        wifi.phones(0)
        advanceTimeBy(5_000)
        assertTrue(!wifi.held)
        assertEquals(null, link.up.join)
        link.close()
        runCurrent()
    }

    @Test
    fun `its own on the rider's wish, also after a trip to the settings`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        wifi.allowed = false
        link.useOwn()
        runCurrent()
        assertEquals(PhoneState.NeedsOk(), link.state.value)
        wifi.allowed = true
        wifi.located = false
        advanceTimeBy(2_000)
        assertEquals(PhoneState.LocationOff, link.state.value)
        link.pause()
        wifi.located = true
        link.open()
        runCurrent()
        assertEquals(PhoneStep.JOIN, link.up.step)
        link.close()
        link.open()
        runCurrent()
        assertEquals("a new visit begins from the start", null, link.up.join)
        link.close()
        runCurrent()
    }

    @Test
    fun `when its own cannot be made any other Wi-Fi will do`() = runTest {
        wifi.works = false
        val link = link()
        link.open()
        runCurrent()
        link.useOwn()
        assertEquals(PhoneState.Making, link.state.value)
        advanceTimeBy(7_000)
        assertEquals(PhoneStep.SCAN, link.up.step)
        assertTrue("and the page says so", link.up.ownFailed)
        shared = null
        advanceTimeBy(2_000)
        assertEquals(PhoneState.Failed, link.state.value)
        wifi.radio = false
        advanceTimeBy(2_000)
        assertEquals(PhoneState.WifiOff, link.state.value)
        link.close()
        runCurrent()
    }

    @Test
    fun `Stop does not cut off a video that the phone still saves`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        ask(link.up.base + "shots")
        val at = URI(link.up.base)
        Socket(at.host, at.port).use { film ->
            film.getOutputStream().write("GET ${at.path}shots/film HTTP/1.1\r\n\r\n".toByteArray())
            film.getInputStream().read()
            assertEquals("bye", ask(link.up.base + "stop", "POST"))
            advanceTimeBy(5_000)
            assertEquals("it goes on", PhoneStep.LINKED, link.up.step)
        }
        settle()
        advanceTimeBy(1_500)
        assertEquals(PhoneState.Ended, link.state.value)
        link.close()
        runCurrent()
    }

    @Test
    fun `a Wi-Fi that drops is waited for, and the page on the phone goes on`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        val here = link.up.base + "here"
        assertEquals("ok", ask(here))
        assertEquals("no page yet, so the code stays", PhoneStep.SCAN, link.up.step)
        ask(link.up.base + "shots")

        shared = null
        advanceTimeBy(2_000)
        assertEquals(PhoneState.Dropped, link.state.value)
        assertThrows(IOException::class.java) { ask(here) }
        advanceTimeBy(60_000)
        assertEquals("nothing else is begun", PhoneState.Dropped, link.state.value)
        assertTrue(!wifi.held)

        shared = HERE
        advanceTimeBy(2_000)
        assertEquals(PhoneStep.SCAN, link.up.step)
        ask(here)
        assertEquals("without another scan", PhoneStep.LINKED, link.up.step)
        link.show(PhoneStep.SCAN)
        ask(here)
        assertEquals("a code shown on purpose stays", PhoneStep.SCAN, link.up.step)
        assertTrue("but the way back is to the phone", link.up.met)
        link.close()
        runCurrent()
    }

    @Test
    fun `the page goes on after the Karoo's screen was off`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        ask(link.up.base + "shots")
        link.pause()
        link.open()
        runCurrent()
        ask(link.up.base + "shots/file")
        assertEquals(PhoneStep.LINKED, link.up.step)
        val old = link.up.base
        link.close()
        link.open()
        runCurrent()
        assertNotEquals("who had the link has to scan the new one", old, link.up.base)
        assertThrows(IOException::class.java) { ask(old + "shots") }
        assertEquals("a new visit begins with the code", PhoneStep.SCAN, link.up.step)
        link.close()
        runCurrent()
    }

    @Test
    fun `an ended link stays shut when the next visit is cut short`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        val old = link.up.base
        link.close()
        link.open()
        link.pause()
        link.open()
        runCurrent()
        assertNotEquals(old, link.up.base)
        link.close()
        runCurrent()
    }

    @Test
    fun `a phone that falls silent is waited for, and its questions keep no screen on`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        ask(link.up.base + "shots")
        repeat(6) {
            advanceTimeBy(10_000)
            ask(link.up.base + "here")
        }
        assertTrue(!link.up.quiet && link.quietMs >= 60_000)
        advanceTimeBy(45_000)
        assertTrue(link.up.quiet && link.up.step == PhoneStep.LINKED)
        ask(link.up.base + "here")
        assertTrue(!link.up.quiet)
        link.close()
        runCurrent()
    }

    @Test
    fun `after a no the page says at once what else will do`() = runTest {
        shared = null
        wifi.allowed = false
        val link = link()
        link.open()
        advanceTimeBy(10_000)
        assertEquals(PhoneState.NeedsOk(), link.state.value)
        link.refused(PhoneRefusal.ONCE)
        runCurrent()
        assertEquals(PhoneState.NeedsOk(PhoneRefusal.ONCE), link.state.value)
        shared = HERE
        advanceTimeBy(2_000)
        assertEquals(PhoneStep.SCAN, link.up.step)
        link.close()
        runCurrent()
    }

    @Test
    fun `a late end of the one before leaves the next alone`() = runTest {
        val link = link()
        link.open()
        runCurrent()
        ask(link.up.base + "stop", "POST")
        link.close()
        link.open()
        advanceTimeBy(8_000)
        assertEquals(PhoneStep.SCAN, link.up.step)
        link.close()
        runCurrent()
        assertEquals(PhoneState.Looking, link.state.value)
    }

    /** As many zeros as anybody reads. */
    private object Zeros : InputStream() {
        override fun read(): Int = 0

        override fun read(into: ByteArray, from: Int, count: Int): Int = count
    }

    private companion object {
        val HERE: InetAddress = InetAddress.getLoopbackAddress()
    }
}
