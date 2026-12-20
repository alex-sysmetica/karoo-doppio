package com.alex.karoo.doppio.app.core.guard

import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import java.io.File
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * `ids.lock` is the one frozen list of the ids and keys that a rider's data and ride pages refer
 * to. An id may be added, never removed or renamed: the codec reads a renamed key as its default
 * without an error, so this test is the only guard.
 *
 * Every id the build holds must have its line, and every line must name an id the build holds.
 * Where each family comes from:
 * - From the symbols of `:app-core`: `value`, `colour`, `preset`, `lang`, `picture` (the
 *   constants of the tables), `group` and `category` (the group table), the `file`, `key`
 *   and `enum` lines of `doppio` and `doppio_runtime` ([SettingsCodec]), `tap` (the On tap
 *   choices a [FieldConfig] stores, [TapIds.OFFERED]), `special` (the kinds of specialty field,
 *   [SpecialIds.OFFERED]).
 * - From the repository read as text, as `:app-core` has no `BuildConfig` and no ride kit:
 *   `application` (`app/build.gradle.kts`), `extension` and `type` (`gradle.properties`),
 *   `action` (the update card's, from the ride kit's `UpdateNames.kt`, and each action the app's
 *   manifest names under the application id), the `file` and `key` lines of `update_check`
 *   (`UpdateNames.kt`), `asset` (`ReleaseManifest.kt` in `build-logic`).
 *
 * Two kinds of line name no id the build holds today: a name taken for later work, marked with a
 * comment that starts with `reserved`, and a pattern, an id with `*`. Icons are never stored, so
 * there is no `icon` family.
 *
 * What this test cannot see, so review must: it compares the build with the file as it is now,
 * never with its earlier version. A line removed or edited together with its id, or a `reserved`
 * comment added to silence a removal, passes. And it reads files that are no inputs of its test
 * task: after a change to them alone, run it with `--rerun`, as the local check does.
 */
