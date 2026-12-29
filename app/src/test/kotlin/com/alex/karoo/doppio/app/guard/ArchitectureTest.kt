package com.alex.karoo.doppio.app.guard

import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Rules 5, 7, 10 and 11 of the module rules, as source scans from the repository root.
 *
 * - Rule 5: `app.ui` never uses `app.shell.screens`; `app.ride` never uses `app.ui` or any
 *   `app.shell` package; `io.hammerhead` appears in `:app` only in `app.karoo`, `app.ride`,
 *   `app.probe` and the debug source set's `app.debug`.
 * - Rule 7: only `:app-field` creates a `Typeface`, parses an icon path (`PathParser`) and
 *   paints a plan (a `when` over `DrawOp`).
 * - Rule 10: no file git tracks in the three kit modules names the app.
 * - Rule 11: `app.karoo` (the package, and every file of the folder `app/…/karoo/`) uses from
 *   the app only itself, the port data types of `app.core.values`, and `app.ride.RideLog`
 *   with its `Counter`.
 *
 * Rules 5, 7 and 11 read Kotlin tokens of `src/main` of every module and of `src/debug` and
 * `src/probe` of `:app` and `:app-field`, so comments and string texts never count. Test and
 * test-fixture source sets are never scanned. Rule 10 reads every byte, comments included.
 * A failure means the code moves to a module or package that may hold it: never add an
 * exception here.
 */
class ArchitectureTest {

    @Test
    fun rule5UiNeverUsesTheScreens() {
        val hits = appFiles().filter { it.inPackage("$APP.ui") }.flatMap { file ->
            file.hits { ref -> ref.startsWithName("$APP.shell.screens") }
        }
        assertClean(
            "Rule 5: app.ui never uses app.shell.screens. The registry reaches ShellController " +
                "as the kit's ScreenRegistry, wired in RealAppGraph.",
            hits,
        )
    }

    @Test
    fun rule5RideNeverUsesTheUiOrTheShell() {
        val hits = appFiles().filter { it.inPackage("$APP.ride") }.flatMap { file ->
            file.hits { ref -> ref.startsWithName("$APP.ui") || ref.startsWithName("$APP.shell") }
        }
        assertClean("Rule 5: app.ride never uses app.ui or any app.shell package.", hits)
    }

    @Test
    fun rule5HammerheadOnlyInItsPackages() {
        val hits = appFiles().filterNot { it.mayUseTheSdk() }.flatMap { file ->
            file.hits { ref -> ref.startsWithName("io.hammerhead") }
        }
        assertClean(
            "Rule 5: in :app, io.hammerhead appears only in app.karoo, app.ride, app.probe " +
                "(probe source set) and app.debug (debug source set).",
            hits,
        )
    }

    @Test
    fun rule7OnlyTheFieldModuleCreatesTypefacesParsesPathsAndPaintsPlans() {
        val hits = scannedFiles().filterNot { it.module == "app-field" }.flatMap { rule7Hits(it) }
        assertClean(
            "Rule 7: only :app-field creates a Typeface, parses an icon path (PathParser) and " +
                "paints a plan (a when over DrawOp). Elsewhere, ask app-field for it.",
            hits,
        )
    }

    @Test
    fun rule10TheKitsNeverNameTheApp() {
        val files = trackedKitFiles()
        val hits = files.flatMap { path -> rule10Hits(path, root.resolve(path).readBytes()) }
        println("ArchitectureTest: rule 10 read ${files.size} tracked files of the kit modules")
        assertClean(
            "Rule 10: the kits are app-agnostic. No file of $KIT_MODULES names the app: no " +
                "doppio.app, doppio/app, app-core, app-shell, app-field, type id doppio-<n>, " +
                "and no 'doppio' outside the family name \"Karoo Doppio\" and the kits' own " +
                "packages and modules.",
            hits,
        )
    }

