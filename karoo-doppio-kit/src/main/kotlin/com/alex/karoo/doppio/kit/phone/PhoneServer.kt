package com.alex.karoo.doppio.kit.phone

import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * A small web server on the Karoo for a phone on the same Wi-Fi: the phone needs no app and no
 * internet, only the link, which the rider gives it as a QR code.
 *
 * The link is `http://<Karoo>:<port>/<token>/<site>/<path>`. [sites]: each site by its name in the
 * link. The token is what lets a phone in: 72 random bits, new with each server and after [renew].
 * Without it there is nothing but the page [lost]. The connection itself is not encrypted, as a Karoo can have no
 * certificate a browser trusts. So the server runs only while the rider wants it, on the Wi-Fi's
 * address alone. It takes `GET` and `HEAD`, and `POST` for a site that says so; what a phone sends
 * with one is not read yet.
 *
 * It runs in the process that draws the ride, so nothing a phone asks for may end it: a site that
 * fails is an answer of its own. [lost] is the page for whoever opens a link that leads nowhere,
 * as one from before the app began anew: a browser would show an empty white one.
 *
 * [stuckMs]: how long a phone may take nothing before its place goes to another one.
 *
 * [start] and [stop] come from one thread at a time, never from the main one.
 */
class PhoneServer(
    private val sites: Map<String, PhoneSite>,
    private val log: (String) -> Unit,
    private val lost: () -> PhoneAnswer? = { null },
    token: String = newToken(),
    private val stuckMs: Long = 30_000,
) {
    private var running: Running? = null

    @Volatile
    private var token = token

    /** From the next [start] on the links given out before lead nowhere. */
    fun renew() {
        token = newToken()
    }

    /** It listens. Android ends that by itself when the address goes away. */
    val alive: Boolean get() = running?.alive == true

    /** Something goes over to a phone right now, as a video that it saves. */
    val sending: Boolean get() = running?.sending == true

    /**
     * Listens on [address] and returns the link that the names of the sites follow, with a slash at
     * its end. Listening already, it stops there first.
     *
     * @throws IOException when the address cannot be listened on.
     */
    fun start(address: InetAddress): String {
        stop()
        val socket = listen(address)
        running = Running(socket).also(Running::begin)
        return "http://${PhoneAddress.host(address)}:${socket.localPort}/$token/"
    }

    /** Ends at once, also what is being sent. */
    fun stop() {
        running?.end()
        running = null
    }

    /** The port that a phone's open page still has from before, or any free one. */
    private fun listen(address: InetAddress): ServerSocket = try {
        bound(address, PORT)
    } catch (_: IOException) {
        bound(address, 0)
    }

    private fun bound(address: InetAddress, port: Int): ServerSocket {
        val socket = ServerSocket()
        try {
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(address, port), WAITING)
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        return socket
    }

    /** One run of the server, from [begin] to [end]. */
    private inner class Running(private val socket: ServerSocket) {
        private val open = HashSet<Socket>()

        /** Those a worker is busy with, each with the moment at which bytes last went over it. */
        private val served = HashMap<Socket, Long>()
        private val workers = ThreadPoolExecutor(
            WORKERS, WORKERS, 10, TimeUnit.SECONDS, LinkedBlockingQueue(IN_LINE),
        ) { Thread(it, "phone-link").apply { isDaemon = true } }
            .apply { allowCoreThreadTimeOut(true) }

        val alive: Boolean get() = !socket.isClosed

        val sending: Boolean
            get() = synchronized(served) {
                served.values.any { System.nanoTime() - it < STILL_NS }
            }

        fun begin() {
            Thread(::accept, "phone-link-door").apply { isDaemon = true }.start()
        }

        fun end() {
            socket.close()
            workers.shutdown()
            synchronized(open) { open.toList() }.forEach(Socket::close)
        }

        private fun accept() {
            while (!socket.isClosed) {
                val phone = try {
                    socket.accept()
                } catch (_: IOException) {
                    // Closed by end(), or by Android as the address went: it fails for good then.
                    socket.close()
                    break
                }
                synchronized(open) { open += phone }
                dropStuck()
                try {
                    workers.execute { serve(phone) }
                } catch (_: RejectedExecutionException) {
                    // The line is full, or it is the end.
                    close(phone)
                }
            }
        }

        private fun moved(phone: Socket) =
            synchronized(served) { served[phone] = System.nanoTime() }

        /**
         * When all workers are busy, ends the connections over which nothing has gone for a while.
         * Writing has no time limit, so a phone that went off in the middle of a video would hold
         * its worker for minutes. One that only paused it asks for the rest again.
         */
        private fun dropStuck() {
            val late = System.nanoTime() - stuckMs * 1_000_000
            val stuck = synchronized(served) {
                if (served.size < WORKERS) return
                served.filterValues { it < late }.keys
            }
            stuck.forEach(Socket::close)
        }

        @Suppress("TooGenericExceptionCaught")
        private fun serve(phone: Socket) {
            moved(phone)
            try {
                phone.soTimeout = PATIENCE_MS
                val input = phone.getInputStream().buffered()
                val sent = Watched(phone.getOutputStream()) { moved(phone) }
                val out = BufferedOutputStream(sent, CHUNK)
                val head = Head.read(input)
                if (head != null) reply(Reply(out, head), head)
                out.flush()
            } catch (_: IOException) {
                // The phone left, or said nothing for too long.
            } catch (e: RuntimeException) {
                log("phone.link answer failed: $e")
            } catch (e: OutOfMemoryError) {
                log("phone.link answer failed: $e")
            } finally {
                synchronized(served) { served -= phone }
                close(phone)
            }
        }

        private fun close(phone: Socket) {
            synchronized(open) { open -= phone }
            try {
                phone.close()
            } catch (_: IOException) {
                // Closed is closed.
            }
        }
    }

    /** Without the token there is nothing, whatever the phone asks. */
    private fun reply(reply: Reply, head: Head) {
        val parts = head.path.removePrefix("/").split('/', limit = 3)
        val site = if (parts.size < 2 || !same(parts[0], token)) null else sites[parts[1]]
        val post = head.method == "POST"
        when {
            site == null -> reply.nothing(nowhere(head))
            !post && head.method != "GET" && head.method != "HEAD" -> reply.refused()
            post && !site.takesPosts -> reply.refused()
            else -> {
                val path = parts.getOrElse(2) { "" }.trimEnd('/')
                val answer = answer(parts[1], site, PhoneRequest(path, head.query, post))
                if (answer == null) reply.nothing(nowhere(head)) else reply.send(answer)
            }
        }
    }

    /** The page for a person, and nothing for a picture that a page misses. */
    private fun nowhere(head: Head): PhoneAnswer? = if (head.wantsPage) lost() else null

    /** What [site] gives. It may fail in any way, as on a file that went away meanwhile. */
    @Suppress("TooGenericExceptionCaught")
    private fun answer(name: String, site: PhoneSite, request: PhoneRequest): PhoneAnswer? = try {
        site.answer(request)
    } catch (e: IOException) {
        log("phone.site $name failed: $e")
        null
    } catch (e: RuntimeException) {
        log("phone.site $name failed: $e")
        null
    } catch (e: OutOfMemoryError) {
        log("phone.site $name failed: $e")
        null
    }

    companion object {
        private const val PORT = 8080

        /** As many as a phone's browser opens at once, and as many again for a second phone. */
        private const val WORKERS = 12

        /** How many more wait for their turn: a browser asks no second time for a picture. */
        private const val IN_LINE = 64
        private const val WAITING = 64
        private const val PATIENCE_MS = 10_000

        /** A phone that has taken nothing for so long takes nothing now. */
        private const val STILL_NS = 2_000_000_000L
        internal const val CHUNK = 32 * 1024

        private const val TOKEN_BYTES = 9

        private fun newToken(): String {
            val bytes = ByteArray(TOKEN_BYTES).also(SecureRandom()::nextBytes)
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }

        /** Takes as long for a wrong first letter as for a wrong last one. */
        private fun same(a: String, b: String): Boolean =
            java.security.MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
    }
}

