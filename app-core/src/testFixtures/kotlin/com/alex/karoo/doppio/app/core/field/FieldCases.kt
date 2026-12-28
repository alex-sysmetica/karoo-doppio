package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import java.time.ZoneOffset

/**
 * What the field recording holds (KE-123): the app's own fields on today's settings, in every
 * cell of the Karoo. Test data of the recorder, read by no app code.
 *
 * - [fields]: every house blend, one single per group, the field without data in its states on
 *   the plan pairs and a single, the unset tile, and the two example fields with an extra.
 * - [zoneBars]: a value with its average and the rider's zones (KE-206), live and without data.
 * - [looks]: Baseline and Header under the settings that change the geometry: Main size, cards,
 *   Long names, Secondary first, Zone look, Zone number, Average bar, the lap bar, Secondary size
 *   −3 … +3, Secondary font, the bolds.
 * - [PLAN_FIELDS]: the fields whose plans (ops and colours) are recorded too, with their digits
 *   replaced 0 … 9 under two looks, and, under Header, a held second value.
 * - [names]: every field name in every language, in a cell of each label size.
 * - [words]: the field's own words in every language. Only their measurements are recorded.
 */
object FieldCases {
    val catalogue: Catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    /** Every cell of the Karoo's table. */
    val cells: List<String> = CellTableGen.all.map { it.key }

    /** One field of the table. [extra]: an example field's extra, which goes into the env. */
    data class Field(val id: String, val content: FieldContent, val extra: FieldExtra? = null)

    /** One look: a style and the cards. [tag] names it in a case id. */
    data class Look(val tag: String, val style: FieldStyle, val env: FieldEnv)

