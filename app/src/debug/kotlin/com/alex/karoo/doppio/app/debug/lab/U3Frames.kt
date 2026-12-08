package com.alex.karoo.doppio.app.debug.lab

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FixtureCase
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.MarkPlace.PER_CATEGORY
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.field.LabFixtures
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.app.shell.IconLead
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * The lab frames of the app's field element views, by name: each field element in each of its
 * states, made by hand. The fields are Baseline cases of the preview cell from the field fixtures,
 * in the light palette; the words are the English tables' or the lab's own.
 *
 * Every element that can be a stop is one, so the `focus` and `ring` extras show its ring: the
 * option cards, the field cards with a chevron and the value options.
 */
object U3Frames {
    val all: Map<String, (LabEnv) -> ShellFrame<*>> = mapOf(
        "u3-field" to { _ -> frame("u3-field", fields()) },
        "u3-field-intro4" to { _ -> frame("u3-field-intro4", intro4()) },
        "u3-pair" to { _ -> frame("u3-pair", listOf(pair(loop = false))) },
        "u3-pair-loop" to { _ -> frame("u3-pair-loop", listOf(pair(loop = true))) },
        "u3-cards-corner" to { _ -> frame("u3-cards-corner", presetCards()) },
        "u3-cards-by-name" to { _ -> frame("u3-cards-by-name", optionCards()) },
        "u3-field-cards" to { _ -> frame("u3-field-cards", fieldCards()) },
        "u3-zone-rows" to { env -> frame("u3-zone-rows", listOf(zoneRows(env))) },
        "u3-value-options" to { _ -> frame("u3-value-options", valueOptions()) },
        "u3-grid-per-category" to { env -> grids(env, "u3-grid-per-category", PER_CATEGORY) },
        "u3-grid-top" to { env -> grids(env, "u3-grid-top", MarkPlace.TOP) },
        "u3-grid-bottom" to { env -> grids(env, "u3-grid-bottom", MarkPlace.BOTTOM) },
    )

    // The fields of the fixtures, read once: the lab asks for its frames again at each start.

    private val cases: Map<String, FixtureCase> by lazy {
        val wanted = CASES.toMutableSet()
        val found = HashMap<String, FixtureCase>()
        LabFixtures.open(FITS).use { gz ->
            for (case in FixtureLoader.cases(gz)) {
                val name = case.id.removePrefix(CASE_PREFIX)
                if (name !in wanted || case.cellKey != PreviewCell.KEY) continue
                // Baseline cases: the brief's set. Header cases can join once wanted.
                if (case.style.layout != Layout.BASELINE) continue
                found[name] = case
                wanted -= name
                if (wanted.isEmpty()) break
            }
        }
        found
    }

    private fun case(name: String): FixtureCase =
        cases[name] ?: error("No Baseline case $CASE_PREFIX$name of the preview cell")

    private fun shot(name: String): FieldShot =
        case(name).let { FieldShot(it.content, it.style, it.palette) }

    private val strings = StringTables.strings(LangIds.EN)
    private val names = StringTables.fieldNames(LangIds.EN)

    private fun emptyCup(): FieldShot =
        shot(SPEED).copy(content = null, emptyWords = strings[StringIds.EMPTY_CUP])

    /** A zone field of [name] showing [main] in zone [n]. */
    private fun zoneShot(name: String, main: Int, n: Int): FieldShot {
        val shot = shot(name)
        val values = shot.content as FieldContent.Values
        val zone = values.second as Second.Zone
        val content = values.copy(
            main = MainText.Text(main.toString(), live = true),
            second = zone.copy(n = n),
        )
        return shot.copy(content = content)
    }

    // The frames.

    /** A field at its own size and at 0.95, a zone field, and the empty cup. */
    private fun fields(): List<Element> = listOf(
        field("plain", 24.0, 70.0, shot(SPEED), 1.0),
        field("scaled", 24.0, 212.0, shot(ASC_REM), 0.95),
        field("zone", 24.0, 348.0, shot(HR_ZONE), 1.0),
        field("cup", 24.0, 490.0, emptyCup(), 1.0),
        field("cupSmall", 24.0, 632.0, emptyCup(), 0.70),
    )

    /**
     * The two examples of intro4 as they will stand: on an empty panel, at 0.62 turned +3° and at
     * 0.80 turned −3°, each with the soft shadow; and a plain field without it, under the panel.
     */
    private fun intro4(): List<Element> = listOf(
        Panel(
            ElementId("panel"),
            RectPx(24.0, 216.0, 432.0, 300.0),
            inner = null,
        ),
        field("wind", 292.0, 232.0, shot(WIND), 0.62, rotationDeg = 3.0, shadow = true)
            .copy(rect = RectPx(292.0, 232.0, 148.0, 78.0)),
        field("axs", 44.0, 388.0, shot(SPEED), 0.80, rotationDeg = -3.0, shadow = true)
            .copy(rect = RectPx(44.0, 388.0, 190.0, 101.0)),
        field("plain", 24.0, 560.0, shot(SPEED), 0.80),
    )

