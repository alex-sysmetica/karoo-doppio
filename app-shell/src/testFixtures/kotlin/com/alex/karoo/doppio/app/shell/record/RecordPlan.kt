package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.PhoneRefusal
import com.alex.karoo.doppio.app.shell.PhoneState
import com.alex.karoo.doppio.app.shell.PhoneStep
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.ViewState
import java.time.LocalDateTime

/**
 * What a recording holds: the stored states, the screens each one is recorded on and with which
 * routes, and the walks. Test data of the recorder, read by no app code.
 *
 * A line's id is `<screen>[-<slot>[-<card>][-<role>]]__<state>` ([lineId]). Every state is recorded
 * in every language of [LANGS] unless it names its own.
 */
object RecordPlan {
    /** The languages of a recording, English first. */
    val LANGS: List<Lang> = LanguageTableGen.rows.map { it.id }

    /** Those with both voices, the café's and the mechanic's (KE-189). */
    val VOICED: Set<Lang> = LANGS.filter { StringTables.voices(it) != null }.toSet()

    /** The screens of a state. */
    sealed interface Screens {
        /** Every screen. */
        data object All : Screens

        /** The screens whose `fresh` page in the same language draws an example field. */
        data object WithFields : Screens

        data class Only(val ids: List<ScreenId>) : Screens
    }

    /**
     * What a page shows that is no record of the rider's (KE-238): the [captures] on the Karoo, and
     * how far the link to a [phone] is.
     */
    data class Shown(
        val captures: List<CaptureItem> = emptyList(),
        val phone: PhoneState = PhoneState.Looking,
    )

    /**
     * One stored state. [view]: the picker view its pages open with. [langs]: the languages it
     * is recorded in, `null` for all. [shown]: what there is beside the records.
     */
    data class State(
        val id: String,
        val ui: UiState,
        val screens: Screens,
        val view: ViewState = ViewState(),
        val langs: Set<Lang>? = null,
        val shown: Shown = Shown(),
    )

    /** The state `news`: lower than every release, never `null`. */
    const val NEWS_SEEN = "0.9.0"

    private val fresh = StateJson.FRESH

    /** With Ring the bell and its bell on the field, in a colour that is not the default. */
    private fun FieldConfig.ringing(): FieldConfig =
        copy(tap = TapIds.RING_BELL, tapIcon = true, tapIconColour = TapIconColour.GREY)

    /** The four Blends of `filled`: a house blend, a single, a pair with a zone, a second alone. */
    private val filledFields: List<FieldConfig> = listOf(
        FieldConfig(main = ValueId("SPEED"), second = ValueId("AVERAGE_SPEED")),
        FieldConfig(main = ValueId("HEART_RATE")),
        FieldConfig(main = ValueId("POWER"), second = ValueId("POWER_ZONE")),
        FieldConfig(second = ValueId("CADENCE")),
    ).let { it + fresh.fields.drop(it.size) }

    private val filled: UiState = fresh.copy(
        fields = filledFields,
        state = fresh.state.copy(introDone = true, seenOnRide = true),
    )

    private val auto: UiState = filled.copy(
        fields = listOf(
            FieldConfig(ValueId("doppio:AUTO_CLIMB_LEFT"), ValueId("doppio:AUTO_TIME_TO_SUN")),
            FieldConfig(ValueId("TIME_OF_ARRIVAL"), ValueId("doppio:AUTO_SUN")),
        ) + filledFields.drop(2),
    )

    /**
     * Four Blends with a style of their own (KE-199): a pair, a single, a pair with a zone and one
     * that switches by itself too; the fifth is a pair in the style of all fields.
     */
    private val ownStyle: UiState = filled.copy(
        fields = listOf(
            filledFields[0].copy(
                style = StylePatch(layout = Layout.HEADER, colour = ColourId("cherry")),
            ),
            filledFields[1].copy(style = StylePatch(colour = ColourId("cobalt"))),
            filledFields[2].copy(
                style = StylePatch(zoneColours = ZoneColours.ONE, zoneLook = ZoneLook.TENTHS),
            ),
            FieldConfig(
                ValueId("doppio:AUTO_CLIMB_LEFT"), ValueId("doppio:AUTO_TIME_TO_SUN"),
                style = StylePatch(highlight = Highlight.SECONDARY),
            ),
            FieldConfig(ValueId("AVERAGE_SPEED_LAP"), ValueId("AVERAGE_SPEED")),
        ) + filledFields.drop(5),
    )

    /**
     * `trim` (KE-240): two Blends with a temperature of the ride, one that trims its peaks and one
     * that does not, and a Trio with such a card.
     */
    private val trim: UiState = filled.copy(
        fields = listOf(
            FieldConfig(
                ValueId("doppio:AVG_TEMPERATURE"), ValueId("TEMPERATURE"), trimPeaks = true,
            ),
            FieldConfig(ValueId("doppio:MIN_TEMPERATURE"), ValueId("doppio:MAX_TEMPERATURE")),
        ) + filledFields.drop(2),
        specials = listOf(
            SpecialConfig(
                SpecialIds.TRIO,
                listOf(
                    FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED")),
                    FieldConfig(ValueId("doppio:AVG_TEMPERATURE"), trimPeaks = true),
                    FieldConfig(ValueId("CADENCE")),
                ),
            ),
        ).let { it + fresh.specials.drop(it.size) },
    )

    /** Blend 1 with a zone, every field in [layout] and with a zone that looks so (KE-206). */
    private fun zoneLook(look: ZoneLook, layout: Layout, zone: String): UiState = filled.copy(
        fields = listOf(FieldConfig(ValueId("HEART_RATE"), ValueId(zone))) + filledFields.drop(1),
        style = filled.style.copy(layout = layout, zoneLook = look),
    )