    private val ctx = AssembleCtx(
        units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC),
        zones = ZoneCounts(hr = 5, power = 7),
        names = StringTables.fieldNames(Lang("en")),
        fieldStrings = StringTables.strings(Lang("en")),
        catalogue = catalogue,
        app = AppSettings(),
        clock24h = true,
        zone = ZoneOffset.UTC,
    )

    private val HEART_RATE = ValueId("HEART_RATE")

    private val NO_DATA = listOf(
        StringIds.FIELD_SEARCHING, StringIds.FIELD_NO_ROUTE, StringIds.FIELD_NO_GPS_SIGNAL,
        StringIds.FIELD_NO_LAPS_YET, StringIds.FIELD_NO_SENSOR,
    )

    private val HINTS = listOf(
        StringIds.FIELD_HINT to StringIds.FIELD_HINT_SHORT,
        StringIds.FIELD_HINT_TAP to StringIds.FIELD_HINT_TAP_SHORT,
    )

    private fun slug(text: String) = text.lowercase().replace('_', '-')

    private fun sample(main: ValueId, second: ValueId?) =
        FieldAssembler.sample(Slot(1), FieldConfig(main = main, second = second), ctx)
            as FieldContent.Values

    /** The house blends, each as the app shows its sample. */
    val blends: List<Field> = catalogue.blends.map { b ->
        Field("${slug(b.main.value)}.${slug(b.second.value)}", sample(b.main, b.second))
    }.distinctBy { it.id }

    /** The first value of each group, alone. */
    val singles: List<Field> = catalogue.groups.mapNotNull { g ->
        catalogue.inGroup(g.id, PickRole.MAIN).firstOrNull()
    }.distinctBy { it.id }.map { v -> Field("${slug(v.id.value)}-only", sample(v.id, null)) }

    /**
     * A plain pair, a pair with a zone, a pair with the longest second value and a rate with its
     * slash (drawn compact in Baseline): their plans too.
     */
    val PLAN_FIELDS: List<String> = listOf(
        blends.first { secondText(it)?.isNotEmpty() == true }.id,
        blends.first { (it.content as FieldContent.Values).second is Second.Zone }.id,
        blends.maxBy { secondText(it)?.length ?: 0 }.id,
        checkNotNull(blends.firstOrNull { secondText(it)?.contains("%/") == true }) {
            "no house blend with a rate and its slash in its sample"
        }.id,
    ).distinct()

    private fun secondText(f: Field): String? =
        ((f.content as FieldContent.Values).second as? Second.Text)?.text

    /**
     * The field without data, on the plan pairs and a single: the main in words (no sensor), the
     * main as "--" (no number yet), the second value missing, the second value held, both as
     * "--", words beside a missing or a held second value. The words are the app's own.
     */
    val noData: List<Field> = buildList {
        val pairs = PLAN_FIELDS.map { id -> blends.first { it.id == id } }
        val single = singles.first()
        // A sensor's value without its sensor: the Karoo's own words.
        val words = FieldAssembler.content(
            Slot(1), FieldConfig(main = HEART_RATE), Reading.NoSensor, null, ctx,
        ).let { (it as FieldContent.Values).main }
        check(words is MainText.Words) { "no words for a heart rate without its sensor: $words" }
        (pairs + single).forEach { f ->
            val v = f.content as FieldContent.Values
            val probe = NameProbe(mainText(v), secondText(v))
            add(Field("${f.id}.nd-words", v.copy(main = words, nameProbe = probe)))
            add(Field("${f.id}.nd-dashes", v.copy(main = MainText.Dashes, nameProbe = probe)))
            val second = v.second ?: return@forEach
            add(Field("${f.id}.nd-missing", v.copy(second = missing(second))))
            add(Field("${f.id}.nd-held", v.copy(second = Second.Held(second))))
            // Words beside a second value without a number: Header falls back to the pair's own
            // header where the words would leave the cell.
            add(
                Field(
                    "${f.id}.nd-words-missing",
                    v.copy(
                        main = words,
                        second = missing(second),
                        nameProbe = probe,
                    ),
                ),
            )
            add(
                Field(
                    "${f.id}.nd-words-held",
                    v.copy(main = words, second = Second.Held(second), nameProbe = probe),
                ),
            )
            add(
                Field(
                    "${f.id}.nd-both",
                    v.copy(
                        main = MainText.Dashes,
                        second = missing(second),
                        nameProbe = probe,
                    ),
                ),
            )
        }
    }

    /** The tile of an unset Blend, as a ride page shows it. */
    val unset: List<Field> = listOf(
        Field("blend-1.nd-unset", FieldAssembler.content(Slot(1), FieldConfig(), null, null, ctx)),
    )

    /** The example fields with a dial and a ladder, as the app's examples draw them. */
    val extras: List<Field> = listOf(
        Field(
            "wind",
            FieldContent.Values(
                name = ctx.names.name(FieldNameIds.WIND),
                icons = listOf(IconIds.WIND),
                main = MainText.Text("18", live = true),
                second = Second.Text("-2", IconIds.WIND, true),
            ),
            FieldExtra.WindDial(deg = 200.0),
        ),
        Field(
            "gear",
            FieldContent.Values(
                name = ctx.names.name(FieldNameIds.GEAR_RATIO),
                icons = emptyList(),
                main = MainText.Text("2.94", live = true),
                second = Second.Text("17", null, true),
            ),
            FieldExtra.GearLadder(cogs = 12, current = 6, mainPx = 60),
        ),
    )

    /**
     * A zone with its tenth (KE-202): on the chip as Text draws it, as the fill of a bar. In
     * English and in Polish, whose word for a zone is the longest.
     */
    val zoneTenths: List<Field> = listOf(
        Triple("en", "HEART_RATE", "HR_ZONE"), Triple("pl", "POWER", "POWER_ZONE"),
    ).map { (lang, main, zone) ->
        val config = FieldConfig(ValueId(main), ValueId(zone))
        val words = ctx.copy(names = StringTables.fieldNames(Lang(lang)))
        val id = "${slug(main)}.${slug(zone)}.tenth.$lang"
        Field(id, FieldAssembler.sample(Slot(1), config, words, ZoneLook.TENTHS))
    }

    /**
     * A value with its average and the rider's zones (KE-206): with both numbers, without the
     * main's, without the average, and with four digits over the last zone, beside an average of
     * three digits and of two, which leaves the main the most room.
     */
    val zoneBars: List<Field> = buildList {
        fun add(id: String, main: String, average: String, bar: ZoneBar, widest: String) {
            val v = sample(ValueId(main), ValueId(average)).copy(widest = widest, bar = bar)
            add(Field("$id.bar", v))
            val words = (noData.first().content as FieldContent.Values).main
            add(Field("$id.bar.nd-words", v.copy(main = words, bar = bar.copy(now = null))))
            val without = v.copy(
                second = missing(checkNotNull(v.second)), bar = bar.copy(average = null),
            )
            add(Field("$id.bar.nd-missing", without))
        }
        add(
            "heart-rate", "HEART_RATE", "AVERAGE_HR",
            ZoneBar(ZoneKind.HR, 5, ZoneSpot(3, 6), ZoneSpot(2, 4)), widest = "000",
        )
        val power = ZoneBar(ZoneKind.POWER, 7, ZoneSpot(3, 9), ZoneSpot(2, 8))
        add("power", "SMOOTHED_3S_AVERAGE_POWER", "AVERAGE_POWER", power, widest = "0000")
        val sprint = sample(ValueId("SMOOTHED_3S_AVERAGE_POWER"), ValueId("AVERAGE_POWER")).copy(
            main = MainText.Text("1084", live = true),
            widest = "0000",
            bar = power.copy(now = ZoneSpot(7, 10)),
        )
        add(Field("power.bar.sprint", sprint))
        val low = sprint.copy(
            second = (sprint.second as Second.Text).copy(text = "71"),
            bar = power.copy(now = ZoneSpot(7, 10), average = ZoneSpot(1, 4)),
        )
        add(Field("power.bar.sprint.low-average", low))
    }

    val fields: List<Field> =
        blends + singles + noData + unset + extras + zoneTenths + zoneBars

    /** A look whose zones are bars, unless [zones] says otherwise. */
    private fun look(
        tag: String,
        style: StyleSettings,
        cardsOff: Boolean = false,
        zones: ZoneLook = ZoneLook.BAR,
    ) = Look(
        tag,
        FieldAssembler.style(style.copy(zoneLook = zones), AppSettings()),
        FieldEnv(cardsOff = cardsOff),
    )

    /** [Look] with the settings of a bar both off. */
    private fun Look.bare(tag: String) =
        copy(tag = tag, style = style.copy(zoneNumber = false, averageBar = false))

    /** [style] with the average's bar, and the colour of the rider's zone all over a bar. */
    private fun marked(style: StyleSettings) = style.copy(averageBar = true, barOneColour = true)

    private val B = StyleSettings(layout = Layout.BASELINE, mainSize = MainSize.PER_FIELD)
    private val H = StyleSettings(layout = Layout.HEADER)

    /** The looks of the table. Header's sizes are the rider's −3 … +3. */
    val looks: List<Look> = buildList {
        add(look("b-fit", B))
        add(look("b-same", B.copy(mainSize = MainSize.SAME)))
        add(look("b-fit-off", B, cardsOff = true))
        add(look("b-same-off", B.copy(mainSize = MainSize.SAME), cardsOff = true))
        add(look("b-fit-wrap", B.copy(longNames = LongNames.WRAP)))
        add(look("b-fit-sec1st", B.copy(iconOrder = IconOrder.SECONDARY_FIRST)))
        add(look("b-fit-text", B, zones = ZoneLook.TEXT))
        add(look("b-fit", B).bare("b-fit-bare"))
        add(look("b-fit-often", B.copy(over1000 = true)))
        add(look("b-fit-marked", marked(B)))
        add(look("b-fit-lapbar", B.copy(lapAvgBar = true)))
        add(look("b-fit-s-3", B.copy(secondarySize = SecondarySize.MINUS_3)))
        add(look("b-fit-s+3", B.copy(secondarySize = SecondarySize.PLUS_3)))
        add(look("b-fit-bold", B.copy(mainBold = Bold.PLUS_3, secondBold = Bold.PLUS_3)))
        Line.entries.forEach { line ->
            SecondarySize.entries.forEach { size ->
                val l = if (line == Line.BELOW) "b" else "a"
                add(look("h$l${size.step}", H.copy(secondaryLine = line, secondarySize = size)))
            }
        }
        add(look("hb0-wrap", H.copy(longNames = LongNames.WRAP)))
        add(look("hb0-narrow", H.copy(secondaryFont = SecondaryFont.NARROW)))
        add(look("hb0-bold", H.copy(mainBold = Bold.PLUS_3, secondBold = Bold.PLUS_3)))
        add(look("hb0-text", H, zones = ZoneLook.TEXT))
        add(look("hb0", H).bare("hb0-bare"))
        add(look("hb0-marked", marked(H)))
        add(look("hb0-off", H, cardsOff = true))
    }

    /** The looks whose plans of [PLAN_FIELDS] get their digit variants. */
    val STAB_LOOKS: Set<String> = setOf("b-fit", "hb0")

    /** The digits of those variants: every digit of a value set to one of them. */
    val DIGITS: IntRange = 0..9

    /** Whether [field]'s plans are recorded too, not only its fits. */
    fun planned(field: Field): Boolean =
        field.id in PLAN_FIELDS || field.id.contains(".nd-") || field.extra != null ||
            field in zoneTenths || field in zoneBars

    /*
     * What a whole recording holds, as the parity tests count it: a recorder that drops cases
     * fails them, and so does a table changed without recording again.
     */

    private fun looksOf(layout: Layout) = looks.filter { it.style.layout == layout }

    /** The fits of [layout] that are plans: every field, and the digit variants. */
    fun planFits(layout: Layout): Int = cells.size * looksOf(layout).sumOf { look ->
        fields.size + if (look.tag in STAB_LOOKS) PLAN_FIELDS.size * DIGITS.count() else 0
    }

    /** The plans of [layout], in one theme. */
    fun plans(layout: Layout): Int = cells.size * looksOf(layout).size * fields.count(::planned)

    /** The held seconds: Header's, of [PLAN_FIELDS] with a second value. */
    fun heldFits(): Int = cells.size * looksOf(Layout.HEADER).size * PLAN_FIELDS.count { id ->
        (blends.first { it.id == id }.content as FieldContent.Values).second != null
    }

    /** Baseline's main sizes under Same for all: one per cell and look. */
    fun sameSizes(): Int = cells.size * looksOf(Layout.BASELINE).count {
        it.style.mainSize == MainSize.SAME
    }

    /**
     * The palettes of the plans, one after the other: every offered colour, both highlights,
     * every way of zone colours, both main tones.
     */
    fun palette(i: Int, theme: Theme): PaletteSpec {
        val colours = ColourTableGen.rows.filter { it.offered }.map { it.id }
        return PaletteSpec(
            theme = theme,
            colour = colours[i % colours.size],
            highlight = Highlight.entries[i % Highlight.entries.size],
            zoneColours = ZoneColours.entries[i % ZoneColours.entries.size],
            zoneTint = ZoneTint.entries[i / 2 % ZoneTint.entries.size],
            mainTone = MainTone.entries[i / 3 % MainTone.entries.size],
            lastZones = i % 5 != 0,
        )
    }

    /** The cells of each label size, the first of each. */
    val nameCells: List<String> = CellTableGen.all.groupBy { it.labelSize }.values
        .map { it.first().key }

    /** Every field name in [lang], each once. */
    fun names(lang: Lang): List<Pair<String, FieldName>> {
        val table = StringTables.fieldNames(lang)
        return ValueTableGen.rows.map { it.fieldName }.distinct()
            .map { slug(it.value) to table.name(it) }
            .distinctBy { it.second }
    }

    val langs: List<Lang> = LanguageTableGen.rows.map { it.id }

    /**
     * The words a field draws where its number would be, on a single, and the two hint pairs of
     * the unset tile, each in every language (KE-163).
     */
    val words: List<Field> = langs.flatMap { lang ->
        val t = StringTables.strings(lang)
        val single = singles.first().content as FieldContent.Values
        val tile = unset.single().content as FieldContent.Unset
        val noData = NO_DATA.map { id ->
            Field("${lang.value}.${id.value}", single.copy(main = MainText.Words(t[id])))
        }
        val hints = HINTS.map { (hint, short) ->
            val content = tile.copy(hint = t[hint], hintShort = t[short])
            Field("${lang.value}.${hint.value}", content)
        }
        noData + hints
    }

    private fun mainText(v: FieldContent.Values): String =
        (v.main as? MainText.Text)?.text ?: "--"

    private fun secondText(v: FieldContent.Values): String? = when (val s = v.second) {
        is Second.Text -> s.text
        is Second.Zone -> "${s.word} ${s.n}"
        else -> null
    }

    /** [s] without a number, as the app makes it. */
    private fun missing(s: Second) =
        Second.Missing(iconOf(s), zone = s is Second.Zone, chip = s as? Second.Zone)

    private fun iconOf(s: Second): IconId? = when (s) {
        is Second.Text -> s.icon
        is Second.Zone -> s.icon
        is Second.Missing -> s.icon
        is Second.Held -> iconOf(s.last)
    }
}
