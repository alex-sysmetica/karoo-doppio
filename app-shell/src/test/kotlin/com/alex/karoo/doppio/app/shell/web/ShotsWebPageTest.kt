package com.alex.karoo.doppio.app.shell.web

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.PhoneLinks
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShotsWebPageTest {
    private val at = LocalDateTime.of(2026, 12, 31, 14, 5)
    private val shot = CaptureItem("s12", video = false, at = at)
    private val film = CaptureItem("v7", video = true, at = at.minusDays(1), seconds = 75)
    private val day = WebTones("#fff", "#f4f4f4", "#000", "#666", "#ddd", "#3485EB", "#111111")
    private val look = WebLook(day, day.copy(page = "#1a1a1a", accent = "#77AAFF"), "#2C2E31")

    private fun page(lang: String = "en") = ShotsWebPage(
        StringTables.strings(Lang(lang), mechanic = false),
        clock24h = true,
        look = look,
        storage = WebStorage(used = 9_840_000_000, total = 25_100_000_000, own = 554_073),
    )

    private fun data(shot: CaptureItem) = "data:image/png;base64,${shot.id}"

    @Test
    fun `a card has a picture that opens it large and a button that saves it`() {
        val html = page().all(listOf(shot, film))
        val opens = "<a class=\"shot\" href=\"shots/s12\" draggable=\"false\">" +
            "<img src=\"shots/s12/file\""
        assertTrue(html.contains(opens))
        assertTrue("a video's still", html.contains("<img src=\"shots/v7/still\""))
        assertTrue(html.contains("shots/s12/save\"") && html.contains("shots/v7/save\""))
        assertTrue(html.contains("data-long=\"1:15\"") && html.contains("30 Dec, 14:05"))
        assertFalse("all of them, none over the others", html.contains("class=\"showing\""))
        assertFalse("no picture is in this page itself", html.contains("data:image"))
        assertTrue(html.contains("<base href=\"./\">"))
    }

    @Test
    fun `one of them opens over the page that has it, and is in the page itself`() {
        val many = List(ShotsWebPage.PER_PAGE + 3) { shot.copy(id = "s$it") }
        val last = many.last()
        val html = page().one(many, last, data(last))
        val large = html.substringAfter("id=\"view\"")
        assertTrue(html.contains("class=\"showing\"") && html.contains("<base href=\"../\">"))
        assertEquals("the second page", 3, html.split("class=\"card\"").size - 1)
        assertTrue(large.contains("<img src=\"${data(last)}\""))
        assertTrue(large.contains("save\" href=\"shots/${last.id}/save\""))
        assertTrue("the way back without a script", large.contains("close\" href=\"shots\""))
        assertTrue(large.contains("<p class=\"place\">${many.size} / ${many.size}</p>"))
        val gone = page().one(many, last, null).substringAfter("id=\"view\"")
        assertTrue("not to be read", gone.contains("<img src=\"shots/${last.id}/file\""))
    }

    @Test
    fun `a video plays from the Karoo`() {
        val large = page().one(listOf(shot, film), film, null).substringAfter("id=\"view\"")
        assertTrue(large.contains("poster=\"shots/v7/still\" src=\"shots/v7/file\""))
    }

    @Test
    fun `the arrows go to the ones beside it, and are hidden at the ends`() {
        val three = List(3) { shot.copy(id = "s$it") }
        fun side(of: Int, name: String) = page().one(three, three[of], null)
            .substringAfter("<a class=\"side $name\" href=\"").substringBefore("<svg")
        assertTrue(side(1, "left").startsWith("shots/s0\"") && "hidden" !in side(1, "left"))
        assertTrue(side(1, "right").startsWith("shots/s2\"") && "hidden" !in side(1, "right"))
        assertTrue("hidden" in side(0, "left") && "hidden" in side(2, "right"))
        val list = page().all(three)
        assertTrue(list.contains("data-id=\"s1\" data-place=\"2 / 3\""))
        assertEquals(2, Regex("class=\"side [^>]*hidden>").findAll(list).count())
    }

    @Test
    fun `every page stops the link by a post, but the last one`() {
        val stops = "<form method=\"post\" action=\"stop\""
        assertTrue(page().all(listOf(shot)).contains(stops))
        val last = WebPage(StringTables.strings(Lang("en")), look).goodbye("shots")
        assertFalse(last.contains(stops))
    }

    /** The script goes before the style: a picked theme is there before anything is drawn. */
    @Test
    fun `light or dark and the side of the cross can be picked`() {
        val html = page().all(listOf(shot))
        assertFalse("nothing is picked yet", html.contains("<html data-theme"))
        assertTrue(html.contains("@media(prefers-color-scheme:dark){:root:not([data-theme=light])"))
        assertTrue(html.contains(":root[data-theme=dark]{--page:#1a1a1a"))
        assertTrue(html.indexOf("<script") in 0 until html.indexOf("<link rel=\"stylesheet\""))
        assertEquals(
            listOf(
                "auto" to "Automatic", "light" to "Light", "dark" to "Dark",
                "left" to "Left", "right" to "Right",
            ),
            Regex("data-pick=\"(\\w+)\">.*?<span>(\\w+)</span>").findAll(html)
                .map { it.groupValues[1] to it.groupValues[2] }.toList(),
        )
    }

    @Test
    fun `some can be picked and deleted, and the page has the questions for it`() {
        val html = page().all(listOf(shot, film))
        assertTrue(html.contains("class=\"pick\"") && html.contains("class=\"picked\""))
        assertTrue(html.contains("data-ask=\"Delete it"))
        assertTrue(html.contains("data-ask-many=\"Delete {0}"))
        assertTrue(html.contains("data-keep-many=\"Keep them\"") && html.contains("id=\"ask\""))
        val large = page().one(listOf(shot, film), shot, null).substringAfter("id=\"view\"")
        assertTrue(large.contains("class=\"glass round delete\""))
        assertFalse("nothing to pick", page().all(emptyList()).contains("class=\"pick"))
    }

    @Test
    fun `the page has the words for a Karoo that is gone, and the last page needs none`() {
        val html = page().all(listOf(shot))
        assertTrue(html.contains("id=\"lost\"") && html.contains("Your Karoo does not answer"))
        assertTrue(html.contains("This link is old") && html.contains("data-gone="))
        val web = WebPage(StringTables.strings(Lang("en"), mechanic = false), look)
        assertFalse(web.goodbye("shots").contains("id=\"lost\""))
        assertTrue("the riders go", web.goodbye("shots").contains("class=\"hero done\""))
    }

    /** At the address of one that is gone all links must still lead to the others. */
    @Test
    fun `those that are there stand in for one that is gone`() {
        val html = page().instead(listOf(film))
        assertTrue(html.contains("<base href=\"../\">") && html.contains("data-id=\"v7\""))
        assertFalse(html.contains("class=\"showing\""))
    }

    /** Under an old link no file can be had, so the page must do without any. */
    @Test
    fun `the page for an old link brings all it needs`() {
        val html = WebPage(StringTables.strings(Lang("en"), mechanic = false), look).lost()
        assertTrue(html.contains("Scan the code on your Karoo again."))
        assertFalse(Regex("src=|href=|url\\(").containsMatchIn(html))
    }

    @Test
    fun `the menu says how full the Karoo is, in the numbers of the language`() {
        val used = page().storage()
        assertTrue(page().all(listOf(shot)).contains("<div class=\"storage\">$used</div>"))
        assertTrue(used, used.contains("9.8 GB of 25.1 GB used") && used.contains("0.6 MB"))
        assertTrue("the bar", used.contains("M0 0H39V1H0Z"))
        assertTrue(page("de").storage().contains("9,8"))
    }

    @Test
    fun `the page wears the rider's colour, by day and at night`() {
        val html = page().all(listOf(shot))
        listOf("--accent:#3485EB", "--accent:#77AAFF", "--page:#1a1a1a", "--jersey:#2C2E31")
            .forEach { assertTrue(it, html.contains(it)) }
    }

    @Test
    fun `many of them take several pages`() {
        val per = ShotsWebPage.PER_PAGE
        val many = List(per * 2 + 1) { shot.copy(id = "s$it") }
        val first = page().all(many)
        assertEquals(per, first.split("class=\"card\"").size - 1)
        assertTrue(first.contains("shots?from=s$per\"") && !first.contains(">Newer</a>"))
        val last = page().all(many, "s${per * 2}")
        assertEquals(1, last.split("class=\"card\"").size - 1)
        assertTrue(last.contains("shots?from=s$per\"") && !last.contains(">Older</a>"))
        assertTrue(last.contains("data-place=\"${many.size} / ${many.size}\""))
        assertFalse(page().all(listOf(shot)).contains("<nav>"))
    }

    /** The page is still open while some of it are deleted, and its link was made before. */
    @Test
    fun `after a delete the next page begins where this one ended`() {
        val per = ShotsWebPage.PER_PAGE
        val many = List(per * 2) { shot.copy(id = "s$it") }
        val next = page().all(many.drop(20), "s$per")
        assertEquals("s$per", next.substringAfter("data-id=\"").substringBefore('"'))
        assertTrue(next.contains("shots?from=s20\""))
        val gone = page().all(many.drop(20), "s3")
        assertTrue("from one that is gone itself", gone.contains("data-id=\"s20\""))
    }

    @Test
    fun `without any it says how to make one`() {
        val html = page().all(emptyList())
        assertTrue(html.contains("Nothing here yet") && !html.contains("class=\"card\""))
    }

    @Test
    fun `it loads nothing from elsewhere`() {
        val html = page().all(listOf(shot, film))
        assertFalse(html.contains("http://") || html.contains("https://"))
    }

    @Test
    fun `a text cannot become HTML`() {
        assertEquals("&lt;b&gt; &amp; &quot;c&quot;", WebPage.text("<b> & \"c\""))
    }

    @Test
    fun `the time is written as the language and the clock have it`() {
        assertEquals("31 Dec, 2:05 PM", shot.label(Lang("en"), clock24h = false).uppercaseEnd())
        assertEquals("12月31日, 14:05", shot.label(Lang("ja"), clock24h = true))
        assertTrue(shot.label(Lang("uk"), clock24h = true).endsWith(", 14:05"))
    }

    @Test
    fun `only links of this app are taken from a saved page`() {
        listOf("shots", "shots/s12", "shots/v7").forEach { assertTrue(it, PhoneLinks.known(it)) }
        listOf("", "shots/", "shots/x1", "shots/s1/file", "../etc", "trips").forEach {
            assertFalse(it, PhoneLinks.known(it))
        }
    }

    private fun String.uppercaseEnd() = dropLast(2) + takeLast(2).uppercase()
}
