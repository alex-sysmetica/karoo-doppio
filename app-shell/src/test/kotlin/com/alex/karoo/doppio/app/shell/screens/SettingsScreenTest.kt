package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.gen.AppInfoGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.DebugHooks
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ShellTexts
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `settings`: the page equals its fixture lines in every recorded state and five languages, the
 * switches walk passes over the real page, and what no fixture line holds: the row icons, the
 * bands, what each ● writes, the footer's template.
 */
class SettingsScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETTINGS)
        println("settings: $lines fixture lines equal")
    }

    /** ● on Top button arrows shows the tabs in the same step, ● again takes them away. */
    @Test
    fun theSwitchesWalkPasses() {
        println("settings: ${SettingsAndTextPages.replayWalks("switches")} walks replayed")
    }

    @Test
    fun theRowsAreEightAndTheBandsTwoInTheOrderBelow() {
        // Night mode's strip comes first, where Home's card sends the rider (KE-176). The rows of
        // Accessibility and of Developer are on pages of their own, each opened by a row. What's
        // new opens from Home's news card alone. A band Control Center (KE-113) holds Show in
        // Control Center and the row Card colour, above About, where Developer is before Licences.
        val frame = SettingsScreen.build(SettingsAndTextPages.ctx(ScreenId.SETTINGS))
        val rows = frame.elements.filterIsInstance<Row>()
        assertEquals(
            listOf(
                "sUpd", "rLang", "rAcc", "hCards", "sCards", "rCards", "hAbout", "rHelp",
                "rDev", "rLic",
            ),
            rows.map { it.id.id },
        )
        assertEquals(
            listOf("night", "sUpd", "rLang", "rAcc", "sCards", "rCards", "rHelp", "rDev", "rLic"),
            frame.stops.filter { it.within == null }.map { it.id.id },
        )
        assertEquals("night", frame.start?.id)
        val strip = frame.elements.filterIsInstance<Segmented>().single()
        assertTrue(strip.rect.y + strip.rect.h < rows.first().rect.y)
        rows.zipWithNext().forEach { (a, b) -> assertEquals(a.rect.y + a.rect.h, b.rect.y, 0.0) }
    }

    /**
     * Night mode goes with the Karoo for a new rider. ● goes into the strip, to the way in use, and
     * ● on another stores it (KE-176).
     */
    @Test
    fun nightModeGoesWithTheKarooUntilAnotherWayIsPicked() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        fun ctx() = SettingsAndTextPages.ctx(ScreenId.SETTINGS, editor)
        fun strip() =
            SettingsScreen.build(ctx()).elements.filterIsInstance<Segmented>().single()
        assertEquals(listOf("Off", "On", "With the Karoo"), strip().options)
        assertEquals(2, strip().selected)
        assertEquals(StopId("night-2"), press(ctx(), "night")?.focus)
        for ((k, mode) in listOf(NightMode.OFF, NightMode.ON, NightMode.KAROO).withIndex()) {
            assertNull(press(ctx(), "night-$k"))
            assertEquals(mode, editor.ui.app.nightMode)
            assertEquals(k, strip().selected)
        }
    }

    /** Whoever picked in Settings knows of night mode: Home's card about it does not come back. */
    @Test
    fun aPickOfNightModeMarksItsCardSeen() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        assertFalse(editor.ui.state.nightSeen)
        press(SettingsAndTextPages.ctx(ScreenId.SETTINGS, editor), "night-0")
        assertTrue(editor.ui.state.nightSeen)
    }

    /** Show in Control Center is off for a new rider, and ● turns it on (KE-113). */
    @Test
    fun showInControlCenterIsOffAndTurnsOn() {
        val editor = FakeEditor(SettingsAndTextPages.ui())
        val ctx = SettingsAndTextPages.ctx(ScreenId.SETTINGS, editor = editor)
        val frame = SettingsScreen.build(ctx)
        val row = frame.elements.filterIsInstance<Row>().single { it.id.id == "sCards" }
        assertEquals(listOf("Show in Control Center"), row.title)
        assertEquals(false, row.on)
        frame.stops.single { it.id.id == "sCards" }
            .press(SettingsAndTextPages.ctx(ScreenId.SETTINGS, editor = editor))
        assertEquals(true, editor.ui.app.controlCenterCards)
    }

    /** Card colour, under Control Center, names the colour picked and opens its page. */
    @Test
    fun cardColourNamesItsColourAndOpensItsPage() {
        val frame = SettingsScreen.build(SettingsAndTextPages.ctx(ScreenId.SETTINGS))
        val band = frame.elements.filterIsInstance<Row>().single { it.id.id == "hCards" }
        assertEquals(listOf("CONTROL CENTER"), band.title)
        val row = frame.elements.filterIsInstance<Row>().single { it.id.id == "rCards" }
        assertEquals(listOf("Card colour"), row.title)
        assertEquals(listOf("Blue"), row.sub)
        val stop = frame.stops.single { it.id.id == "rCards" }
        val opened = stop.press(SettingsAndTextPages.ctx(ScreenId.SETTINGS))
        assertEquals(Route(ScreenId.CARD_COLOUR), opened?.go)
    }

    /**
     * A switch row is 103 high while its name and its help take one line each (here at 8 px a
     * character), as the Karoo's own rows are. A name too long for its column is split there, as
     * its help is: on two lines it makes its row 139, and the rows under it move down 36.
     */
    @Test
    fun aSwitchRowIs103AndItsNameWrapsAtItsColumn() {
        val en = StringTables.strings(LangIds.EN)
        val long = "Update notices for every fresh roast we pour"
        fun ctx(t: Strings) = HomeFieldChecks.measuredByLength(
            SettingsAndTextPages.ctx(ScreenId.SETTINGS, t = t),
            8.0,
        )
        fun rows(t: Strings) = SettingsScreen.build(ctx(t)).elements.filterIsInstance<Row>()
            .associateBy { it.id.id }
        val one = rows(en)
        val upd = one.getValue("sUpd")
        assertEquals(listOf("Update notices"), upd.title)
        assertEquals(1, upd.sub.size)
        assertEquals(103.0, upd.rect.h, 0.0)
        val two = rows(SettingsAndTextPages.Override(en, StringIds.UPDATE_NOTICES, long))
        val wrapped = two.getValue("sUpd")
        val split = Lines.split(long, TextStyle.TITLE, SWITCH_COLUMN, ctx(en).measure)
        assertEquals(split, wrapped.title)
        assertEquals(2, wrapped.title.size)
        assertEquals(1, wrapped.sub.size)
        assertEquals(139.0, wrapped.rect.h, 0.0)
        // Accessibility is the row under Update notices since its switches moved (KE-98).
        assertEquals(one.getValue("rAcc").rect.y + 36, two.getValue("rAcc").rect.y, 0.0)
    }

    /**
     * The rows of the pages under Settings follow the one row rule, as Settings' own do:
     * Accessibility's four switches, Developer's rows and, in a debug build, its row Debug and the
     * Debug page's switch and row Timing lab. Each title is split at its column (a switch's 350, a
     * nav row's 339.83), and each row is as high as its lines need. At 24 px a character the names
     * wrap and the rows grow; the rows of a page follow each other without a gap.
     */
    @Test
    fun theAccessibilityAndDebugRowsFollowTheOneRowRule() {
        val hooks = object : DebugHooks {
            private var remember = false
            override val rememberFirstRun: Boolean get() = remember

            override fun setRememberFirstRun(on: Boolean) {
                remember = on
            }

            override fun startTimingLab() = Unit
        }
        val pages = mapOf(
            ScreenId.SETTINGS to SettingsScreen,
            ScreenId.ACCESSIBILITY to AccessibilityScreen,
            ScreenId.DEVELOPER to DeveloperScreen,
            ScreenId.DEBUG to DebugScreen,
        )
        listOf(8.0, 24.0).forEach { px ->
            val measure = object : TextMeasure {
                override fun width(text: String, style: TextStyle): Double = text.length * px
            }
            val wrapped = pages.mapValues { (id, screen) ->
                val ctx = SettingsAndTextPages.ctx(id, debug = hooks, measure = measure)
                val rows = screen.build(ctx).elements.filterIsInstance<Row>()
                rows.zipWithNext { a, b -> assertEquals(a.rect.y + a.rect.h, b.rect.y, 0.0) }
                val boxes = rows.filter { it.kind != RowKind.SECTION }
                boxes.forEach { row ->
                    val where = "${id.id} at $px px a character: ${row.id.id}"
                    val column = if (row.kind == RowKind.SWITCH) SWITCH_COLUMN else NAV_COLUMN
                    val name = row.title.joinToString(" ")
                    val split = Lines.split(name, TextStyle.TITLE, column, measure)
                    assertEquals(where, split, row.title)
                    assertEquals(where, Heights.row(row.title.size, row.sub.size), row.rect.h, 0.0)
                }
                boxes.count { it.title.size > 1 }
            }
            val ids = pages.keys.associateWith { id ->
                pages.getValue(id).build(SettingsAndTextPages.ctx(id, debug = hooks))
                    .elements.filterIsInstance<Row>().map { it.id.id }
            }
            val developer = listOf(
                "sLogs", "sCities", "hTour", "rTour", "sTour", "hSetup", "rSetup", "sSetup",
                "rDebug",
            )
            assertEquals(developer, ids.getValue(ScreenId.DEVELOPER))
            assertEquals(listOf("sDebugFirstRun", "rTimingLab"), ids.getValue(ScreenId.DEBUG))
            if (px == 8.0) {
                assertEquals(0, wrapped.getValue(ScreenId.ACCESSIBILITY))
            } else {
                assertEquals(4, wrapped.getValue(ScreenId.ACCESSIBILITY))
                assertEquals(1, wrapped.getValue(ScreenId.DEBUG))
            }
        }
    }

    /**
     * The Debug page's row Timing lab (KE-116): a nav row without an icon under the switch. ●
     * starts the lab once through the debug hooks and the page stays. Without the hooks, as in a
     * release build, the row is not there.
     */
    @Test
    fun theDebugPagesTimingLabRowStartsTheLabAndStays() {
        var started = 0
        val hooks = object : DebugHooks {
            override val rememberFirstRun: Boolean = false

            override fun setRememberFirstRun(on: Boolean) = Unit

            override fun startTimingLab() {
                started++
            }
        }
        val ctx = SettingsAndTextPages.ctx(ScreenId.DEBUG, debug = hooks)
        val frame = DebugScreen.build(ctx)
        val row = frame.elements.filterIsInstance<Row>().single { it.id.id == "rTimingLab" }
        assertEquals(RowKind.NAV, row.kind)
        assertNull(row.icon)
        assertEquals(listOf("Timing lab"), row.title)
        val stop = frame.stops.single { it.id.id == "rTimingLab" }
        assertEquals(PillWord.OPEN, stop.pill)
        assertNull(stop.press(ctx))
        assertEquals(1, started)
        val release = DebugScreen.build(SettingsAndTextPages.ctx(ScreenId.DEBUG))
        assertTrue(release.stops.none { it.id.id == "rTimingLab" })
    }

    /** The row icons are slots no fixture line holds; a switch row has none. */
    @Test
    fun eachRowCarriesItsIconSlotAndNoSwitchHasOne() {
        val rows = SettingsScreen.build(SettingsAndTextPages.ctx(ScreenId.SETTINGS)).elements
            .filterIsInstance<Row>().associateBy { it.id.id }
        mapOf(
            "rLang" to RowSlots.LANGUAGE,
            "rAcc" to RowSlots.ACCESSIBILITY,
            "rDev" to RowSlots.DEBUG,
            "rHelp" to RowSlots.HELP,
            "rLic" to RowSlots.LICENCES,
        ).forEach { (id, slot) ->
            assertEquals(id, RowKind.NAV, rows.getValue(id).kind)
            assertEquals(id, slot.ref(), rows.getValue(id).icon)
        }
        assertEquals(RowKind.SWITCH, rows.getValue("sUpd").kind)
        assertNull(rows.getValue("sUpd").icon)
        val acc = AccessibilityScreen.build(SettingsAndTextPages.ctx(ScreenId.ACCESSIBILITY))
            .elements.filterIsInstance<Row>().associateBy { it.id.id }
        assertEquals(listOf("sRed", "sHome", "sTabs", "sText"), acc.keys.toList())
        acc.forEach { (id, row) ->
            assertEquals(id, RowKind.SWITCH, row.kind)
            assertNull(id, row.icon)
        }
    }

    /** A band: the name in capitals, no icon, count or fold mark, and no stop. */
    @Test
    fun theBandsArePlainBandsWithoutAStop() {
        val frame = SettingsScreen.build(SettingsAndTextPages.ctx(ScreenId.SETTINGS))
        // Accessibility is a row now, its switches on their own page.
        mapOf("hCards" to "CONTROL CENTER", "hAbout" to "ABOUT").forEach { (id, title) ->
            val band = frame.elements.filterIsInstance<Row>().single { it.id.id == id }
            assertEquals(RowKind.SECTION, band.kind)
            assertEquals(listOf(title), band.title)
            assertEquals(Dims.SECTION_H.toDouble(), band.rect.h, 0.0)
            assertNull(band.icon)
            assertNull(band.count)
            assertNull(band.open)
            assertTrue(frame.stops.none { it.element == band.id })
        }
    }

    /**
     * Each switch flips its own setting and nothing else in the records, and the page stays.
     * The page built after each press shows the switch in its new state: on or off, and the pill
     * that says what ● does next. Pressed twice, it is back where it started.
     */
    @Test
    fun eachSwitchFlipsItsSettingAndStays() {
        val flags = mapOf<String, (AppSettings) -> Boolean>(
            "sUpd" to { it.updateNotices },
            "sRed" to { it.reduceAnimation },
            // Static Home image shows the stored animateExamples inverted (KE-94).
            "sHome" to { !it.animateExamples },
            "sTabs" to { it.topButtonArrows },
            "sText" to { it.buttonText },
            "sTour" to { it.tourEachTime },
            "sSetup" to { it.setupEachTime },
            "sLogs" to { it.debugLogs },
            "sCities" to { it.longCities },
        )
        val flips = mapOf<String, (AppSettings) -> AppSettings>(
            "sUpd" to { it.copy(updateNotices = !it.updateNotices) },
            "sRed" to { it.copy(reduceAnimation = !it.reduceAnimation) },
            "sHome" to { it.copy(animateExamples = !it.animateExamples) },
            "sTabs" to { it.copy(topButtonArrows = !it.topButtonArrows) },
            "sText" to { it.copy(buttonText = !it.buttonText) },
            "sTour" to { it.copy(tourEachTime = !it.tourEachTime) },
            "sSetup" to { it.copy(setupEachTime = !it.setupEachTime) },
            "sLogs" to { it.copy(debugLogs = !it.debugLogs) },
            "sCities" to { it.copy(longCities = !it.longCities) },
        )
        flips.forEach { (id, flip) ->
            val editor = FakeEditor(SettingsAndTextPages.ui())
            val before = editor.ui
            val was = flags.getValue(id)(before.app)
            assertSwitchShows(id, editor, was)
            assertNull(id, press(SettingsAndTextPages.ctx(pageOf(id), editor), id))
            assertEquals(id, before.copy(app = flip(before.app)), editor.ui)
            assertSwitchShows(id, editor, !was)
            assertNull(id, press(SettingsAndTextPages.ctx(pageOf(id), editor), id))
            assertEquals(id, before, editor.ui)
            assertSwitchShows(id, editor, was)
        }
    }

    /** Developer's two rows Show now open the welcome tour and the welcome setup, as a push. */
    @Test
    fun developerOpensEachPartOfTheFirstRun() {
        mapOf("rTour" to ScreenId.WELCOME, "rSetup" to ScreenId.LANG).forEach { (id, screen) ->
            val editor = FakeEditor(SettingsAndTextPages.ui())
            val before = editor.ui
            val outcome = press(SettingsAndTextPages.ctx(ScreenId.DEVELOPER, editor), id)
            assertEquals(id, Outcome(go = Route(screen)), outcome)
            assertEquals(id, before, editor.ui)
        }
    }

    /** Every other row opens its screen as a push (`welcome` too: it is then no root). */
    @Test
    fun theOtherRowsOpenTheirScreensAndWriteNothing() {
        mapOf(
            "rLang" to ScreenId.LANG_SET,
            "rDev" to ScreenId.DEVELOPER,
            "rHelp" to ScreenId.CONTRIB,
            "rLic" to ScreenId.LICENCES,
        ).forEach { (id, screen) ->
            val editor = FakeEditor(SettingsAndTextPages.ui())
            val outcome = press(SettingsAndTextPages.ctx(ScreenId.SETTINGS, editor), id)
            assertEquals(id, Outcome(go = Route(screen)), outcome)
            assertEquals(id, SettingsAndTextPages.ui(), editor.ui)
        }
    }

    /**
     * Language names the language, or says that field names stay in English while that switch
     * is on in another language than English: the stored switch, else on for a Karoo in English
     * (KE-112).
     */
    @Test
    fun languageNamesTheFieldNamesInEnglishOnlyOutsideEnglish() {
        fun sub(app: AppSettings, karooEnglish: Boolean = false): List<String> {
            val ctx = SettingsAndTextPages.ctx(
                ScreenId.SETTINGS,
                FakeEditor(SettingsAndTextPages.ui().copy(app = app)),
                t = StringTables.strings(app.language ?: LangIds.EN),
                karooEnglish = karooEnglish,
            )
            return SettingsScreen.build(ctx).elements.filterIsInstance<Row>()
                .single { it.id.id == "rLang" }.sub
        }
        assertEquals(listOf("English"), sub(AppSettings(LangIds.EN, fieldNamesEnglish = true)))
        assertEquals(listOf("Deutsch"), sub(AppSettings(LangIds.DE)))
        val german = StringTables.strings(LangIds.DE)
        val englishNames = listOf(
            german.format(StringIds.SETTINGS_LANGUAGE_SUB_ENGLISH_NAMES, "Deutsch"),
        )
        assertEquals(englishNames, sub(AppSettings(LangIds.DE, fieldNamesEnglish = true)))
        // Nothing stored: on while the Karoo is in English; a stored Off wins.
        assertEquals(englishNames, sub(AppSettings(LangIds.DE), karooEnglish = true))
        val off = AppSettings(LangIds.DE, fieldNamesEnglish = false)
        assertEquals(listOf("Deutsch"), sub(off, karooEnglish = true))
    }

    /**
     * The footer formats its template with the app's own version and the short address and adds
     * no break of its own, under today's template and under the one that breaks the line itself.
     * With that one the dot is gone and the address stands on line 2. The version is the build's,
     * not the newest release's, which What's new names.
     */
    @Test
    fun theFooterFollowsItsTemplateAndItsLineBreak() {
        val version = SettingsAndTextPages.VERSION_NAME
        val newest = ReleasesGen.all.first().version
        assertTrue(version != newest)
        val english = StringTables.strings(LangIds.EN)
        val broken = SettingsAndTextPages.Override(
            english,
            StringIds.SETTINGS_FOOTER,
            "Doppio {0}\n{1}",
        )
        val measure = SettingsAndTextPages.ctx(ScreenId.SETTINGS).measure
        listOf(english, broken).forEach { t ->
            assertEquals(
                Lines.split(
                    t.format(StringIds.SETTINGS_FOOTER, version, AppInfoGen.shortUrl),
                    TextStyle.SMALL,
                    Dims.COL_W.toDouble(),
                    measure,
                ),
                foot(t),
            )
        }
        assertEquals(listOf("Doppio $version", AppInfoGen.shortUrl), foot(broken))
    }

    private fun foot(t: Strings): List<String> =
        SettingsScreen.build(SettingsAndTextPages.ctx(ScreenId.SETTINGS, t = t)).elements
            .filterIsInstance<Text>().single { it.id.id == "foot" }.lines

    private fun press(ctx: BuildCtx, id: String): Outcome? =
        screenOf(ctx.route.screen).build(ctx).stops.single { it.id.id == id }.press(ctx)

    /** Update notices stays on Settings; the others are on Accessibility and on Developer. */
    private fun pageOf(id: String): ScreenId = when (id) {
        "sUpd" -> ScreenId.SETTINGS
        "sTour", "sSetup", "sLogs", "sCities" -> ScreenId.DEVELOPER
        else -> ScreenId.ACCESSIBILITY
    }

    private fun screenOf(screen: ScreenId) = when (screen) {
        ScreenId.ACCESSIBILITY -> AccessibilityScreen
        ScreenId.DEVELOPER -> DeveloperScreen
        else -> SettingsScreen
    }

    /**
     * The switch [id] on the page built from [editor]'s records is [on]: its toggle has no word,
     * and its pill says Turn off or Turn on.
     */
    private fun assertSwitchShows(id: String, editor: FakeEditor, on: Boolean) {
        val ctx = SettingsAndTextPages.ctx(pageOf(id), editor)
        val frame = screenOf(pageOf(id)).build(ctx)
        val row = frame.elements.filterIsInstance<Row>().single { it.id.id == id }
        assertEquals(id, on, row.on)
        assertEquals(id, "", row.toggleWord)
        assertEquals(
            id,
            if (on) PillWord.TURN_OFF else PillWord.TURN_ON,
            frame.stops.single { it.id.id == id }.pill,
        )
    }

    private companion object {
        /** A switch's name and help column: the row less its padding, the toggle and a gap. */
        const val SWITCH_COLUMN = 350.0

        /** A nav row's title and second line column: less the icon and the chevron too. */
        const val NAV_COLUMN = 339.828125
    }
}

