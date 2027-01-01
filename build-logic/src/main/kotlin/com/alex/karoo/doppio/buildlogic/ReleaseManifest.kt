package com.alex.karoo.doppio.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuiltArtifactsLoader
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.StringReader
import java.util.Properties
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
import org.gradle.api.tasks.InputFiles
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
            "auto-switch.png",
            "trio.png",
            "heart-rate-and-power.png",
            "styles.png",
            "colours.png",
            "own-style.png",
            "day-and-night.png",
            "setup.png",
            "languages.png",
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

        /** The longest name that takes one line of the extension library's list, by its font. */
        const val NAME_LIMIT = 24

        /**
         * The manifest of one release, from the build's own values. [label] is the name in the
         * Karoo's extension library. It begins with [appName], the name on the Karoo itself, so a
         * rider finds there what they picked in the library.
         */
        fun of(
            label: String,
            appName: String,
            applicationId: String,
            versionName: String,
            versionCode: Int,
            repoUrl: String,
            developer: String,
            description: String,
            releaseNotes: String,
        ): UpdateManifest {
            require(label == label.trim()) { "doppio.storeName starts or ends with white space" }
            require(appName.isNotBlank() && (label == appName || label.startsWith("$appName: "))) {
                "doppio.storeName \"$label\" is neither the app's name, \"$appName\", nor that " +
                    "name with a colon and a few words more"
            }
            require(label.length <= NAME_LIMIT) {
                "doppio.storeName \"$label\" has ${label.length} characters: over $NAME_LIMIT it " +
                    "takes more than one line of the Karoo's list"
            }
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
 * `releaseManifest`: writes two of a release's assets into `app/build.nosync/`: `manifest.json`,
 * the update manifest, and `doppio.apk`, a copy of the release APK that `verifyApk` checked. Both
 * come from one run, so they belong together.
 *
 *     ./gradlew :app:releaseManifest -PpublishedCode=<n> -PreleaseNotes="..."
 *
 * `publishedCode` is the `latestVersionCode` of the manifest published now, 0 before the first
 * release. Without `releaseNotes` the notes are written empty, with a warning in the log.
 * The task refuses to run unless `doppio.versionCode` is above it, and refuses a build
 * made with `-PmanifestUrl`, a page picture that is missing, is no PNG of the Karoo's size or
 * is not in the manifest, and a value no manifest can hold.
 *
 * It refuses an APK that is not for riders too: one signed with a debug key or with another key
 * than the releases before it, one built from files that are in no commit, one whose version name
 * is out already, a trial build and one that `verifyApk` did not check ([apkRefusals]).
 * Only this task refuses them: `assembleRelease` and `verifyApk` run in every clone, so anybody
 * can build Doppio for themselves.
 *
 * It depends on [JVM_TEST_TASKS], the debug JVM test task of every module, and being in the task
 * graph turns the strict switches on for them (see [DoppioRootPlugin]): a release cannot be made
 * while a generated file is a stub, a text ships in English only or a unit is only reported. The
 * probe and release test tasks are not run.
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

    /** `doppio.storeName`: the name in the Karoo's extension library, over the app page too. */
    @get:Input
    abstract val storeName: Property<String>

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

    /** The `doppio.` properties that are not as `gradle.properties` has them ([overridden]). */
    @get:Input
    abstract val overriddenProperties: ListProperty<String>

    /** True where the release key is ([hasReleaseKey]). */
    @get:Input
    abstract val releaseKey: Property<Boolean>

    /** The certificate of the key that signs here ([releaseCertificate]). */
    @get:Input
    @get:Optional
    abstract val certificate: Property<String>

    /** `doppio.releaseCertificate`: the one that every release has. */
    @get:Input
    abstract val wantedCertificate: Property<String>

    /** The root of the checkout, for what git says of it ([uncommittedFiles], [hasTag]). */
    @get:Internal
    abstract val checkout: DirectoryProperty

    /** The commit of the checkout before anything was built. Set as [testsLeftOut] is. */
    @get:Internal
    abstract val commitAtStart: Property<String>

    /** The release variant's APK, and what reads the folder it is in. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val releaseApks: DirectoryProperty

    @get:Internal
    abstract val loader: Property<BuiltArtifactsLoader>

    /** False when `verifyApk` is left out of this run, with `-x`. Set as [testsLeftOut] is. */
    @get:Internal
    abstract val apkVerified: Property<Boolean>

    /** The JVM test tasks left out of this run, with `-x`. Set once the task graph is known. */
    @get:Internal
    abstract val testsLeftOut: ListProperty<String>

    @get:OutputFile
    abstract val manifestFile: RegularFileProperty

    /** The copy of the release APK, under the name the manifest links. */
    @get:OutputFile
    abstract val apkFile: RegularFileProperty

    init {
        outputs.upToDateWhen { false }
    }

    /** The guards: fails with the reasons to refuse this release, or does nothing. */
    fun checkRelease() {
        val root = checkout.get().asFile
        val reasons = refusals(versionCode.get(), publishedCode.orNull, manifestUrlSet.get()) +
            apkRefusals(
                releaseKey = releaseKey.get(),
                certificate = certificate.orNull,
                wantedCertificate = wantedCertificate.get(),
                versionName = versionName.get(),
                tagged = hasTag(root, releaseTag(versionName.get())) == true,
                uncommitted = uncommittedFiles(root)
                    ?.plus(ignoredSources(root).orEmpty().map { "!! $it" }),
                commitAtStart = commitAtStart.orNull,
                commit = headCommit(root),
                overridden = overriddenProperties.get(),
                apkVerified = apkVerified.get(),
            ) +
            pictureProblems(pictures.get().asFile)
        if (reasons.isNotEmpty()) throw GradleException(reasons.joinToString("\n"))
        // Throws on a value no manifest can hold, such as an empty developer.
        manifest()
    }

    private fun manifest() = UpdateManifest.of(
        label = storeName.get(),
        appName = hostAppName(hostStrings.get().asFile.readText()),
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
        // Again: the tests took their time, and a file or the commit may have changed under them.
        checkRelease()
        val manifest = manifest()
        val apk = builtApks(loader.get(), releaseApks.get()).singleOrNull()
            ?: throw GradleException("more than one APK in ${releaseApks.get().asFile}")
        apk.copyTo(apkFile.get().asFile, overwrite = true)
        logger.quiet("Wrote ${apkFile.get().asFile}")
        val file = manifestFile.get().asFile
        file.parentFile.mkdirs()
        file.writeText(manifest.toJson(), Charsets.UTF_8)
        logger.quiet("Wrote $file (${manifest.latestVersion}, code ${manifest.latestVersionCode})")
        if (manifest.releaseNotes.isBlank()) {
            logger.warn("The release notes are empty: pass them with -PreleaseNotes=\"...\".")
        }
        logger.quiet(
            "A release needs a third asset, ${UpdateManifest.ICON_ASSET}: take the one of the " +
                "release before, or the Karoo shows no icon.",
        )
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

        /**
         * The reasons to refuse the APK of this build: no [releaseKey], a [certificate] that is not
         * the [wantedCertificate], a [versionName] that is [tagged] already, files that are in no
         * commit ([uncommittedFiles], `null` where git cannot say), a [commit] that is not the
         * [commitAtStart], [overridden] properties, or no `verifyApk` in the run.
         */
        fun apkRefusals(
            releaseKey: Boolean,
            certificate: String?,
            wantedCertificate: String,
            versionName: String,
            tagged: Boolean,
            uncommitted: List<String>?,
            commitAtStart: String?,
            commit: String?,
            overridden: List<String>,
            apkVerified: Boolean,
        ): List<String> = buildList {
            if (!releaseKey) {
                add(
                    "There is no $KEY_FILE, so the APK has this machine's debug key: a rider " +
                        "could never install the next release over it. Make the release where " +
                        "the release key is. To build Doppio for yourself, run assembleRelease.",
                )
            }
            if (releaseKey && certificate != wantedCertificate) {
                add(
                    "The key of $KEY_FILE is not the one of the releases: its certificate is " +
                        "$certificate, doppio.releaseCertificate is $wantedCertificate. No rider " +
                        "could install this APK over the Doppio they have.",
                )
            }
            if (tagged) {
                add(
                    "${releaseTag(versionName)} is out already: raise doppio.versionName in " +
                        "gradle.properties, and write its release note.",
                )
            }
            if (uncommitted == null) {
                add("git does not say which commit this is: make the release from a checkout.")
            } else if (uncommitted.isNotEmpty()) {
                val more = uncommitted.size - NAMED_FILES
                add(
                    "The APK would hold code that is in no commit. Commit these files or take " +
                        "them out of the checkout (${uncommitted.size}):\n" +
                        uncommitted.take(NAMED_FILES).joinToString("\n") { "  $it" } +
                        if (more > 0) "\n  and $more more" else "",
                )
            }
            if (commit != commitAtStart) {
                add(
                    "The checkout was at ${commitAtStart ?: "no commit"} when this run began and " +
                        "is at ${commit ?: "no commit"} now, so the APK may hold code of both. " +
                        "Run releaseManifest again.",
                )
            }
            if (overridden.isNotEmpty()) {
                add(
                    "Not as the gradle.properties of this commit has it: " +
                        "${overridden.joinToString()}. Run releaseManifest without -P for it, " +
                        "and look into the gradle.properties of your home folder.",
                )
            }
            if (!apkVerified) {
                add("$VERIFY_APK_TASK is left out (-x): a release needs it.")
            }
        }

        /**
         * The names of the `doppio.` properties that this build has [inUse] and that are not
         * [inFile], the `gradle.properties` of the checkout, or not the same there: set on the
         * command line, in the environment or in the home folder. The APK and the manifest would
         * not be what the commit says.
         */
        fun overridden(inUse: Map<String, String>, inFile: Map<String, String>): List<String> =
            inUse.filter { (name, value) -> inFile[name] != value }.keys.sorted()

        /** The tag of the release [versionName]. */
        fun releaseTag(versionName: String): String = "v$versionName"

        /** So many files that are in no commit are named, the rest are counted. */
        private const val NAMED_FILES = 10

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
         * name is exactly what the Karoo shows. Runs of white space become one space, as Android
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
                "$APP_NAME_RESOURCE holds markup: the manifest needs plain text"
            }
            val text = element.textContent.trim().replace(Regex("\\s+"), " ")
            require(text.isNotEmpty()) { "$APP_NAME_RESOURCE is empty" }
            require(text.none { it == '\\' || it == '"' } && text[0] != '@' && text[0] != '?') {
                "$APP_NAME_RESOURCE \"$text\" is not plain text: the manifest takes it as is"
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

/** The entries of the `gradle.properties` of [root]. */
private fun propertiesOf(root: Project): Map<String, String> {
    val entries = Properties()
    root.file("gradle.properties").inputStream().use(entries::load)
    return entries.stringPropertyNames().associateWith(entries::getProperty)
}

fun registerReleaseManifest(project: Project) {
    val providers = project.providers
    val hostStringsFile = project.layout.projectDirectory.file(ReleaseManifest.HOST_STRINGS)
    fun prop(name: String): Provider<String> = providers.gradleProperty(name).orElse(
        providers.provider<String> { throw GradleException("gradle.properties has no $name") },
    )
    val task = project.tasks.register(RELEASE_MANIFEST_TASK, ReleaseManifest::class.java) {
        group = "release"
        description = "Writes manifest.json, the update manifest of a release, and doppio.apk, " +
            "its APK, into app/build.nosync. Needs -PpublishedCode=<n>, the release key and a " +
            "checkout without changes. Pass -PreleaseNotes=\"...\" too: without it the notes " +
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
        storeName.set(prop("doppio.storeName"))
        developer.set(prop("doppio.developer"))
        appDescription.set(prop("doppio.description"))
        pictures.set(project.rootProject.layout.projectDirectory.dir(UpdateManifest.PICTURE_FOLDER))
        hostStrings.set(hostStringsFile)
        publishedCode.set(providers.gradleProperty("publishedCode"))
        releaseNotes.set(providers.gradleProperty("releaseNotes").orElse(""))
        manifestUrlSet.set(providers.gradleProperty("manifestUrl").map { true }.orElse(false))
        overriddenProperties.set(
            providers.gradlePropertiesPrefixedBy("doppio.").map {
                ReleaseManifest.overridden(it, propertiesOf(project.rootProject))
            },
        )
        releaseKey.set(hasReleaseKey(project))
        certificate.set(providers.provider { releaseCertificate(project) })
        wantedCertificate.set(prop("doppio.releaseCertificate"))
        checkout.set(project.rootProject.layout.projectDirectory)
        manifestFile.set(project.layout.buildDirectory.file(UpdateManifest.MANIFEST_ASSET))
        apkFile.set(project.layout.buildDirectory.file(UpdateManifest.APK_ASSET))
    }
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val apks = variant.artifacts.get(SingleArtifact.APK)
        val apkLoader = variant.artifacts.getBuiltArtifactsLoader()
        task.configure {
            applicationId.set(variant.applicationId)
            releaseApks.set(apks)
            loader.set(apkLoader)
        }
    }
    // The guards run as soon as the task graph is known, before the test tasks spend their time.
    project.gradle.taskGraph.whenReady {
        allTasks.filterIsInstance<ReleaseManifest>().forEach { release ->
            release.apkVerified.set(hasTask("${project.path}:$VERIFY_APK_TASK"))
            release.commitAtStart.set(headCommit(release.checkout.get().asFile))
            release.checkRelease()
            release.testsLeftOut.set(JVM_TEST_TASKS.filterNot { hasTask(it) })
        }
    }
}
