package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint

// The stored records. Every key has a default, so an absent record reads as a fresh install.
// Records and enums carry no serialization annotations: SettingsCodec maps every key by hand,
// and the stored text of an enum constant is name.lowercase() (MAIN_FIRST -> main_first).

/**
 * One Blend, stored under `field.<n>`: its pair, its On tap choice and the style settings that are
 * its own.
 *
 * [main] absent: an empty cup. [second] absent with a main: a Single shot. [tap]: what a tap on
 * the field on a ride page does, one of [TapIds.OFFERED] ([tapOf]); while the field shows its
 * placeholder, a tap opens the Blend's page instead (KE-119). [tapIcon]: whether the field shows the icon of
 * its tap, which only the taps of [TapIds.WITH_ICON] have (`TapMark`); [tapIconColour]: that
 * icon's colour. [bellVolume]: how loud Ring the bell rings, a step of [BellVolume] (KE-196).
 * [videoLength]: how long Record a video records, in seconds, one of [VideoLength];
 * [captureBeep]: whether the Karoo beeps for a capture (KE-216). The five stay stored under
 * another [tap]. [trimPeaks]: the temperatures of the ride leave out the time the Karoo is warm
 * from indoors (KE-240); it stays stored under a pair without one ([trims]). [style]: the settings
 * this Blend has its own value for, over the style of all Blends (`withOwn`, KE-199); `null`, as in
 * every record of 1.0.0, when it has none.
 *
 * The stored key `zoneDetail`, what a zone showed beside its number (KE-202), is retired: how a
 * zone looks is a setting of the style ([StyleSettings.zoneLook], KE-206), and the schema 7 step of
 * `Migrations` moves it there.
 */
data class FieldConfig(
    val main: ValueId? = null,
    val second: ValueId? = null,
    val tap: TapId = TapIds.DEFAULT,
    val tapIcon: Boolean = false,
    val tapIconColour: TapIconColour = TapIconColour.TEXT,
    val bellVolume: Int = BellVolume.DEFAULT,
    val videoLength: Int = VideoLength.DEFAULT,
    val captureBeep: Boolean = true,
    val trimPeaks: Boolean = false,
    val style: StylePatch? = null,
)

/**
 * The steps of a Blend's Bell volume, the quietest first (KE-196). What each one sounds like is
 * `ride.Bell`'s. [DEFAULT] is louder than the one bell of 1.0.0.
 */
object BellVolume {
    val STEPS = 1..8
    const val DEFAULT = 6
}

/** The lengths a video of the screen may have, in seconds, in the order of the page (KE-216). */
object VideoLength {
    val SECONDS = listOf(5, 15, 30, 60)
    const val DEFAULT = 15
}

/** What a tap on this field does: its own choice, or that [app] has for all fields (KE-238). */
fun FieldConfig.tapOf(app: AppSettings): TapId = if (tap == TapIds.DEFAULT) app.tap else tap

/** The one test of an empty cup: no main value. A second value without a main stays empty. */
val FieldConfig.isEmpty: Boolean get() = main == null

/** The values [FieldConfig.trimPeaks] is about: what Doppio keeps of the ride's air (KE-240). */
val TRIMMABLE: Set<ValueId> = setOf(
    ValueIds.DOPPIO_MIN_TEMPERATURE, ValueIds.DOPPIO_MAX_TEMPERATURE,
    ValueIds.DOPPIO_AVG_TEMPERATURE,
)

/** Whether the field has one of [TRIMMABLE], so that its page has the setting Trim the peaks. */
val FieldConfig.canTrim: Boolean get() = main != null && (main in TRIMMABLE || second in TRIMMABLE)

/** Whether the field trims its peaks now: the lists say so with a tag. */
val FieldConfig.trims: Boolean get() = trimPeaks && canTrim

/** False when a stored value id is not in this build's catalogue. Such a field draws as unset. */
fun FieldConfig.known(catalogue: Catalogue): Boolean =
    listOfNotNull(main, second).all { catalogue.byId(it) != null }