/** [to], which tells [moved] of each time it could write. */
private class Watched(private val to: OutputStream, private val moved: () -> Unit) :
    OutputStream() {
    override fun write(byte: Int) = write(byteArrayOf(byte.toByte()))

    override fun write(bytes: ByteArray, from: Int, count: Int) {
        to.write(bytes, from, count)
        moved()
    }

    override fun flush() = to.flush()
}

/**
 * The first lines of a request. [method], [path] and [query] of its first line, decoded; [range]:
 * the bytes it wants of a file, as its header says it. [wantsPage]: a browser opens the address
 * itself, and does not only load something for a page.
 */
internal class Head(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val range: String?,
    val wantsPage: Boolean = false,
) {
    companion object {
        private const val LONGEST = 8 * 1024

        /** For all of it together: one letter now and then keeps nobody else waiting. */
        private const val LONGEST_NS = 10_000_000_000L

        /**
         * `null`: no request, as from a browser that opened a connection and did not need it.
         * [from] has a buffer, and is read up to the end of the head and no further.
         */
        fun read(from: InputStream): Head? {
            val lines = lines(from) ?: return null
            val first = lines.firstOrNull()?.split(' ') ?: return null
            if (first.size != 3 || !first[2].startsWith("HTTP/1.")) return null
            val target = first[1]
            fun header(name: String): String? =
                lines.drop(1).firstOrNull { it.startsWith("$name:", ignoreCase = true) }
                    ?.substringAfter(':')?.trim()
            return try {
                Head(
                    method = first[0],
                    path = decoded(target.substringBefore('?').replace("+", "%2B")),
                    query = query(target.substringAfter('?', "")),
                    range = header("range"),
                    wantsPage = header("accept")?.contains("text/html") == true,
                )
            } catch (_: IllegalArgumentException) {
                // A % that starts no byte.
                null
            }
        }

        private fun query(text: String): Map<String, String> =
            text.split('&').filter(String::isNotEmpty).associate {
                decoded(it.substringBefore('=')) to decoded(it.substringAfter('=', ""))
            }

        private fun decoded(text: String): String = URLDecoder.decode(text, "UTF-8")

        /** The lines up to the empty one; `null` when they never end or are too long. */
        private fun lines(from: InputStream): List<String>? {
            val text = StringBuilder()
            val end = System.nanoTime() + LONGEST_NS
            while (!text.endsWith("\r\n\r\n")) {
                val byte = from.read()
                val late = System.nanoTime() - end > 0
                if (byte < 0 || late || text.length >= LONGEST) return null
                text.append(byte.toChar())
            }
            return text.trimEnd().split("\r\n")
        }
    }
}

