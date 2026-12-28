package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.AppInfoGen
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ShellTexts
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.facts
import com.alex.karoo.doppio.app.shell.harness.shotFacts
import com.alex.karoo.doppio.app.shell.harness.shots
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every word a screen shows or speaks comes from the string tables (KE-163). A word written in a
 * screen is English in every language, and the check that no text ships in English only
 * (`StringTablesTest` with `doppio.strictStrings`) cannot see it: it counts the ids of
 * `StringIds.EXTRA_EN`.
 *
 * Every screen is built in every state of [RecordPlan] with tables in which each letter is
 * [M]. A letter left in the frame did not come from a table. Let through: the names in
 * [NAMES], which are the same in every language, and the Debug page, which no release build shows.
 *
 * A failure gives the page and the text: give the text an id in `StringIds`, with a row in all
 * five tables, and in `EXTRA_EN` while it has no translation.
 */
class TextsFromTablesTest {
    @Test
    fun noScreenShowsOrSpeaksAWordOfItsOwn() {
        var pages = 0
        val own = sortedMapOf<String, MutableSet<String>>()
        for (state in RecordPlan.STATES) {
            val screens = when (val s = state.screens) {
                is RecordPlan.Screens.Only -> s.ids
                else -> ScreenId.entries
            }
            for (route in screens.flatMap { RecordPlan.routes(state.id, it) }) {
                if (route.screen == ScreenId.DEBUG) continue
                val frame = Screens.screen(route).build(marked(state, route))
                pages++
                for (text in frame.texts()) {
                    if (hasAWord(text)) {
                        own.getOrPut("${route.screen.id}: $text") { sortedSetOf() } += state.id
                    }
                }
            }
        }
        assertTrue("only $pages pages built", pages > 150)
        assertEquals(
            "texts written in a screen",
            "",
            own.entries.joinToString("\n") { (text, states) -> "$text  (${states.first()})" },
        )
    }

    // The check above stands on these: they prove the marking and the matching.

    @Test
    fun aTableTextIsMarkedAndItsPlaceholdersAreFilled() {
        val t = MarkedStrings(StringTables.strings(EN))
        assertEquals("$M$M$M", t[StringId("off")])
        assertEquals("$M$M$M$M$M$M 1 $M$M 4", t.format(StringId("position_option"), 1, 4))
        assertTrue('3' in t.plural(PluralId("n_values"), 3))
    }

    @Test
    fun aWordOfItsOwnIsFoundAndANameIsNot() {
        assertTrue(hasAWord("Off"))
        assertTrue(hasAWord("$M$M$M: Example field"))
        listOf("$M$M$M 27.8", "+1", "−3", "Karoo", "Українська", "DOPPIO $M", "Z3", "Z2.9", "Z2")
            .forEach { assertTrue(it, !hasAWord(it)) }
    }

    /** The context of [route] in [state], as a recording builds it, over the marked tables. */
    private fun marked(state: RecordPlan.State, route: Route): BuildCtx {
        val editor = FakeEditor(state.ui)
        val c = RecordCtx.build(EN, editor, route, state.view, true, Measure, { Probe }, NOTICES)
        val t = MarkedStrings(c.t)
        return BuildCtx(
            ui = c.ui, route = c.route, view = c.view, t = t,
            valueNames = MarkedStrings(c.valueNames), names = MarkedNames(c.names),
            measure = c.measure, fieldProbe = c.fieldProbe, catalogue = c.catalogue, env = c.env,
            root = c.root, editor = c.editor, texts = ShellTexts(t), debug = c.debug,
            voices = c.voices?.let { Voices(MarkedStrings(it.cafe), MarkedStrings(it.mechanic)) },
        )
    }

    /** All a page shows and speaks, its example fields too. */
    private fun ScreenFrame<BuildCtx>.texts(): List<String> = elements.flatMap { e ->
        val shown = (e.facts()["text"] as List<*>).map { it.toString() }
        val options = (e as? Segmented)?.options.orEmpty()
        shown + options + e.spoken.texts() + e.shots().flatMap { shot ->
            val facts = shotFacts(shot)
            val name = facts["name"] as? FieldName
            listOfNotNull(facts["emptyWords"], name?.full).map { it.toString() } +
                name?.shorts.orEmpty()
        }
    } + stops.flatMap { it.spoken.texts() }

    private fun Spoken?.texts(): List<String> =
        if (this == null) emptyList() else listOfNotNull(label, state, position)

    private class MarkedStrings(private val of: Strings) : Strings {
        override val lang: Lang get() = of.lang
        override fun get(id: StringId): String = mark(of[id])
        override fun format(id: StringId, vararg args: Any): String =
            args.foldIndexed(this[id]) { i, text, arg -> text.replace("{$i}", arg.toString()) }
        override fun plural(id: PluralId, n: Int): String = mark(of.plural(id, n))
    }

    private class MarkedNames(private val of: FieldNames) : FieldNames {
        override val lang: Lang get() = of.lang
        override fun name(id: FieldNameId): FieldName =
            of.name(id).let { FieldName(mark(it.full), it.shorts.map(::mark)) }
        override fun card(id: FieldNameId): FieldName =
            of.card(id).let { FieldName(mark(it.full), it.shorts.map(::mark)) }
        override val zoneWord: String get() = mark(of.zoneWord)
        override fun blend(n: Int): String = mark(of.blend(n))
        override fun special(n: Int): String = mark(of.special(n))
    }

    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * style.sizePx * .5
    }

    private object Probe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
            word.length * sizePx * .5

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = true
    }

    private companion object {
        val EN = Lang("en")

        /** Stands for every letter of a table's text. No letter itself. */
        const val M = '¤'

        const val NOTICES = "1"

        /**
         * What no language translates: the two products, each language's own name, the start of
         * the repository's address, and in a value's sample the unit `%/h` and a zone's sign.
         */
        val NAMES = listOf("Karoo", "Doppio", "%/h", "Z3", "Z2.9", "Z2") +
            AppInfoGen.shortUrl.substringBeforeLast("karoo") +
            LanguageTableGen.rows.map { it.nativeName }

        fun mark(text: String): String =
            text.map { if (it.isLetter()) M else it }.joinToString("")

        fun hasAWord(text: String): Boolean =
            NAMES.fold(text) { left, name -> left.replace(name, "", ignoreCase = true) }
                .any(Char::isLetter)
    }
}
