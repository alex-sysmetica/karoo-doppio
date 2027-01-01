package com.alex.karoo.doppio.app.shell.web

import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.PhoneLinks

/**
 * The screenshots and videos on a phone (KE-238): [all] of them as cards, [PER_PAGE] on a page, in
 * one of three sizes, to be picked by holding one and then deleted together. [one] is in the
 * middle of the screen over the blurred others, from where a finger, the arrow keys or the arrows
 * at the sides go on to the next.
 *
 * The large picture is in the page itself, as a `data:` address: put there by the server on a page
 * of its own, else by the script. An iPhone then shares the picture, by AirDrop too; of one with an
 * address it shares the address, which is dead once the link is closed. The browser's own Share
 * button does not exist here: browsers keep it to pages with a certificate. So a picture is shared
 * by holding it. The button saves the file, which an iPhone puts into its downloads.
 *
 * The cards have addresses, and load as they come into sight: a page with all pictures in it would
 * take many megabytes of the memory that the ride fields share.
 */
class ShotsWebPage(
    private val t: Strings,
    private val clock24h: Boolean,
    look: WebLook,
    private val storage: WebStorage? = null,
) {
    private val page = WebPage(t, look, storage)

    /** What the menu says of the storage, on its own: a page asks for it after a [DELETE]. */
    fun storage(): String = storage?.let(page::used).orEmpty()

    /**
     * [PER_PAGE] of all [shots], [from] the one with this id on, or the first ones. Its address is
     * `…/shots`. A page goes by its first one, not by a number: after some were deleted on the page
     * before, a number would skip as many.
     */
    fun all(shots: List<CaptureItem>, from: String? = null): String =
        page(shots, maxOf(0, shots.indexOfFirst { it.id == from }), "./", null, null)

    /** The first page of all [shots] at the address of one that is gone: `…/shots/<id>`. */
    fun instead(shots: List<CaptureItem>): String = page(shots, 0, "../", null, null)

    /**
     * The page of [shots] that has [shot], with it over the others: `…/shots/<id>`. [picture]: a
     * screenshot as a `data:` address, `null` for a video.
     */
    fun one(shots: List<CaptureItem>, shot: CaptureItem, picture: String?): String {
        val at = shots.indexOf(shot)
        return page(shots, at - at % PER_PAGE, "../", shot, picture)
    }

    /** The page of [shots] that begins with the one at [start]. */
    private fun page(
        shots: List<CaptureItem>,
        start: Int,
        up: String,
        shown: CaptureItem?,
        picture: String?,
    ): String {
        val here = shots.drop(start).take(PER_PAGE)
        val body = if (here.isEmpty()) {
            "<main><div class=\"head\"><h1>${word(StringIds.SHOTS)}</h1></div>" +
                "<p class=\"text\">${word(StringIds.WEB_EMPTY)}</p></main>"
        } else {
            "<main data-ask=\"${word(StringIds.WEB_DELETE_ASK)}\" " +
                "data-ask-many=\"${word(StringIds.WEB_DELETE_MANY)}\" " +
                "data-yes=\"${word(StringIds.SHOTS_DELETE)}\" " +
                "data-keep-many=\"${word(StringIds.WEB_KEEP_MANY)}\" " +
                "data-picked=\"${word(StringIds.WEB_PICKED)}\">" +
                "${SIZES.joinToString("") { it.input }}<div class=\"head\">" +
                "<h1>${word(StringIds.SHOTS)}</h1>${sizes()}${picked()}</div>" +
                here.withIndex().joinToString("\n", "<div class=\"grid\">", "</div>") { (i, shot) ->
                    card(shot, "${start + i + 1} / ${shots.size}")
                } + "${turns(shots, start)}</main>${view(shots, shown, picture)}"
        }
        val title = t[StringIds.SHOTS]
        return page.html(title, up, SITE, body, shown != null, picks = here.isNotEmpty())
    }

    /** [place]: which of them it is, as `2 / 5`. */
    private fun card(shot: CaptureItem, place: String): String {
        val at = "$SITE/${shot.id}"
        val label = label(shot)
        val src = "$at/${if (shot.video) STILL else FILE}"
        val film = if (!shot.video) "" else
            "<span class=\"play\">${WebIcons.PLAY}</span><span class=\"long\">${shot.length}</span>"
        val long = if (shot.video) " data-long=\"${shot.length}\"" else ""
        return "<div class=\"card\" data-id=\"${shot.id}\" data-place=\"$place\" " +
            "data-when=\"$label\"$long>" +
            "<a class=\"shot\" href=\"$at\" draggable=\"false\">" +
            "<img src=\"$src\" alt=\"$label\" loading=\"lazy\" draggable=\"false\">$film" +
            "<span class=\"mark\">${WebIcons.TICK}</span></a>" +
            "<div><span>$label</span><a class=\"glass round\" href=\"$at/$SAVE\" " +
            "aria-label=\"${word(StringIds.WEB_SAVE)}\">${WebIcons.SAVE}</a></div></div>"
    }

    /**
     * One of [shots], large: [shot], or a place that the script fills. The script puts the others
     * beside it, to be swiped to; without it the arrows open their pages.
     */
    private fun view(shots: List<CaptureItem>, shot: CaptureItem?, picture: String?): String {
        val i = shots.indexOf(shot)
        val at = "$SITE/${shot?.id}"
        val media = when {
            shot == null -> ""
            shot.video -> "<video controls playsinline muted preload=\"metadata\" " +
                "poster=\"$at/$STILL\" src=\"$at/$FILE\"></video>"
            else -> "<img src=\"${picture ?: "$at/$FILE"}\" alt=\"${label(shot)}\">"
        }
        val place = if (shot == null) "" else "${i + 1} / ${shots.size}"
        val newer = shots.getOrNull(i - 1).takeIf { shot != null }
        val older = shots.getOrNull(i + 1).takeIf { shot != null }
        return "<div class=\"view\" id=\"view\" role=\"dialog\" aria-modal=\"true\" " +
            "tabindex=\"-1\" data-id=\"${shot?.id.orEmpty()}\" " +
            "data-gone=\"${word(StringIds.WEB_GONE)}\"><p class=\"place\">$place</p>" +
            "<a class=\"glass round close\" href=\"$SITE\" " +
            "aria-label=\"${word(StringIds.WEB_CLOSE)}\">${WebIcons.CLOSE}</a>" +
            "<div class=\"track\"><div class=\"slide\">$media</div></div>" +
            side("left", newer, StringIds.WEB_NEWER, WebIcons.LEFT) +
            side("right", older, StringIds.WEB_OLDER, WebIcons.RIGHT) +
            "<p class=\"when\">${shot?.let(::label).orEmpty()}</p>" +
            "<div class=\"acts\"><a class=\"glass pill save\" href=\"$at/$SAVE\">" +
            "${WebIcons.SAVE}${word(StringIds.WEB_SAVE)}</a>" +
            "<button type=\"button\" class=\"glass round delete\" " +
            "aria-label=\"${word(StringIds.SHOTS_DELETE)}\">${WebIcons.BIN}</button></div></div>"
    }

    /** The arrow on the side [name] that goes on [to] another one; hidden where there is none. */
    private fun side(name: String, to: CaptureItem?, says: StringId, icon: String): String =
        "<a class=\"side $name\" href=\"$SITE/${to?.id.orEmpty()}\" " +
            "aria-label=\"${word(says)}\"${if (to == null) " hidden" else ""}>$icon</a>"

    private class Size(val id: String, val name: StringId, val icon: String, first: Boolean) {
        val input = "<input class=\"size\" type=\"radio\" name=\"size\" id=\"$id\"" +
            (if (first) " checked" else "") + ">"
    }

    private fun sizes(): String = SIZES.joinToString("", "<div class=\"sizes\">", "</div>") {
        "<label for=\"${it.id}\" title=\"${word(it.name)}\" aria-label=\"${word(it.name)}\">" +
            "${it.icon}</label>"
    }

    /** In place of the sizes while cards are being picked: what to do with them. */
    private fun picked(): String = "<div class=\"picked\">" +
        "<button type=\"button\" class=\"glass pill low all\">" +
        "${word(StringIds.WEB_PICK_ALL)}</button>" +
        "<button type=\"button\" class=\"glass round delete\" " +
        "aria-label=\"${word(StringIds.SHOTS_DELETE)}\">${WebIcons.BIN}</button>" +
        "<button type=\"button\" class=\"glass round done\" " +
        "aria-label=\"${word(StringIds.WEB_CLOSE)}\">${WebIcons.CLOSE}</button></div>"

    /** The ways to the page before the one that begins at [start], and to the one after it. */
    private fun turns(shots: List<CaptureItem>, start: Int): String {
        if (shots.size <= PER_PAGE) return ""
        fun turn(to: Int, text: StringId) = shots.getOrNull(to)?.let {
            "<a class=\"glass pill\" href=\"$SITE?$FROM=${it.id}\">${word(text)}</a>"
        }.orEmpty()
        val newer = if (start > 0) turn(maxOf(0, start - PER_PAGE), StringIds.WEB_NEWER) else ""
        return "<nav>$newer${turn(start + PER_PAGE, StringIds.WEB_OLDER)}</nav>"
    }

    private fun label(shot: CaptureItem): String = WebPage.text(shot.label(t.lang, clock24h))

    private fun word(id: StringId): String = WebPage.text(t[id])

    companion object {
        private const val SITE = PhoneLinks.SHOTS

        /** The parts of a link after a capture's id: to be shown, a video's still, to be saved. */
        const val FILE = "file"
        const val STILL = "still"
        const val SAVE = "save"

        /** The same for a `POST` that deletes it. */
        const val DELETE = "delete"

        /** The id of a page's first one, in the query. */
        const val FROM = "from"

        /** A year of screenshots is a few pages. */
        const val PER_PAGE = 60

        private val SIZES = listOf(
            Size("small", StringIds.WEB_SIZE_SMALL, WebIcons.SMALL, first = false),
            Size("medium", StringIds.WEB_SIZE_MEDIUM, WebIcons.MEDIUM, first = true),
            Size("large", StringIds.WEB_SIZE_LARGE, WebIcons.LARGE, first = false),
        )
    }
}
