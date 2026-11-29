package com.alex.karoo.doppio.app.core.guard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * Rule 6 of the module rules, as a source scan of `:app-core`'s `src/main`.
 *
 * - The `field` packages never use `catalogue`, `values`, `i18n` or `store`.
 * - `field.layout` uses no `kotlin.math.round`, no `roundToInt` and no `Float`: layout maths is
 *   `Double` and rounds through `JsMath`.
 *
 * The scan reads Kotlin tokens, so comments and string texts never count. Test and test-fixture
 * source sets are not scanned. A failure means the code moves to a package that may hold it:
 * never add an exception here.
 */
class ArchitectureTest {

    @Test
    fun rule6FieldNeverUsesTheDataPackages() {
        val hits = mainFiles().filter { it.inPackage(FIELD) }.flatMap { file ->
            file.references
                .filter { ref -> DATA_PACKAGES.any { ref.startsWithName(it) } }
                .map { ref -> "${file.path}:${ref.line}  ${ref.name}" }
        }
        assertClean(
            "Rule 6: the field engine (app.core.field) never uses catalogue, values, i18n or " +
                "store. Pass what it needs as plain values of the field package.",
            hits,
        )
    }

    @Test
    fun rule6LayoutHasNoFloatAndNoKotlinRounding() {
        val hits = mainFiles().filter { it.inPackage(LAYOUT) }.flatMap { file -> layoutHits(file) }
        assertClean(
            "Rule 6: app.core.field.layout has no kotlin.math.round, no Math.round, no " +
                "roundToInt and no Float (no Float literal, toFloat or FloatArray either). " +
                "Layout maths is Double and rounds through JsMath.",
            hits,
        )
    }

    // The scanner's own tests: a word in a comment, a KDoc or a string is not code.

    @Test
    fun theScannerSkipsCommentsKDocAndStrings() {
        val source = """
            package com.alex.karoo.doppio.app.core.field.layout

            /** Never a Float here, never roundToInt: see kotlin.math.round. */
            internal object Sample {
                // Float, roundToInt, com.alex.karoo.doppio.app.core.catalogue.Catalogue
                /* a nested /* Float */ comment, still a comment: roundToInt */
                val text = "Float roundToInt ${'$'}{'}'} com.alex.karoo.doppio.app.core.values"
                val raw = ${"\"\"\""}Float " roundToInt${"\"\"\""}
                val char = 'F'
                fun width(x: Double): Double = x.toDouble()
            }
        """.trimIndent()
        val file = Source("Sample.kt", source)
        assertEquals(emptyList<String>(), layoutHits(file))
        val names = file.references.map { it.name }
        assertEquals(emptyList<String>(), names.filter { it.contains("catalogue") })
    }

    @Test
    fun theScannerFindsCodeInsideStringTemplates() {
        val source = """
            package com.alex.karoo.doppio.app.core.field.layout
            internal object Sample {
                val a = "${'$'}{1.5.roundToInt()} and ${'$'}{Float.MAX_VALUE}"
            }
        """.trimIndent()
        assertEquals(2, layoutHits(Source("Sample.kt", source)).size)
    }

    @Test
    fun theScannerFindsEveryKindOfRounding() {
        val source = """
            package com.alex.karoo.doppio.app.core.field.layout
            import kotlin.math.round
            import kotlin.math.roundToInt
            internal object Sample {
                fun a(x: Double): Float = x.toFloat()
                fun b(x: Double) = kotlin.math.round(x)
                fun c(x: Double) = x.roundToInt()
            }
        """.trimIndent()
        val hits = layoutHits(Source("Sample.kt", source))
        assertEquals(hits.joinToString("\n"), 6, hits.size)
        val star = """
            package com.alex.karoo.doppio.app.core.field.layout
            import kotlin.math.*
            internal fun d(x: Double) = round(x) + abs(x)
        """.trimIndent()
        assertEquals(1, layoutHits(Source("Star.kt", star)).size)
    }

    @Test
    fun theScannerFindsEveryWayAFloatGetsIn() {
        val source = """
            package com.alex.karoo.doppio.app.core.field.layout
            internal object Sample {
                fun a(w: Double) = w * 0.1f
                fun b(w: Double) = w + 2F + 1e3f
                fun c(w: Double) = (w / 2).toFloat()
                fun d() = FloatArray(2)
                fun e() = floatArrayOf(1.0f)
                fun f(x: List<Double>) = x.map { it }.toDoubleArray()
                fun g(w: Double) = Math.round(w)
            }
        """.trimIndent()
        val hits = layoutHits(Source("Sample.kt", source))
        // a: 0.1f; b: 2F, 1e3f; c: toFloat; d: FloatArray; e: floatArrayOf, 1.0f; g: Math.round.
        assertEquals(hits.joinToString("\n"), 8, hits.size)
        val clean = """
            package com.alex.karoo.doppio.app.core.field.layout
            internal object Sample {
                const val MASK = 0xFF
                const val BITS = 0b1111
                fun a(w: Double) = w * 0.1 + 2.0 + 1e3 + 0xFFL
                fun b(w: Double) = JsMath.round(w)
                val Floater = 1
            }
        """.trimIndent()
        assertEquals(emptyList<String>(), layoutHits(Source("Clean.kt", clean)))
    }

