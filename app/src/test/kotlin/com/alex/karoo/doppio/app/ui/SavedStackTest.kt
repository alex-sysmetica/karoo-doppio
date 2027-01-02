package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.PillSpec
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The JSON forms of `MainActivity`, on the JVM: the stack it saves in `onSaveInstanceState`
 * ([SavedStack]), the one-entry stack its debug extras open, and its dump line ([DumpLine]).
 *
 * The saved stack goes through its text, as the activity's saved state holds it. Two cases read
 * fixtures that this repository does not hold, and skip without them: the routes of the debug
 * asset `states.json`, and the steps of `walks.jsonl.gz`.
 */
class SavedStackTest {

    @Test
    fun theSavedStackDecodesToTheSameStackFocusScrollMovedAndDragged() {
        val state = ShellState(
            listOf(
                Entry(Route(ScreenId.HOME), focus = StopId("rFields"), moved = true),
                Entry(Route(ScreenId.FIELDS), focus = StopId("f3"), scroll = 212, dragged = true),
                Entry(Route(ScreenId.FIELD, Slot(4)), focus = StopId("rMain"), moved = true),
                Entry(
                    Route(ScreenId.PICK_VALUE, Slot(4), PickRole.SECOND),
                    focus = StopId("v-2-1"),
                    scroll = 1270,
                    view = ViewState(folded = setOf("speed", "power"), stripScroll = 136),
                    moved = true,
                ),
            ),
            ring = true,
        )

        assertEquals(state, roundTrip(state))
    }

    @Test
    fun aFreshEntryComesBackFreshWithTheRingHidden() {
        val state = ShellState(listOf(Entry(Route(ScreenId.WELCOME))))

        assertEquals(state, roundTrip(state))
    }

    @Test
    fun everyScreenWithItsArgumentsAndAPickerViewComesBack() {
        for (screen in ScreenId.entries) {
            val slot = Slot(10).takeIf { screen in WITH_SLOT }
            val role = PickRole.MAIN.takeIf { screen == ScreenId.PICK_VALUE }
            val special = SpecialSlot(5).takeIf { screen in WITH_SPECIAL }
            val card = 2.takeIf { screen in WITH_CARD }
            val view = ViewState("power", setOf("cadence"), 7, example = "478x200", before = "en")
            val state = ShellState(
                listOf(
                    Entry(Route(ScreenId.HOME), focus = StopId("rStyle")),
                    Entry(
                        Route(screen, slot, role, special, card),
                        focus = StopId("x"),
                        scroll = 3,
                        view = view,
                    ),
                ),
            )

            assertEquals(screen.id, state, roundTrip(state))
        }
    }

    /** The style pages of one Blend (KE-199) come back as its own, not as those of all Blends. */
    @Test
    fun theStylePagesOfABlendComeBack() {
        for (screen in listOf(ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR)) {
            for (slot in listOf(null, Slot(3))) {
                val state = ShellState(listOf(Entry(Route(screen, slot))))
                assertEquals(screen.id, state, roundTrip(state))
            }
        }
    }

    /** The pages that fill a pair serve a card of a specialty field as well (KE-201). */
    @Test
    fun thePagesOfACardComeBackWithTheirCard() {
        val place = SpecialSlot(2)
        val state = ShellState(
            listOf(
                Entry(Route(ScreenId.SPECIALS), focus = StopId("s1")),
                Entry(Route(ScreenId.SPECIAL, special = place), focus = StopId("rCard1")),
                Entry(Route(ScreenId.ON_TAP, special = place)),
                Entry(Route(ScreenId.SPECIAL_CARD, special = place, card = 1)),
                Entry(Route(ScreenId.BLENDS, special = place, card = 1)),
                Entry(Route(ScreenId.TRIM, special = place, card = 1)),
                Entry(Route(ScreenId.PICK_VALUE, null, PickRole.SECOND, place, card = 1)),
            ),
        )
        assertEquals(state, roundTrip(state))
    }

