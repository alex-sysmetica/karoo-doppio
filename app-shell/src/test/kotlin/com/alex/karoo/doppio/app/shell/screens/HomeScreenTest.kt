package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureMiss
import com.alex.karoo.doppio.app.shell.harness.FixtureTextMeasure
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.WalkFrame
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `home` against the fixture in every recorded state and five languages, its walk over the real
 * screens, and what no fixture line holds: the row icons, the news card's parts, ◀, the Style
 * row's layout and colour, and a Blend whose value this build does not know.
 */
class HomeScreenTest {
    private val en = Lang("en")

    /** Five states in five languages: a state lost from every language fails here too. */
    @Test
    fun everyLineOfHomeIsTheScreen() {
        val recorded = ScreenFixtures.lines().count { it.screen == ScreenId.HOME }
        assertEquals(recorded, HomeFieldChecks.parity(ScreenId.HOME, HomeScreen))
    }

    /**
     * The news card draws each item on one line and never breaks or cuts it, so every item of
     * every release fits between its bullet and the card's padding, in each language (KE-163).
     * The card's text is What's new's own size, and an item is a line of the release's bullets
     * there: its recorded width, less the bullet and its space.
     */
    @Test
    fun everyItemOfTheNewsCardFitsItsLine() {
        for (lang in ScreenFixtures.langs) {
            val measure = FixtureTextMeasure(lang)
            val t = StringTables.strings(lang)
            for (item in ReleasesGen.all.flatMap { it.cardItems }) {
                val wide = measure.width("• ${t[item]}", TextStyle.BODY) - BULLET_W
                assertTrue("${lang.value} \"${t[item]}\": $wide px", wide <= NEWS_ITEM_W)
            }
        }
    }

    /**
     * The content is 1164 high with a hint card and 1040 without while every row is 103 and
     * the card 104 high, as in the design; a row or the card that grows with its lines makes it
     * as much longer, and the cards follow the rows. There is one hint card at most: how to add
     * Doppio to a ride page, or once it is there the one about night mode, or none.
     */
    @Test
    fun theContentIs1164HighWithAHintCardAnd1040Without() {
        val cards = mapOf("fresh" to "hint", "filled" to "night", "night" to null)
        for ((state, card) in cards) {
            val frame = build("home__$state")
            assertEquals(state, listOfNotNull(card), HINTS.filter(frame::has))
            val height = (if (card == null) 1040 else 1164) + frame.grown()
            assertEquals(state, height, frame.contentHeight.toDouble(), 0.0)
            assertTheCardsFollowTheRows(frame)
        }
    }

    /**
     * ● on the card about night mode opens Settings, where it comes first, and the card has done
     * its work: it is gone, with night mode as it was (KE-176).
     */
    @Test
    fun theCardAboutNightModeOpensSettingsAndIsGone() {
        val line = ScreenFixtures.line(en, "home__filled")
        val editor = FakeEditor(line.ui)
        val ctx = line.ctx(editor)
        val outcome = HomeScreen.build(ctx).stops.single { it.id == StopId("night") }.press(ctx)
        assertEquals(Route(ScreenId.SETTINGS), outcome?.go)
        assertEquals("the way back finds its row", StopId("rSettings"), outcome?.focus)
        assertEquals(line.ui.app, editor.ui.app)
        assertEquals(line.ui.state.copy(nightSeen = true), editor.ui.state)
        val again = HomeScreen.build(line.ctx(editor))
        assertEquals(emptyList<String>(), HINTS.filter(again::has))
    }

    /** At night the card is there too: a rider whose pages went dark reads where to change it. */
    @Test
    fun theCardAboutNightModeIsThereAtNight() {
        val stored = SettingsAndTextPages.ui()
        val ridden = stored.copy(state = stored.state.copy(introDone = true, seenOnRide = true))
        val dark = SettingsAndTextPages.ctx(ScreenId.HOME, FakeEditor(ridden), karooNight = true)
        assertTrue(dark.night)
        assertEquals(listOf("night"), HINTS.filter(HomeScreen.build(dark)::has))
    }