    @Test
    fun theScannerReadsImportsAndQualifiedNames() {
        val source = """
            package com.alex.karoo.doppio.app.core.field
            import com.alex.karoo.doppio.app.core.values.Reading
            import com.alex.karoo.doppio.app.core.valuesx.Other
            internal val x = com.alex.karoo.doppio.app.core.i18n.Strings::class
        """.trimIndent()
        val names = Source("Sample.kt", source).references
            .filter { ref -> DATA_PACKAGES.any { ref.startsWithName(it) } }
            .map { it.name }
        assertEquals(
            listOf(
                "com.alex.karoo.doppio.app.core.values.Reading",
                "com.alex.karoo.doppio.app.core.i18n.Strings",
            ),
            names,
        )
    }

    private fun layoutHits(file: Source): List<String> {
        val hits = mutableListOf<String>()
        val starMath = file.imports.any { it.name == "kotlin.math" && it.star }
        file.references.filter { it.startsWithName("kotlin.math.round") }
            .forEach { hits += "${file.path}:${it.line}  ${it.name}" }
        val words = file.tokens
        words.forEachIndexed { i, token ->
            if (token.kind == Kind.NUMBER && isFloatLiteral(token.text)) {
                hits += "${file.path}:${token.line}  ${token.text} (a Float literal)"
            }
            if (token.kind != Kind.WORD) return@forEachIndexed
            val call = words.getOrNull(i + 1)?.text == "("
            val member = words.getOrNull(i - 1)?.text == "."
            when {
                token.text == "roundToInt" || token.text in FLOAT_WORDS ->
                    hits += "${file.path}:${token.line}  ${token.text}"
                token.text == "round" && call && !member && starMath ->
                    hits += "${file.path}:${token.line}  round (kotlin.math.*)"
                token.text == "round" && call && member && words.getOrNull(i - 2)?.text == "Math" ->
                    hits += "${file.path}:${token.line}  Math.round"
            }
        }
        return hits
    }

    /** `0.1f`, `2F`, `1e3f`: a decimal number with the Float suffix. `0xFF` is hex, not one. */
    private fun isFloatLiteral(text: String): Boolean =
        !text.startsWith("0x", ignoreCase = true) && !text.startsWith("0b", ignoreCase = true) &&
            text.endsWith('f', ignoreCase = true)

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
        const val FIELD = "$APP.core.field"
        const val LAYOUT = "$APP.core.field.layout"
        val DATA_PACKAGES = listOf("catalogue", "values", "i18n", "store").map { "$APP.core.$it" }

        /** The words that bring a Float into the layout: the type, its arrays, conversions. */
        val FLOAT_WORDS = setOf("Float", "FloatArray", "toFloat", "toFloatArray", "floatArrayOf")

        /** The repository root: the test runs in the module's folder. */
        val root: File = checkNotNull(File("").absoluteFile.parentFile).also { root ->
            check(root.resolve("settings.gradle.kts").isFile) {
                "ArchitectureTest runs in a module folder of the repository, not in $root"
            }
        }

        fun mainFiles(): List<Source> {
            val main = root.resolve("app-core/src/main")
            return main.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .sortedBy { it.path }
                .map { Source(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
                .toList()
        }
    }
}

// A small Kotlin lexer: enough to tell code from comments and strings, and to read the package,
// the imports and every qualified name with its line.

private enum class Kind { WORD, NUMBER, SYMBOL, NEWLINE }

private class Token(val kind: Kind, val text: String, val line: Int)

/** A dotted name in code, such as an import or a fully qualified call. */
private class Ref(val name: String, val line: Int, val star: Boolean = false) {
    /** True when this name is [prefix] or lies inside it: `a.b.c` starts with `a.b`, not `a.bc`. */
    fun startsWithName(prefix: String): Boolean = name == prefix || name.startsWith("$prefix.")
}

private class Source(val path: String, text: String) {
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
                    val (p, e) = dotted(i + 1)
                    val star = tokens.getOrNull(e)?.text == "." &&
                        tokens.getOrNull(e + 1)?.text == "*"
                    val ref = Ref(p, token.line, star)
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
