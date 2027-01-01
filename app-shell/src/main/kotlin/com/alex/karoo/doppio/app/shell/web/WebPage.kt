package com.alex.karoo.doppio.app.shell.web

import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import java.util.Locale

/**
 * The colours of a page on a phone by day or at night, each `#RRGGBB`: those of the app's palette
 * with the same names, and [accent], the rider's own.
 */
data class WebTones(
    val page: String,
    val ground: String,
    val text: String,
    val muted: String,
    val line: String,
    val accent: String,
    val onAccent: String,
)

/**
 * Both looks of a page: the phone has it in one, until the other is picked there. [jersey]: the
 * rider's colour in the gallery.
 */
data class WebLook(val day: WebTones, val night: WebTones, val jersey: String)

/**
 * How much of the Karoo's storage is in use, in bytes: [used] of [total], and [own], what Doppio
 * keeps of what the pages show.
 */
data class WebStorage(val used: Long, val total: Long, val own: Long)

/**
 * The frame of every page that Doppio shows on a phone (KE-238), whatever it shares: the bar with
 * the name, the menu of settings and the button that stops the link, the gallery under it,
 * and the page's own body. How it looks is in `assets/web/page.css`, what it does by itself in
 * `page.js`; each page works without the script too.
 *
 * Every address in a page is seen from the token's folder on, whatever the page's own is: a `base`
 * says so, and it stays when the script changes the address.
 */