/**
 * A Blend, or a card of a Trio, pours, and shows a field, when it has a main value and every value
 * it holds is known to this build. Fields names these Blends and Home counts them.
 */
fun FieldConfig.pours(catalogue: Catalogue): Boolean = !isEmpty && known(catalogue)

/**
 * One specialty field, stored under `special.<n>` (KE-201).
 *
 * [kind] absent: an empty place. [cards]: what each card shows, [Specials.CARDS] of them, the left
 * one first. A card of a Trio may be empty, as a Blend may, and a new Trio has three such (KE-221).
 * The field's On tap and the settings of it are kept in the left card, empty or not; the others
 * have none. [names]: what a name becomes that is too long for its card. [style]: the settings of
 * the style that are this field's own, for all its cards (KE-209).
 *
 * Three settings of a Trio's cards with zones: [secondIcon], whether a zone bar has the icon of the
 * second value beside it, or its place too; [averageTitle], whether heart rate and power have their
 * average in the place of their name, over or under a bar of the rider's zones; and
 * [averageColour], the colour of the average's number there ([averageAsName]).
 *
 * A field of one value ([zoneKind], KE-206) has its pair in the first card, and what its Power
 * switch says is that card's main value ([ZoneFields]). The other two are empty. It has the icon
 * of its tap, as a Blend has; a card of a Trio has no room for one and shows none, whatever is
 * stored.
 */
data class SpecialConfig(
    val kind: SpecialId? = null,
    val cards: List<FieldConfig> = List(Specials.CARDS) { FieldConfig() },
    val names: CardNames = CardNames.SHORT,
    val style: StylePatch? = null,
    val secondIcon: Boolean = true,
    val averageTitle: AverageTitle = AverageTitle.OFF,
    val averageColour: AverageColour = AverageColour.AUTO,
) {
    init {
        require(cards.size == Specials.CARDS) { "SpecialConfig: ${cards.size} cards" }
    }
}

/**
 * What the specialty fields of one value show (KE-206): that value, its average over the ride and
 * the rider's zones of it.
 */
object ZoneFields {
    /** The values Power can show, in the order of its switch: now, over 3 seconds, over 10. */
    val POWERS: List<ValueId> = listOf(
        ValueIds.POWER, ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.SMOOTHED_10S_AVERAGE_POWER,
    )

    /** Whether a field of the zones [kind] can show [pair]. */
    fun has(kind: ZoneKind, pair: FieldConfig): Boolean = when (kind) {
        ZoneKind.HR -> pair.main == ValueIds.HEART_RATE && pair.second == ValueIds.AVERAGE_HR
        ZoneKind.POWER -> pair.main in POWERS && pair.second == ValueIds.AVERAGE_POWER
    }

    /** [pair] with the average in the place of the zone of the same value; else as it is. */
    fun withAverage(pair: FieldConfig): FieldConfig = when {
        pair.main == ValueIds.HEART_RATE && pair.second == ValueIds.HR_ZONE ->
            pair.copy(second = ValueIds.AVERAGE_HR)
        pair.main in POWERS && pair.second == ValueIds.POWER_ZONE ->
            pair.copy(second = ValueIds.AVERAGE_POWER)
        else -> pair
    }
}

/** The zones a field of one value is about ([ZoneFields]); `null` for any other kind. */
val SpecialConfig.zoneKind: ZoneKind?
    get() = when (kind) {
        SpecialIds.HEART_RATE -> ZoneKind.HR
        SpecialIds.POWER -> ZoneKind.POWER
        else -> null
    }

/**
 * The cards the field shows: the first alone in a field of one value, else all. With the average as
 * the title ([SpecialConfig.averageTitle]) a card of a value and its zone reads the average: Doppio
 * works the zone out of the number, as in a field of one value.
 */
val SpecialConfig.shown: List<FieldConfig>
    get() = when {
        zoneKind != null -> cards.take(1)
        averageTitle == AverageTitle.OFF -> cards
        else -> cards.map(ZoneFields::withAverage)
    }