/** Writes the answer to [head] to [out], in HTTP/1.1, one for each connection. */
internal class Reply(private val out: OutputStream, private val head: Head) {
    /** There is no such thing; [page] says so to a person. */
    fun nothing(page: PhoneAnswer? = null) {
        if (page == null) return plain("404 Not Found")
        val lines = listOf("Content-Type: ${page.type}", "Content-Length: ${page.length}")
        head("404 Not Found", lines)
        if (head.method != "HEAD") page.open().use { copy(it, 0, page.length) }
    }

    fun refused() = plain("405 Method Not Allowed", listOf("Allow: GET, HEAD"))

    private fun plain(status: String, more: List<String> = emptyList()) {
        head(status, listOf("Content-Length: 0") + more)
    }

    /** The whole file, or the part of it that a phone asks for: iPhones play a video in parts. */
    fun send(answer: PhoneAnswer) {
        val asked = head.range
        val part = if (asked == null) 0 until answer.length else part(asked, answer.length)
        if (part == null) {
            val all = "Content-Range: bytes */${answer.length}"
            return plain("416 Range Not Satisfiable", listOf(all))
        }
        val whole = part == 0 until answer.length
        val size = part.last - part.first + 1
        val lines = listOfNotNull(
            "Content-Type: ${answer.type}",
            "Content-Length: $size",
            "Accept-Ranges: bytes",
            "Content-Range: bytes ${part.first}-${part.last}/${answer.length}".takeIf { !whole },
            answer.saveAs?.let {
                "Content-Disposition: attachment; filename*=UTF-8''${escaped(it)}"
            },
        )
        val status = if (whole) "200 OK" else "206 Partial Content"
        val kept = if (answer.keeps) KEPT else NOT_KEPT
        if (head.method == "HEAD") return head(status, lines, kept)
        val from = try {
            answer.open()
        } catch (_: IOException) {
            // It went away since it was listed.
            return nothing()
        }
        from.use {
            head(status, lines, kept)
            copy(it, part.first, size)
        }
    }

    private fun head(status: String, lines: List<String>, kept: String = NOT_KEPT) {
        val all = listOf("HTTP/1.1 $status") + lines + kept + ALWAYS
        out.write(all.joinToString("\r\n", postfix = "\r\n\r\n").toByteArray())
    }

    private fun copy(from: InputStream, start: Long, size: Long) {
        val chunk = ByteArray(PhoneServer.CHUNK)
        var skip = start
        while (skip > 0) skip -= read(from, chunk, skip)
        var left = size
        while (left > 0) {
            val n = read(from, chunk, left)
            out.write(chunk, 0, n)
            left -= n
        }
    }

    /** At least one byte: a file shorter than it said would leave the phone waiting. */
    private fun read(from: InputStream, chunk: ByteArray, most: Long): Int {
        val n = from.read(chunk, 0, minOf(most, chunk.size.toLong()).toInt())
        return if (n > 0) n else throw EOFException()
    }

    companion object {
        /** What is the rider's is kept nowhere on the way; a style or a font for a day. */
        private const val NOT_KEPT = "Cache-Control: no-store"
        private const val KEPT = "Cache-Control: private, max-age=86400"

        /** Nothing is guessed, told to others or loaded from elsewhere. */
        private val ALWAYS = listOf(
            "Connection: close",
            "X-Content-Type-Options: nosniff",
            "Referrer-Policy: no-referrer",
            "Content-Security-Policy: default-src 'none'; img-src 'self' data:; " +
                "media-src 'self'; font-src 'self'; style-src 'self' 'unsafe-inline'; " +
                "script-src 'self'; connect-src 'self'; form-action 'self'; frame-ancestors 'none'",
        )

        /** `bytes=5-9`, `bytes=5-` or `bytes=-5`, of [length]; `null`: there is no such part. */
        internal fun part(asked: String, length: Long): LongRange? {
            val spec = asked.removePrefix("bytes=")
            if (spec == asked) return 0 until length
            // Of several parts the first one: no browser asks for more to play a video.
            val from = spec.substringBefore(',').substringBefore('-').trim().toLongOrNull()
            val to = spec.substringBefore(',').substringAfter('-', "").trim().toLongOrNull()
            val range = when {
                from != null -> from..minOf(to ?: Long.MAX_VALUE, length - 1)
                to != null && to > 0 -> maxOf(0, length - to) until length
                else -> return null
            }
            return range.takeUnless(LongRange::isEmpty)
        }

        private fun escaped(name: String): String =
            URLEncoder.encode(name, "UTF-8").replace("+", "%20").replace("*", "%2A")
    }
}
