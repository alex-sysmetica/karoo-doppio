package com.alex.karoo.doppio.buildlogic

import groovy.json.JsonSlurper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseManifestTest {
    private val repo = "https://github.com/example/karoo-doppio"

    private fun manifest(
        label: String = "Example",
        repoUrl: String = repo,
        description: String = "One line.",
        releaseNotes: String = "Notes.",
    ) = UpdateManifest.of(
        label = label,
        applicationId = "com.example.app",
        versionName = "1.2.3",
        versionCode = 7,
        repoUrl = repoUrl,
        description = description,
        releaseNotes = releaseNotes,
    )

    @Suppress("UNCHECKED_CAST")
    private fun decode(json: String) = JsonSlurper().parseText(json) as Map<String, Any?>

    /** The fields of the SDK's KarooAppManifest, read from the vendored source: name to type. */
    private fun sdkSchema(): Map<String, String> {
        val source = File("../karoo-ext/src/main/kotlin/io/hammerhead/karooext/models")
            .resolve("KarooAppManifest.kt")
        assertTrue("the vendored SDK is missing: $source", source.isFile)
        return Regex("""^\s*val (\w+): ([\w<>]+)\??""", RegexOption.MULTILINE)
            .findAll(source.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test
    fun writesEveryFieldOfTheSdkSchemaButDeveloperAndScreenshots() {
        val schema = sdkSchema()
        val fields = decode(manifest().toJson())
        assertEquals(schema.keys - setOf("developer", "screenshotUrls"), fields.keys)
        fields.forEach { (name, value) ->
            val type = when (value) {
                is String -> "String"
                is Int -> "Int"
                is List<*> -> if (value.all { it is String }) "List<String>" else "List"
                else -> value?.javaClass?.name
            }
            assertEquals("the type of $name", schema[name], type)
        }
    }

    @Test
    fun writesTheFieldsInTheSdkOrder() {
        val order = sdkSchema().keys.filter { it != "developer" && it != "screenshotUrls" }
        val written = Regex("""^ {2}"(\w+)":""", RegexOption.MULTILINE)
            .findAll(manifest().toJson()).map { it.groupValues[1] }.toList()
        assertEquals(order, written)
    }

    @Test
    fun pointsAtTheAssetsOfTheNewestRelease() {
        val fields = decode(manifest().toJson())
        assertEquals("$repo/releases/latest/download/doppio.apk", fields["latestApkUrl"])
        assertEquals("$repo/releases/latest/download/doppio-icon.png", fields["iconUrl"])
        assertEquals(listOf("performance"), fields["tags"])
        assertEquals("com.example.app", fields["packageName"])
        assertEquals("1.2.3", fields["latestVersion"])
        assertEquals(7, fields["latestVersionCode"])
    }

    @Test
    fun keepsTheFileAsciiAndEveryTextExact() {
        val notes = "Line \"one\"\n• two\\three\ttab é 🚴"
        val json = manifest(description = "Café — one", releaseNotes = notes).toJson()
        assertTrue(json.all { it.code in 0x20..0x7e || it == '\n' })
        assertTrue(json.endsWith("}\n"))
        val fields = decode(json)
        assertEquals(notes, fields["releaseNotes"])
        assertEquals("Café — one", fields["description"])
    }

    @Test
    fun refusesARepositoryAddressThatBreaksTheLinks() {
        listOf("$repo ", "$repo/", "http://example.com/karoo-doppio", "").forEach { url ->
            assertThrows(url, IllegalArgumentException::class.java) { manifest(repoUrl = url) }
        }
    }

    @Test
    fun refusesAnEmptyDescription() {
        assertThrows(IllegalArgumentException::class.java) { manifest(description = " ") }
    }

    @Test
    fun refusesAMissingPublishedCode() {
        val refusals = ReleaseManifest.refusals(2, null, manifestUrlSet = false)
        assertEquals(1, refusals.size)
        assertTrue(refusals.single().contains("-PpublishedCode"))
    }

    @Test
    fun refusesACodeThatDidNotRise() {
        assertEquals(1, ReleaseManifest.refusals(2, "2", manifestUrlSet = false).size)
        assertEquals(1, ReleaseManifest.refusals(2, "3", manifestUrlSet = false).size)
        assertEquals(emptyList<String>(), ReleaseManifest.refusals(2, "1", manifestUrlSet = false))
        assertEquals(emptyList<String>(), ReleaseManifest.refusals(1, "0", manifestUrlSet = false))
    }

    @Test
    fun refusesAPublishedCodeThatIsNotAVersionCode() {
        listOf("", "one", "-1", "1.5").forEach { code ->
            assertEquals(code, 1, ReleaseManifest.refusals(2, code, manifestUrlSet = false).size)
        }
    }

    @Test
    fun refusesABuildWithAnotherManifestUrl() {
        val refusals = ReleaseManifest.refusals(2, "1", manifestUrlSet = true)
        assertEquals(1, refusals.size)
        assertTrue(refusals.single().contains("-PmanifestUrl"))
    }

    private fun strings(body: String) = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
        "<resources>\n" +
        "  <string name=\"host_extension_name\">Other</string>\n" +
        "  $body\n" +
        "</resources>\n"

    @Test
    fun readsTheAppNameFromTheHostStrings() {
        val xml = strings("<string name=\"host_app_name\">Example</string>")
        assertEquals("Example", ReleaseManifest.hostAppName(xml))
    }

    @Test
    fun readsWhiteSpaceAsAndroidDoes() {
        val xml = strings("<string name=\"host_app_name\">\n  Two\n  words </string>")
        assertEquals("Two words", ReleaseManifest.hostAppName(xml))
    }

    @Test
    fun refusesAnAppNameThatIsNotPlainText() {
        listOf(
            "",
            "<string name=\"host_app_name\"> </string>",
            "<string name=\"host_app_name\">It\\'s</string>",
            "<string name=\"host_app_name\">\"Quoted\"</string>",
            "<string name=\"host_app_name\">@string/other</string>",
            "<string name=\"host_app_name\">A <b>bold</b> name</string>",
            "<string name=\"host_app_name\">A</string><string name=\"host_app_name\">B</string>",
        ).forEach { body ->
            assertThrows(body, IllegalArgumentException::class.java) {
                ReleaseManifest.hostAppName(strings(body))
            }
        }
    }
}