    /**
     * One row component (rule 2b): the second lines are written to fit one line, but a row still
     * grows with a text that does not. At 13.5 px a character the second line of Settings,
     * "Language, updates and more", takes two lines in 339.8 px. Its row is 133 high, and the hint
     * card, the heading and the news move down 30.
     */
    @Test
    fun aRowWhoseSecondLineWrapsMovesTheCardsDown() {
        val fresh = HomeScreen.build(byLength("home__fresh", WIDE))
        val settings = fresh.at("rSettings") as Row
        assertEquals(listOf("Settings"), settings.title)
        assertEquals(2, settings.sub.size)
        assertEquals(133.0, settings.rect.h, 0.0)
        assertEquals(690.0, fresh.at("hint").rect.y, 0.0)
        assertEquals(1194, fresh.contentHeight)
        assertTheCardsFollowTheRows(fresh)
        val without = HomeScreen.build(byLength("home__night", WIDE))
        assertEquals(1070, without.contentHeight)
        assertTheCardsFollowTheRows(without)
    }

    /** No back pill and no Close pill: ◀ leaves Doppio. */
    @Test
    fun homeHasTheBackPillAndItsBackLeaves() {
        // Home has the back pill; it and ◀ leave Doppio (KE-95).
        val line = ScreenFixtures.line(en, "home__fresh")
        val ctx = line.ctx()
        val frame = HomeScreen.build(ctx)
        assertTrue(frame.has("back"))
        // The pill closes Doppio, so it draws the exit mark.
        assertEquals(MarkIds.EXIT, (frame.elements.single { it.id.id == "back" } as Pill).icon)
        assertFalse(frame.hasBar)
        assertEquals(Outcome(leave = true), frame.onBack?.invoke(ctx))
    }

    @Test
    fun theRowsCarryTheirIcons() {
        val frame = build("home__fresh")
        assertEquals(RowSlots.FIELDS.ref(), (frame.at("rFields") as Row).icon)
        assertEquals(RowSlots.STYLE.ref(), (frame.at("rStyle") as Row).icon)
        assertEquals(RowSlots.SETTINGS.ref(), (frame.at("rSettings") as Row).icon)
    }

    /**
     * The picture wears the page's colour, which every fixture line has as Karoo, so another
     * colour is set here too (its Style row is in no line, so the widths are a stand-in). It moves
     * only while [Env.animate] says so: off when the rider turns the examples off, and off when
     * the system turns animators off with the examples still on.
     */
    @Test
    fun thePictureIsTheRiderInTheRidersColourAndMovesOnlyWithAnimation() {
        val line = ScreenFixtures.line(en, "home__fresh")
        val ctx = line.ctx()
        val picture = HomeScreen.build(ctx).at("ill") as Picture
        assertTrue(picture.animated)
        assertEquals(ColourIds.KAROO.ref(), picture.picture.tint)
        val inCobalt = ctxWith(ctx) { it.copy(colour = ColourIds.COBALT) }
        val cobalt = HomeScreen.build(HomeFieldChecks.measuredByLength(inCobalt))
        assertEquals(ColourIds.COBALT.ref(), (cobalt.at("ill") as Picture).picture.tint)
        val still = line.ui.copy(app = line.ui.app.copy(animateExamples = false))
        assertFalse((HomeScreen.build(line.ctx(FakeEditor(still))).at("ill") as Picture).animated)
        // Static Home image alone stills the rider (KE-94); Reduce animation does not.
        val reduced = line.ui.copy(app = line.ui.app.copy(reduceAnimation = true))
        assertTrue((HomeScreen.build(line.ctx(FakeEditor(reduced))).at("ill") as Picture).animated)
        val noAnimators = ctxWith(ctx, env = ctx.env.copy(animateHome = false))
        assertTrue(noAnimators.ui.app.animateExamples)
        assertFalse((HomeScreen.build(noAnimators).at("ill") as Picture).animated)
    }