    @Test
    fun rule11TheKarooPackageStaysMovable() {
        val karoo = appFiles().filter { it.inPackage("$APP.karoo") || it.inFolder("app/karoo") }
        val hits = karoo.flatMap { file ->
            file.hits { ref -> ref.startsWithName(APP) && !rule11Allows(ref) }
        }
        assertClean(
            "Rule 11: app.karoo uses from $APP only app.karoo itself, the port data types of " +
                "app.core.values (${PORT_TYPES.joinToString()}) and app.ride.RideLog with its " +
                "Counter. Ids reach it as plain strings.",
            hits,
        )
    }

    // The scanners' own tests.

    @Test
    fun theTokenScanSkipsCommentsKDocAndStrings() {
        val source = """
            package com.alex.karoo.doppio.app.ui
            /** Never Typeface.create here, nor a when over DrawOp: see PathParser. */
            class Sample {
                // import com.alex.karoo.doppio.app.shell.screens.Screens
                /* io.hammerhead.karooext.KarooSystemService /* nested */ Typeface.create */
                val a = "io.hammerhead.karooext ${'$'}{'}'} Typeface.create(x) PathParser"
                val b = ${"\"\"\""}when (op) { is DrawOp.Text -> 1 }${"\"\"\""}
            }
        """.trimIndent()
        val file = Source("app", "main", "Sample.kt", source)
        assertEquals(emptyList<String>(), rule7Hits(file))
        assertEquals(emptyList<String>(), file.hits { true }.filter { "hammerhead" in it })
        assertEquals(emptyList<String>(), file.hits { true }.filter { "screens" in it })
    }

    @Test
    fun theRule7ScanFindsEachKind() {
        val source = """
            package com.alex.karoo.doppio.app.ui
            import android.graphics.Typeface
            import androidx.core.graphics.PathParser
            import com.alex.karoo.doppio.app.core.field.DrawOp.Text
            class Sample {
                val a = Typeface.create("sans-serif", Typeface.NORMAL)
                val b = android.graphics.Typeface.CustomFallbackBuilder(family)
                fun c(op: DrawOp) = when (op) {
                    is DrawOp.Line -> 1
                    else -> 2
                }
                fun d(op: Any) = when {
                    op is Text -> 1
                    else -> 2
                }
            }
        """.trimIndent()
        val hits = rule7Hits(Source("app", "main", "Sample.kt", source))
        assertEquals(hits.joinToString("\n"), 5, hits.size)
    }

    @Test
    fun aWhenThatOnlyBuildsDrawOpsIsNotPainting() {
        val source = """
            package com.alex.karoo.doppio.app.core.field.layout
            internal fun ops(kind: Int): List<DrawOp> = when (kind) {
                1 -> listOf(DrawOp.Line(0.0, 0.0))
                2 -> {
                    val x = when (kind) { 2 -> DrawOp.Poly(emptyList(), role) else -> null }
                    listOfNotNull(x)
                }
                else -> emptyList<DrawOp>()
                    .plus(DrawOp.Poly(emptyList(), role))
            }
            internal fun more(kind: Int, compact: Boolean): List<DrawOp> = when (kind) {
                1 -> if (compact) listOf(DrawOp.Line(1.0))
                else listOf(DrawOp.Box(1.0))
                2 -> listOf(DrawOp.Line(1.0)) +
                    DrawOp.Box(3.0)
                3 -> emptyMap<DrawOp, Int>().keys.toList()
                else -> listOf(DrawOp.Line(1.0), DrawOp.Box(2.0))
            }
            fun one(k: Int) = when (k) { 1 -> DrawOp.Clear; else -> DrawOp.Box(1.0) }
        """.trimIndent()
        assertEquals(emptyList<String>(), rule7Hits(Source("app-core", "main", "S.kt", source)))
    }