/** The zones card [i] of a Trio has a bar of, under or over its average; `null`: none. */
fun SpecialConfig.barOf(i: Int): ZoneKind? =
    if (zoneKind != null || averageTitle == AverageTitle.OFF) {
        null
    } else {
        ZoneKind.entries.firstOrNull { ZoneFields.has(it, shown[i]) }
    }

/**
 * Whether an average as the title is in the colour of the name it stands for in the field's
 * [style], else in that of a second value: as picked, or as [AverageColour.AUTO] has it. So with
 * Highlight on the second value it is in the rider's colour, in either place.
 */
fun SpecialConfig.averageAsName(style: StyleSettings): Boolean = when (averageColour) {
    AverageColour.AUTO ->
        averageTitle == AverageTitle.BAR_BELOW && style.highlight == Highlight.MAIN
    AverageColour.NAME -> averageTitle != AverageTitle.OFF
    AverageColour.SECOND -> false
}

/** Whether a card of a Trio has such a bar ([barOf]): its style shows whatever Zone look says. */
val SpecialConfig.hasBars: Boolean
    get() = cards.indices.any { barOf(it) != null }

/**
 * Whether the zones of a Trio are such bars alone ([barOf]), with no zone as the second value of
 * another card: then Zone look changes nothing on it.
 */
fun SpecialConfig.onlyBars(catalogue: Catalogue): Boolean = hasBars && shown.none { card ->
    card.second?.let(catalogue::byId)?.source is SourceDef.ZoneStream
}

/**
 * This style as the specialty field [config] has it: as its kind does, and a Trio whose zones are
 * bars alone ([onlyBars]) in the look of a bar.
 */
fun StyleSettings.asSpecial(config: SpecialConfig, catalogue: Catalogue): StyleSettings =
    asSpecial(config.kind).let {
        if (config.onlyBars(catalogue)) it.copy(zoneLook = ZoneLook.BAR) else it
    }

/**
 * This style as a specialty field of [kind] has it. The cards of a Trio are always laid out as
 * Header side by side, which cards so narrow are made for (KE-201), and so is a place that has no
 * field yet. A field of one value has the rider's layout, and is always a zone bar (KE-206).
 */
fun StyleSettings.asSpecial(kind: SpecialId?): StyleSettings = when (kind) {
    SpecialIds.HEART_RATE, SpecialIds.POWER -> copy(zoneLook = ZoneLook.BAR)
    else -> copy(layout = Layout.HEADER)
}

/** A name too long for its card: a short one of its own, or the whole name in smaller text. */
enum class CardNames { SHORT, SMALLER }

/** [f] put in place of card [i]. */
inline fun SpecialConfig.withCard(i: Int, f: (FieldConfig) -> FieldConfig): SpecialConfig =
    copy(cards = cards.mapIndexed { n, card -> if (n == i) f(card) else card })

/** This list with what is at [from] put at [to]; what is between the two moves up by one. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }

/**
 * A Trio with its card [from] put at place [to], the cards between the two moved up (KE-242). A
 * card takes its values along, and whether their peaks are trimmed. What a tap on the field does is
 * the field's, so it stays in the left card whichever that is now. A field of one value has no
 * cards to move.
 */
fun SpecialConfig.moved(from: Int, to: Int): SpecialConfig {
    if (from == to || zoneKind != null) return this
    return copy(
        cards = cards.zip(cards.moved(from, to)) { place, card ->
            place.copy(main = card.main, second = card.second, trimPeaks = card.trimPeaks)
        },
    )
}

/**
 * Whether the place has a field in the app: a kind this build has, and in a field of one value a
 * pair that kind can have ([ZoneFields]). A Trio is there with three empty cards too (KE-221). Any
 * other place is an empty one, and its record is not rewritten.
 */
fun SpecialConfig.isThere(catalogue: Catalogue): Boolean {
    if (kind !in SpecialIds.OFFERED) return false
    val zones = zoneKind ?: return true
    return shown.single().let { it.pours(catalogue) && ZoneFields.has(zones, it) }
}