    /** What a QR code or a question is for (KE-238): one picture stays one, not all of them. */
    @Test
    fun thePagesOfACaptureComeBackWithItsLink() {
        for (page in listOf(ScreenId.PHONE, ScreenId.SHOT_DELETE)) {
            for (link in listOf(null, "shots", "shots/s12")) {
                val state = ShellState(listOf(Entry(Route(page, link = link))))
                assertEquals("$page $link", state, roundTrip(state))
            }
        }
    }

    /** The first run's Icons page went with KE-145: a setup left there opens on Zones under it. */
    @Test
    fun aSetupSavedOnTheIconsPageOpensOnZones() {
        fun saved(vararg screens: String) = SavedStack.decode(
            Json.parseToJsonElement(
                screens.joinToString(prefix = "{\"ring\": true, \"stack\": [", postfix = "]}") {
                    """{"route": {"screen": "$it"}, "focus": "mp-1", "moved": true}"""
                },
            ),
        )
        fun screens(state: ShellState) = state.stack.map { (it.route as Route).screen }

        val zones = saved("setup2", "setupZones", "setupIcons")
        assertEquals(listOf(ScreenId.SETUP2, ScreenId.SETUP_ZONES), screens(zones))
        assertTrue(zones.ring)
        val done = saved("setupZones", "setupIcons", "done")
        assertEquals(listOf(ScreenId.SETUP_ZONES, ScreenId.DONE), screens(done))
        // Alone it names nothing this build can open: the activity starts as without it.
        val alone = runCatching { saved("setupIcons") }.exceptionOrNull()
        assertTrue("$alone", alone is IllegalArgumentException)
    }

    @Test
    fun aKeyThatIsMissingTakesItsDefault() {
        val text = """{"stack": [{"route": {"screen": "home"}}]}"""

        val state = SavedStack.decode(Json.parseToJsonElement(text))

        assertEquals(ShellState(listOf(Entry(Route(ScreenId.HOME)))), state)
    }

    @Test
    fun aFormItCannotReadThrowsWhatTheActivityCatches() {
        val unreadable = listOf(
            "",
            "{",
            "[]",
            """{"ring": true}""",
            """{"stack": []}""",
            """{"stack": [{"focus": "next"}]}""",
            """{"stack": [{"route": {"screen": "karoo"}}]}""",
            """{"stack": [{"route": {"slot": 1}}]}""",
            """{"stack": [{"route": {"screen": "field"}}]}""",
            """{"stack": [{"route": {"screen": "blends", "slot": 16}}]}""",
            """{"stack": [{"route": {"screen": "pickValue", "slot": 1}}]}""",
            """{"stack": [{"route": {"screen": "special"}}]}""",
            """{"stack": [{"route": {"screen": "special", "special": 6}}]}""",
            """{"stack": [{"route": {"screen": "specialCard", "special": 1}}]}""",
            """{"stack": [{"route": {"screen": "specialCard", "special": 1, "card": 3}}]}""",
            """{"stack": [{"route": {"screen": "specialPlace", "special": 1}}]}""",
            """{"stack": [{"route": {"screen": "pickValue", "slot": 1, "role": "third"}}]}""",
            """{"stack": [{"route": {"screen": "phone", "link": "trips/1"}}]}""",
            """{"stack": [{"route": {"screen": "home"}, "scroll": "top"}]}""",
            """{"stack": [{"route": {"screen": "home"}, "focus": 3}]}""",
            """{"stack": [{"route": {"screen": "home"}, "moved": "yes"}]}""",
        )
        for (text in unreadable) {
            val thrown = runCatching { SavedStack.decode(Json.parseToJsonElement(text)) }
                .exceptionOrNull()
            // What MainActivity catches: it then opens as it would without the form.
            val caught = thrown is IllegalArgumentException || thrown is IllegalStateException
            assertTrue("$text gave $thrown", caught)
        }
    }

    @Test
    fun theDebugExtrasOpenOneEntryWithTheRingHiddenAndMovedFalse() {
        val picker = SavedStack.opened(
            """{"screen": "pickValue", "slot": 2, "role": "second"}""",
            """{"filter": null, "folded": ["speed"], "stripScroll": 0}""",
        )
        val home = SavedStack.opened("""{"screen": "home"}""", null)

        val view = ViewState(folded = setOf("speed"))
        val entry = Entry(Route(ScreenId.PICK_VALUE, Slot(2), PickRole.SECOND), view = view)
        assertEquals(ShellState(listOf(entry), ring = false), picker)
        assertEquals(ShellState(listOf(Entry(Route(ScreenId.HOME)))), home)
    }