class FrozenIdsTest {
    @Test
    fun theFileIsPlainUtf8WithLfAndItsHeader() {
        val bytes = LOCK.readBytes()
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val text = try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            throw AssertionError("ids.lock is not UTF-8", e)
        }
        assertTrue("ids.lock holds a CR: its lines end with LF alone", '\r' !in text)
        assertTrue("ids.lock does not end with LF", text.endsWith("\n"))
        assertEquals(HEADER, text.lineSequence().first())
    }

    @Test
    fun everyLineIsAnEntryOfAKnownFamilySortedAndOnce() {
        val problems = mutableListOf<String>()
        lines().forEach { line ->
            if (line.family !in FAMILIES) {
                problems += "${line.where}: unknown family '${line.family}'"
            }
        }
        lines().zipWithNext().forEach { (a, b) ->
            val order = compareValuesBy(a, b, { it.family }, { it.id })
            if (order == 0) problems += "${b.where}: '${b.entry}' is there twice"
            if (order > 0) problems += "${b.where}: '${b.entry}' comes before '${a.entry}'"
        }
        assertNoProblem(problems)
    }

    @Test
    fun everyIdTheBuildHoldsHasItsLine() {
        val locked = locked()
        val missing = held().flatMap { (family, ids) ->
            (ids - locked[family].orEmpty()).map { "$family $it" }
        }
        assertNoProblem(
            missing.sorted(),
            "the build holds ids that ids.lock lacks. " +
                "Add each line in the commit that adds its id",
        )
    }

    @Test
    fun everyLineNamesAnIdTheBuildHolds() {
        val held = held()
        val gone = lines().filterNot { it.reserved || it.pattern }
            .filter { it.id !in held[it.family].orEmpty() }
            .map { "${it.where}: ${it.entry}" }
        assertNoProblem(
            gone,
            "ids.lock names ids the build no longer holds. An id is never removed or renamed: " +
                "bring it back",
        )
    }

    /**
     * Doppio DEV and Doppio Probe can be on a Karoo beside a rider's Doppio, so no two of the three
     * have an id in common, and no prefix of type ids is the beginning of another.
     */
    @Test
    fun theOtherAppsHaveIdsOfTheirOwn() {
        val properties = Properties().apply { File(ROOT, PROPERTIES).reader().use(::load) }
        for (name in listOf("extensionId", "typePrefix")) {
            val ids = listOf("doppio.", "doppio.dev.", "doppio.probe.").map {
                checkNotNull(properties.getProperty(it + name)) { "$PROPERTIES has no $it$name" }
            }
            for (id in ids) {
                val alike = (ids - id).filter { name == "typePrefix" && it.startsWith(id) }
                assertTrue("$name $id is there twice", ids.count { it == id } == 1)
                assertTrue("$name $id begins $alike too", alike.isEmpty())
            }
        }
    }

    /** One entry of `ids.lock`: its [family], its [id], and what its comment says. */
    private class Line(val number: Int, val family: String, val id: String, comment: String?) {
        val entry = "$family $id"
        val where = "ids.lock:$number"
        val reserved = comment?.startsWith("reserved") == true
        val pattern = '*' in id
    }

    private fun lines(): List<Line> = LOCK.readLines().mapIndexedNotNull { index, raw ->
        val entry = raw.substringBefore('#').trim()
        if (entry.isEmpty()) return@mapIndexedNotNull null
        val comment = raw.substringAfter('#', "").trim().takeIf { '#' in raw }
        val parts = entry.split(' ')
        if (parts.size != 2 || parts.any { it.isEmpty() }) {
            fail("ids.lock:${index + 1} is not '<family> <id>': '$raw'")
        }
        Line(index + 1, parts[0], parts[1], comment)
    }

    private fun locked(): Map<String, Set<String>> =
        lines().groupBy({ it.family }, { it.id }).mapValues { it.value.toSet() }

    /** Every id the build holds today, by family. */
    private fun held(): Map<String, Set<String>> {
        val codec = SettingsCodec(ColourTableGen)
        val kit = File(ROOT, UPDATE_NAMES).readText()
        val updateFile = constant(kit, "FILE", UPDATE_NAMES)
        val updateKeys = constants(kit, "KEY_\\w+", UPDATE_NAMES)
        val applicationId = single(
            Regex("""applicationId\s*=\s*"([^"]+)""""),
            File(ROOT, APP_BUILD).readText(),
            APP_BUILD,
        )
        val properties = Properties().apply { File(ROOT, PROPERTIES).reader().use(::load) }
        fun property(name: String) = checkNotNull(properties.getProperty(name)) {
            "$PROPERTIES has no $name"
        }
        val typePrefix = property("doppio.typePrefix")
        val types = (1..property("doppio.fieldCount").toInt()).map { "$typePrefix$it" } +
            (1..property("doppio.specialCount").toInt()).map { "${typePrefix}special-$it" }
        val release = File(ROOT, RELEASE_MANIFEST).readText()
        val assets = constants(release, "\\w+_ASSET", RELEASE_MANIFEST)
        return mapOf(
            "application" to setOf(applicationId),
            "extension" to setOf(property("doppio.extensionId")),
            "type" to types.toSet(),
            "action" to setOf(applicationId + constant(kit, "TAP_ACTION", UPDATE_NAMES)) +
                manifestActions(applicationId),
            "asset" to assets,
            "file" to setOf(SettingsCodec.FILE, SettingsCodec.RUNTIME_FILE, updateFile),
            "key" to codec.keys.toSet() + updateKeys.map { "$updateFile/$it" },
            "enum" to codec.enumTexts.flatMap { (enum, texts) -> texts.map { "$enum.$it" } }
                .toSet(),
            "value" to constantsOf(ValueIds),
            "group" to GroupTableGen.groups.map { it.id.value }.toSet(),
            "category" to GroupTableGen.blendCategories.map { it.id.value }.toSet(),
            "colour" to constantsOf(ColourIds),
            "preset" to constantsOf(PresetIds),
            "lang" to constantsOf(LangIds),
            "picture" to constantsOf(PictureIds),
            "tap" to TapIds.OFFERED.map { it.value }.toSet(),
            "special" to SpecialIds.OFFERED.map { it.value }.toSet(),
        )
    }

    /** The actions the app's manifest names under the application id, for [applicationId]. */
    private fun manifestActions(applicationId: String): Set<String> =
        Regex("""android:name="\$\{applicationId\}(\.\w+)"""")
            .findAll(File(ROOT, APP_MANIFEST).readText())
            .map { applicationId + it.groupValues[1] }
            .toSet()

    private fun assertNoProblem(problems: List<String>, what: String = "ids.lock is not as asked") {
        if (problems.isNotEmpty()) fail("$what:\n" + problems.joinToString("\n") { "  $it" })
    }

    private companion object {
        const val HEADER = "# ids.lock: add-only. One entry per line: <family> <id>"
        const val APP_BUILD = "app/build.gradle.kts"
        const val APP_MANIFEST = "app/src/main/AndroidManifest.xml"
        const val PROPERTIES = "gradle.properties"
        const val UPDATE_NAMES =
            "karoo-doppio-kit/src/main/kotlin/com/alex/karoo/doppio/kit/UpdateNames.kt"
        const val RELEASE_MANIFEST =
            "build-logic/src/main/kotlin/com/alex/karoo/doppio/buildlogic/ReleaseManifest.kt"

        val FAMILIES = setOf(
            "action", "application", "asset", "category", "colour", "enum", "extension", "file",
            "group", "key", "lang", "picture", "preset", "special", "tap", "type", "value",
        )

        /** The repository root: the test runs in the module's folder. */
        val ROOT: File = checkNotNull(File("").absoluteFile.parentFile).also { root ->
            check(root.resolve("settings.gradle.kts").isFile) {
                "FrozenIdsTest runs in a module folder of the repository, not in $root"
            }
        }

        val LOCK = File(ROOT, "ids.lock")

        /**
         * The ids of a constants object of the tables. Each id is a value class over a `String`, so
         * its backing field is a static `String` field of the object.
         */
        fun constantsOf(holder: Any): Set<String> = holder.javaClass.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { field ->
                field.isAccessible = true
                field.get(null) as String
            }
            .toSet()
            .also { check(it.isNotEmpty()) { "${holder.javaClass.simpleName} holds no id" } }

        /** The text of the one `const val [name] = "…"` of a source file. */
        fun constant(source: String, name: String, path: String): String =
            single(Regex("""const val $name = "([^"]+)""""), source, path)

        /** The texts of every `const val` whose name matches [name]. */
        fun constants(source: String, name: String, path: String): Set<String> =
            Regex("""const val $name = "([^"]+)"""").findAll(source).map { it.groupValues[1] }
                .toSet()
                .also { check(it.isNotEmpty()) { "$path has no const val $name" } }

        fun single(regex: Regex, source: String, path: String): String {
            val found = regex.findAll(source).map { it.groupValues[1] }.toList()
            check(found.size == 1) { "$path: ${found.size} matches of $regex, not 1" }
            return found.single()
        }
    }
}
