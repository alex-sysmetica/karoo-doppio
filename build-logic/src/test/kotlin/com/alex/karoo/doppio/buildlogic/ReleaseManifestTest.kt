package com.alex.karoo.doppio.buildlogic

import groovy.json.JsonSlurper
import java.awt.image.BufferedImage
import java.io.File
import java.util.Properties
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReleaseManifestTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val repo = "https://github.com/example/karoo-doppio"

    private fun manifest(
        label: String = "Example: Two Things",
        appName: String = "Example",
        repoUrl: String = repo,
        developer: String = "Someone",
        description: String = "One line.",
        releaseNotes: String = "Notes.",
    ) = UpdateManifest.of(
        label = label,
        appName = appName,
        applicationId = "com.example.app",
        versionName = "1.2.3",
        versionCode = 7,
        repoUrl = repoUrl,
        developer = developer,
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
    fun writesEveryFieldOfTheSdkSchema() {
        val schema = sdkSchema()
        val fields = decode(manifest().toJson())
        assertEquals(schema.keys, fields.keys)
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
        val order = sdkSchema().keys.toList()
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
        assertEquals("Someone", fields["developer"])
    }

    @Test
    fun linksThePicturesOnMainInTheirOrder() {
        val base = "https://raw.githubusercontent.com/example/karoo-doppio/main/docs/store/"
        val urls = decode(manifest().toJson())["screenshotUrls"]
        val names = listOf(
            "two-shots", "ready-pairs", "auto-switch", "trio", "heart-rate-and-power", "styles",
            "colours", "own-style", "day-and-night", "setup", "languages",
        )
        assertEquals(names.map { "$base$it.png" }, urls)
    }

    @Test
    fun theRepositoryHoldsEveryPictureAndNoOther() {
        val store = File("..").resolve(UpdateManifest.PICTURE_FOLDER)
        assertEquals(emptyList<String>(), ReleaseManifest.pictureProblems(store))
    }

    private fun picture(name: String, width: Int = 480, height: Int = 800, format: String = "png") {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        assertTrue(ImageIO.write(image, format, folder.root.resolve(name)))
    }

    @Test
    fun refusesAPictureThatIsMissingOrWrongOrNotNamed() {
        fun problems() = ReleaseManifest.pictureProblems(folder.root)
        fun wrong(what: String) =
            listOf("docs/store/setup.png is $what: the page takes 480 x 800 PNGs.")
        assertEquals(UpdateManifest.PICTURES.size, problems().size)
        UpdateManifest.PICTURES.forEach { picture(it) }
        folder.root.resolve(".DS_Store").writeText("")
        assertEquals(emptyList<String>(), problems())

        picture("setup.png", width = 800, height = 480)
        assertEquals(wrong("800 x 480"), problems())
        picture("setup.png", format = "jpg")
        assertEquals(wrong("no PNG"), problems())
        folder.root.resolve("setup.png").writeText("")
        assertEquals(wrong("no PNG"), problems())

        picture("setup.png")
        picture("stray.png")
        assertEquals(listOf("docs/store/stray.png is not in the manifest."), problems())
    }

    /** The page's own text and name, read as Gradle reads them. */
    @Test
    fun thePageTextKeepsItsLines() {
        val properties = Properties()
        File("../gradle.properties").inputStream().use(properties::load)
        val description = properties.getProperty("doppio.description")
        val fields = decode(
            manifest(
                developer = properties.getProperty("doppio.developer"),
                description = description,
            ).toJson(),
        )
        assertEquals(description, fields["description"])
        val lines = description.lines()
        assertEquals("lines with a space at an end", lines.map { it.trim() }, lines)
        assertTrue("Karoo 3 only: a line of its own, high up", "Karoo 3 only." in lines.take(6))
        assertTrue("the page fits 16 lines", lines.size <= 16)
        val items = lines.filter { it.startsWith("\u2022 ") }
        assertTrue("the list is there", items.isNotEmpty())
        assertEquals("items over one line", emptyList<String>(), items.filter { it.length > 36 })
        val counts = description.replace("Karoo 3", "").filter(Char::isDigit)
        assertEquals("the text counts something", "", counts)
    }

    /** The name in the library, read as Gradle reads it, beside the one on the Karoo. */
    @Test
    fun theNameInTheLibraryIsTheOneOfTheBuildAndPassesItsRules() {
        val properties = Properties()
        File("../gradle.properties").inputStream().use(properties::load)
        val name = properties.getProperty("doppio.storeName")
        val strings = File("../app").resolve(ReleaseManifest.HOST_STRINGS).readText()
        val fields = decode(
            manifest(label = name, appName = ReleaseManifest.hostAppName(strings)).toJson(),
        )
        assertEquals(name, fields["label"])
    }

    @Test
    fun takesTheAppNameAloneOrWithAFewWordsMore() {
        listOf("Example", "Example: Two Things").forEach { label ->
            assertEquals(label, decode(manifest(label = label).toJson())["label"])
        }
    }

    @Test
    fun takesANameOfOneLineAndRefusesALongerOne() {
        val longest = "Example: ".padEnd(UpdateManifest.NAME_LIMIT, 'x')
        assertEquals(longest, decode(manifest(label = longest).toJson())["label"])
        assertThrows(IllegalArgumentException::class.java) { manifest(label = longest + "x") }
    }

    @Test
    fun refusesANameInTheLibraryThatIsNotTheAppName() {
        listOf("", " ", "Other", "Examples", "Example:", "Things: Example", "Example ").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { manifest(label = it) }
        }
        assertThrows(IllegalArgumentException::class.java) { manifest(label = "", appName = "") }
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
        listOf(
            "$repo ",
            "$repo/",
            "http://example.com/karoo-doppio",
            "https://example.com/karoo-doppio",
            "",
        ).forEach { url ->
            assertThrows(url, IllegalArgumentException::class.java) { manifest(repoUrl = url) }
        }
    }

    @Test
    fun refusesAnEmptyDescription() {
        assertThrows(IllegalArgumentException::class.java) { manifest(description = " ") }
    }

    @Test
    fun refusesADescriptionThatLeavesAGap() {
        listOf("One line.\n", "\nOne line.", " One line.").forEach { text ->
            assertThrows(text, IllegalArgumentException::class.java) {
                manifest(description = text)
            }
        }
    }

    @Test
    fun refusesAnEmptyDeveloper() {
        assertThrows(IllegalArgumentException::class.java) { manifest(developer = " ") }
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

    private fun apkRefusals(
        releaseKey: Boolean = true,
        certificate: String? = "5aca",
        tagged: Boolean = false,
        uncommitted: List<String>? = emptyList(),
        commitAtStart: String? = "1a2b3c4",
        commit: String? = commitAtStart,
        overridden: List<String> = emptyList(),
        apkVerified: Boolean = true,
    ) = ReleaseManifest.apkRefusals(
        releaseKey, certificate, "5aca", "1.1.0", tagged,
        uncommitted, commitAtStart, commit, overridden, apkVerified,
    )

    @Test
    fun takesAnApkWithTheReleaseKeyFromACleanCheckout() {
        assertEquals(emptyList<String>(), apkRefusals())
    }

    @Test
    fun refusesAnApkWithADebugKey() {
        val refusal = apkRefusals(releaseKey = false).single()
        assertTrue(refusal, "keystore.properties" in refusal && "debug key" in refusal)
        assertTrue("says what to do without the key: $refusal", "assembleRelease" in refusal)
    }

    @Test
    fun refusesAnApkWithAnotherKeyThanTheReleases() {
        val refusal = apkRefusals(certificate = "0bad").single()
        assertTrue(refusal, "0bad" in refusal && "5aca" in refusal)
        assertEquals("one reason is enough", 1, apkRefusals(false, certificate = null).size)
    }

    @Test
    fun refusesAVersionNameThatIsOut() {
        val refusal = apkRefusals(tagged = true).single()
        assertTrue(refusal, "v1.1.0 is out" in refusal && "doppio.versionName" in refusal)
    }

    @Test
    fun refusesAnApkFromFilesThatAreInNoCommit() {
        val refusal = apkRefusals(uncommitted = listOf(" M app/Old.kt", "?? app/New.kt")).single()
        assertTrue(refusal, "in no commit" in refusal)
        assertTrue(refusal, refusal.endsWith("(2):\n   M app/Old.kt\n  ?? app/New.kt"))
        val many = apkRefusals(uncommitted = List(57) { "?? $it.kt" }).single()
        assertTrue(many, many.endsWith("\n  ?? 9.kt\n  and 47 more"))
    }

    @Test
    fun refusesAnApkWhoseCommitIsNotKnown() {
        val refusal = apkRefusals(uncommitted = null, commitAtStart = null).single()
        assertTrue(refusal, "git does not say" in refusal)
    }

    /** A pull or a commit during the run leaves nothing uncommitted behind. */
    @Test
    fun refusesAnApkWhenTheCommitChangedDuringTheRun() {
        val refusal = apkRefusals(commitAtStart = "1a2b3c4", commit = "5d6e7f8").single()
        assertTrue(refusal, "1a2b3c4" in refusal && "5d6e7f8" in refusal)
        assertTrue(refusal, "no commit" in apkRefusals(commit = null).single())
    }

    @Test
    fun refusesAnotherPropertyThanTheFileHasAndAnApkNobodyChecked() {
        val refusal = apkRefusals(overridden = listOf("doppio.homeFps", "doppio.versionCode"))
        assertTrue("doppio.homeFps, doppio.versionCode" in refusal.single())
        assertTrue("verifyApk" in apkRefusals(apkVerified = false).single())
    }

    @Test
    fun knowsThePropertiesThatAreNotOfTheFile() {
        val file = mapOf("doppio.versionCode" to "217", "doppio.versionName" to "1.1.1")
        assertEquals(emptyList<String>(), ReleaseManifest.overridden(file, file))
        val inUse = file + mapOf("doppio.versionCode" to "300", "doppio.homeFps" to "30")
        assertEquals(
            listOf("doppio.homeFps", "doppio.versionCode"),
            ReleaseManifest.overridden(inUse, file),
        )
    }

    @Test
    fun namesEveryReasonAtOnce() {
        val refusals = apkRefusals(
            releaseKey = false,
            tagged = true,
            uncommitted = listOf("?? a"),
            commitAtStart = "1a2b3c4",
            commit = "5d6e7f8",
            overridden = listOf("doppio.homeFps"),
            apkVerified = false,
        )
        assertEquals(6, refusals.size)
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