    /** The news card holds the newest release in its own parts, which a line holds as one list. */
    @Test
    fun theNewsCardHoldsTheNewestReleaseInItsParts() {
        val release = ReleasesGen.all.first()
        val line = ScreenFixtures.line(en, "home__fresh")
        val seen = line.ui.copy(state = line.ui.state.copy(whatsNewSeen = release.version))
        val ctx = line.ctx(FakeEditor(seen))
        val read = HomeScreen.build(ctx).at("news") as Card
        assertEquals(CardKind.NEWS, read.kind)
        assertEquals(listOf(ctx.t[release.tag]), read.title)
        assertEquals(release.version, read.version)
        assertEquals(release.cardItems.map { listOf(ctx.t[it]) }, read.lines)
        assertEquals(ctx.t[StringIds.NEWS_ALL_UPDATES], read.more)
        assertNull(read.badge)
        val unread = build("home__news").at("news") as Card
        assertEquals(ctx.t[StringIds.BADGE_NEW], unread.badge)
    }

    /** ● on the news card marks the newest release read and opens What's new. */
    @Test
    fun theNewsCardMarksTheNewestReleaseRead() {
        val line = ScreenFixtures.line(en, "home__news")
        val editor = FakeEditor(line.ui)
        val ctx = line.ctx(editor)
        val outcome = HomeScreen.build(ctx).stops.single { it.id == StopId("news") }.press(ctx)
        assertEquals(Route(ScreenId.WHATS_NEW), outcome?.go)
        assertEquals(ReleasesGen.all.first().version, editor.ui.state.whatsNewSeen)
        assertNull((HomeScreen.build(line.ctx(editor)).at("news") as Card).badge)
    }

    /**
     * The Style row says the layout and the colour, whatever preset the style matches: a preset
     * of the same layout, another layout, and a style changed by hand that matches none.
     */
    @Test
    fun theStyleRowNamesTheLayoutAndTheColour() {
        assertEquals(listOf("Baseline · Karoo"), styleRow { it }.sub)
        val second = styleRow { it.copy(highlight = Highlight.SECONDARY) }
        assertEquals(listOf("Baseline · Karoo"), second.sub)
        val header = styleRow { it.copy(layout = Layout.HEADER, colour = ColourIds.COBALT) }
        assertEquals(listOf("Header · Cobalt"), header.sub)
        val byHand = styleRow {
            it.copy(highlight = Highlight.MAIN, iconOrder = IconOrder.SECONDARY_FIRST)
        }
        assertEquals(listOf("Baseline · Karoo"), byHand.sub)
    }

    /** A colour without a name leaves its name out: the layout stands alone, spoken too. */
    @Test
    fun theStyleRowLeavesOutAColourWithoutAName() {
        val frame = styled { it.copy(colour = ColourIds.MOKA_POT) }
        assertEquals(listOf("Baseline"), (frame.at("rStyle") as Row).sub)
        val spoken = frame.stops.single { it.id == StopId("rStyle") }.spoken.label
        assertEquals("Style. Baseline", spoken)
    }

    /** A Blend whose value this build does not know is an empty cup: Home does not count it. */
    @Test
    fun aBlendWithAnUnknownValueIsNotCounted() {
        val line = ScreenFixtures.line(en, "home__filled")
        val ui = HomeFieldChecks.withBlend(line.ui, 5, FieldConfig(main = UNKNOWN))
        val row = HomeScreen.build(line.ctx(FakeEditor(ui))).at("rFields") as Row
        assertEquals(listOf("3 of 10 ready to pour"), row.sub)
        val fresh = ScreenFixtures.line(en, "home__fresh")
        val alone = HomeFieldChecks.withBlend(fresh.ui, 1, FieldConfig(ValueId("SPEED"), UNKNOWN))
        val empty = HomeScreen.build(fresh.ctx(FakeEditor(alone))).at("rFields") as Row
        assertEquals(listOf("Ten empty cups to fill"), empty.sub)
    }

    /** The walk `pill` stays on Home, Fields and One field: replayed over the real screens. */
    @Test
    fun theWalkPillPassesOverTheRealScreens() {
        assertEquals(5, HomeFieldChecks.replay("pill"))
    }

    private fun styleRow(change: (StyleSettings) -> StyleSettings): Row =
        styled(change).at("rStyle") as Row

    /** Home with the style changed: no fixture line holds its texts, so each is 10 px a letter. */
    private fun styled(change: (StyleSettings) -> StyleSettings): ScreenFrame<BuildCtx> =
        HomeScreen.build(ctxWith(byLength("home__fresh"), change = change))