    /**
     * Each `route` and `view` of `states.json` reads into the one-entry stack the debug extras
     * open, and writes back as it was. No screen is built here: the screens' own tests do that.
     */
    @Test
    fun everyRouteAndViewOfStatesJsonReadsIntoOneEntryAndWritesBack() {
        val file = root.resolve("app/src/debug/assets/states.json")
        assumeTrue("fixtures absent (Q30)", file.isFile)

        val opened = HashSet<String>()
        for ((state, value) in Json.parseToJsonElement(file.readText()).jsonObject) {
            for ((screen, at) in value.jsonObject.getValue("routes").jsonObject) {
                val route = at.jsonObject.getValue("route")
                val view = at.jsonObject.getValue("view")
                val entry = SavedStack.opened(route.toString(), view.toString()).stack.single()
                val where = "$state › $screen"
                assertEquals(where, screen, (entry.route as Route).screen.id)
                assertEquals(where, route, SavedStack.json(entry.route as Route))
                assertEquals(where, view, SavedStack.json(entry.view))
                opened += screen
            }
        }
        assertEquals(ScreenId.entries.map { it.id }.toSet(), opened)
    }

    @Test
    fun theDumpLineHasTheKeysAndFormsOfAWalkStep() {
        val frame = ShellFrame(
            screen = screen("pickValue"),
            focus = StopId("v-0-0"),
            ring = true,
            scroll = 70,
            stripScroll = 200,
            tabs = Tabs(TabMark.LEFT, TabMark.RIGHT),
            pill = PillSpec(PillWord.SHOW_ALL, PillWord.SHOW_ALL.mark, "Show all", false),
        )
        val said = Said(
            StringId("said_poured"),
            listOf(
                Arg.Value(ValueId("SPEED")),
                Arg.Str(StringId("speed")),
                Arg.Num(1),
                Arg.Text("A"),
            ),
        )

        val line = DumpLine.of(frame, Route(ScreenId.PICK_VALUE, Slot(1), PickRole.MAIN), said)

        val want = """
            {"screen": "pickValue", "slot": 1, "role": "main", "focus": "v-0-0", "ring": true,
             "scroll": 70, "stripScroll": 200, "pill": "show_all",
             "tabs": {"up": "left", "down": "right"},
             "said": {"id": "said_poured", "args": [{"type": "Value", "id": "SPEED"},
               {"type": "Str", "id": "speed"}, {"type": "Num", "n": 1},
               {"type": "Text", "text": "A"}]}}
        """
        assertEquals(KEYS, line.keys.toList())
        assertEquals(Json.parseToJsonElement(want), line)
    }

    @Test
    fun aDumpLineOfAPageWithNothingShownHoldsNulls() {
        val frame = ShellFrame(screen("contrib"), null, false, 0, 0, tabs = null, pill = null)

        val line = DumpLine.of(frame, Route(ScreenId.CONTRIB), said = null)

        val want = """
            {"screen": "contrib", "slot": null, "role": null, "focus": null, "ring": false,
             "scroll": 0, "stripScroll": 0, "pill": null, "tabs": null, "said": null}
        """
        assertEquals(Json.parseToJsonElement(want), line)
    }