    @Test
    fun theRule7ScanFindsEveryShapeOfAWhenOverDrawOp() {
        val source = """
            package com.alex.karoo.doppio.app.core.field
            import com.alex.karoo.doppio.app.core.field.DrawOp as Op
            class Sample {
                fun a(x: Any) = when (x) {
                    1 -> listOf(1) +
                        listOf(2)
                    DrawOp.Clear -> 2
                    else -> 3
                }
                fun b(op: Any) = when {
                    op == DrawOp.Clear -> 1
                    else -> 2
                }
                fun c(o: Any) = when (o) { is DrawOp.Line -> 1; is DrawOp.Box -> 2; else -> 3 }
                fun d(o: Any) = when (o) {
                    !is com.alex.karoo.doppio.app.core.field.DrawOp.Text -> 1
                    else -> 2
                }
                fun e(o: Any) = when (o) {
                    is Op.Text -> 1
                    else -> 2
                }
                fun f(o: Any) = when (o) {
                    DrawOp.Clear,
                    DrawOp.Reset,
                    -> 1
                    else -> 2
                }
            }
        """.trimIndent()
        val hits = rule7Hits(Source("app-core", "main", "Sample.kt", source))
        assertEquals(hits.joinToString("\n"), 6, hits.size)
    }

    @Test
    fun theRule7ScanReadsAStarImportAndATypealiasOfDrawOp() {
        assertTrue("DrawOp's members from :app-core: $drawOpMembers", "Glyph" in drawOpMembers)
        val star = """
            package com.alex.karoo.doppio.app.ui
            import com.alex.karoo.doppio.app.core.field.DrawOp.*
            fun paint(op: Any) = when (op) { is Glyph -> 1; is Line -> 2; else -> 3 }
        """.trimIndent()
        val alias = """
            package com.alex.karoo.doppio.app.ui
            typealias Op = com.alex.karoo.doppio.app.core.field.DrawOp
            fun paint(op: Any) = when (op) { is Op.Box -> 1; else -> 2 }
        """.trimIndent()
        // Without the star import, a Glyph of its own is not an op.
        val neither = """
            package com.alex.karoo.doppio.app.ui
            fun paint(op: Any) = when (op) { is Glyph -> 1; else -> 2 }
        """.trimIndent()
        assertEquals(1, rule7Hits(Source("app", "main", "Star.kt", star)).size)
        assertEquals(1, rule7Hits(Source("app", "main", "Alias.kt", alias)).size)
        assertEquals(emptyList<String>(), rule7Hits(Source("app", "main", "Neither.kt", neither)))
    }

    @Test
    fun theRule10ScanReadsCommentsAndAllowsTheKitsOwnNames() {
        val clean = """
            // Karoo Doppio: the UI kit, :karoo-doppio-ui-android. See karoo-doppio-kit/LICENSE.
            package com.alex.karoo.doppio.ui.android
            import com.alex.karoo.doppio.kit.UpdateCheck
            // src/main/kotlin/com/alex/karoo/doppio/ui/Element.kt
        """.trimIndent()
        assertEquals(emptyList<String>(), rule10Hits("k.kt", clean.toByteArray()))
        listOf(
            "// doppio",
            "// Doppio's field",
            "import com.alex.karoo.doppio.app.core.Ids",
            "see com/alex/karoo/doppio/app/",
            "uses app-core",
            "type doppio-3",
            "id(\"doppio.root\")",
            "package com.alex.karoo.doppio.uikit",
        ).forEach { line ->
            assertEquals(line, 1, rule10Hits("k.kt", line.toByteArray()).size)
        }
    }

    @Test
    fun theRule11ScanAllowsThePortTypesOnly() {
        val source = """
            package com.alex.karoo.doppio.app.karoo
            import com.alex.karoo.doppio.app.karoo.internal.Mapper
            import com.alex.karoo.doppio.app.core.values.StreamSample
            import com.alex.karoo.doppio.app.core.values.StreamSample.Streaming
            import com.alex.karoo.doppio.app.core.values.UnitPrefs
            import com.alex.karoo.doppio.app.ride.RideLog
            import com.alex.karoo.doppio.app.ride.Counter
            import com.alex.karoo.doppio.app.core.values.Reading
            import com.alex.karoo.doppio.app.core.values.*
            import com.alex.karoo.doppio.app.core.catalogue.Catalogue
            import com.alex.karoo.doppio.app.ride.RideLogger
        """.trimIndent()
        val file = Source("app", "main", "Sample.kt", source)
        val hits = file.hits { ref -> ref.startsWithName(APP) && !rule11Allows(ref) }
        assertEquals(hits.joinToString("\n"), 4, hits.size)
        // A file of the karoo folder is read whatever its package line says.
        val folder = "app/src/main/kotlin/com/alex/karoo/doppio/app"
        val stray = Source("app", "main", "$folder/karoo/Stray.kt", "package x.y\n")
        assertEquals(true, stray.inFolder("app/karoo"))
        assertEquals(false, Source("app", "main", "$folder/karoox/A.kt", "").inFolder("app/karoo"))
        assertEquals(false, Source("app", "main", "$folder/ui/A.kt", "").inFolder("app/karoo"))
    }

