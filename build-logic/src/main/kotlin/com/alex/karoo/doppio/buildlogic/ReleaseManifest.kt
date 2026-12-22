package com.alex.karoo.doppio.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import org.xml.sax.InputSource

/**
 * What a GitHub release says about itself, as JSON: one of the release's assets, so its newest
 * copy has a fixed address, the one in the app's manifest. Its fields are the ones of the SDK's
 * `KarooAppManifest`, in that order. The Karoo's page of the app, which a rider reads before
 * installing it, is drawn from them.
 */
data class UpdateManifest(
    val label: String,
    val packageName: String,
    val latestApkUrl: String,
    val latestVersion: String,
    val latestVersionCode: Int,
    val iconUrl: String,
    val developer: String,
    val description: String,
    val releaseNotes: String,
    val screenshotUrls: List<String>,
    val tags: List<String>,
) {
    /**
     * The manifest as JSON: two-space indents, a final newline, ASCII only. Every other character
     * is written as a `\u` escape, so the file reads the same whatever charset a client assumes.
     */
    fun toJson(): String = listOf(
        "label" to jsonString(label),
        "packageName" to jsonString(packageName),
        "latestApkUrl" to jsonString(latestApkUrl),
        "latestVersion" to jsonString(latestVersion),
        "latestVersionCode" to latestVersionCode.toString(),
        "iconUrl" to jsonString(iconUrl),
        "developer" to jsonString(developer),
        "description" to jsonString(description),
        "releaseNotes" to jsonString(releaseNotes),
        "screenshotUrls" to screenshotUrls.joinToString(",\n    ", "[\n    ", "\n  ]") {
            jsonString(it)
        },
        "tags" to tags.joinToString(", ", "[", "]") { jsonString(it) },
    ).joinToString(",\n", "{\n", "\n}\n") { (name, value) -> "  ${jsonString(name)}: $value" }

    companion object {
        /** The release assets: the manifest itself and the two it points at. */
        const val MANIFEST_ASSET = "manifest.json"
        const val APK_ASSET = "doppio.apk"
        const val ICON_ASSET = "doppio-icon.png"

        /** One of the SDK's four tags. */
        val TAGS = listOf("performance")

        /** The folder of the page's pictures, in the repository. */
        const val PICTURE_FOLDER = "docs/store"

        /**
         * The page's pictures, in the order a rider swipes through them. They are no release
         * assets: the manifest links them on `main`, so a picture can be replaced without a
         * release. For the same reason a file here is never renamed or removed while a published
         * manifest names it, and its name says nothing that can change, such as a count.
         */
        val PICTURES = listOf(
            "two-shots.png",
            "ready-pairs.png",
            "styles.png",
            "colours.png",
            "day-and-night.png",
            "setup.png",
        )

        /** Where [PICTURES] are read from: the files as they are on `main` now. */
        fun pictureBase(repoUrl: String): String {
            val repository = repoUrl.removePrefix(GITHUB)
            require(repository != repoUrl) { "doppio.repoUrl does not start with $GITHUB" }
            return "https://raw.githubusercontent.com/$repository/main/$PICTURE_FOLDER/"
        }

        private const val GITHUB = "https://github.com/"

        /** Where the release assets are downloaded from: always the newest normal release. */
        fun downloadBase(repoUrl: String): String {
            require(repoUrl.startsWith("https://")) { "doppio.repoUrl is not an https address" }
            require(repoUrl.none(Char::isWhitespace)) { "doppio.repoUrl holds white space" }
            require(!repoUrl.endsWith("/")) { "doppio.repoUrl ends with a slash" }
            return "$repoUrl/releases/latest/download/"
        }

        /** The manifest of one release, from the build's own values. */
        fun of(
            label: String,
            applicationId: String,
            versionName: String,
            versionCode: Int,
            repoUrl: String,
            developer: String,
            description: String,
            releaseNotes: String,
        ): UpdateManifest {
            require(label.isNotBlank()) { "the app name is empty" }
            require(applicationId.isNotBlank() && applicationId.none(Char::isWhitespace)) {
                "the application id \"$applicationId\" is not a package name"
            }
            require(versionName.isNotBlank()) { "doppio.versionName is empty" }
            require(versionCode >= 1) { "doppio.versionCode is $versionCode" }
            require(developer.isNotBlank()) { "doppio.developer is empty" }
            require(description.isNotBlank()) { "doppio.description is empty" }
            // The page draws every line break: one at an end would leave a gap.
            require(description == description.trim()) {
                "doppio.description starts or ends with white space"
            }
            val base = downloadBase(repoUrl)
            return UpdateManifest(
                label = label,
                packageName = applicationId,
                latestApkUrl = base + APK_ASSET,
                latestVersion = versionName,
                latestVersionCode = versionCode,
                iconUrl = base + ICON_ASSET,
                developer = developer,
                description = description,
                releaseNotes = releaseNotes,
                screenshotUrls = PICTURES.map { pictureBase(repoUrl) + it },
                tags = TAGS,
            )
        }
    }
}

