package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import java.io.InputStream
import org.junit.Assume

/**
 * The field's fixture files, for the tests of this module. They are not part of this repository:
 * a test that reads one skips, with [ABSENT] as its message, where none of them is there. Where
 * only some are there, the files are broken, and the test fails.
 *
 * Any field test may use this object. The readers behind it are in [FixtureLoader].
 */
internal object FieldFixtures {
    const val METRICS = "metrics.json.gz"
    const val FITS = "fits.jsonl.gz"
    const val PLANS = "plans.jsonl.gz"
    const val NAMES = "names.jsonl.gz"

    /** The skip message that `parityCheck` looks for. */
    const val ABSENT = "fixtures absent (Q30)"

    private val FILES = listOf(METRICS, FITS, PLANS, NAMES)

    /** A release build sets it: then nothing may be left to do. */
    val strict: Boolean get() = System.getProperty("doppio.strictGen") == "true"

    /** Reads fixture file [name] with [read]. Skips the test where the fixtures are absent. */
    fun <T> read(name: String, read: (InputStream) -> T): T {
        Assume.assumeTrue(ABSENT, FILES.any { stream(it)?.use { true } == true })
        val stream = checkNotNull(stream(name)) { "the fixtures are there, but not $name" }
        return stream.use(read)
    }

    /** The recorded measurements, read once. */
    fun metrics(): FixtureMetrics =
        recorded ?: read(METRICS, FixtureLoader::metrics).also { recorded = it }

    private var recorded: FixtureMetrics? = null

    /** A new engine over the generated tables, with the recorded measurements. */
    fun engine(
        metrics: FieldMetrics = metrics(),
        headerIcons: HeaderIcons = HeaderIconsGen,
        baselineIcons: BaselineIcons = BaselineIconsGen,
    ): FieldEngine = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        headerIcons = headerIcons,
        baselineIcons = baselineIcons,
        metrics = metrics,
    )

    /** What a layout object gets, for a test of one part. */
    fun layoutEnv(metrics: FieldMetrics = metrics()): LayoutEnv = LayoutEnv(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen),
        metrics = metrics,
        cache = EngineCache(),
        headerReach = HeaderIconsGen.reach(),
    )

    /** The spec of a recorded case, as the app would pass it. */
    fun FixtureCase.spec(engine: FieldEngine): FieldSpec =
        FieldSpec(engine.cell(cellKey), content, style, env)

    private fun stream(name: String): InputStream? =
        javaClass.getResourceAsStream("/fixtures/field/$name")
}