    private fun rule7Hits(file: Source): List<String> {
        val hits = mutableListOf<String>()
        val t = file.tokens
        // Names that stand for DrawOp or one of its members: imported members, import aliases,
        // every member after a star import of DrawOp, and type aliases of DrawOp.
        val imported = file.imports.filterNot { it.star }.mapNotNull { import ->
            when {
                import.name.contains(".DrawOp.") ->
                    import.alias ?: import.name.substringAfterLast('.')
                import.name.endsWith(".DrawOp") -> import.alias
                else -> null
            }
        }.toSet()
        val starred = file.imports.any { it.star && it.name.endsWith(".DrawOp") }
        val members = if (starred) drawOpMembers else emptySet()
        val fromDrawOp = (imported + members).let { it + typeAliasesOf(t, it) }
        t.forEachIndexed { i, token ->
            if (token.kind != Kind.WORD) return@forEachIndexed
            val next = t.getOrNull(i + 1)?.text
            val after = t.getOrNull(i + 2)
            when {
                token.text == "Typeface" && next == "." && after?.kind == Kind.WORD &&
                    after.text in TYPEFACE_MAKERS ->
                    hits += "${file.path}:${token.line}  Typeface.${after.text}"
                token.text == "PathParser" ->
                    hits += "${file.path}:${token.line}  PathParser"
                token.text == "when" && t.getOrNull(i - 1)?.text != "." &&
                    whenOverDrawOp(t, i, fromDrawOp) ->
                    hits += "${file.path}:${token.line}  a when over DrawOp"
            }
        }
        return hits
    }

    private fun assertClean(rule: String, hits: List<String>) {
        if (hits.isNotEmpty()) {
            fail(
                "$rule\nMove the code; never add an exception to this scan. " +
                    "${hits.size} hit(s):\n" + hits.joinToString("\n") { "  $it" },
            )
        }
    }