    /**
     * `trio`: two specialty fields with an empty place between them. The first is one of single
     * and paired cards with a zone, the second has long names, in a smaller text, a zone too, and
     * rings.
     */
    private val trio: UiState = filled.copy(
        specials = listOf(
            SpecialConfig(
                SpecialIds.TRIO,
                listOf(
                    FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED")),
                    FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
                    FieldConfig(ValueId("CADENCE")),
                ),
            ),
            SpecialConfig(),
            SpecialConfig(
                SpecialIds.TRIO,
                listOf(
                    FieldConfig(ValueId("ELEVATION_REMAINING"), ValueId("ELEVATION_GAIN"))
                        .ringing(),
                    FieldConfig(ValueId("SMOOTHED_3S_AVERAGE_POWER"), ValueId("POWER_ZONE")),
                    FieldConfig(ValueId("DISTANCE"), ValueId("DISTANCE_TO_DESTINATION")),
                ),
                names = CardNames.SMALLER,
            ),
        ).let { it + fresh.specials.drop(it.size) },
    )

    /**
     * `trio_empty` (KE-221): a Trio as it starts, one with a value in its middle card alone, and
     * one with the first house Trio.
     */
    private val trioEmpty: UiState = filled.copy(
        specials = SpecialConfig(SpecialIds.TRIO).let { empty ->
            val speed = FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED"))
            listOf(
                empty, empty.withCard(1) { speed }, HouseTrios.all.first().pouredInto(empty),
            )
        }.let { it + fresh.specials.drop(it.size) },
    )

    /**
     * `trio_style`: `trio` with a style of its own on each of the two fields (KE-209), the second
     * with a value that switches by itself too, so that its card has both tags (KE-211).
     */
    private val trioStyle: UiState = trio.copy(
        specials = trio.specials.mapIndexed { i, special ->
            when (i) {
                0 -> special.copy(
                    style = StylePatch(
                        colour = ColourId("cherry"), highlight = Highlight.SECONDARY,
                        secondaryLine = Line.ABOVE,
                    ),
                )
                2 -> special.copy(
                    style = StylePatch(zoneColours = ZoneColours.ONE, zoneLook = ZoneLook.TENTHS),
                ).withCard(2) {
                    FieldConfig(
                        ValueId("doppio:AUTO_CLIMB_LEFT"), ValueId("doppio:AUTO_TIME_TO_SUN"),
                    )
                }
                else -> special
            }
        },
    )

    /**
     * `trio_average`: `trio` with heart rate and power on the first field, each with its average
     * in the place of its name and the bar over it, and the second field with no icon beside the
     * zone bar.
     */
    private val trioAverage: UiState = trio.copy(
        specials = trio.specials.mapIndexed { i, special ->
            when (i) {
                0 -> special.copy(
                    cards = listOf(
                        FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")),
                        FieldConfig(ValueId("SPEED"), ValueId("AVERAGE_SPEED")),
                        FieldConfig(ValueId("SMOOTHED_3S_AVERAGE_POWER"), ValueId("POWER_ZONE")),
                    ),
                    averageTitle = AverageTitle.BAR_ABOVE,
                    averageColour = AverageColour.NAME,
                )
                2 -> special.copy(secondIcon = false)
                    .withCard(0) { FieldConfig(ValueId("HEART_RATE"), ValueId("HR_ZONE")) }
                else -> special
            }
        },
    )

    /**
     * `zone_fields`: Heart rate, whose tap rings and shows its bell, Power, an empty place, and
     * Power again on the power of now with a style of its own, in the other layout (KE-206).
     */
    private val zoneFields: UiState = filled.copy(
        specials = listOf(
            zoneField(SpecialIds.HEART_RATE, "HEART_RATE", "AVERAGE_HR") { it.ringing() },
            zoneField(SpecialIds.POWER, "SMOOTHED_3S_AVERAGE_POWER", "AVERAGE_POWER"),
            SpecialConfig(),
            zoneField(SpecialIds.POWER, "POWER", "AVERAGE_POWER").copy(
                style = StylePatch(
                    layout = Layout.HEADER, colour = ColourId("cobalt"), zoneNumber = false,
                    averageBar = true,
                ),
            ),
        ).let { it + fresh.specials.drop(it.size) },
    )

    /** A specialty field of the value [main], its average and its zones, its tap as [f] sets it. */
    private fun zoneField(
        kind: SpecialId,
        main: String,
        average: String,
        f: (FieldConfig) -> FieldConfig = { it },
    ): SpecialConfig =
        SpecialConfig(kind).withCard(0) { f(FieldConfig(ValueId(main), ValueId(average))) }

    private fun only(vararg ids: ScreenId) = Screens.Only(ids.toList())

    private fun style(f: (com.alex.karoo.doppio.app.core.model.StyleSettings) ->
    com.alex.karoo.doppio.app.core.model.StyleSettings): UiState =
        fresh.copy(style = f(fresh.style))

    /** A video, and two screenshots of two days: the newest first. */
    private val captures = LocalDateTime.of(2026, 12, 31, 14, 5).let { at ->
        listOf(
            CaptureItem("v7", video = true, at = at, seconds = 15, bytes = 7_500_000),
            CaptureItem("s12", video = false, at = at.minusMinutes(1), bytes = 120_000),
            CaptureItem("s3", video = false, at = at.minusDays(1), bytes = 90_000),
        )
    }

    /** The states of the link to a phone, by the end of their id: `phone_join`. */
    private val phones: Map<String, PhoneState> = run {
        val base = "http://192.168.1.20:8080/AbCdEfGh1234/"
        val join = "WIFI:T:WPA;S:DIRECT-K3-Doppio-abc;P:abcdefgh2345;;"
        fun own(step: PhoneStep) = PhoneState.Up(base, step, join, joined = true)
        val linked = PhoneState.Up(base, PhoneStep.LINKED, met = true)
        mapOf(
            "scan" to PhoneState.Up(base, PhoneStep.SCAN),
            "own_failed" to PhoneState.Up(base, PhoneStep.SCAN, ownFailed = true),
            "join" to own(PhoneStep.JOIN).copy(joined = false),
            "joined" to own(PhoneStep.JOIN),
            "open" to own(PhoneStep.SCAN),
            "linked" to linked,
            "quiet" to linked.copy(quiet = true),
            "ask" to linked.copy(step = PhoneStep.ASK),
            "making" to PhoneState.Making,
            "dropped" to PhoneState.Dropped,
            "ok" to PhoneState.NeedsOk(),
            "no" to PhoneState.NeedsOk(PhoneRefusal.ONCE),
            "never" to PhoneState.NeedsOk(PhoneRefusal.FOR_GOOD),
            "location" to PhoneState.LocationOff,
            "off" to PhoneState.WifiOff,
            "failed" to PhoneState.Failed,
            "ended" to PhoneState.Ended,
        )
    }

