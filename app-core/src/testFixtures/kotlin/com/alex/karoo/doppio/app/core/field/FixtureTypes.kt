package com.alex.karoo.doppio.app.core.field

/** One `text` entry of `metrics.json.gz`: the question and the recorded answer. */
data class TextQuery(val face: Face, val sizePx: Double, val text: String, val box: TextBox)

/**
 * One case of the fixture matrix, as specs. [recordedSide] is the mock's Secondary side, `left`
 * or `right`: [FieldStyle] has no side since KE-114, so the tests that compare the recorded
 * output read it here.
 */
data class FixtureCase(
    val id: String,
    val cellKey: String,
    val content: FieldContent,
    val style: FieldStyle,
    val env: FieldEnv,
    val palette: PaletteSpec,
    val recordedSide: String = "right",
)

/**
 * One recorded display list in one theme ([FixtureCase.palette]): the case, the plan and the hex
 * of each op in that theme.
 *
 * A lone zone chip has no cell and no field: [chip] is set, and [case] holds an empty cell key
 * and an empty field with the zone as its second value.
 */
data class PlanCase(
    val case: FixtureCase,
    val w: Int,
    val h: Int,
    val headerBandPx: Int,
    val ops: List<DrawOp>,
    val hex: List<String>,
    val chip: ChipCase? = null,
)

/** What `FieldEngine.zoneChip` is asked for a lone zone chip. */
data class ChipCase(val zone: Second.Zone, val sizePx: Int, val meter: Boolean)

/** One line of `fits.jsonl.gz`. */
sealed interface FitLine {
    val id: String
}

/**
 * A case with its expected fit. The tags say whose line it is:
 *
 * - [stab]: the id of the case that this one repeats with other digits.
 * - [held]: the id of the case that this one repeats with a held second value.
 * - [safe]: [out] is the fit of the fallback plan, not of the plan.
 */
data class FitCase(
    val case: FixtureCase,
    val out: FitOut,
    val stab: String?,
    val held: String?,
    val safe: Boolean,
) : FitLine {
    override val id: String get() = case.id

    /** No tag, or other digits only: the engine's plan has this fit. */
    val isPlan: Boolean get() = held == null && !safe
}

/**
 * One main size of Same for all: [main] is the size of cell [cellKey] in [style] and [env].
 * [probes] says with which pairs and icon sets it was worked out, as JSON text.
 */
data class SameCase(
    override val id: String,
    val cellKey: String,
    val style: FieldStyle,
    val env: FieldEnv,
    val probes: String,
    val main: Int,
) : FitLine

/**
 * A recorded fit. [m], [s] and [secText] are `main`, `second` and `secondText` of [FitInfo],
 * [same] its `sameSize`, [baseline] the cell's; the others have the names of [FitInfo].
 */
data class FitOut(
    val m: Int,
    val s: Int,
    val secText: String?,
    val step: Int,
    val stepDown: Int,
    val baseline: Double,
    val secondBaseline: Double?,
    val labelTop: Double?,
    val iconY: Double?,
    val name: String,
    val nameSize: Double,
    val same: Int?,
)

/**
 * One line of `names.jsonl.gz`: a name in a cell beside [icons] icons, and what became of it.
 *
 * - [mode]: `shorten`, `wrap` or `best_fit`. [topLine], [noOverflow]: the header's options.
 * - [how]: `native`, `wrapped`, `short`, `smaller` or `short, smaller`.
 * - [cjkWrap]: the rule for a Japanese name applies, which the recording does not have. [halves]
 *   are the two lines it gives.
 */
data class NameCase(
    val id: String,
    val lang: String,
    val name: FieldName,
    val cellKey: String,
    val icons: Int,
    val mode: String,
    val topLine: Boolean,
    val noOverflow: Boolean,
    val room: Double,
    val left: Double,
    val how: String,
    val overflow: Boolean,
    val lines: List<Line>,
    val cjkWrap: Boolean,
    val halves: List<String>,
) {
    data class Line(
        val text: String,
        val size: Double,
        val x: Double,
        val baseline: Double,
        val capsTop: Double,
    )
}