    /** The zones step's pair: HR and POWER, still or climbing through their zones. */
    private fun pair(loop: Boolean): FieldPair {
        val hr = HR_LOOP.mapIndexed { i, main -> zoneShot(HR_ZONE, main, i + 1) }
        val power = POWER_LOOP.mapIndexed { i, main -> zoneShot(POWER_ZONE, main, i + 1) }
        return FieldPair(
            ElementId("pair"),
            RectPx(0.0, 154.0, 480.0, 120.0),
            a = hr[HR_STILL],
            b = power[POWER_STILL],
            scale = 0.95,
            pad = 12,
            loop = if (loop) ZoneLoop(hr, power, LOOP_MS) else null,
            spoken = Spoken("Two example fields: heart rate and power", null, SpokenRole.IMAGE),
        )
    }

    /** Preset cards, two to a row, selected and not. */
    private fun presetCards(): List<Element> {
        val shots = listOf(SPEED, POWER, HR_ZONE, ASC_REM)
        val captions = listOf("Classic", "Big numbers", "Zones", "Climber").map(::listOf)
        return shots.mapIndexed { i, name ->
            FieldOptionCard(
                ElementId("p$i"),
                RectPx(24.0 + (i % 2) * 222, 80.0 + (i / 2) * 164, 210.0, 150.0),
                fields = listOf(shot(name)),
                caption = captions[i],
                tickAt = TickAt.CORNER,
                selected = i == 0 || i == 3,
                scale = 0.70,
            )
        }
    }

    /**
     * Option cards as a setting lays them out: two in a row at 0.70, three in a row at 0.47 with a
     * caption of two lines, and two in a row with two fields each at 0.38.
     */
    private fun optionCards(): List<Element> {
        val two = optionRow("two", 80.0, 2, fields = 1, listOf("Below", "Beside").map(::listOf))
        val three = optionRow(
            "three", 230.0, 3, fields = 1,
            listOf(listOf("Short", "names"), listOf("Wrap", "names"), listOf("Karoo", "own")),
        )
        val pairs = optionRow("pairs", 372.0, 2, fields = 2, listOf("Same", "Own").map(::listOf))
        return two + three + pairs
    }

    private fun optionRow(
        key: String,
        y: Double,
        cols: Int,
        fields: Int,
        captions: List<List<String>>,
    ): List<Element> {
        val gap = 12.0
        val w = (432.0 - gap * (cols - 1)) / cols
        val scale = minOf(0.7, (w - 24 - (fields - 1) * 6) / fields / PreviewCell.W)
        val lines = captions.maxOf { it.size }
        val h = Math.round(10 + PreviewCell.H * scale + 6 + 21.6 * lines + 12).toDouble()
        val shots = listOf(SPEED, POWER, ASC_REM, HR_ZONE)
        return captions.mapIndexed { k, caption ->
            FieldOptionCard(
                ElementId("$key-$k"),
                RectPx(24.0 + k * (w + gap), y, w, h),
                fields = List(fields) { shot(shots[(k + it) % shots.size]) },
                caption = caption,
                tickAt = TickAt.BY_NAME,
                selected = k == 0,
                scale = scale,
            )
        }
    }

    /**
     * Field cards with the preview of 150, one line and two lines each, as high as their lines
     * need ([Heights.card]), and the tile of 190.
     */
    private fun fieldCards(): List<Element> = listOf(
        FieldCard(
            ElementId("one"),
            RectPx(24.0, 80.0, 432.0, Heights.card(1, 1)),
            field = shot(SPEED),
            title = listOf("Blend 1"),
            sub = listOf("Speed · Average"),
            chevron = true,
            previewW = 150,
            selected = false,
        ),
        FieldCard(
            ElementId("two"),
            RectPx(24.0, 208.0, 432.0, Heights.card(2, 2)),
            field = shot(ASC_REM),
            title = listOf("A blend with a", "long name"),
            sub = listOf("Ascent remaining ·", "Total ascent"),
            chevron = true,
            previewW = 150,
            selected = true,
        ),
        FieldCard(
            ElementId("tile"),
            RectPx(24.0, 384.0, 432.0, Heights.tile(1, 1)),
            field = shot(POWER),
            title = listOf("Power"),
            sub = listOf("with 3s power"),
            chevron = false,
            previewW = 190,
            selected = false,
            spoken = Spoken("An example field: power", null, SpokenRole.IMAGE),
        ),
    )