    private val FIELD_SCREENS = listOf(ScreenId.FIELD, ScreenId.FIELDS)

    val STATES: List<State> = listOf(
        State("fresh", fresh, Screens.All),
        State("arrows_on", fresh.copy(app = fresh.app.copy(topButtonArrows = true)), Screens.All),
        // The mechanic's texts (KE-189): every page, as any text can differ
        State(
            "mechanic",
            fresh.copy(app = fresh.app.copy(mechanicTexts = true)),
            Screens.All,
            langs = VOICED,
        ),
        State("text_on", fresh.copy(app = fresh.app.copy(buttonText = true)), Screens.All),
        State("header", style { it.copy(layout = Layout.HEADER) }, Screens.WithFields),
        State(
            "header_above",
            style { it.copy(layout = Layout.HEADER, secondaryLine = Line.ABOVE) },
            only(ScreenId.STYLE, ScreenId.PRESETS),
        ),
        // Header's own lap average bar off (KE-141): its legend icons without the bar
        State(
            "header_bar_off",
            style { it.copy(layout = Layout.HEADER, headerLapAvgBar = false) },
            only(ScreenId.STYLE, ScreenId.PICK_VALUE, ScreenId.BLENDS),
        ),
        State(
            "wrap",
            style { it.copy(longNames = LongNames.WRAP) },
            only(ScreenId.SETUP2, ScreenId.STYLE, ScreenId.FIELDS, ScreenId.FIELD, ScreenId.BLENDS),
        ),
        State(
            "fields_en",
            fresh.copy(app = fresh.app.copy(fieldNamesEnglish = true)),
            only(
                ScreenId.LANG, ScreenId.LANG_SET, ScreenId.SETTINGS, ScreenId.FIELDS,
                ScreenId.FIELD, ScreenId.BLENDS, ScreenId.PICK_VALUE, ScreenId.STYLE,
            ),
            langs = LANGS.drop(1).toSet(),
        ),
        State(
            "english",
            fresh.copy(app = fresh.app.copy(language = LANGS.first())),
            only(ScreenId.LANG, ScreenId.LANG_SET),
        ),
        // French picked after the update by a rider who had English (KE-205)
        State(
            "picked_french",
            fresh.copy(app = fresh.app.copy(language = LangIds.FR)),
            only(ScreenId.LANG_NEW),
            view = ViewState(before = LangIds.EN.value),
        ),
        State(
            "filled",
            filled,
            only(
                ScreenId.HOME, ScreenId.FIELDS, ScreenId.FIELD, ScreenId.BLENDS,
                ScreenId.PICK_VALUE, ScreenId.ON_TAP,
            ),
        ),
        State(
            "filter",
            filled,
            only(ScreenId.BLENDS, ScreenId.PICK_VALUE),
            view = ViewState(filter = "power"),
        ),
        // The auto-switch values (KE-184) in two Blends, and the lists under their filter
        State(
            "auto",
            auto,
            only(
                ScreenId.FIELDS, ScreenId.FIELD, ScreenId.BLENDS, ScreenId.PICK_VALUE,
                ScreenId.ON_TAP,
            ),
        ),
        // Trim the peaks (KE-240): its tag in the lists, its row, and its page
        State(
            TRIM,
            trim,
            only(
                ScreenId.FIELDS, ScreenId.FIELD, ScreenId.TRIM, ScreenId.SPECIALS,
                ScreenId.SPECIAL, ScreenId.SPECIAL_CARD,
            ),
        ),
        State(
            "auto_filter",
            auto,
            only(ScreenId.BLENDS, ScreenId.PICK_VALUE),
            view = ViewState(filter = "auto_switch"),
        ),
        // House blends under one of its last two filters, which have no section
        State(
            "lap_filter",
            filled,
            only(ScreenId.BLENDS),
            view = ViewState(filter = "lap"),
        ),
        // A style of the Blend's own (KE-199), and its pages
        State(
            OWN_STYLE,
            ownStyle,
            only(
                ScreenId.FIELDS, ScreenId.FIELD, ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR,
                ScreenId.PICK_VALUE,
            ),
        ),
        // The two looks of a zone that no new rider has (KE-206), one per layout
        State(
            "zone_text",
            zoneLook(ZoneLook.TEXT, Layout.HEADER, "HR_ZONE"),
            Screens.Only(listOf(ScreenId.STYLE, ScreenId.SETUP_ZONES) + FIELD_SCREENS),
        ),
        State(
            "zone_tenths",
            zoneLook(ZoneLook.TENTHS, Layout.BASELINE, "POWER_ZONE"),
            Screens.Only(listOf(ScreenId.STYLE, ScreenId.SETUP_ZONES) + FIELD_SCREENS),
        ),
        State(
            "folded",
            filled,
            only(ScreenId.BLENDS, ScreenId.PICK_VALUE),
            view = ViewState(folded = setOf("speed")),
        ),
        // The specialty fields (KE-201): the list, a field's page, a card's, and its pickers
        State(
            TRIO,
            trio,
            only(
                ScreenId.HOME, ScreenId.SPECIALS, ScreenId.SPECIAL, ScreenId.SPECIAL_CARD,
                ScreenId.SPECIAL_PLACE, ScreenId.BLENDS, ScreenId.PICK_VALUE, ScreenId.ON_TAP,
            ),
        ),
        // Trios with empty cards (KE-221), and the house Trios
        State(
            TRIO_EMPTY,
            trioEmpty,
            only(
                ScreenId.HOME, ScreenId.SPECIALS, ScreenId.SPECIAL, ScreenId.SPECIAL_CARD,
                ScreenId.SPECIAL_PLACE, ScreenId.HOUSE_TRIOS,
            ),
        ),
        // A style of a Trio's own (KE-209), and its pages
        State(
            TRIO_STYLE,
            trioStyle,
            only(
                ScreenId.SPECIALS, ScreenId.SPECIAL, ScreenId.STYLE, ScreenId.COLOUR,
                ScreenId.BLENDS,
            ),
        ),
        // A Trio with its averages in the place of names, and one with no icon beside its bars
        State(
            TRIO_AVERAGE,
            trioAverage,
            only(ScreenId.SPECIALS, ScreenId.SPECIAL, ScreenId.STYLE, ScreenId.BLENDS),
        ),
        // Heart rate and Power (KE-206): their pages, their own styles and the pages under those
        State(
            ZONE_FIELDS,
            zoneFields,
            only(
                ScreenId.HOME, ScreenId.SPECIALS, ScreenId.SPECIAL, ScreenId.STYLE,
                ScreenId.PRESETS, ScreenId.COLOUR, ScreenId.ON_TAP,
            ),
        ),
        // The bar without its number, with the average's bar, and the main value in the colour of
        // its zone (KE-228)
        State(
            "zone_bare",
            style { it.copy(zoneNumber = false, averageBar = true, zoneMain = true) },
            only(ScreenId.STYLE, ScreenId.SETUP_ZONES),
        ),
        State(
            "news",
            filled.copy(state = filled.state.copy(whatsNewSeen = NEWS_SEEN)),
            only(ScreenId.HOME, ScreenId.SETTINGS),
        ),
        State(
            "colour",
            style {
                it.copy(
                    colour = ColourId("cobalt"),
                    highlight = Highlight.SECONDARY,
                    zoneColours = ZoneColours.KAROO,
                )
            },
            only(
                ScreenId.TINT, ScreenId.COLOUR, ScreenId.STYLE, ScreenId.PRESETS,
                ScreenId.PICK_VALUE, ScreenId.SETUP_ZONES, ScreenId.UPDATE_NEW,
                ScreenId.ZONES_NEW, ScreenId.CUSTOM_NEW, ScreenId.DRAWER_NEW, ScreenId.BELL_NEW,
                ScreenId.TAP_NEW,
            ),
        ),
        State(
            "pins",
            style {
                it.copy(
                    mainSize = MainSize.SAME,
                    secondarySize = SecondarySize.PLUS_2,
                    secondaryFont = SecondaryFont.NARROW,
                    mainBold = Bold.PLUS_2,
                    longNames = LongNames.WRAP,
                )
            },
            only(
                ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4,
                ScreenId.SETUP1, ScreenId.PRESETS, ScreenId.SETUP_SIZE, ScreenId.SETUP_FONT,
            ),
        ),
        State(
            "zone_follow",
            style { it.copy(zoneTint = ZoneTint.FOLLOW_HIGHLIGHT) },
            only(ScreenId.STYLE, ScreenId.SETUP_ZONES),
        ),
        State(
            "lap_bar_on",
            style { it.copy(lapAvgBar = true) },
            only(
                ScreenId.STYLE, ScreenId.PICK_VALUE, ScreenId.INTRO2, ScreenId.BLENDS,
            ),
        ),
        State(
            "intro_again",
            fresh.copy(
                style = fresh.style.copy(colour = ColourId("raspberry")),
                state = fresh.state.copy(introDone = true),
            ),
            only(
                ScreenId.WELCOME, ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3,
                ScreenId.INTRO4,
                // The pages the walks show_tour and show_setup pass on the way
                ScreenId.SETTINGS, ScreenId.DEVELOPER, ScreenId.LANG, ScreenId.HOME,
            ),
        ),
        State(
            "bold",
            style { it.copy(mainBold = Bold.PLUS_2, secondBold = Bold.PLUS_1) },
            Screens.Only(
                listOf(ScreenId.STYLE, ScreenId.SETUP_FONT, ScreenId.SETUP_SIZE) + FIELD_SCREENS,
            ),
        ),
        State(
            "narrow",
            style { it.copy(secondaryFont = SecondaryFont.NARROW) },
            Screens.Only(listOf(ScreenId.STYLE) + FIELD_SCREENS),
        ),
        State(
            "size_minus3",
            style { it.copy(secondarySize = SecondarySize.MINUS_3) },
            Screens.Only(listOf(ScreenId.STYLE) + FIELD_SCREENS),
        ),
        State(
            "size_plus3",
            style { it.copy(secondarySize = SecondarySize.PLUS_3) },
            Screens.Only(listOf(ScreenId.STYLE) + FIELD_SCREENS),
        ),
        State(
            "tone_default",
            style { it.copy(mainTone = MainTone.DEFAULT) },
            Screens.Only(listOf(ScreenId.STYLE, ScreenId.SETUP_FONT) + FIELD_SCREENS),
        ),
        State(
            "reduce_motion",
            fresh.copy(app = fresh.app.copy(reduceAnimation = true, animateExamples = false)),
            only(ScreenId.WELCOME, ScreenId.HOME, ScreenId.ACCESSIBILITY),
        ),
        State(
            "cards",
            fresh.copy(
                app = fresh.app.copy(controlCenterCards = true, cardColour = CardColour.PURPLE),
            ),
            only(ScreenId.SETTINGS, ScreenId.CARD_COLOUR),
        ),
        State(
            "night",
            filled.copy(
                app = filled.app.copy(nightMode = NightMode.DARK),
                specials = zoneFields.specials,
            ),
            only(
                ScreenId.HOME, ScreenId.SETTINGS, ScreenId.FIELDS, ScreenId.STYLE,
                ScreenId.SPECIALS, ScreenId.SPECIAL, ScreenId.NIGHT, ScreenId.NIGHT_NEW,
                ScreenId.NIGHT_SET, ScreenId.HOME_RIDER, ScreenId.UPDATE_NEW, ScreenId.SWITCH_NEW,
                ScreenId.SPECIALS_NEW, ScreenId.TAP_NEW, ScreenId.VOICE_NEW, ScreenId.LANG_NEW,
                ScreenId.ZONES_NEW, ScreenId.CUSTOM_NEW, ScreenId.DRAWER_NEW, ScreenId.BELL_NEW,
            ),
        ),
        // Through with the pages after the update: How should Doppio talk? stands alone (KE-214)
        State(
            "updated",
            fresh.copy(
                state = fresh.state.copy(introDone = true, updateSeen = UpdatePages.VERSION),
            ),
            only(ScreenId.VOICE_NEW),
        ),
        State(
            "tap_set",
            filled.copy(
                fields = filled.fields.mapIndexed { i, f ->
                    if (i == 0) f.copy(tap = TapIds.OPEN_BLEND) else f
                },
            ),
            only(ScreenId.FIELD, ScreenId.ON_TAP),
        ),
        // On tap, for all fields: a field that follows it, and one that has None of its own (KE-238)
        State(
            TAP_ALL,
            filled.copy(
                fields = filled.fields.mapIndexed { i, f ->
                    if (i == 1) f.copy(tap = TapIds.NONE) else f
                },
                app = filled.app.copy(tap = TapIds.OPEN_BLEND),
            ),
            only(ScreenId.FIELD, ScreenId.ON_TAP, ScreenId.SETTINGS, ScreenId.TAP_ALL),
        ),
        State(
            "bell_set",
            filled.copy(
                fields = filled.fields.mapIndexed { i, f ->
                    if (i == 0) f.ringing() else f
                },
            ),
            only(ScreenId.FIELD, ScreenId.ON_TAP),
        ),
        // Screenshots and videos (KE-238): the list, one of them and the question; then the list
        // and the question while two are marked, and the video while it plays
        State(
            SHOTS,
            filled,
            only(ScreenId.SHOTS, ScreenId.SHOT, ScreenId.SHOT_DELETE),
            shown = Shown(captures),
        ),
        State(
            SHOTS_MARKED,
            filled,
            only(ScreenId.SHOTS, ScreenId.SHOT_DELETE),
            view = ViewState(picked = setOf("v7", "s3")),
            shown = Shown(captures),
        ),
        State(
            "shot_playing",
            filled,
            only(ScreenId.SHOT),
            view = ViewState(example = "v7", picked = setOf("v7")),
            shown = Shown(captures),
        ),
    ) + phones.map { (id, phone) ->
        State("phone_$id", filled, only(ScreenId.PHONE), shown = Shown(captures, phone))
    } + HomeRider.entries.drop(1).map { rider ->
        // Each other rider on Home (KE-204), where the pick is made and named, and where it shows
        State(
            "rider_${rider.id}",
            fresh.copy(app = fresh.app.copy(homeRider = rider)),
            only(ScreenId.HOME, ScreenId.SETTINGS, ScreenId.HOME_RIDER, ScreenId.NIGHT),
        )
    }