class WebPage(
    private val t: Strings,
    private val look: WebLook,
    private val storage: WebStorage? = null,
) {
    /**
     * A page called [title] with [body], in HTML. [up]: the way from its address to the token's
     * folder. [files]: the site there that has the page's files. [shown]: it opens with one thing
     * over the others. [picks]: it has things to be picked.
     */
    fun html(
        title: String,
        up: String,
        files: String,
        body: String,
        shown: Boolean = false,
        picks: Boolean = false,
    ): String = frame(
        title = "${text(title)} · ${word(StringIds.DOPPIO)}",
        up = up,
        files = files,
        mark = if (shown) " class=\"showing\"" else "",
        body = """
            <header class="top"><img src="$files/$ICON" alt=""><b>${word(StringIds.DOPPIO)}</b>
            ${settings(picks)}
            <form method="post" action="$STOP" data-ask="${word(StringIds.WEB_STOP_ASK)}"
            data-yes="${word(StringIds.WEB_STOP)}" data-gone="${word(StringIds.WEB_STOP_GONE)}">
            <button class="glass pill low">
            ${WebIcons.UNPLUG}${word(StringIds.WEB_STOP)}</button></form></header>
            $GALLERY
            $body
            ${question()}
            ${away()}
        """.trimIndent(),
    )

    /** What the script shows while the Karoo does not answer, and for a moment when it is back. */
    private fun away(): String = "<div id=\"lost\" role=\"status\" hidden>${WebIcons.UNPLUG}" +
        "<p class=\"gone\"><b>${word(StringIds.WEB_AWAY)}</b>${word(StringIds.WEB_AWAY_NOTE)}</p>" +
        "<p class=\"old\"><b>${word(StringIds.WEB_OLD)}</b>${word(StringIds.WEB_OLD_NOTE)}</p>" +
        "<p class=\"back\"><b>${word(StringIds.WEB_BACK)}</b></p></div>"

    /** What the script asks before it stops or deletes something, in a pane over all else. */
    private fun question(): String = "<dialog id=\"ask\" data-failed=\"" +
        "${word(StringIds.WEB_FAILED)}\" data-gone=\"${word(StringIds.WEB_GONE)}\"><p></p><div>" +
        "<button type=\"button\" class=\"glass pill no\">${word(StringIds.PHONE_KEEP)}</button>" +
        "<button type=\"button\" class=\"glass pill yes\"></button></div></dialog>"

    /**
     * The last page, once the phone has stopped the link. The Karoo stays for it a little longer:
     * its picture is a new one.
     */
    fun goodbye(files: String): String = frame(
        title = word(StringIds.DOPPIO),
        up = "./",
        files = files,
        mark = "",
        body = """
            <header class="top"><img src="$files/$ICON" alt="">
            <b>${word(StringIds.DOPPIO)}</b></header>
            $GALLERY_DONE
            <main><div class="head"><h1>${word(StringIds.WEB_CLOSED)}</h1></div>
            <p class="text">${word(StringIds.WEB_CLOSED_NOTE)}</p></main>
        """.trimIndent(),
    )

    /**
     * The page for a link that leads nowhere, as one from before the app began anew. Under it no
     * file can be had either, so it brings the little it needs.
     */
    fun lost(): String = """
<!DOCTYPE html>
<html lang="${t.lang.value}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light dark">
<title>${word(StringIds.DOPPIO)}</title>
<style>:root{${tones(look.day)}}
@media(prefers-color-scheme:dark){:root{${tones(look.night)}}}
body{display:grid;place-content:center;min-height:90vh;margin:0 28px;background:var(--page);
color:var(--text);font:500 17px/1.45 system-ui,sans-serif;text-align:center}
svg{width:64px;margin:0 auto;fill:none;stroke:var(--accent);stroke-width:2}
h1{font-size:26px;margin:18px 0 6px}p{margin:0;color:var(--muted)}</style>
</head>
<body>${WebIcons.UNPLUG}<h1>${word(StringIds.WEB_OLD)}</h1>
<p>${word(StringIds.WEB_OLD_NOTE)}</p></body>
</html>
""".trimStart()

    private fun frame(title: String, up: String, files: String, mark: String, body: String) = """
<!DOCTYPE html>
<html lang="${t.lang.value}"$mark>
<head>
<meta charset="utf-8">
<base href="$up">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="color-scheme" content="light dark">
<title>$title</title>
<link rel="icon" href="$files/$ICON">
<style>:root{${tones(look.day)}}
@media(prefers-color-scheme:dark){:root:not([data-theme=light]){${tones(look.night)}}}
:root[data-theme=dark]{${tones(look.night)}}</style>
<script src="$files/$SCRIPT"></script>
<link rel="stylesheet" href="$files/$STYLE">
</head>
<body>
$body
</body>
</html>
""".trimStart()

    private fun tones(of: WebTones): String =
        "--page:${of.page};--ground:${of.ground};--text:${of.text};--muted:${of.muted};" +
            "--line:${of.line};--accent:${of.accent};--on:${of.onAccent};" +
            "--jersey:${look.jersey}"

    /**
     * What can be set on the phone, which the script keeps there: light or dark, as the phone has
     * it until one is picked, and the side of the button that closes what is open over the page.
     * Above them, where the page has [picks], the way to pick some without holding one; below, how
     * full the Karoo is. Without the script it could do nothing, and page.css hides it.
     */
    private fun settings(picks: Boolean): String = "<details class=\"settings\">" +
        "<summary class=\"glass round\" aria-label=\"${word(StringIds.SETTINGS)}\">" +
        "${WebIcons.CHAINRING}</summary><div class=\"menu\">" +
        (if (picks) pick() else "") +
        setting(
            "theme",
            StringIds.WEB_THEME,
            Pick("auto", StringIds.NIGHT_AUTO, WebIcons.AUTO),
            Pick("light", StringIds.NIGHT_IDLE_LIGHT, WebIcons.SUN),
            Pick("dark", StringIds.NIGHT_IDLE_DARK, WebIcons.MOON),
        ) +
        setting(
            "close",
            StringIds.WEB_CLOSE_SIDE,
            Pick("left", StringIds.WEB_LEFT, WebIcons.CLOSE_LEFT),
            Pick("right", StringIds.WEB_RIGHT, WebIcons.CLOSE_RIGHT),
        ) + (storage?.let { "<div class=\"storage\">${used(it)}</div>" } ?: "") +
        "</div></details>"

    private fun pick(): String = "<button type=\"button\" class=\"pick\">${WebIcons.PICK}" +
        "<span>${word(StringIds.WEB_PICK)}</span></button>"

    /** How full the Karoo is, as a bar and in words, and what of it is Doppio's. */
    fun used(of: WebStorage): String {
        val share = if (of.total > 0) (of.used * 100 / of.total).coerceIn(0, 100) else 0
        val line = t.format(StringIds.WEB_STORAGE_USED, size(of.used), size(of.total))
        val own = t.format(StringIds.WEB_STORAGE_OWN, size(of.own))
        return "<p>${word(StringIds.WEB_STORAGE)}</p>" +
            "<svg class=\"bar\" viewBox=\"0 0 100 1\" preserveAspectRatio=\"none\" " +
            "aria-hidden=\"true\"><path d=\"M0 0H100V1H0Z\"/>" +
            "<path d=\"M0 0H${share}V1H0Z\"/></svg>" +
            "<small>${text(line)}</small><small>${text(own)}</small>"
    }

    /** [bytes] in GB, or in MB below one, as the storage of a phone is counted: by thousands. */
    private fun size(bytes: Long): String {
        val large = bytes >= GB
        val number = "%.1f".format(Locale(t.lang.value), bytes.toDouble() / if (large) GB else MB)
        return t.format(if (large) StringIds.WEB_GB else StringIds.WEB_MB, number)
    }

    private class Pick(val id: String, val name: StringId, val icon: String)

    /** One setting, [id] for the script, with its [picks] under its [name]. */
    private fun setting(id: String, name: StringId, vararg picks: Pick): String =
        "<div role=\"radiogroup\" aria-label=\"${word(name)}\"><p>${word(name)}</p>" +
            picks.joinToString("") {
                "<button type=\"button\" role=\"radio\" data-set=\"$id\" " +
                    "data-pick=\"${it.id}\">${it.icon}<span>${word(it.name)}</span>" +
                    "${WebIcons.TICK}</button>"
            } + "</div>"

    private fun word(id: StringId): String = text(t[id])

    companion object {
        /** The files every page needs, by their names in a link. */
        const val ICON = "icon"
        const val STYLE = "style"
        const val SCRIPT = "script"

        /** The site that stops the link, by its name in a link. */
        const val STOP = "stop"

        private const val MB = 1_000_000L
        private const val GB = 1_000 * MB

        /**
         * Riders who photograph a picture of Doppio: one of them wears the rider's colour. The
         * layers are page.css's, in the crop and the light that the page has.
         */
        private const val GALLERY = "<div class=\"hero\"><i></i><i></i><i></i></div>"

        /** The same gallery once the link is closed: the phones are down, and the riders go. */
        private const val GALLERY_DONE = "<div class=\"hero done\"><i></i><i></i><i></i></div>"

        /** [plain] as HTML has it, in a text or in an attribute. */
        fun text(plain: String): String = plain
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}

/** The signs on a phone's page, as SVG: lines in the colour of the words beside them. */
internal object WebIcons {
    private fun lines(path: String) =
        "<svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"$path\"/></svg>"

    /** A plug and its socket, pulled apart, with sparks over the gap. */
    const val UNPLUG = "<svg viewBox=\"0 0 24 24\" aria-hidden=\"true\">" +
        "<path d=\"M0 13.5H4M9 11H12M9 16H12M20.5 13.5H24\"/>" +
        "<path d=\"M9.8 2.6L11.2 5.6M13.4 1.2V4.6M17 2.6L15.6 5.6\"/>" +
        "<path fill=\"currentColor\" d=\"M4 9H9V18H4ZM15.5 9H20.5V18H15.5Z\"/></svg>"
    val BIN = lines("M3 6H21M9 6V2.5H15V6M5.5 6L6.5 21.5H17.5L18.5 6M10 10V17.5M14 10V17.5")
    val PICK = lines("M12 2.5a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19M7.5 12.3L10.8 15.6L16.5 9")
    val SAVE = lines("M12 3V15.5M6.5 10.5L12 16L17.5 10.5M4 20.5H20")
    val CLOSE = lines("M5 5L19 19M19 5L5 19")
    val LEFT = lines("M15.5 3.5L7 12L15.5 20.5")
    val RIGHT = lines("M8.5 3.5L17 12L8.5 20.5")
    val PLAY = lines("M5 3L20 12L5 21Z")
    val TICK = lines("M4 12.5L9.5 18L20 6.5")
    val SUN = lines(
        "M7.5 12a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0-9 0M12 1.5V4M12 20V22.5M1.5 12H4M20 12H22.5" +
            "M4.6 4.6L6.3 6.3M17.7 17.7L19.4 19.4M19.4 4.6L17.7 6.3M6.3 17.7L4.6 19.4",
    )
    val MOON = lines("M20.5 14.5A9 9 0 0 1 9.5 3.5A9 9 0 1 0 20.5 14.5Z")

    /** A page with the cross in one of its upper corners. */
    val CLOSE_LEFT = lines("M3 3H21V21H3ZM6.5 6.5L11 11M11 6.5L6.5 11")
    val CLOSE_RIGHT = lines("M3 3H21V21H3ZM13 6.5L17.5 11M17.5 6.5L13 11")

    /** The site's gear: a bike's chainring, twenty teeth and four arms. */
    val CHAINRING = "<svg class=\"ring\" viewBox=\"0 0 24 24\" aria-hidden=\"true\">" +
        "<path fill-rule=\"evenodd\" d=\"" + (
            "M11.08 1.39L11.18 0.67Q11.23 0.33 11.58 0.33L12.42 0.33Q12.77 0.33 12.82 " +
            "0.67L12.92 1.39A1.04 1.04 0 0 0 14.4 1.63L14.72 0.97Q14.88 0.66 15.21 0.77L16 " +
            "1.03Q16.34 1.13 16.28 1.48L16.15 2.19A1.04 1.04 0 0 0 17.49 2.88L18 2.36Q18.24 " +
            "2.1 18.52 2.31L19.2 2.8Q19.48 3.01 19.32 3.32L18.98 3.96A1.04 1.04 0 0 0 20.04 " +
            "5.02L20.68 4.68Q20.99 4.52 21.2 4.8L21.69 5.48Q21.9 5.76 21.64 6L21.12 6.51A1.04 " +
            "1.04 0 0 0 21.81 7.85L22.52 7.72Q22.87 7.66 22.97 8L23.23 8.79Q23.34 9.12 23.03 " +
            "9.28L22.37 9.6A1.04 1.04 0 0 0 22.61 11.08L23.33 11.18Q23.67 11.23 23.67 " +
            "11.58L23.67 12.42Q23.67 12.77 23.33 12.82L22.61 12.92A1.04 1.04 0 0 0 22.37 " +
            "14.4L23.03 14.72Q23.34 14.88 23.23 15.21L22.97 16Q22.87 16.34 22.52 16.28L21.81 " +
            "16.15A1.04 1.04 0 0 0 21.12 17.49L21.64 18Q21.9 18.24 21.69 18.52L21.2 " +
            "19.2Q20.99 19.48 20.68 19.32L20.04 18.98A1.04 1.04 0 0 0 18.98 20.04L19.32 " +
            "20.68Q19.48 20.99 19.2 21.2L18.52 21.69Q18.24 21.9 18 21.64L17.49 21.12A1.04 " +
            "1.04 0 0 0 16.15 21.81L16.28 22.52Q16.34 22.87 16 22.97L15.21 23.23Q14.88 23.34 " +
            "14.72 23.03L14.4 22.37A1.04 1.04 0 0 0 12.92 22.61L12.82 23.33Q12.77 23.67 12.42 " +
            "23.67L11.58 23.67Q11.23 23.67 11.18 23.33L11.08 22.61A1.04 1.04 0 0 0 9.6 " +
            "22.37L9.28 23.03Q9.12 23.34 8.79 23.23L8 22.97Q7.66 22.87 7.72 22.52L7.85 " +
            "21.81A1.04 1.04 0 0 0 6.51 21.12L6 21.64Q5.76 21.9 5.48 21.69L4.8 21.2Q4.52 " +
            "20.99 4.68 20.68L5.02 20.04A1.04 1.04 0 0 0 3.96 18.98L3.32 19.32Q3.01 19.48 2.8 " +
            "19.2L2.31 18.52Q2.1 18.24 2.36 18L2.88 17.49A1.04 1.04 0 0 0 2.19 16.15L1.48 " +
            "16.28Q1.13 16.34 1.03 16L0.77 15.21Q0.66 14.88 0.97 14.72L1.63 14.4A1.04 1.04 0 " +
            "0 0 1.39 12.92L0.67 12.82Q0.33 12.77 0.33 12.42L0.33 11.58Q0.33 11.23 0.67 " +
            "11.18L1.39 11.08A1.04 1.04 0 0 0 1.63 9.6L0.97 9.28Q0.66 9.12 0.77 8.79L1.03 " +
            "8Q1.13 7.66 1.48 7.72L2.19 7.85A1.04 1.04 0 0 0 2.88 6.51L2.36 6Q2.1 5.76 2.31 " +
            "5.48L2.8 4.8Q3.01 4.52 3.32 4.68L3.96 5.02A1.04 1.04 0 0 0 5.02 3.96L4.68 " +
            "3.32Q4.52 3.01 4.8 2.8L5.48 2.31Q5.76 2.1 6 2.36L6.51 2.88A1.04 1.04 0 0 0 7.85 " +
            "2.19L7.72 1.48Q7.66 1.13 8 1.03L8.79 0.77Q9.12 0.66 9.28 0.97L9.6 1.63A1.04 1.04 " +
            "0 0 0 11.08 1.39ZM11.77 3.43A8.57 8.57 0 0 1 19.83 8.52L14.45 7.89Q14.1 7.85 " +
            "13.76 7.78L12.29 7.5Q11.8 7.4 11.8 6.9ZM9.69 4.58Q9.73 4.2 10.11 4.2L10.15 " +
            "4.2Q10.53 4.2 10.53 4.58L10.53 5.92Q10.53 6.3 10.15 6.3L9.86 6.3Q9.48 6.3 9.53 " +
            "5.92ZM20.57 11.77A8.57 8.57 0 0 1 15.48 19.83L16.11 14.45Q16.15 14.1 16.22 " +
            "13.76L16.5 12.29Q16.6 11.8 17.1 11.8ZM19.42 9.69Q19.8 9.73 19.8 10.11L19.8 " +
            "10.15Q19.8 10.53 19.42 10.53L18.08 10.53Q17.7 10.53 17.7 10.15L17.7 9.86Q17.7 " +
            "9.48 18.08 9.53ZM12.23 20.57A8.57 8.57 0 0 1 4.17 15.48L9.55 16.11Q9.9 16.15 " +
            "10.24 16.22L11.71 16.5Q12.2 16.6 12.2 17.1ZM14.31 19.42Q14.27 19.8 13.89 " +
            "19.8L13.85 19.8Q13.47 19.8 13.47 19.42L13.47 18.08Q13.47 17.7 13.85 17.7L14.14 " +
            "17.7Q14.52 17.7 14.47 18.08ZM3.43 12.23A8.57 8.57 0 0 1 8.52 4.17L7.89 9.55Q7.85 " +
            "9.9 7.78 10.24L7.5 11.71Q7.4 12.2 6.9 12.2ZM4.58 14.31Q4.2 14.27 4.2 13.89L4.2 " +
            "13.85Q4.2 13.47 4.58 13.47L5.92 13.47Q6.3 13.47 6.3 13.85L6.3 14.14Q6.3 14.52 " +
            "5.92 14.47ZM9.7 12a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0 -4.6 0Z"
            ) + "\"/></svg>"

    /** A disc, one half of it filled: light by day and dark at night. */
    const val AUTO = "<svg viewBox=\"0 0 24 24\" aria-hidden=\"true\">" +
        "<path d=\"M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0\"/>" +
        "<path fill=\"currentColor\" d=\"M12 3a9 9 0 0 1 0 18Z\"/></svg>"
    val SMALL = lines(cells(3, 5.2, 7.4))
    val MEDIUM = lines(cells(2, 8.4, 11.6))
    val LARGE = lines("M3 2H21V22H3Z")

    /** A square of [n] × [n] cells, each [side] wide and [pitch] from the next. */
    private fun cells(n: Int, side: Double, pitch: Double): String = buildString {
        for (y in 0 until n) for (x in 0 until n) {
            append("M${2 + x * pitch} ${2 + y * pitch}h${side}v${side}h-${side}Z")
        }
    }
}