    private companion object {
        const val APP = "com.alex.karoo.doppio.app"

        /** The kit modules of rule 10. */
        val KIT_MODULES = listOf("karoo-doppio-ui", "karoo-doppio-ui-android", "karoo-doppio-kit")

        /** The port data types of `app.core.values` and the types their properties use. */
        val PORT_TYPES = listOf(
            "StreamSample",
            "RidePhase",
            "ProfileSnapshot",
            "NavSnapshot",
            "PageSnapshot",
            "UnitPrefs",
            "UnitSystem",
            "ZoneCounts",
            "ZoneLimits",
            "NavKind",
        )

        /** What `app.karoo` may use from the app besides itself. */
        val RULE_11_ALLOWED = PORT_TYPES.map { "$APP.core.values.$it" } +
            listOf("$APP.ride.RideLog", "$APP.ride.Counter")

        /** `Typeface.<name>` calls and builders that create a typeface. */
        val TYPEFACE_MAKERS = setOf(
            "create",
            "createFromAsset",
            "createFromFile",
            "Builder",
            "CustomFallbackBuilder",
        )

        /** Source sets scanned per module: `src/main` everywhere, plus these. */
        val EXTRA_SETS = mapOf(
            "app" to listOf("debug", "probe"),
            "app-field" to listOf("debug", "probe"),
        )

        /** The repository root: the test runs in the module's folder. */
        val root: File = checkNotNull(File("").absoluteFile.parentFile).also { root ->
            check(root.resolve("settings.gradle.kts").isFile) {
                "ArchitectureTest runs in a module folder of the repository, not in $root"
            }
        }

        /** The modules the build includes, read from `settings.gradle.kts`. */
        val modules: List<String> by lazy {
            val settings = root.resolve("settings.gradle.kts").readText()
            Regex("""include\(\s*"(:[^"]+)"\s*\)""").findAll(settings)
                .map { it.groupValues[1].removePrefix(":").replace(':', '/') }
                .toList()
                .also { check(it.isNotEmpty()) { "settings.gradle.kts includes no module" } }
        }

        val scanned: List<Source> by lazy {
            modules.flatMap { module ->
                (listOf("main") + EXTRA_SETS[module].orEmpty()).flatMap { set ->
                    val dir = root.resolve("$module/src/$set")
                    dir.walkTopDown()
                        .filter { it.isFile && it.extension == "kt" }
                        .sortedBy { it.path }
                        .map { file ->
                            Source(
                                module,
                                set,
                                file.relativeTo(root).invariantSeparatorsPath,
                                file.readText(),
                            )
                        }
                        .toList()
                }
            }
        }

        fun scannedFiles(): List<Source> = scanned

        fun appFiles(): List<Source> = scanned.filter { it.module == "app" }

        fun Source.mayUseTheSdk(): Boolean =
            packageName == "$APP.karoo" ||
                packageName == "$APP.ride" ||
                (set == "probe" && packageName == "$APP.probe") ||
                (set == "debug" && packageName == "$APP.debug")

        fun Source.hits(banned: (Ref) -> Boolean): List<String> =
            references.filter(banned).map { "$path:${it.line}  ${it.shown}" }

        fun rule11Allows(ref: Ref): Boolean =
            ref.startsWithName("$APP.karoo") || RULE_11_ALLOWED.any { ref.startsWithName(it) }

        /** Every file git tracks in the kit modules, never one in a build folder. */
        fun trackedKitFiles(): List<String> {
            val process = ProcessBuilder(listOf("git", "ls-files", "-z", "--") + KIT_MODULES)
                .directory(root)
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.readBytes().toString(Charsets.UTF_8)
            check(process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0) {
                "rule 10 needs git: 'git ls-files' failed in $root:\n$out"
            }
            return out.split('\u0000')
                .filter { it.isNotEmpty() }
                .filterNot { path -> path.split('/').any { it in IGNORED_FOLDERS } }
                .filter { root.resolve(it).isFile }
                .sorted()
        }

        val IGNORED_FOLDERS = setOf("build", "build.nosync", ".gradle")

        /** Texts that name the app. */
        val NAMES_THE_APP = listOf(
            Regex("""doppio\.app"""),
            Regex("""doppio/app"""),
            Regex("""app-core"""),
            Regex("""app-shell"""),
            Regex("""app-field"""),
            Regex("""doppio-[0-9]+"""),
        )

        /** The only places the word may stand in a kit: the family name and the kits' names. */
        val KIT_NAMES = Regex(
            """Karoo Doppio|""" +
                """com[./]alex[./]karoo[./]doppio[./](ui|kit)(?![A-Za-z0-9_])|""" +
                """karoo-doppio-(ui-android|ui|kit)(?![A-Za-z0-9_-])""",
        )

        fun rule10Hits(path: String, bytes: ByteArray): List<String> {
            val hits = mutableListOf<String>()
            // ISO-8859-1 keeps one character per byte, so a binary file is read too.
            String(bytes, Charsets.ISO_8859_1).split('\n').forEachIndexed { index, line ->
                val where = "$path:${index + 1}"
                val found = NAMES_THE_APP.flatMap { regex -> regex.findAll(line).map { it.value } }
                    .toMutableList()
                val allowed = KIT_NAMES.findAll(line).map { it.range }.toList()
                Regex("doppio", RegexOption.IGNORE_CASE).findAll(line)
                    .filter { word -> allowed.none { word.range.first in it } }
                    .forEach { found += it.value }
                if (found.isNotEmpty()) {
                    hits += "$where  ${found.distinct().joinToString()}: ${line.trim().take(100)}"
                }
            }
            return hits
        }

        /**
         * True when the `when` at token [at] is over a `DrawOp`: its subject names `DrawOp` or a
         * name imported from it, or, at the top level of its block, an op is type-tested
         * (`is DrawOp.Text`, `!is Text`) or ends a condition (`DrawOp.Clear ->`,
         * `op == DrawOp.Clear ->`). Painting dispatches on the op's type. Code that only builds
         * ops never type-tests them, so a `when` that builds ops in its branches, on one line or
         * over several, is not painting. The scan never needs to know where a branch ends.
         */
        fun whenOverDrawOp(t: List<Token>, at: Int, fromDrawOp: Set<String>): Boolean {
            fun namesAnOp(k: Int) =
                t[k].kind == Kind.WORD && (t[k].text == "DrawOp" || t[k].text in fromDrawOp)
            var i = at + 1
            if (t.getOrNull(i)?.text == "(") {
                val close = matching(t, i)
                if ((i + 1 until close).any { namesAnOp(it) }) return true
                i = close + 1
            }
            while (t.getOrNull(i)?.kind == Kind.NEWLINE) i++
            if (t.getOrNull(i)?.text != "{") return false
            val end = matching(t, i)
            var depth = 0
            var k = i + 1
            while (k < end) {
                if (depth == 0 && t[k].kind == Kind.WORD && t[k - 1].text != ".") {
                    // A dotted name at the top level of the block: is it an op?
                    var after = k + 1
                    while (after + 1 < end && t[after].text == "." &&
                        t[after + 1].kind == Kind.WORD
                    ) {
                        after += 2
                    }
                    val anOp = (k until after step 2).any { t[it].text == "DrawOp" } ||
                        t[k].text in fromDrawOp
                    if (anOp && (t[k - 1].text == "is" || endsACondition(t, after, end))) {
                        return true
                    }
                    k = after
                    continue
                }
                depth += depthChange(t[k])
                k++
            }
            return false
        }

        /** True when the token at [at] ends a `when` condition: `->`, or `,` and then `->`. */
        fun endsACondition(t: List<Token>, at: Int, end: Int): Boolean {
            var n = at
            if (n < end && t[n].text == ",") {
                n++
                while (n < end && t[n].kind == Kind.NEWLINE) n++
            }
            return n < end && t[n].text == "->"
        }

        fun depthChange(token: Token): Int = when (token.text) {
            "(", "[", "{" -> if (token.kind == Kind.SYMBOL) 1 else 0
            ")", "]", "}" -> if (token.kind == Kind.SYMBOL) -1 else 0
            else -> 0
        }

        /**
         * The names of DrawOp's members, read from its interface in `:app-core`: what a star
         * import of `DrawOp.*` brings in.
         */
        val drawOpMembers: Set<String> by lazy {
            scanned.filter { it.module == "app-core" && it.set == "main" }
                .firstNotNullOfOrNull { drawOpMembersIn(it.tokens) }
                .orEmpty()
        }

        /** The classes and objects declared directly in `interface DrawOp { … }`, or null. */
        fun drawOpMembersIn(t: List<Token>): Set<String>? {
            val at = t.indices.firstOrNull { i ->
                t[i].text == "interface" && t.getOrNull(i + 1)?.text == "DrawOp"
            } ?: return null
            var open = at + 2
            while (open < t.size && t[open].text != "{") open++
            if (open >= t.size) return null
            val close = matching(t, open)
            val names = mutableSetOf<String>()
            var depth = 0
            for (k in open + 1 until close) {
                val maker = t[k].text == "class" || t[k].text == "object"
                if (depth == 0 && maker && t.getOrNull(k + 1)?.kind == Kind.WORD) {
                    names += t[k + 1].text
                }
                depth += depthChange(t[k])
            }
            return names
        }

        /** The names of `typealias X = …` whose right side names DrawOp or one of [names]. */
        fun typeAliasesOf(t: List<Token>, names: Set<String>): Set<String> {
            val aliases = mutableSetOf<String>()
            t.forEachIndexed { i, token ->
                if (token.text != "typealias" || t.getOrNull(i + 1)?.kind != Kind.WORD) {
                    return@forEachIndexed
                }
                var k = i + 2
                while (k < t.size && t[k].text != "=") k++
                var end = k + 1
                while (end < t.size && t[end].kind != Kind.NEWLINE) end++
                val right = (k + 1 until end).map { t[it] }.filter { it.kind == Kind.WORD }
                if (right.any { it.text == "DrawOp" || it.text in names }) {
                    aliases += t[i + 1].text
                }
            }
            return aliases
        }

        /** The index of the bracket that closes the one at [open], or the last index. */
        fun matching(t: List<Token>, open: Int): Int {
            var depth = 0
            for (k in open until t.size) {
                depth += depthChange(t[k])
                if (depth == 0) return k
            }
            return t.size - 1
        }
    }
}

