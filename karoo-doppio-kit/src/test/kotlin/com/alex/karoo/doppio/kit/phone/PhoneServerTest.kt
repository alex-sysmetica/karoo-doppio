package com.alex.karoo.doppio.kit.phone

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.Socket
import java.net.URI
import java.util.concurrent.ConcurrentLinkedQueue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The server over real sockets of this machine's own loopback address. */
class PhoneServerTest {
    private val asked = mutableListOf<PhoneRequest>()
    private val film = ByteArray(100_000) { (it % 251).toByte() }

    private val server = PhoneServer(
        mapOf(
            "shots" to PhoneSite { request ->
                synchronized(asked) { asked += request }
                when (request.path) {
                    "" -> PhoneAnswer.page("<p>Привіт</p>")
                    "film" -> PhoneAnswer("video/mp4", film.size.toLong(), saveAs = "a б.mp4") {
                        ByteArrayInputStream(film)
                    }
                    "style" -> PhoneAnswer.bytes("text/css", ByteArray(3), keeps = true)
                    "endless" -> PhoneAnswer("video/mp4", ENDLESS) { Zeros }
                    "gone" -> throw IOException("gone")
                    "broken" -> error("broken")
                    else -> null
                }
            },
            "stop" to object : PhoneSite {
                override val takesPosts = true

                override fun answer(request: PhoneRequest) =
                    if (request.post) PhoneAnswer.page("bye") else null
            },
        ),
        log = {},
        lost = { PhoneAnswer.page("scan again") },
        token = "secret",
        stuckMs = 50,
    )
    private val link = server.start(InetAddress.getLoopbackAddress())

    @After
    fun stop() = server.stop()

    private class Got(val head: String, val body: ByteArray) {
        val status = head.substringBefore("\r\n").substringAfter(' ').take(3).toInt()

        fun header(name: String): String? = head.lines()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()
    }

    private fun ask(path: String, method: String = "GET", vararg headers: String): Got {
        val at = URI(link)
        Socket(at.host, at.port).use { socket ->
            val lines = listOf("$method $path HTTP/1.1", "Host: karoo") + headers
            val head = lines.joinToString("\r\n", postfix = "\r\n\r\n")
            socket.getOutputStream().write(head.toByteArray())
            val all = socket.getInputStream().readBytes()
            val end = String(all, Charsets.ISO_8859_1).indexOf("\r\n\r\n")
            return Got(String(all, 0, end), all.copyOfRange(end + 4, all.size))
        }
    }

    @Test
    fun `the link opens the site's page`() {
        assertTrue(link, link.endsWith("/secret/"))
        val page = ask("/secret/shots")
        assertEquals(200, page.status)
        assertEquals("<p>Привіт</p>", page.body.decodeToString())
        assertEquals("text/html; charset=utf-8", page.header("Content-Type"))
        assertEquals("no-store", page.header("Cache-Control"))
        assertEquals(200, ask("/secret/shots/").status)
    }

    @Test
    fun `without the token, or for a site it does not have, there is nothing`() {
        listOf("/", "/shots", "/wrong/shots", "/secret", "/secret/trips", "/secret/shots/none")
            .forEach { assertEquals(it, 404, ask(it).status) }
        assertEquals(listOf(PhoneRequest("none")), asked)
    }

    /** A picture that a page misses is nothing; a person gets a page, not an empty white one. */
    @Test
    fun `a person with a link that leads nowhere is told`() {
        for (at in listOf("/wrong/shots", "/secret/shots/none", "/secret/shots/gone")) {
            val page = ask(at, "GET", "Accept: text/html,application/xhtml+xml,*/*;q=0.8")
            assertEquals(at, 404, page.status)
            assertEquals(at, "scan again", page.body.decodeToString())
            assertEquals(at, 0, ask(at, "GET", "Accept: image/webp,*/*").body.size)
            assertEquals(at, 0, ask(at, "HEAD", "Accept: text/html").body.size)
        }
    }

    @Test
    fun `a phone keeps a style, and nothing of the rider's`() {
        val style = ask("/secret/shots/style").header("Cache-Control")
        assertEquals("private, max-age=86400", style)
        assertEquals("no-store", ask("/secret/shots/film").header("Cache-Control"))
    }

    /** Phones that went off in the middle of a video hold no place for the others. */
    @Test
    fun `phones that take nothing more make room`() {
        val at = URI(link)
        val stuck = List(12) {
            Socket(at.host, at.port).apply {
                val head = "GET /secret/shots/endless HTTP/1.1\r\n\r\n"
                getOutputStream().write(head.toByteArray())
                getInputStream().read()
            }
        }
        Thread.sleep(300)
        assertEquals(200, ask("/secret/shots").status)
        stuck.forEach(Socket::close)
    }

    @Test
    fun `it only reads, but for a site that takes posts`() {
        assertEquals(405, ask("/secret/shots", "POST", "Content-Length: 0").status)
        assertEquals(405, ask("/secret/stop", "DELETE").status)
        assertEquals("the site is not asked", 0, asked.size)
        assertEquals(404, ask("/secret/stop").status)
        assertEquals("bye", ask("/secret/stop", "POST", "Content-Length: 0").body.decodeToString())
        assertEquals(404, ask("/wrong/stop", "POST", "Content-Length: 0").status)
        val button = ask("/wrong/stop", "POST", "Content-Length: 0", "Accept: text/html")
        assertEquals("a button of a page that is old", "scan again", button.body.decodeToString())
        val head = ask("/secret/shots/film", "HEAD")
        assertEquals(200, head.status)
        assertEquals("100000", head.header("Content-Length"))
        assertEquals(0, head.body.size)
    }

