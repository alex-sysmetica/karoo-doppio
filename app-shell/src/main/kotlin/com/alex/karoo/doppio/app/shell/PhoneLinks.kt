package com.alex.karoo.doppio.app.shell

/**
 * What the page On your phone can show a QR code for (KE-238), as the link's end after the address
 * of the server on the Karoo. The first part names the site that answers, so a new thing to share
 * is a new name here and a site for it: the page, the code and the server stay as they are.
 */
object PhoneLinks {
    /** The site of the screenshots and videos. */
    const val SHOTS = "shots"

    /** The page of the one screenshot or video [id]. */
    fun shot(id: String): String = "$SHOTS/$id"

    /** What the question about several of them is about: [ids], in place of a link's one. */
    fun several(ids: Collection<String>): String = "$SHOTS/${ids.joinToString(",")}"

    /** The ids in a link of [shot] or [several]. */
    fun idsOf(link: String?): List<String> =
        link.orEmpty().substringAfter('/', "").split(',').filter(String::isNotEmpty)

    /** Whether [text] is a link of [several], or of [shot]. */
    fun isSeveral(text: String): Boolean = SEVERAL.matches(text)

    /** Whether [link] can be the end of a link: what a saved stack holds is not trusted. */
    fun known(link: String): Boolean = FORM.matches(link)

    private val FORM = Regex("$SHOTS(/[sv][0-9]{1,18})?")
    private val SEVERAL = Regex("$SHOTS/[sv][0-9]{1,18}(,[sv][0-9]{1,18})*")
}