    /**
     * The zone examples: heart rate 1 to 5 and power 1 to 7 at size 25, the chips per line and the
     * height from the probe's chip width, as the style page works them out.
     */
    private fun zoneRows(env: LabEnv): ZoneRows {
        val size = ZONE_SIZE
        val base = shot(HR_ZONE)
        val meter = base.style.zoneMeter
        val word = names.zoneWord
        val chipH = size * FieldTokensGen.type.number.digitHeight
        val kinds = listOf(
            Triple("Heart rate · 5 zones", ZoneKind.HR, 5),
            Triple("Power · 7 zones", ZoneKind.POWER, 7),
        )
        val rows = kinds.map { (label, kind, of) ->
            val w = env.fieldProbe.chipWidth(word, of, size, meter)
            val perLine = max(1, floor((432.0 + 8) / (w + 8)).toInt())
            val chips = (1..of).map { n ->
                val zone = Second.Zone(n, of, kind, word, icon = null, live = true)
                ChipShot(zone, size, meter, base.palette)
            }
            ZoneRowSpec(label, kind, of, perLine, chips)
        }
        val lines = rows.sumOf {
            ZoneRows.CHIPS_DOWN + ceil(it.of / it.perLine.toDouble()) * (chipH + 8)
        }
        val h = lines + 8 * (rows.size - 1)
        return ZoneRows(
            ElementId("zx"),
            RectPx(24.0, 80.0, 432.0, ceil(h)),
            rows = rows,
            sizePx = size,
            spoken = Spoken(
                "Zone examples: ${rows.joinToString(", ") { it.label }}",
                null,
                SpokenRole.IMAGE,
            ),
        )
    }

    /**
     * Value options with their icons: a top mark, a lap average's bar, one unavailable. Each is
     * as high as its lines need ([Heights.option]): 88 with its second line, 8 px apart.
     */
    private fun valueOptions(): List<Element> {
        val palette = shot(SPEED).palette
        val h = Heights.option(1, 1, VALUE_OPTION_H)
        fun option(id: String, y: Double, title: String, sub: String, lead: IconLead) = Option(
            ElementId(id),
            RectPx(24.0, y, 432.0, h),
            variant = OptionVariant.VALUE,
            title = listOf(title),
            sub = listOf(sub),
            lead = IconLeads(
                ElementId("$id.lead"),
                RectPx(44.0, y + (h - LEAD) / 2, LEAD, LEAD),
                icons = listOf(lead),
                palette = palette,
            ),
            flag = null,
            sample = emptyList(),
            selected = false,
            enabled = true,
        )
        val speed = iconOf(FieldNameIds.MAX_SPEED, MarkPlace.PER_CATEGORY, lapAvgBar = false)
        val lap = iconOf(FieldNameIds.LAP_AVG_SPEED, MarkPlace.PER_CATEGORY, lapAvgBar = true)
        val hr = iconOf(FieldNameIds.MAX_HR, MarkPlace.PER_CATEGORY, lapAvgBar = false)
        return listOf(
            option("max", 80.0, "Max speed", "48.2", IconLead(speed, ColourRole.MainIcon)),
            option("lap", 176.0, "Lap avg speed", "27.8", IconLead(lap, ColourRole.Secondary))
                .copy(selected = true),
            option("hr", 272.0, "Max HR", "Needs a sensor", IconLead(hr, ColourRole.SingleIcon))
                .copy(enabled = false),
        )
    }

    /**
     * The Icons step's grid on two panels, under [place], with the lap average bar off and on. A
     * panel is 210 high, as the step's own is.
     */
    private fun grids(env: LabEnv, id: String, place: MarkPlace): ShellFrame<Unit> {
        fun panel(key: String, y: Double, bar: Boolean): Panel {
            val rect = RectPx(24.0, y, 432.0, ICON_PANEL_H)
            val icons = ICON_GRID.map { IconLead(iconOf(it, place, bar), ColourRole.SingleIcon) }
            val captions = ICON_GRID.map {
                env.fieldProbe.shortOf(names.name(it), CAPTION_PX, CAPTION_ROOM)
            }
            val grid = IconGrid(
                ElementId("$key.inner"),
                rect,
                icons = icons,
                captions = captions,
                palette = shot(SPEED).palette,
                boxPx = ICON_BOX,
            )
            val spoken = Spoken("Ten value icons", null, SpokenRole.IMAGE)
            return Panel(ElementId(key), rect, inner = grid, spoken = spoken)
        }
        val panels = listOf(panel("barOff", 70.0, bar = false), panel("barOn", 310.0, bar = true))
        return frame(id, panels)
    }