/**
 * `releaseManifest`: writes `app/build.nosync/manifest.json`, the update manifest of a release.
 *
 *     ./gradlew :app:releaseManifest -PpublishedCode=<n> -PreleaseNotes="..."
 *
 * `publishedCode` is the `latestVersionCode` of the manifest published now, 0 before the first
 * release. Without `releaseNotes` the notes are written empty, with a warning in the log.
 * The task refuses to run unless `doppio.versionCode` is above it, and refuses a build
 * made with `-PmanifestUrl`, a page picture that is missing, is no PNG of the Karoo's size or
 * is not in the manifest, and a value no manifest can hold. It depends on [JVM_TEST_TASKS], the
 * debug JVM test task of every module, and being in the task graph turns the strict switches on
 * for them (see [DoppioRootPlugin]): a release cannot be made while a generated file is a stub,
 * a text ships in English only or a unit is only reported. The probe and release test tasks are
 * not run.
 */
abstract class ReleaseManifest : DefaultTask() {
    /** `doppio.versionCode`: the APK reads the same property, so the codes are equal. */
    @get:Input
    abstract val versionCode: Property<Int>

    @get:Input
    abstract val versionName: Property<String>

    /** The application id of the release variant. */
    @get:Input
    abstract val applicationId: Property<String>

    @get:Input
    abstract val repoUrl: Property<String>

    /** `doppio.developer`: who the app page says made it. */
    @get:Input
    abstract val developer: Property<String>

    /** `doppio.description`: the app page's text. */
    @get:Input
    abstract val appDescription: Property<String>

    /** The folder of the app page's pictures ([UpdateManifest.PICTURE_FOLDER]). */
    @get:Internal
    abstract val pictures: DirectoryProperty

    /** `strings_host.xml`, the one home of the app name (`host_app_name`). */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val hostStrings: RegularFileProperty

    @get:Input
    @get:Optional
    abstract val publishedCode: Property<String>

    @get:Input
    abstract val releaseNotes: Property<String>

    /** True when the build was made with `-PmanifestUrl`. */
    @get:Input
    abstract val manifestUrlSet: Property<Boolean>

    /** The JVM test tasks left out of this run, with `-x`. Set once the task graph is known. */
    @get:Internal
    abstract val testsLeftOut: ListProperty<String>

    @get:OutputFile
    abstract val manifestFile: RegularFileProperty

    init {
        outputs.upToDateWhen { false }
    }

    /** The guards: fails with the reasons to refuse this release, or does nothing. */
    fun checkRelease() {
        val reasons = refusals(versionCode.get(), publishedCode.orNull, manifestUrlSet.get()) +
            pictureProblems(pictures.get().asFile)
        if (reasons.isNotEmpty()) throw GradleException(reasons.joinToString("\n"))
        // Throws on a value no manifest can hold, such as an empty developer.
        manifest()
    }