    private fun build(id: String): ScreenFrame<BuildCtx> {
        val line = ScreenFixtures.line(en, id)
        return HomeScreen.build(line.ctx())
    }

    /** The context of the line [id], its texts [px] a character. */
    private fun byLength(id: String, px: Double = 10.0): BuildCtx =
        HomeFieldChecks.measuredByLength(ScreenFixtures.line(en, id).ctx(), px)

    /** How much more than 103 the rows and than 104 the hint card are high, together. */
    private fun ScreenFrame<BuildCtx>.grown(): Double {
        val hint = elements.singleOrNull { it.id.id in HINTS }
        val rows = ROWS.sumOf { at(it).rect.h - Dims.ROW_H }
        return rows + (hint?.rect?.h?.minus(Heights.HINT_H) ?: 0.0)
    }

    /**
     * Each row is as high as its lines need ([Heights.row]), one under the other; a hint card
     * too ([Heights.hint]), 11 px under the rows, and the news heading 20 px under it, else 11 px
     * under the rows.
     */
    private fun assertTheCardsFollowTheRows(frame: ScreenFrame<BuildCtx>) {
        val rows = ROWS.map { frame.at(it) as Row }
        rows.forEach {
            assertEquals(it.id.id, Heights.row(it.title.size, it.sub.size), it.rect.h, 0.0)
        }
        rows.zipWithNext { a, b -> assertEquals(b.id.id, a.rect.y + a.rect.h, b.rect.y, 0.0) }
        val cards = rows.last().rect.let { it.y + it.h } + ROWS_TO_CARDS
        val hint = frame.elements.singleOrNull { it.id.id in HINTS } as Card?
        val heading = if (hint == null) {
            cards
        } else {
            assertEquals(cards, hint.rect.y, 0.0)
            assertEquals(Heights.hint(hint.title.size, hint.lines.single().size), hint.rect.h, 0.0)
            cards + hint.rect.h + HINT_TO_HEADING
        }
        assertEquals(heading, frame.at("hwn").rect.y, 0.0)
    }

    private companion object {
        /** A character's width at which Settings' second line wraps, and no other text does. */
        const val WIDE = 13.5

        /** Fields, Style and Settings. */
        val ROWS = listOf("rFields", "rStyle", "rSettings")

        /** The two hint cards, of which Home shows one at most. */
        val HINTS = listOf("hint", "night")

        /** The cards 11 px under the rows; the news heading 20 px under the hint card. */
        const val ROWS_TO_CARDS = 11.0
        const val HINT_TO_HEADING = 20.0

        /**
         * The room of a news item: the card of 432 px, less its border, padding and bullet
         * column on the left (44) and its padding and border on the right (20).
         */
        const val NEWS_ITEM_W = Dims.COL_W - 44 - 20

        /** `• ` in the text of What's new. */
        const val BULLET_W = 16.0

        /** A value id no build has: one only a later build could have stored. */
        val UNKNOWN = ValueId("NOT_IN_THIS_BUILD")
    }
}

/**
 * The context [ctx] with [env] and with the style its page reads changed; its editor keeps the
 * stored one.
 */
private fun ctxWith(
    ctx: BuildCtx,
    env: Env = ctx.env,
    change: (StyleSettings) -> StyleSettings = { it },
): BuildCtx = BuildCtx(
    ui = ctx.ui.copy(style = change(ctx.ui.style)),
    route = ctx.route,
    view = ctx.view,
    t = ctx.t,
    valueNames = ctx.valueNames,
    names = ctx.names,
    measure = ctx.measure,
    fieldProbe = ctx.fieldProbe,
    catalogue = ctx.catalogue,
    env = env,
    root = ctx.root,
    editor = ctx.editor,
    texts = ctx.texts,
)

/**
 * What the tests of `home`, `fields` and `field` share: the parity of one screen with every line
 * of it, and the replay of a walk that stays on these three screens.
 */