    /**
     * The icon of the value named [name], placed as the style says. MAX HR and MAX CADENCE are no
     * values of the catalogue: their icons are the choices of the same names.
     */
    private fun iconOf(name: FieldNameId, place: MarkPlace, lapAvgBar: Boolean): IconId {
        val icon = when (name) {
            FieldNameIds.MAX_HR -> IconIds.MAX_HR
            FieldNameIds.MAX_CADENCE -> IconIds.MAX_CADENCE
            else -> ValueTableGen.rows.first { it.fieldName == name }.icons.first()
        }
        return IconChoicesGen.place(icon, place, lapAvgBar)
    }

    private fun field(
        id: String,
        x: Double,
        y: Double,
        shot: FieldShot,
        scale: Double,
        rotationDeg: Double = 0.0,
        shadow: Boolean = false,
    ) = Field(
        ElementId(id),
        RectPx(x, y, PreviewCell.W * scale, PreviewCell.H * scale),
        shot = shot,
        scale = scale,
        rotationDeg = rotationDeg,
        shadow = shadow,
        spoken = Spoken("An example field", null, SpokenRole.IMAGE),
    )

    private fun frame(id: String, elements: List<Element>): ShellFrame<Unit> {
        val stops = elements.mapNotNull(::stop)
        val lowest = elements.maxOfOrNull { it.rect.y + it.rect.h } ?: 0.0
        val screen = ScreenFrame(
            id = id,
            elements = elements,
            stops = stops,
            start = stops.firstOrNull()?.id,
            contentHeight = maxOf(Dims.SCREEN_H, lowest.toInt() + EngineDims.TAIL),
            topInset = null,
            hasBar = false,
            onBack = null,
        )
        return ShellFrame(
            screen,
            focus = stops.firstOrNull()?.id,
            ring = false,
            scroll = 0,
            stripScroll = 0,
            tabs = null,
            pill = null,
        )
    }

    /** The stop on [e], if it is one: an option card, a field card with a chevron, an option. */
    private fun stop(e: Element): Stop<Unit>? {
        val role = when (e) {
            is FieldOptionCard, is Option -> SpokenRole.OPTION
            is FieldCard -> SpokenRole.BUTTON.takeIf { e.chevron }
            else -> null
        } ?: return null
        return Stop(
            id = StopId(e.id.id),
            element = e.id,
            pill = PillWord.OPEN,
            spoken = Spoken("Stop ${e.id.id}", null, role),
            press = { Outcome() },
        )
    }

    private const val FITS = "fits.jsonl.gz"
    private const val CASE_PREFIX = "238x126.b-fit."
    private const val SPEED = "speed"
    private const val POWER = "power"
    private const val ASC_REM = "asc-rem"
    private const val WIND = "wind"
    private const val HR_ZONE = "hr-zone"
    private const val POWER_ZONE = "power-zone"
    private val CASES = setOf(SPEED, POWER, ASC_REM, WIND, HR_ZONE, POWER_ZONE)

    /** The zone loop: a value per zone; the still frame HR 152 in zone 3, POWER 312 in zone 5. */
    private val HR_LOOP = listOf(112, 131, 152, 168, 183)
    private val POWER_LOOP = listOf(128, 176, 215, 252, 312, 352, 461)
    private const val HR_STILL = 2
    private const val POWER_STILL = 4
    private const val LOOP_MS = 3500

    private const val ZONE_SIZE = 25
    private const val LEAD = 29.0

    /** A value option's least height, as the value pickers' (88 with its second line). */
    private const val VALUE_OPTION_H = 84

    /** The Icons step's example panel: 210 high, as the step has it so the page fits. */
    private const val ICON_PANEL_H = 210.0

    /** The Icons step's ten values and their captions: the short name at 15 px in 74 px. */
    private val ICON_GRID = listOf(
        FieldNameIds.MAX_SPEED,
        FieldNameIds.MAX_POWER,
        FieldNameIds.MAX_HR,
        FieldNameIds.MAX_CADENCE,
        FieldNameIds.TARGET_POWER,
        FieldNameIds.TIME_TO_SUNSET,
        FieldNameIds.TIME_TO_SUNRISE,
        FieldNameIds.LAP_MAX_SPEED,
        FieldNameIds.LAP_MIN_ELEVATION,
        FieldNameIds.LAP_AVG_SPEED,
    )
    private const val ICON_BOX = 58
    private const val CAPTION_PX = 15.0
    private const val CAPTION_ROOM = 74.0
}