// A small Kotlin lexer: enough to tell code from comments and strings, and to read the package,
// the imports and every qualified name with its line.

private enum class Kind { WORD, NUMBER, SYMBOL, NEWLINE }

private class Token(val kind: Kind, val text: String, val line: Int)

/** A dotted name in code, such as an import or a fully qualified call. */
private class Ref(
    val name: String,
    val line: Int,
    val star: Boolean = false,
    val alias: String? = null,
) {
    val shown: String get() = if (star) "$name.*" else name

    /** True when this name is [prefix] or lies inside it: `a.b.c` starts with `a.b`, not `a.bc`. */
    fun startsWithName(prefix: String): Boolean = name == prefix || name.startsWith("$prefix.")
}

private class Source(val module: String, val set: String, val path: String, text: String) {
    val tokens: List<Token> = Lexer(text).run()
    val packageName: String
    val imports: List<Ref>
    val references: List<Ref>

    init {
        var pkg = ""
        val imports = mutableListOf<Ref>()
        val refs = mutableListOf<Ref>()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            if (token.kind != Kind.WORD) {
                i++
                continue
            }
            val atLineStart = i == 0 || tokens[i - 1].kind == Kind.NEWLINE
            val (name, end) = dotted(i)
            when {
                atLineStart && token.text == "package" && end == i + 1 -> {
                    val (p, e) = dotted(i + 1)
                    pkg = p
                    i = e
                    continue
                }
                atLineStart && token.text == "import" && end == i + 1 -> {
                    var (p, e) = dotted(i + 1)
                    val star = tokens.getOrNull(e)?.text == "." &&
                        tokens.getOrNull(e + 1)?.text == "*"
                    if (star) e += 2
                    val alias = if (tokens.getOrNull(e)?.text == "as") {
                        tokens.getOrNull(e + 1)?.text.also { e += 2 }
                    } else {
                        null
                    }
                    val ref = Ref(p, token.line, star, alias)
                    imports += ref
                    refs += ref
                    i = e
                    continue
                }
                tokens.getOrNull(i - 1)?.text != "." -> refs += Ref(name, token.line)
            }
            i = end
        }
        packageName = pkg
        this.imports = imports
        references = refs
    }

    fun inPackage(prefix: String): Boolean =
        packageName == prefix || packageName.startsWith("$prefix.")

    /**
     * True when the file lies in the folder [tail] of the package tree, or below it, whatever
     * its package line says: `app/karoo` is `…/com/alex/karoo/doppio/app/karoo/`.
     */
    fun inFolder(tail: String): Boolean = "/com/alex/karoo/doppio/$tail/" in path

    /** The dotted name that starts at token [start], and the index after it. */
    private fun dotted(start: Int): Pair<String, Int> {
        if (tokens.getOrNull(start)?.kind != Kind.WORD) return "" to start
        val parts = mutableListOf(tokens[start].text)
        var i = start + 1
        while (tokens.getOrNull(i)?.text == "." && tokens.getOrNull(i + 1)?.kind == Kind.WORD) {
            parts += tokens[i + 1].text
            i += 2
        }
        return parts.joinToString(".") to i
    }
}