internal object HomeFieldChecks {
    /** The three screens of this package, and no other. */
    val registry = ScreenRegistry<BuildCtx> { route ->
        when ((route as Route).screen) {
            ScreenId.HOME -> HomeScreen
            ScreenId.FIELDS -> FieldsScreen
            ScreenId.FIELD -> FieldScreen
            else -> error("The walk leaves home, fields and field for ${route.screen.id}")
        }
    }

    /**
     * Compares [screen] with every line of [id] in the five languages through the screen parity
     * runner, what each stop's ● does included, and fails with every difference. Prints the
     * lines compared per state and language. Returns how many lines were compared.
     */
    fun parity(id: ScreenId, screen: Screen<BuildCtx>): Int {
        val lines = ScreenFixtures.lines().filter { it.screen == id }
        assertTrue("no fixture line of ${id.id}", lines.isNotEmpty())
        val found = lines.flatMap { ScreenParity.compare(it, screen) }
        val counts = lines.groupBy { it.state }.map { (state, inState) ->
            "$state ${inState.map { it.lang.value }.sorted()}"
        }
        val differing = found.map { it.where }.distinct().size
        println("${id.id}: ${lines.size} lines, ${lines.size - differing} equal: $counts")
        assertTrue(
            "${id.id}: ${found.size} differences\n" + found.take(SHOWN).joinToString("\n"),
            found.isEmpty(),
        )
        return lines.size
    }

    /**
     * Replays the walk [name] in each language through the engine over the three real screens:
     * after every event the screen, focus, ring, scroll, pill, tabs and what was said are the
     * walk's. Returns how many languages it passed in.
     */
    fun replay(name: String): Int {
        val walks = ScreenFixtures.walks.filter { it.name == name }
        assertTrue("no walk $name", walks.isNotEmpty())
        val engine = ShellEngine(registry)
        val failed = walks.mapNotNull { walk ->
            val fixture = FixtureWalk(walk)
            var state = fixture.start
            walk.steps.forEachIndexed { i, step ->
                fixture.step = i
                val at = "${walk.where}, step ${i + 1} (${step.event})"
                val reduced = try {
                    engine.reduce(state, step.event, fixture::ctx)
                } catch (e: FixtureMiss) {
                    return@mapNotNull "$at: ${e.message}"
                }
                val got: WalkFrame? = fixture.frameOf(reduced)
                if (got != step.frame) return@mapNotNull "$at: expected ${step.frame}, got $got"
                state = reduced.state
            }
            null
        }
        assertTrue(failed.joinToString("\n"), failed.isEmpty())
        println("walk $name: ${walks.size} languages, ${walks.sumOf { it.steps.size }} steps")
        return walks.size
    }

    /**
     * The context [ctx] with widths of [px] a character, ten by default, for a page no fixture
     * line holds, so no run measured its texts. A name of ten characters fits every field.
     */
    fun measuredByLength(ctx: BuildCtx, px: Double = PX_PER_CHARACTER): BuildCtx = BuildCtx(
        ui = ctx.ui,
        route = ctx.route,
        view = ctx.view,
        t = ctx.t,
        valueNames = ctx.valueNames,
        names = ctx.names,
        measure = object : TextMeasure {
            override fun width(text: String, style: TextStyle): Double = text.length * px
        },
        fieldProbe = object : FieldProbe by ctx.fieldProbe {
            override fun longNamesShow(name: FieldName, icons: Int): Boolean =
                name.full.length > SHORT_NAME
        },
        catalogue = ctx.catalogue,
        env = ctx.env,
        root = ctx.root,
        editor = ctx.editor,
        texts = ctx.texts,
        debug = ctx.debug,
        voices = ctx.voices,
    )

    /** A copy of the records with Blend [n] (from 1) changed to [f]. */
    fun withBlend(ui: UiState, n: Int, f: FieldConfig): UiState =
        ui.copy(fields = ui.fields.mapIndexed { i, old -> if (i == n - 1) f else old })

    private const val SHOWN = 60
    private const val PX_PER_CHARACTER = 10.0
    private const val SHORT_NAME = 10
}

private fun ScreenFrame<BuildCtx>.at(id: String): Element = elements.single { it.id.id == id }

private fun ScreenFrame<BuildCtx>.has(id: String): Boolean = elements.any { it.id.id == id }