    private fun manifest() = UpdateManifest.of(
        label = hostAppName(hostStrings.get().asFile.readText()),
        applicationId = applicationId.get(),
        versionName = versionName.get(),
        versionCode = versionCode.get(),
        repoUrl = repoUrl.get(),
        developer = developer.get(),
        description = appDescription.get(),
        releaseNotes = releaseNotes.get(),
    )

    @TaskAction
    fun write() {
        checkRelease()
        val manifest = manifest()
        val file = manifestFile.get().asFile
        file.parentFile.mkdirs()
        file.writeText(manifest.toJson(), Charsets.UTF_8)
        logger.quiet("Wrote $file (${manifest.latestVersion}, code ${manifest.latestVersionCode})")
        if (manifest.releaseNotes.isBlank()) {
            logger.warn("The release notes are empty: pass them with -PreleaseNotes=\"...\".")
        }
        val leftOut = testsLeftOut.getOrElse(emptyList())
        if (leftOut.isNotEmpty()) {
            logger.warn(
                "Written without these test tasks (-x): ${leftOut.joinToString()}. " +
                    "Never publish this manifest.",
            )
        }
    }

    companion object {
        /** The file of `:app` that holds the names the Karoo host reads. */
        const val HOST_STRINGS = "src/main/res/values/strings_host.xml"
        const val APP_NAME_RESOURCE = "host_app_name"

        /**
         * The reasons to refuse a release: no `publishedCode`, a version code that did not rise
         * above it, or an APK that asks a trial address for updates.
         */
        fun refusals(
            versionCode: Int,
            publishedCode: String?,
            manifestUrlSet: Boolean,
        ): List<String> = buildList {
            val published = publishedCode?.toIntOrNull()
            when {
                publishedCode == null -> add(
                    "releaseManifest needs -PpublishedCode=<n>: the latestVersionCode of the " +
                        "manifest published now, 0 before the first release.",
                )
                published == null || published < 0 -> add(
                    "-PpublishedCode=$publishedCode is not a version code (a whole number, " +
                        "0 or more).",
                )
                versionCode <= published -> add(
                    "doppio.versionCode $versionCode is not above the published code " +
                        "$published: raise it in gradle.properties.",
                )
            }
            if (manifestUrlSet) {
                add(
                    "-PmanifestUrl is set: riders with this APK would never hear of the next " +
                        "release. Run releaseManifest without it.",
                )
            }
        }

        /** The Karoo's own screen: what a page picture measures, in pixels. */
        const val PICTURE_WIDTH = 480
        const val PICTURE_HEIGHT = 800

        /**
         * What is wrong with the page's pictures in [folder]: one of [UpdateManifest.PICTURES]
         * that is missing or no PNG of the Karoo's size, or a file the manifest does not name.
         */
        fun pictureProblems(folder: File): List<String> = buildList {
            UpdateManifest.PICTURES.forEach { name ->
                val file = folder.resolve(name)
                val path = "${UpdateManifest.PICTURE_FOLDER}/$name"
                if (!file.isFile) {
                    add("$path is missing: the update manifest links it.")
                } else {
                    val size = pngSize(file)
                    if (size != PICTURE_WIDTH to PICTURE_HEIGHT) {
                        val found = size?.let { (width, height) -> "$width x $height" } ?: "no PNG"
                        val wanted = "$PICTURE_WIDTH x $PICTURE_HEIGHT"
                        add("$path is $found: the page takes $wanted PNGs.")
                    }
                }
            }
            folder.list().orEmpty().filter { it !in UpdateManifest.PICTURES && it[0] != '.' }
                .sorted()
                .forEach { add("${UpdateManifest.PICTURE_FOLDER}/$it is not in the manifest.") }
        }

        /** The width and height a PNG file states in its first chunk, or null for no PNG. */
        private fun pngSize(file: File): Pair<Int, Int>? = try {
            DataInputStream(file.inputStream()).use { png ->
                if (png.readLong() != PNG_SIGNATURE) return null
                png.readInt() // The length of the first chunk.
                if (png.readInt() != PNG_IHDR) return null
                png.readInt() to png.readInt()
            }
        } catch (e: EOFException) {
            null
        }

        private const val PNG_SIGNATURE = -0x76afb1b8f2f5e5f6L // 89 50 4E 47 0D 0A 1A 0A
        private const val PNG_IHDR = 0x49484452

        /**
         * The text of `host_app_name` in a string resource file. Only plain text passes: an
         * Android escape, a quote, a reference or markup inside the string is refused, so the
         * label is exactly what the Karoo shows. Runs of white space become one space, as Android
         * reads them.
         */
        fun hostAppName(xml: String): String {
            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                isXIncludeAware = false
                isExpandEntityReferences = false
            }
            val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val nodes = document.getElementsByTagName("string")
            val matches = (0 until nodes.length)
                .map { nodes.item(it) as Element }
                .filter { it.getAttribute("name") == APP_NAME_RESOURCE }
            require(matches.isNotEmpty()) { "strings_host.xml has no $APP_NAME_RESOURCE" }
            require(matches.size == 1) { "strings_host.xml has $APP_NAME_RESOURCE twice" }
            val element = matches.single()
            require(element.getElementsByTagName("*").length == 0) {
                "$APP_NAME_RESOURCE holds markup: the manifest label needs plain text"
            }
            val text = element.textContent.trim().replace(Regex("\\s+"), " ")
            require(text.isNotEmpty()) { "$APP_NAME_RESOURCE is empty" }
            require(text.none { it == '\\' || it == '"' } && text[0] != '@' && text[0] != '?') {
                "$APP_NAME_RESOURCE \"$text\" is not plain text: the manifest label takes it as is"
            }
            return text
        }
    }
}

