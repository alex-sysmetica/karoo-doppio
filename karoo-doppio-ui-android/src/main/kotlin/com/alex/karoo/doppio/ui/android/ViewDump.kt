package com.alex.karoo.doppio.ui.android

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.android.elements.ElementView
import org.json.JSONArray
import org.json.JSONObject

/**
 * The views a [ShellHost] has attached, as text: one JSON object per line.
 *
 * The first line is the host: `screen` · `scroll`, the page scroll on screen now · `views`, the
 * number of element views · `ring`, the focus as it is drawn (`id`, `part`, `look`), only while
 * it shows.
 *
 * Then one line per element view, the page's first, then the chrome's, then the pills', each in
 * drawing order:
 * `id` · `type`, the element's class · `view`, the view's class · `fixed` · `rect`, its place in
 * the coordinates of `Element.rect` · `at`, its place on the host's screen · `text`, the words
 * the element has for its view to draw (the tabs: the names of their marks) · `label` and
 * `state`, what a screen reader says · `click`, the events its parts send. A place is
 * `[x, y, w, h]` in px, read from the view, unturned.
 *
 * A view inside an element view has a line after it: `in`, the element's id · `view` · `at` ·
 * `label` and `state`. A key without a value is left out. An element too far from the screen has
 * no view, so it has no line.
 */
object ViewDump {
    fun text(host: ShellHost): String = lines(host).joinToString("\n")

    fun lines(host: ShellHost): List<JSONObject> {
        val layers = listOf(host.page, host.chrome, host.pills)
        val head = JSONObject()
            .put("screen", host.frame?.screen?.id)
            .put("scroll", host.shownScroll)
            .put("views", layers.sumOf { it.shown.size })
            .put("ring", layers.firstNotNullOfOrNull { ring(it) })
        return listOf(head) + layers.flatMap { layer ->
            layer.shown.flatMap { listOf(line(host, it)) + inner(host, it.element, it.view) }
        }
    }

    private fun ring(layer: ElementLayer): JSONObject? {
        val view = layer.ring.view ?: return null
        val shown = layer.shown.first { it.view === view }
        val part = shown.presses.map { it.part }
            .firstOrNull { view.partView(it) === layer.ring.part }
        return JSONObject()
            .put("id", shown.element.id.id)
            .put("part", part)
            .put("look", view.focus.toString())
    }

    private fun line(host: ShellHost, shown: Shown): JSONObject {
        val element = shown.element
        val view = shown.view
        val click = shown.presses.map { it.event.toString() }
        return JSONObject()
            .put("id", element.id.id)
            .put("type", element.javaClass.simpleName)
            .put("view", view.javaClass.simpleName)
            .put("fixed", element.fixed)
            .put("rect", place(Rect(view.left, view.top, view.right, view.bottom)))
            .put("at", onScreen(host, view))
            .put("text", words(element))
            .spoken(view)
            .put("click", if (click.isEmpty()) null else JSONArray(click))
    }

    /** The views inside [parent], outermost first. */
    private fun inner(host: ShellHost, of: Element, parent: ViewGroup): List<JSONObject> =
        (0 until parent.childCount).map(parent::getChildAt).flatMap { child ->
            val line = JSONObject()
                .put("in", of.id.id)
                .put("view", child.javaClass.simpleName)
                .put("at", onScreen(host, child))
                .spoken(child)
            listOf(line) + if (child is ViewGroup) inner(host, of, child) else emptyList()
        }

    private fun JSONObject.spoken(view: View): JSONObject =
        put("label", view.contentDescription).put("state", ViewCompat.getStateDescription(view))

    /** Where [view] is on the host's screen: through every parent, the page scroll included. */
    private fun onScreen(host: ShellHost, view: View): JSONArray {
        val box = Rect(0, 0, view.width, view.height)
        host.offsetDescendantRectToMyCoords(view, box)
        return place(box)
    }

    private fun place(box: Rect): JSONArray =
        JSONArray(listOf(box.left, box.top, box.width(), box.height()))

    /** The words of a kit element; `null`: it has none, or it is an element of the app. */
    private fun words(e: Element): String? = when (e) {
        is TitleBar -> e.text
        is Pill -> e.word.takeIf { e.showWord }
        is KeyTabs -> "${e.up}\n${e.down}"
        is SkipPill -> e.word
        is VersionLabel -> e.text
        is Text -> e.lines.joinToString("\n")
        is Row -> (e.title + e.sub + listOfNotNull(e.toggleWord, e.count, e.tag?.text))
            .joinToString("\n")
        is SwitchBox -> (e.title + e.toggleWord).joinToString("\n")
        is Option -> (e.title + e.sub + e.sample + listOfNotNull(e.tag?.text))
            .joinToString("\n")
        is Segmented -> e.options.joinToString("\n")
        is Swatch -> e.name
        is Tape -> e.text
        is Callout -> (listOf(e.title) + e.sub).joinToString("\n")
        is Step -> (listOf(e.n.toString()) + e.lines).joinToString("\n")
        is MarkText -> e.lines.joinToString("\n").ifEmpty { null }
        is Card -> (e.title + listOfNotNull(e.version, e.badge) + e.lines.flatten() +
            listOfNotNull(e.more)).joinToString("\n")
        is Link -> e.text
        else -> null
    }
}