private class Lexer(private val s: String) {
    private var i = 0
    private var line = 1
    private val out = mutableListOf<Token>()

    fun run(): List<Token> {
        code(inTemplate = false)
        return out
    }

    private fun code(inTemplate: Boolean) {
        var depth = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '\n' -> {
                    out += Token(Kind.NEWLINE, "\n", line)
                    line++
                    i++
                }
                c.isWhitespace() -> i++
                s.startsWith("//", i) -> while (i < s.length && s[i] != '\n') i++
                s.startsWith("/*", i) -> blockComment()
                s.startsWith("\"\"\"", i) -> {
                    i += 3
                    string(raw = true)
                }
                c == '"' -> {
                    i++
                    string(raw = false)
                }
                c == '\'' -> charLiteral()
                c == '`' -> {
                    val end = s.indexOf('`', i + 1).let { if (it < 0) s.length else it }
                    out += Token(Kind.WORD, s.substring(i + 1, end), line)
                    i = end + 1
                }
                c.isLetter() || c == '_' -> word()
                c.isDigit() -> number()
                c == '{' -> {
                    depth++
                    symbol("{")
                }
                c == '}' -> {
                    if (inTemplate && depth == 0) {
                        i++
                        return
                    }
                    depth--
                    symbol("}")
                }
                else -> symbol(SYMBOLS.firstOrNull { s.startsWith(it, i) } ?: c.toString())
            }
        }
    }

    private fun symbol(text: String) {
        out += Token(Kind.SYMBOL, text, line)
        i += text.length
    }

    private fun word() {
        val start = i
        while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++
        out += Token(Kind.WORD, s.substring(start, i), line)
    }

    private fun number() {
        val start = i
        while (i < s.length) {
            val c = s[i]
            val fraction = c == '.' && i + 1 < s.length && s[i + 1].isDigit()
            val exponentSign = (c == '+' || c == '-') && s[i - 1].let { it == 'e' || it == 'E' } &&
                !s.startsWith("0x", start) && !s.startsWith("0X", start)
            if (c.isLetterOrDigit() || c == '_' || fraction || exponentSign) i++ else break
        }
        out += Token(Kind.NUMBER, s.substring(start, i), line)
    }

    private fun blockComment() {
        var nesting = 0
        val startLine = line
        while (i < s.length) {
            when {
                s.startsWith("/*", i) -> {
                    nesting++
                    i += 2
                }
                s.startsWith("*/", i) -> {
                    nesting--
                    i += 2
                    if (nesting == 0) break
                }
                else -> {
                    if (s[i] == '\n') line++
                    i++
                }
            }
        }
        if (line > startLine) out += Token(Kind.NEWLINE, "\n", line - 1)
    }

    private fun charLiteral() {
        i++
        while (i < s.length && s[i] != '\'' && s[i] != '\n') {
            i += if (s[i] == '\\') 2 else 1
        }
        i++
    }

    private fun string(raw: Boolean) {
        while (i < s.length) {
            val c = s[i]
            when {
                raw && s.startsWith("\"\"\"", i) -> {
                    i += 3
                    while (i < s.length && s[i] == '"') i++
                    return
                }
                !raw && c == '\\' -> i += 2
                !raw && c == '"' -> {
                    i++
                    return
                }
                c == '$' && s.getOrNull(i + 1) == '{' -> {
                    i += 2
                    code(inTemplate = true)
                }
                c == '$' && s.getOrNull(i + 1)?.let { it.isLetter() || it == '_' } == true -> {
                    i++
                    word()
                }
                else -> {
                    if (c == '\n') line++
                    i++
                }
            }
        }
    }

    private companion object {
        val SYMBOLS = listOf("?.", "?:", "->", "::", "..", "&&", "||", "==", "!=", "<=", ">=")
    }
}