    /** A page may load all that a site has, and nothing from elsewhere. */
    @Test
    fun `a page may use its own styles, scripts, pictures, videos and fonts`() {
        val rules = ask("/secret/shots").header("Content-Security-Policy").orEmpty().split("; ")
        assertTrue("default-src 'none'" in rules)
        listOf("img", "media", "font", "style", "script", "connect").forEach { kind ->
            val rule = rules.single { it.startsWith("$kind-src ") }
            assertTrue(rule, "'self'" in rule)
        }
        assertFalse(rules.any { "http" in it || "*" in it })
    }

    @Test
    fun `a site that fails is an answer, and the server goes on`() {
        assertEquals(404, ask("/secret/shots/broken").status)
        assertEquals(200, ask("/secret/shots").status)
        assertTrue(server.alive)
    }

    @Test
    fun `many at once all get their turn`() {
        val got = ConcurrentLinkedQueue<Int>()
        List(50) { Thread { got += ask("/secret/shots/film").body.size }.apply { start() } }
            .forEach(Thread::join)
        assertEquals(List(50) { film.size }, got.toList())
    }

    @Test
    fun `a video goes in the parts a phone asks for`() {
        val whole = ask("/secret/shots/film")
        assertTrue(film.contentEquals(whole.body))
        assertEquals("bytes", whole.header("Accept-Ranges"))
        assertEquals(
            "attachment; filename*=UTF-8''a%20%D0%B1.mp4",
            whole.header("Content-Disposition"),
        )

        val first = ask("/secret/shots/film", "GET", "Range: bytes=0-1")
        assertEquals(206, first.status)
        assertEquals("bytes 0-1/100000", first.header("Content-Range"))
        assertEquals(2, first.body.size)

        val rest = ask("/secret/shots/film", "GET", "range: bytes=99990-")
        assertTrue(film.copyOfRange(99_990, 100_000).contentEquals(rest.body))
        assertEquals(416, ask("/secret/shots/film", "GET", "Range: bytes=100000-").status)
    }

    @Test
    fun `the parts of a file`() {
        assertEquals(5L..9L, Reply.part("bytes=5-9", 100))
        assertEquals(5L..99L, Reply.part("bytes=5-", 100))
        assertEquals(5L..99L, Reply.part("bytes=5-500", 100))
        assertEquals(95L..99L, Reply.part("bytes=-5", 100))
        assertEquals(0L..99L, Reply.part("bytes=-500", 100))
        assertEquals(0L..99L, Reply.part("lines=1-2", 100))
        assertNull(Reply.part("bytes=100-", 100))
        assertNull(Reply.part("bytes=9-5", 100))
        assertNull(Reply.part("bytes=-", 100))
    }

    @Test
    fun `the query and an odd address are read`() {
        ask("/secret/shots/a%20b+c?page=2&x")
        assertEquals(PhoneRequest("a b+c", mapOf("page" to "2", "x" to "")), asked.single())
        assertEquals(404, ask("/secret/shots/gone").status)
        assertEquals(404, ask("/secret/shots/../../etc/passwd").status)
    }

    @Test
    fun `what is no request gets no answer`() {
        listOf("", "GET /%zz HTTP/1.1\r\n\r\n", "hello\r\n\r\n", "x".repeat(9_000)).forEach {
            assertNull(it.take(20), Head.read(ByteArrayInputStream(it.toByteArray())))
        }
    }

    @Test
    fun `stopped, it answers nobody, and it starts again under the same token`() {
        server.stop()
        assertFalse(server.alive)
        assertThrows(IOException::class.java) { ask("/secret/shots") }
        val again = server.start(InetAddress.getLoopbackAddress())
        assertEquals(URI(link).path, URI(again).path)
    }

    @Test
    fun `a link that was given out is nobody's after a new token`() {
        server.stop()
        server.renew()
        val again = server.start(InetAddress.getLoopbackAddress())
        assertNotEquals(URI(link).path, URI(again).path)
        assertEquals(404, ask("/secret/shots").status)
        assertEquals(200, ask(URI(again).path + "shots").status)
    }

    @Test
    fun `each server has a token of its own`() {
        val links = List(2) {
            val other = PhoneServer(emptyMap(), log = {})
            other.start(InetAddress.getLoopbackAddress()).also { other.stop() }
        }
        assertFalse(links[0].substringAfterLast(":") == links[1].substringAfterLast(":"))
        assertTrue(links[0], Regex("http://.+:\\d+/[\\w-]{12}/").matches(links[0]))
    }

    /** As many zeros as anybody reads. */
    private object Zeros : InputStream() {
        override fun read(): Int = 0

        override fun read(into: ByteArray, from: Int, count: Int): Int = count
    }

    private companion object {
        const val ENDLESS = 1L shl 40
    }
}