/**
 * Whether the place shows a field on a ride: it has one ([isThere]), and a card of it pours. Beside
 * that card an empty one stays blank. Without any, it is the placeholder of an unset Blend.
 */
fun SpecialConfig.pours(catalogue: Catalogue): Boolean =
    isThere(catalogue) && firstPoured(catalogue) != null

/**
 * The first card that shows a value, by its place from 0: the one that stands alone where the field
 * has no room for all. `null`: every card is empty.
 */
fun SpecialConfig.firstPoured(catalogue: Catalogue): Int? =
    shown.indexOfFirst { it.pours(catalogue) }.takeIf { it >= 0 }

/**
 * One style for all Blends, stored under `style`; a Blend may have its own value for any setting
 * ([StylePatch]). No preset is stored: it is derived.
 * [lapAvgBar] is Baseline's setting of Style › Icons, off by default. Header has a lap average bar
 * of its own, [headerLapAvgBar], on by default (KE-141): a stored [lapAvgBar] stays Baseline's. No
 * preset writes either. The stored key `markPlace`, where a value icon's marks stood, is retired:
 * every mark has one place (KE-145), and the schema 4 step of `Migrations` deletes it.
 * [zoneLook] is Zone look (KE-206): a zone as its number, with its tenth, or as the zone bar,
 * which it starts as. [zoneNumber] is Zone number: the bar has the number of the rider's zone in
 * it. Both are read by every field with a zone; the specialty fields of one value are always a bar
 * ([asSpecial]). [averageBar] is Average bar, of those fields alone, off by default: the grey bar
 * under the zones, up to the average. It has nothing to do with [lapAvgBar] and
 * [headerLapAvgBar], which are of an icon. No preset writes the three. They take the place of two
 * retired keys: `zoneMeter`, whether every zone had its bars, which the schema 6 step of
 * `Migrations` deletes, and `zoneDetail` of each field, which the schema 7 step moves here.
 * [over1000] is Over 1000 W, of the specialty field Power alone: Rarely gives its bar in a small
 * Baseline field more length, Often keeps the room of a fourth digit. [lastZones] is Colour of
 * numbers: white in the last zones, on a bar and on a chip, or black in all. [barOneColour] is Bar
 * colour: the filled zones of a bar have the colour of the rider's zone, or each its own; `null`
 * until the rider picks one, and [barInOneColour] says what is drawn. No preset writes the three.
 * [zoneMain] is Main value in zone colour (KE-228), of every field with a zone, off by default. No
 * preset writes it.
 * [mainTone] is Main name and icon, under Highlight Secondary; no preset writes it either. It
 * starts at Muted (KE-105).
 * No preset writes [secondaryFont] or [mainSize] (`Presets`).
 * [mainSize] starts at Per field: each field fills its own cell (KE-105).
 * Header reads it not: `FieldAssembler.style` makes a Header field Per field, and the engine
 * plans it so too (`FieldEngine.placed`).
 * Header reads [longNames] not either: `FieldAssembler.style` always shortens a long name there
 * (KE-163).
 * Header has no Secondary side: its second value always stands on the right (KE-99, KE-114). The
 * stored key `secondarySide` is retired: no record reads it, and the codec keeps it in the file
 * through writes. Only the schema 3 step of `Migrations` still rewrites an old `left` there.
 * [mainBold] and [secondBold] are Bold main value and Bold second value: the setup's strips set
 * them, no preset writes them. Both start at Off, which draws the fields as they were before bold.
 */