    fun state(id: String): State = STATES.firstOrNull { it.id == id } ?: error("no state $id")

    /**
     * The routes a state opens a screen with: Blend 1 and its main value, but every kind of
     * Blend and both roles in `filled`, and both roles with the field names in English, in
     * Header, whose icons are its own, and beside an auto-switch value, whose sides are taken. In
     * `own_style` the style pages are those of its five Blends, not of all fields. In `trio` the
     * same pages are those of the middle card of a specialty field, and in `trio_style` the style
     * pages those of its two fields. In `zone_fields` they are those of its three. In `shots` the
     * page of one capture and the question are about a screenshot, in `shots_marked` about two.
     * `trim` has a Blend that trims its peaks and one that does not, and the card that does.
     */
    fun routes(state: String, screen: ScreenId): List<Route> {
        val first = SpecialSlot(1)
        if (state == TRIO) {
            when (screen) {
                ScreenId.SPECIAL -> return (1..3).map { Route(screen, special = SpecialSlot(it)) }
                ScreenId.SPECIAL_CARD, ScreenId.SPECIAL_PLACE ->
                    return List(Specials.CARDS) { Route(screen, special = first, card = it) }
                ScreenId.BLENDS -> return listOf(Route(screen, special = first, card = 1))
                ScreenId.PICK_VALUE -> return PickRole.entries.map {
                    Route(screen, role = it, special = first, card = 1)
                } + Route(screen, role = PickRole.SECOND, special = SpecialSlot(3), card = 1)
                ScreenId.ON_TAP -> return listOf(1, 3).map {
                    Route(screen, special = SpecialSlot(it), card = 0)
                }
                else -> Unit
            }
        }
        if (state == TRIO_EMPTY) {
            when (screen) {
                ScreenId.SPECIAL -> return (1..3).map { Route(screen, special = SpecialSlot(it)) }
                ScreenId.SPECIAL_CARD ->
                    return (0..1).map { Route(screen, special = SpecialSlot(2), card = it) }
                ScreenId.SPECIAL_PLACE ->
                    return listOf(Route(screen, special = SpecialSlot(2), card = 1))
                ScreenId.HOUSE_TRIOS ->
                    return listOf(1, 3).map { Route(screen, special = SpecialSlot(it)) }
                else -> Unit
            }
        }
        if (state == TRIO_STYLE) {
            val both = listOf(first, SpecialSlot(3))
            when (screen) {
                ScreenId.SPECIAL, ScreenId.STYLE -> return both.map { Route(screen, special = it) }
                ScreenId.COLOUR -> return listOf(Route(screen, special = first))
                ScreenId.BLENDS -> return listOf(Route(screen, special = first, card = 1))
                else -> Unit
            }
        }
        if (state == TRIO_AVERAGE) {
            val both = listOf(first, SpecialSlot(3))
            when (screen) {
                ScreenId.SPECIAL -> return both.map { Route(screen, special = it) }
                ScreenId.STYLE -> return listOf(Route(screen, special = first))
                ScreenId.BLENDS -> return listOf(Route(screen, special = first, card = 0))
                else -> Unit
            }
        }
        if (state == ZONE_FIELDS) {
            when (screen) {
                ScreenId.SPECIAL -> return (1..4).map { Route(screen, special = SpecialSlot(it)) }
                ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR ->
                    return listOf(1, 2, 4).map { Route(screen, special = SpecialSlot(it)) }
                ScreenId.ON_TAP -> return listOf(1, 2).map {
                    Route(screen, special = SpecialSlot(it), card = 0)
                }
                else -> Unit
            }
        }
        if (state == TRIM && screen == ScreenId.SPECIAL_CARD) {
            return listOf(Route(screen, special = first, card = 1))
        }
        if (state == SHOTS && screen == ScreenId.SHOT) {
            return listOf(Route(screen, link = PhoneLinks.shot("s12")))
        }
        if (screen == ScreenId.SHOT_DELETE) when (state) {
            SHOTS -> return listOf(Route(screen, link = PhoneLinks.shot("s12")))
            SHOTS_MARKED ->
                return listOf(Route(screen, link = PhoneLinks.several(listOf("v7", "s3"))))
        }
        val slots = when (state) {
            "filled" -> (1..4).map(::Slot)
            OWN_STYLE -> (1..5).map(::Slot)
            TAP_ALL, TRIM -> (1..2).map(::Slot)
            else -> listOf(Slot(1))
        }
        return when (screen) {
            ScreenId.FIELD, ScreenId.ON_TAP, ScreenId.TRIM -> slots.map { Route(screen, it) }
            ScreenId.BLENDS -> slots.map { Route(screen, it) }
            ScreenId.PICK_VALUE ->
                (if (state in BOTH_ROLES) PickRole.entries else listOf(PickRole.MAIN))
                    .map { Route(screen, Slot(1), it) }
            ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR ->
                if (state == OWN_STYLE) slots.map { Route(screen, it) } else listOf(Route(screen))
            ScreenId.SPECIAL, ScreenId.HOUSE_TRIOS -> listOf(Route(screen, special = first))
            ScreenId.SPECIAL_CARD, ScreenId.SPECIAL_PLACE ->
                listOf(Route(screen, special = first, card = 0))
            else -> listOf(Route(screen))
        }
    }