    @Test
    fun theDumpLinePrintsEveryStepOfTheWalksAsTheWalkHasIt() {
        val file = root.resolve("app-shell/src/test/resources/fixtures/screens/walks.jsonl.gz")
        assumeTrue("fixtures absent (Q30)", file.isFile)

        var steps = 0
        GZIPInputStream(file.inputStream()).bufferedReader().useLines { lines ->
            // The first line holds the sources, no walk.
            for (text in lines.drop(1)) {
                val walk = Json.parseToJsonElement(text).jsonObject
                val name = "${walk.text("walk")} (${walk.text("lang")})"
                val all = walk.getValue("steps").jsonArray
                for ((i, step) in all.withIndex()) {
                    val where = "$name, step $i"
                    val frame = step.jsonObject["frame"]
                    // Only a last step may have no frame: it left Doppio.
                    if (frame is JsonNull && i == all.lastIndex) continue
                    val want = frame as? JsonObject
                    checkNotNull(want) { "$where: a frame must be an object, not $frame" }
                    // On a page about a specialty field its place, and its card, follow the role.
                    val place = listOf("special", "card").filter { it in want }
                    val role = KEYS.indexOf("role") + 1
                    val keys = KEYS.take(role) + place + KEYS.drop(role)
                    assertEquals(where, keys, want.keys.toList())
                    val line = DumpLine.of(frameOf(want), SavedStack.routeOf(want), saidOf(want))
                    assertEquals(where, want, line)
                    steps++
                }
            }
        }
        assertTrue("The walks gave no step to print", steps > 0)
        println("SavedStackTest: $steps walk steps printed as the walks have them")
    }

    /** [state] through the text the activity saves, and back. */
    private fun roundTrip(state: ShellState): ShellState =
        SavedStack.decode(Json.parseToJsonElement(SavedStack.encode(state).toString()))

    /** The frame of a walk step: what the dump line reads of a frame. */
    private fun frameOf(step: JsonObject): ShellFrame<Unit> = ShellFrame(
        screen = screen(checkNotNull(step.text("screen"))),
        focus = step.text("focus")?.let(::StopId),
        ring = step.getValue("ring").jsonPrimitive.boolean,
        scroll = step.getValue("scroll").jsonPrimitive.int,
        stripScroll = step.getValue("stripScroll").jsonPrimitive.int,
        tabs = (step["tabs"] as? JsonObject)?.let { Tabs(it.mark("up"), it.mark("down")) },
        pill = step.text("pill")?.let { word ->
            val pill = PillWord.valueOf(word.uppercase())
            PillSpec(pill, pill.mark, text = "", showWord = false)
        },
    )

    private fun saidOf(step: JsonObject): Said? = (step["said"] as? JsonObject)?.let { said ->
        Said(
            StringId(checkNotNull(said.text("id"))),
            said.getValue("args").jsonArray.map { it.jsonObject.arg() },
        )
    }

    private fun JsonObject.arg(): Arg = when (val type = text("type")) {
        "Value" -> Arg.Value(ValueId(checkNotNull(text("id"))))
        "Str" -> Arg.Str(StringId(checkNotNull(text("id"))))
        "Num" -> Arg.Num(getValue("n").jsonPrimitive.int)
        "Text" -> Arg.Text(checkNotNull(text("text")))
        else -> error("No argument type $type: $this")
    }

    private fun JsonObject.mark(key: String): TabMark =
        TabMark.valueOf(checkNotNull(text(key)).uppercase())

    private fun JsonObject.text(key: String): String? =
        get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive?.content

    /** A frame of the screen [id] with nothing on it: the dump line reads only its id. */
    private fun screen(id: String) = ScreenFrame<Unit>(
        id = id,
        elements = emptyList(),
        stops = emptyList(),
        start = null,
        contentHeight = 800,
        topInset = null,
        hasBar = false,
        onBack = null,
    )

    private companion object {
        /** The keys of a walk step's frame, in their order. */
        val KEYS = listOf(
            "screen", "slot", "role", "focus", "ring", "scroll", "stripScroll", "pill", "tabs",
            "said",
        )

        val WITH_CARD = setOf(ScreenId.SPECIAL_CARD, ScreenId.SPECIAL_PLACE)

        val WITH_SPECIAL = WITH_CARD + setOf(ScreenId.SPECIAL, ScreenId.HOUSE_TRIOS)

        val WITH_SLOT = setOf(
            ScreenId.FIELD, ScreenId.BLENDS, ScreenId.PICK_VALUE, ScreenId.ON_TAP, ScreenId.TRIM,
        )

        /** The repository root: the test runs in the module's folder. */
        val root: File = checkNotNull(File("").absoluteFile.parentFile).also { root ->
            check(root.resolve("settings.gradle.kts").isFile) {
                "SavedStackTest runs in a module folder of the repository, not in $root"
            }
        }
    }
}