/** A JSON string literal; [UpdateManifest.toJson] keeps the file ASCII only. */
private fun jsonString(text: String): String = buildString {
    append('"')
    for (c in text) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            in ' '..'~' -> append(c)
            else -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
        }
    }
    append('"')
}

fun registerReleaseManifest(project: Project) {
    val providers = project.providers
    val hostStringsFile = project.layout.projectDirectory.file(ReleaseManifest.HOST_STRINGS)
    fun prop(name: String): Provider<String> = providers.gradleProperty(name).orElse(
        providers.provider<String> { throw GradleException("gradle.properties has no $name") },
    )
    val task = project.tasks.register(RELEASE_MANIFEST_TASK, ReleaseManifest::class.java) {
        group = "release"
        description = "Writes app/build.nosync/manifest.json, the update manifest of a release. " +
            "Needs -PpublishedCode=<n>. Pass -PreleaseNotes=\"...\" too: without it the notes " +
            "are written empty, with a warning."
        // Keep: being in the graph turns the strict switches on for these tasks.
        dependsOn(JVM_TEST_TASKS)
        versionCode.set(
            prop("doppio.versionCode").map {
                it.toIntOrNull() ?: throw GradleException("doppio.versionCode is not a number: $it")
            },
        )
        versionName.set(prop("doppio.versionName"))
        repoUrl.set(prop("doppio.repoUrl"))
        developer.set(prop("doppio.developer"))
        appDescription.set(prop("doppio.description"))
        pictures.set(project.rootProject.layout.projectDirectory.dir(UpdateManifest.PICTURE_FOLDER))
        hostStrings.set(hostStringsFile)
        publishedCode.set(providers.gradleProperty("publishedCode"))
        releaseNotes.set(providers.gradleProperty("releaseNotes").orElse(""))
        manifestUrlSet.set(providers.gradleProperty("manifestUrl").map { true }.orElse(false))
        manifestFile.set(project.layout.buildDirectory.file(UpdateManifest.MANIFEST_ASSET))
    }
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        task.configure { applicationId.set(variant.applicationId) }
    }
    // The guards run as soon as the task graph is known, before the test tasks spend their time.
    project.gradle.taskGraph.whenReady {
        allTasks.filterIsInstance<ReleaseManifest>().forEach { release ->
            release.checkRelease()
            release.testsLeftOut.set(JVM_TEST_TASKS.filterNot { hasTask(it) })
        }
    }
}
