package com.alex.karoo.doppio.kit.phone

import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * What a phone asks a [PhoneSite] for: the [path] inside the site, without a slash in front, empty
 * for its first page, and the [query] after the `?`. [post]: the phone asks for something to be
 * done, by a button of a page, and not only for a page or a file.
 */
data class PhoneRequest(
    val path: String,
    val query: Map<String, String> = emptyMap(),
    val post: Boolean = false,
)

/**
 * What it gets: [length] bytes of [type], read from what [open] gives. [saveAs]: the phone saves
 * them as a file of that name; `null`: it shows them. [keeps]: the same for as long as the link has
 * its token, and nothing of the rider's, so the phone may keep it and ask no second time. [open] is
 * called only when the bytes are sent, and whoever called it closes the stream.
 */
class PhoneAnswer(
    val type: String,
    val length: Long,
    val saveAs: String? = null,
    val keeps: Boolean = false,
    val open: () -> InputStream,
) {
    /** A page, and no picture, font or file of one. */
    val isPage: Boolean get() = type.startsWith("text/html")

    companion object {
        fun page(html: String): PhoneAnswer = bytes("text/html; charset=utf-8", html.toByteArray())

        fun bytes(type: String, bytes: ByteArray, keeps: Boolean = false): PhoneAnswer =
            PhoneAnswer(type, bytes.size.toLong(), keeps = keeps) { ByteArrayInputStream(bytes) }
    }
}

/**
 * One thing the extension shares with a phone, such as its screenshots: a few pages and files under
 * a name of its own in the address of [PhoneServer]. A new thing to share is a new site; the
 * server, the address and the QR code stay as they are.
 */
fun interface PhoneSite {
    /** Whether it does something for a [PhoneRequest.post]; any other site is only read. */
    val takesPosts: Boolean get() = false

    /** `null`: there is no such page. Called on a thread of the server's, several at once. */
    fun answer(request: PhoneRequest): PhoneAnswer?
}