    private const val OWN_STYLE = "own_style"

    private const val TRIO = "trio"

    private const val TRIO_STYLE = "trio_style"

    private const val TRIO_AVERAGE = "trio_average"

    private const val TRIO_EMPTY = "trio_empty"

    private const val ZONE_FIELDS = "zone_fields"

    private const val TAP_ALL = "tap_all"
    private const val TRIM = "trim"

    private const val SHOTS = "shots"

    private const val SHOTS_MARKED = "shots_marked"

    private val BOTH_ROLES = setOf(
        "filled", "fields_en", "header_bar_off", "auto", "auto_filter",
    )

    /** `home__fresh`, `field-2__filled`, `pickValue-1-second__filled`, `specialCard-1-0__trio`. */
    fun lineId(state: String, route: Route): String =
        listOfNotNull(
            route.screen.id, route.slot?.n ?: route.special?.n, route.card, route.role?.written,
        ).joinToString("-") + "__$state"

    /**
     * One walk: from a one-entry stack at [route] in the records of [state], the ring hidden,
     * the [events] one by one. [keys]: key presses only, so it can be replayed with
     * `input keyevent`. [endsOn]: the screen it must end on, `null` when its last event leaves
     * Doppio. A walk that ends elsewhere stops the recording: its events have gone stale.
     * [voiced]: the events in a language with both voices, when it takes others there: its setup
     * has a page more, its Accessibility page a row more (KE-189).
     */
    data class Walk(
        val id: String,
        val keys: Boolean,
        val state: String,
        val route: Route,
        val events: List<ShellEvent>,
        val endsOn: ScreenId?,
        val voiced: List<ShellEvent> = events,
    ) {
        /** The events of a run in [lang]. */
        fun eventsIn(lang: Lang): List<ShellEvent> = if (lang in VOICED) voiced else events
    }