/**
 * What the tests of the settings and text pages share: a context without the fixtures, for the
 * cases no fixture line holds, and the replay of the walks that stay on these pages.
 */
internal object SettingsAndTextPages {
    /** The four pages of this package, by their ids. */
    val screens: Map<ScreenId, Screen<BuildCtx>> = mapOf(
        ScreenId.SETTINGS to SettingsScreen,
        ScreenId.WHATS_NEW to WhatsNewScreen,
        ScreenId.CONTRIB to ContribScreen,
        ScreenId.LICENCES to LicencesScreen,
    )

    /**
     * The context of a one-entry stack on [screen] in the app's defaults, the app in English,
     * the build's version [VERSION_NAME], without the fixtures. Texts measure [CharWidths]; there
     * is no field to probe. [t] replaces the English texts, [editor] holds the records, [notices]
     * is the notices text, [debug] a debug build's hooks and [measure] another measure. [root]
     * `false`: the entry stands on another, as when Home opened it. [valueNames]: the field
     * names' table, [t] unless Field names in English says otherwise.
     */
    fun ctx(
        screen: ScreenId,
        editor: FakeEditor = FakeEditor(ui()),
        notices: String = "",
        t: Strings = StringTables.strings(LangIds.EN),
        debug: DebugHooks? = null,
        measure: TextMeasure = CharWidths,
        karooEnglish: Boolean = false,
        karooNight: Boolean = false,
        root: Boolean = true,
        valueNames: Strings = t,
    ): BuildCtx = BuildCtx(
        ui = editor.ui,
        route = Route(screen),
        view = ViewState(),
        t = t,
        valueNames = valueNames,
        names = StringTables.fieldNames(LangIds.EN),
        measure = measure,
        fieldProbe = NoProbe,
        catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen),
        env = Env(
            versionName = VERSION_NAME,
            systemLang = LangIds.EN,
            notices = notices,
            animate = true,
            clock24h = true,
            karooEnglish = karooEnglish,
            karooNight = karooNight,
        ),
        root = root,
        editor = editor,
        texts = ShellTexts(t),
        debug = debug,
    )

    /** The stored records of a fresh install, the app in English. */
    fun ui(): UiState = UiState(
        fields = List(BLENDS) { FieldConfig() },
        style = StyleSettings(),
        app = AppSettings(language = LangIds.EN),
        state = AppState(),
    )

    /**
     * Replays the walks named [names], each in the five languages, through the engine over this
     * package's real pages; a page of another package comes from the walk's fixture lines. After
     * every event the screen, focus, ring, scroll, strip scroll, pill word, tabs and what was said
     * must be the recorded ones. Returns how many walks were replayed. Skips without the fixtures.
     */
    fun replayWalks(vararg names: String): Int {
        val walks = ScreenFixtures.walks.filter { it.name in names }
        assertEquals(
            "the walks ${names.toList()} in every language",
            names.size * ScreenFixtures.langs.size,
            walks.size,
        )
        val differences = walks.mapNotNull(::replay)
        assertTrue(
            "${differences.size} walk(s) differ:\n" + differences.joinToString("\n"),
            differences.isEmpty(),
        )
        return walks.size
    }

    /** The first step of [walk] whose moment is not the recorded one, `null` when none. */
    private fun replay(walk: Walk): String? {
        val fixture = FixtureWalk(walk)
        val engine = ShellEngine(
            ScreenRegistry { route -> screens[(route as Route).screen] ?: Screens.screen(route) },
        )
        var state = fixture.start
        walk.steps.forEachIndexed { i, step ->
            fixture.step = i
            val reduced = engine.reduce(state, step.event, fixture::ctx)
            val got = fixture.frameOf(reduced)
            if (got != step.frame) {
                return "${walk.where}, step ${i + 1} (${step.event}): " +
                    "expected ${step.frame}, got $got"
            }
            state = reduced.state
        }
        return null
    }

    /** Every character 10 px wide: a measure for texts no fixture holds. */
    private object CharWidths : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * CHAR_W
    }

    /** [base], with the text of [id] replaced by [template]. */
    class Override(
        private val base: Strings,
        private val id: StringId,
        private val template: String,
    ) : Strings by base {
        override fun get(id: StringId): String = if (id == this.id) template else base[id]

        override fun format(id: StringId, vararg args: Any): String =
            if (id != this.id) {
                base.format(id, *args)
            } else {
                args.foldIndexed(template) { i, text, arg -> text.replace("{$i}", "$arg") }
            }
    }

    /** The settings and text pages draw no field. */
    private object NoProbe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
            error("no field on this page")

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = error("no field on this page")

        override fun longNamesShow(name: FieldName, icons: Int): Boolean =
            error("no field on this page")
    }

    /**
     * The build's version in this context: unlike the newest release's, so a test can tell which
     * of the two a page shows.
     */
    const val VERSION_NAME = "1.2.3"

    /** The ten Blends of the app. */
    private const val BLENDS = 10

    private const val CHAR_W = 10.0
}