data class StyleSettings(
    val layout: Layout = Layout.BASELINE,
    val iconOrder: IconOrder = IconOrder.MAIN_FIRST,
    val secondarySize: SecondarySize = SecondarySize.DEFAULT,
    val secondaryFont: SecondaryFont = SecondaryFont.VALUE,
    val secondaryLine: Line = Line.BELOW,
    val longNames: LongNames = LongNames.SHORTEN,
    val mainSize: MainSize = MainSize.PER_FIELD,
    val colour: ColourId = ColourId("karoo"),
    val highlight: Highlight = Highlight.MAIN,
    val zoneColours: ZoneColours = ZoneColours.SHADES,
    val zoneTint: ZoneTint = ZoneTint.ALWAYS_COLOUR,
    val lapAvgBar: Boolean = false,
    val mainTone: MainTone = MainTone.MUTED,
    val mainBold: Bold = Bold.OFF,
    val secondBold: Bold = Bold.OFF,
    val headerLapAvgBar: Boolean = true,
    val zoneLook: ZoneLook = ZoneLook.BAR,
    val zoneNumber: Boolean = true,
    val averageBar: Boolean = false,
    val over1000: Boolean = false,
    val lastZones: Boolean = true,
    val barOneColour: Boolean? = null,
    val zoneMain: Boolean = false,
) {
    /**
     * Whether a bar has the colour of the rider's zone all over: as picked ([barOneColour]), else
     * in the Karoo's zone colours alone. In shades of one colour each zone has its own.
     */
    val barInOneColour: Boolean get() = barOneColour ?: (zoneColours == ZoneColours.KAROO)
}

/**
 * The style settings one field has of its own ([FieldConfig.style], KE-199, and
 * [SpecialConfig.style], KE-209): every setting of [StyleSettings], nullable. `null` follows the
 * style of all Blends. `OwnStyle` makes one from the rider's changes, `withOwn` lays it over the
 * style, and the codec stores it under the same key names as [StyleSettings]: a new field goes into
 * all three.
 */
data class StylePatch(
    val layout: Layout? = null,
    val iconOrder: IconOrder? = null,
    val secondarySize: SecondarySize? = null,
    val secondaryFont: SecondaryFont? = null,
    val secondaryLine: Line? = null,
    val longNames: LongNames? = null,
    val mainSize: MainSize? = null,
    val colour: ColourId? = null,
    val highlight: Highlight? = null,
    val zoneColours: ZoneColours? = null,
    val zoneTint: ZoneTint? = null,
    val lapAvgBar: Boolean? = null,
    val mainTone: MainTone? = null,
    val mainBold: Bold? = null,
    val secondBold: Bold? = null,
    val headerLapAvgBar: Boolean? = null,
    val zoneLook: ZoneLook? = null,
    val zoneNumber: Boolean? = null,
    val averageBar: Boolean? = null,
    val over1000: Boolean? = null,
    val lastZones: Boolean? = null,
    val barOneColour: Boolean? = null,
    val zoneMain: Boolean? = null,
)

/**
 * How much heavier a value draws: Off, or +1 to +3. [step] is the engine's step of the outline
 * (`FieldStyle.mainBold`, `FieldStyle.secondBold`, `BoldStroke`). Stored by its name, as every
 * enum: the class name and the constant names are permanent.
 */
enum class Bold(val step: Int) { OFF(0), PLUS_1(1), PLUS_2(2), PLUS_3(3) }