    private val up = ShellEvent.Press(Key.UP)
    private val down = ShellEvent.Press(Key.DOWN)
    private val select = ShellEvent.Press(Key.SELECT)
    private val back = ShellEvent.Press(Key.BACK)

    private fun times(n: Int, vararg e: ShellEvent): List<ShellEvent> =
        List(n) { e.toList() }.flatten()

    private fun tap(stop: String) = ShellEvent.Tap(StopId(stop))

    private fun target(element: String) = ShellEvent.TapTarget(ElementId(element))

    private fun strip(start: Int, dx: Int) = ShellEvent.StripDrag(start, dx)

    /**
     * From Welcome with a pick on each setup page: [before] pages before Font, whose choices are
     * passed over, then Long names, a look of the zones ([ZONE_PICK]) and All set.
     */
    private fun firstRunPicks(before: Int): List<ShellEvent> =
        times(5, select) + times(before, down, select, select) + times(5, down) + select +
            listOf(down, select, select) + ZONE_PICK + select

    /**
     * On the setup's page about zones: into Zone look, its second look picked, then ◀ lets go of
     * the ring, and ● is Next again (KE-237).
     */
    private val ZONE_PICK = listOf(down, select, down, select, back, select)

    val WALKS: List<Walk> = listOf(
        // ● alone: Let's roll, Next × 4, Next on the eight setup pages of Baseline's path (nine
        // with the voices), Home
        Walk(
            "first_run", true, "fresh", Route(ScreenId.WELCOME),
            times(14, select), ScreenId.HOME, voiced = times(15, select),
        ),
        // On each setup page ▼ shows the ring, ● picks the choice and moves to Next, ● goes on;
        // Font takes ▼ to its Next; All set goes home. Baseline's path
        Walk(
            "first_run_picks", true, "fresh", Route(ScreenId.WELCOME),
            firstRunPicks(5), ScreenId.HOME, voiced = firstRunPicks(6),
        ),
        // Skip drops the introduction: Language is the whole stack, so ◀ closes Doppio
        Walk(
            "first_run_back", true, "fresh", Route(ScreenId.WELCOME),
            listOf(select, up, up, select, back), null,
        ),
        // Settings › Developer › Welcome tour › Show now, Let's roll, then Skip: the tour alone
        // ends on Home, as the rider is set up
        Walk(
            "show_tour", true, "intro_again", Route(ScreenId.SETTINGS),
            times(10, down) + listOf(select, down, down, select, select, up, up, select),
            ScreenId.HOME,
        ),
        // Settings › Developer › Welcome setup › Show now, then ◀: the page is under it
        Walk(
            "show_setup", true, "intro_again", Route(ScreenId.SETTINGS),
            times(10, down) + listOf(select) + times(4, down) + listOf(select, back),
            ScreenId.DEVELOPER,
        ),
        Walk(
            "pill", false, "filled", Route(ScreenId.HOME),
            listOf(
                select, down, up, select, down, tap("f1"), back, select, back, down, up, select,
                down, back,
            ),
            ScreenId.HOME,
        ),
        Walk(
            "tabs", true, "arrows_on", Route(ScreenId.BLENDS, Slot(1)),
            listOf(down, up, up) + times(10, down) + listOf(down, up, up, down), ScreenId.BLENDS,
        ),
        // ● on Top button arrows shows the tabs in the same step, ● again takes them away; the
        // same for Text on buttons
        Walk(
            "switches", true, "fresh", Route(ScreenId.ACCESSIBILITY),
            times(3, down) + listOf(select, select, down, select, select),
            ScreenId.ACCESSIBILITY,
            voiced = times(4, down) + listOf(select, select, down, select, select),
        ),
        // ● alone through the pages after the update, which changes nothing, then Home (KE-214)
        Walk(
            "update_pages", true, "fresh", Route(ScreenId.UPDATE_NEW),
            times(UpdatePages.ALL.size, select),
            ScreenId.HOME,
        ),
        // One page on and back; the first page is the whole stack, so ◀ closes Doppio
        Walk(
            "update_back", true, "fresh", Route(ScreenId.UPDATE_NEW),
            listOf(select, back, back), null,
        ),
        // From the page of the specialty fields by Skip over the last pages to Home
        Walk(
            "update_skip", true, "fresh", Route(ScreenId.SPECIALS_NEW), listOf(up, up, select),
            ScreenId.HOME,
        ),
        // Down the long page about zones, under its blur: Zone number picked Off, and on
        Walk(
            "update_zones", true, "fresh", Route(ScreenId.ZONES_NEW),
            times(2, down) + listOf(select, down, select) + times(6, down) + select,
            ScreenId.SWITCH_NEW,
        ),
        // The same without the way down: ◀ lets go of the ring, and ● is Next again (KE-214)
        Walk(
            "update_zones_out", true, "fresh", Route(ScreenId.ZONES_NEW),
            listOf(down, down, back, select), ScreenId.SWITCH_NEW,
        ),
        // And by ▲ past the first setting
        Walk(
            "update_zones_up", true, "fresh", Route(ScreenId.ZONES_NEW),
            listOf(down, up, select), ScreenId.SWITCH_NEW,
        ),
        // From the top row, as the ring starts lower in French and Italian: the second row picked,
        // then the first, which the next page then speaks
        Walk(
            "new_languages", true, "fresh", Route(ScreenId.LANG_NEW),
            listOf(up, up, down, select, up, up, up, select, select), ScreenId.ZONES_NEW,
        ),
        // Into the strip of Automatic and out with the last option; then a dark app, whose pick
        // folds the strip and goes on to Next, then How should Doppio talk? and the languages
        Walk(
            "night", true, "fresh", Route(ScreenId.NIGHT_NEW),
            listOf(down, down, select, down, down, select, down, down, select, select, select),
            ScreenId.LANG_NEW,
        ),
        // Its page in Settings: a pick stays there, Automatic opens its strip again
        Walk(
            "night_set", true, "fresh", Route(ScreenId.NIGHT_SET),
            listOf(down, down, down, select, up, select, down, select, back, back), null,
        ),
        // Settings › On tap, for all fields: the page opens on None, one down is Open the tapped
        // field, and a pick goes back (KE-238)
        Walk(
            "tap_all", true, "fresh", Route(ScreenId.SETTINGS),
            times(5, down) + listOf(select, down, select),
            ScreenId.SETTINGS,
        ),
        // Two riders picked one after the other, each pick staying on the page; ◀ goes back to the
        // row, which names the last
        Walk(
            "home_rider", true, "fresh", Route(ScreenId.SETTINGS),
            times(4, down) + listOf(select, down, down, select, up, select, back),
            ScreenId.SETTINGS,
        ),
        // The voice picked, then the other one, which the next page then talks in; Next is under
        // the ring
        Walk(
            "voice", true, "fresh", Route(ScreenId.VOICE_NEW),
            listOf(down, down, select, up, up, select, up, select, select), ScreenId.LANG_NEW,
        ),
        // Its page in Settings: a pick stays there; opened alone, so ◀ leaves
        Walk(
            "voice_set", true, "fresh", Route(ScreenId.VOICE_SET),
            listOf(down, down, select, up, select, back), null,
        ),
        // House blends from an empty Blend 1: folds, filters, shows all, then a tap pours
        Walk(
            "blends", false, "fresh", Route(ScreenId.FIELD, Slot(1)),
            listOf(
                select, select, up, select, select, up, down, select, up, select, select, up, up,
                up, select, tap("b0"),
            ),
            ScreenId.FIELD,
        ),
        // The value picker, both roles; Blend 1 was opened alone, so ◀ leaves
        Walk(
            "values", true, "filled", Route(ScreenId.FIELD, Slot(1)),
            listOf(down, select, down, select, down, up, up, select, down, select, up, back, back),
            null,
        ),
        Walk(
            "strip_drag", false, "fresh", Route(ScreenId.PICK_VALUE, Slot(1), PickRole.MAIN),
            listOf(strip(240, -200), strip(240, -900), strip(240, 150), down, ShellEvent.TapBack),
            null,
        ),
        Walk(
            "page_without_stops", true, "fresh", Route(ScreenId.CONTRIB),
            listOf(down, up, select, back), null,
        ),
        // Past the last stop ▼ scrolls on, past the first ▲ scrolls back
        Walk(
            "past_the_end", true, "fresh", Route(ScreenId.FIELD, Slot(1)),
            times(6, down) + times(5, up), ScreenId.FIELD,
        ),
        // A long page follows the focus: rule 13
        Walk(
            "long_page", true, "fresh", Route(ScreenId.STYLE),
            times(14, down) + times(6, up), ScreenId.STYLE,
        ),
        Walk(
            "greyed_language_switch", false, "english", Route(ScreenId.LANG_SET),
            listOf(down, target("sEn"), select, ShellEvent.TapBack), null,
        ),
        Walk(
            "tap_pill", false, "filled", Route(ScreenId.HOME),
            times(3, down) + listOf(ShellEvent.TapPill, down, ShellEvent.TapPill, back),
            ScreenId.STYLE,
        ),
        // The Header path of the setup from Presets on: no Main size page, no Long names page
        Walk(
            "first_run_header", true, "header", Route(ScreenId.SETUP1),
            listOf(down, select, select) + times(9, down) + select + ZONE_PICK + select,
            ScreenId.HOME,
        ),
        // Rule 28: ● into Secondary size, ▼ along its options, ● picks and comes out; ● in again,
        // ◀ out without a pick
        Walk(
            "style_switch", true, "fresh", Route(ScreenId.STYLE),
            times(8, down) + listOf(select, down, select, select, back), ScreenId.STYLE,
        ),
        // Rule 28 with cards: past Highlight in one step and back, ● into it, the second card
        Walk(
            "style_cards", true, "fresh", Route(ScreenId.STYLE),
            times(4, down) + listOf(up, select, down, select, down), ScreenId.STYLE,
        ),
        // Blend 1's On tap row opens its picker; a pick goes back to the Blend
        Walk(
            "on_tap", true, "filled", Route(ScreenId.FIELD, Slot(1)),
            times(4, down) + listOf(select) + times(3, down) + listOf(select, back), null,
        ),
        // Blend 1's Style row (KE-199): a colour of its own, back on the Blend, in again, then the
        // button at the end of the page, a tap, gives the shared style back
        Walk(
            "own_style", false, "filled", Route(ScreenId.FIELD, Slot(1)),
            times(3, down) + listOf(select, down, select, down, down, select, back, back) +
                listOf(select, tap("shared"), down, back),
            ScreenId.FIELD,
        ),
        // The same with the row under it: the style of the Blend becomes that of all (KE-206)
        Walk(
            "save_style", false, "filled", Route(ScreenId.FIELD, Slot(1)),
            times(3, down) + listOf(select, down, select, down, down, select, back, back) +
                listOf(select, tap("save"), down, back),
            ScreenId.FIELD,
        ),
        // From an empty place: ● on the last card puts a Trio there and the page becomes its own,
        // ● on House blend and on the first one pours it, ● on the left card, on its main value,
        // and back
        Walk(
            "trio", true, "fresh", Route(ScreenId.SPECIALS),
            listOf(down, select, down, down, select, select, select, down, select, select) +
                times(3, back),
            ScreenId.SPECIALS,
        ),
        // Clear leaves the page with three empty cards, Delete goes to the list (KE-221)
        Walk(
            "trio_clear", false, "trio", Route(ScreenId.SPECIAL, special = SpecialSlot(1)),
            listOf(tap("clear"), down, tap("delete")), ScreenId.SPECIALS,
        ),
        // The middle card of a Trio put at the right by its row Position (KE-242), its page with
        // it, and back to the middle
        Walk(
            "trio_place", true, "trio",
            Route(ScreenId.SPECIAL_CARD, special = SpecialSlot(1), card = 1),
            times(3, down) + listOf(select, down, select, select, up, select),
            ScreenId.SPECIAL_CARD,
        ),
        // A Trio's Style row (KE-209), as own_style
        Walk(
            "trio_style", false, "trio", Route(ScreenId.SPECIAL, special = SpecialSlot(1)),
            times(4, down) + listOf(select, select, down, select, back, back) +
                listOf(select, tap("shared"), down, back),
            ScreenId.SPECIAL,
        ),
        // Heart rate from an empty place (KE-206): the first card, ● makes its page, whose Delete
        // goes back to the list; opened again, the place asks
        Walk(
            "heart_rate", true, "fresh", Route(ScreenId.SPECIALS),
            listOf(down, select, select) + times(10, down) + listOf(select, select, back),
            ScreenId.SPECIALS,
        ),
        // Power, the second card: ● lands on its strip, goes in and picks the power of now; then
        // its Style and back, Average bar off on its own page, and back to the list
        Walk(
            "power", false, "fresh", Route(ScreenId.SPECIALS),
            listOf(down, select, down, select, select, up, select, down, select, back) +
                listOf(tap("ab"), up, up, select, down, back),
            ScreenId.SPECIALS,
        ),
        // Zones in the setup, the same page as after an update: Zone number picked Off, then ◀ lets
        // go of the ring, and ● is Next (KE-237)
        Walk(
            "setup_zones", true, "fresh", Route(ScreenId.SETUP_ZONES),
            times(2, down) + listOf(select, down, select, back, select), ScreenId.DONE,
        ),
        Walk(
            "card_colour", true, "fresh", Route(ScreenId.SETTINGS),
            times(8, down) + listOf(select, down, select, back), ScreenId.SETTINGS,
        ),
    )
}