/**
 * The choices of the Settings screen and of the Language page, stored under `app`.
 *
 * [language] absent: follow the Karoo. [fieldNamesEnglish] absent: on while the Karoo is in
 * English (`LangRule.fieldNamesEnglish`, KE-112). [dataIcons] is reserved: no screen writes it in
 * 1.0.0.
 * [topButtonArrows] and [buttonText] are the two switches of Settings › Accessibility: the two
 * tabs by the top buttons, and the words under the pills' marks. They are the app's own choice,
 * not a Karoo setting, and only the app's screens read them; no field does.
 *
 * [animateExamples] is shown inverted as Settings › Accessibility › Static Home image (KE-94: the
 * stored key stays): `false` keeps Home's rider still. [reduceAnimation] is
 * Settings › Accessibility › Reduce animation: page motion, Welcome's float and the
 * moving examples stand still.
 *
 * [controlCenterCards] is Settings › Control Center › Show in Control Center: Doppio posts its
 * cards there while it is on, and it is off until the rider turns it on. [cardColour] is
 * Settings › Control Center › Card colour: their colour, blue unless the rider picks purple
 * (KE-113).
 *
 * The switches of Settings › Developer: [tourEachTime] and [setupEachTime], each cold start opens
 * the welcome tour or the welcome setup, or with both the whole first run; [debugLogs], Record
 * debug logs: while it is on, Doppio writes what it does in detail to files on the Karoo
 * (KE-160); [longCities], Longer cities: the ride on Home passes every district of a city, else
 * one, another the next time (KE-177).
 *
 * [mechanicTexts] is the pick on How should Doppio talk?, and in Settings › Accessibility › How
 * Doppio talks: the app's texts in plain words, in place of the barista's, in a language
 * that has them (`StringTables.voices`, KE-189).
 *
 * [nightMode] is the pick on Light or dark app?, in the setup and in Settings: when the app's own
 * pages are in night colours, Automatic until the rider picks another way; [nightIdle] is what
 * Automatic does while no ride is active ([NightRule], KE-176).
 * [homeRider] is the pick on Settings › Who rides on Home (KE-204).
 *
 * [tap] is what a tap does on each field without a choice of its own, one of [TapIds.FOR_ALL]
 * (Settings › On tap, for all fields, KE-238): nothing until the rider picks something.
 */
data class AppSettings(
    val language: Lang? = null,
    val fieldNamesEnglish: Boolean? = null,
    val updateNotices: Boolean = true,
    val dataIcons: Boolean = true,
    val animateExamples: Boolean = true,
    val topButtonArrows: Boolean = false,
    val buttonText: Boolean = false,
    val reduceAnimation: Boolean = false,
    val controlCenterCards: Boolean = false,
    val cardColour: CardColour = CardColour.BLUE,
    val tourEachTime: Boolean = false,
    val setupEachTime: Boolean = false,
    val debugLogs: Boolean = false,
    val longCities: Boolean = false,
    val mechanicTexts: Boolean = false,
    val nightMode: NightMode = NightMode.AUTO,
    val nightIdle: NightIdle = NightIdle.SUNSET,
    val homeRider: HomeRider = HomeRider.ROAD,
    val tap: TapId = TapIds.NONE,
)

/**
 * Who rides on Home, and on which bike (KE-204): the rider Home always had or the one with a
 * ponytail, on a road or a gravel bike. [id] is the pick as it is stored, and as its pictures and
 * their table name it.
 */
enum class HomeRider {
    ROAD,
    GRAVEL,
    PONYTAIL_ROAD,
    PONYTAIL_GRAVEL,
    ;

    val id: String get() = name.lowercase()
}

/**
 * The colour of Doppio's Control Center cards. The Karoo gives each kind of card a colour and an
 * icon of its own; Doppio offers the two whose icon is no warning (KE-113): blue with a light
 * bulb, purple with the device.
 */
enum class CardColour { BLUE, PURPLE }

/**
 * Flags the app keeps about itself, stored under `state`.
 *
 * [whatsNewSeen] holds a version name, not an id. [cardHelpSeen]: a Control Center card has
 * opened its page once (KE-113). Kept for the records that hold it: nothing reads or sets it
 * since the cards always carry the line saying what a tap does. [voiceAsked]: the rider has been
 * asked how Doppio talks, in the setup or after an update, and is not asked again (KE-189).
 * [nightAsked]: kept for the records that hold it, as nothing reads or sets it since the pages
 * after an update come as one row. [updateSeen]: the version whose pages after the update the
 * rider has gone through, or does not need after a fresh setup (KE-214).
 */
data class AppState(
    val introDone: Boolean = false,
    val seenOnRide: Boolean = false,
    val whatsNewSeen: String? = null,
    val kitSeen: Boolean = false,
    val cardHelpSeen: Boolean = false,
    val voiceAsked: Boolean = false,
    val nightAsked: Boolean = false,
    val updateSeen: String? = null,
)

/** Which value of a field a picker fills. */
enum class PickRole { MAIN, SECOND }
