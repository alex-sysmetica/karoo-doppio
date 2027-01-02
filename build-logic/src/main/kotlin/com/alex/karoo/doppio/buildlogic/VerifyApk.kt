package com.alex.karoo.doppio.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuiltArtifactsLoader
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * `verifyApk`: inspects the built debug and release APKs.
 *
 * Release APK:
 * - exactly three exported components: `MainActivity`, `DoppioExtension`, `UpdateCardActivity`;
 * - the application id, the extension id, the type ids and the app's own actions are the ones of
 *   the families `application`, `extension`, `type` and `action` of `ids.lock`;
 * - no `android:process`, no `kit_update_*` string resource;
 * - it names the update manifest, or no rider would hear of the next release;
 * - no permission but the app's own signature permission, the two a capture of the screen needs
 *   and the five that let a phone in (see [permissionProblem]).
 *
 * Debug APK, which is Doppio DEV:
 * - the exported components are exactly the three above and the six debug tools;
 * - the application id is the one of `ids.lock` with [AppKind.DEV]'s suffix, and no id of the four
 *   families is in `ids.lock`: nothing of it can take the place of a rider's Doppio;
 * - it names no update manifest.
 *
 * Both: none of the reference author's marks in the dex strings, the manifest or the resource
 * string pools, and no animated icon in the extension XML that Android refuses for its frames (see
 * [iconProblem]).
 * Assets and fonts are not read.
 *
 * While `ids.lock` holds no line of the four families, the ids are not compared: a release stops
 * there ([release]), any other run warns. `releaseManifest` runs this task first, so every
 * release is checked.
 *
 * The APK is read as it ships: a zip whose manifest and XML resources are binary XML, whose
 * resources sit in `resources.arsc` and whose code sits in `classes*.dex`. This file parses the
 * three formats itself, so no SDK tool is needed.
 */
abstract class VerifyApk : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val debugApks: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val releaseApks: DirectoryProperty

    @get:Internal
    abstract val loader: Property<BuiltArtifactsLoader>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val idsLock: RegularFileProperty

    /** The app's namespace: the package of its classes. */
    @get:Input
    abstract val namespace: Property<String>

    /**
     * This run is a release: `releaseManifest` is in the task graph, as the strict switches know
     * it. A release stops on an `ids.lock` without a line of the four families.
     */
    @get:Input
    abstract val release: Property<Boolean>

    @TaskAction
    fun verify() {
        val lock = IdsLock.read(idsLock.get().asFile)
        val problems = mutableListOf<String>()
        builtApks(loader.get(), releaseApks.get()).forEach { problems += checkRelease(it, lock) }
        builtApks(loader.get(), debugApks.get()).forEach { problems += checkDebug(it, lock) }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "verifyApk found ${problems.size} problem(s):\n" +
                    problems.joinToString("\n") { "  - $it" },
            )
        }
    }

    private fun checkRelease(file: File, lock: IdsLock): List<String> = Apk.open(file).use { apk ->
        val name = file.name
        val problems = mutableListOf<String>()
        val app = namespace.get()
        val exported = apk.exportedComponents(app)
        val allowed = releaseComponents(app)
        problems += componentProblems(name, exported, allowed)

        val manifest = apk.manifest
        val elements = manifest.all()
        elements.filter { it.attr(ANDROID_PROCESS, "process") != null }.forEach {
            problems += "$name: <${it.name}> sets android:process " +
                "'${it.attr(ANDROID_PROCESS, "process")}'. Service and activity share one process."
        }
        val applicationId = manifest.attr(null, "package")
        elements.filter { it.name in PERMISSION_ELEMENTS }
            .mapNotNull { permissionProblem(it, applicationId) }
            .forEach { problems += "$name: $it" }
        apk.resources.entries.filter { it.type == "string" && it.name.startsWith("kit_update_") }
            .forEach {
                problems += "$name: the string resource '${it.name}'. The ride kit has no " +
                    "strings: the app passes its texts in."
            }

        val ids = apk.ids(lock)
        if (lock.isEmpty && release.get()) {
            problems += "$name: ids.lock holds no line of the families ${IdsLock.FAMILIES}, so " +
                "a release cannot compare the APK's ids. Fill them in ids.lock: they are " +
                "${ids.describe()}."
        } else if (lock.isEmpty) {
            logger.warn(
                "verifyApk: ids.lock holds no line of the families ${IdsLock.FAMILIES}: the ids " +
                    "of $name are not compared yet, and a release stops here. They are " +
                    "${ids.describe()}.",
            )
        } else {
            IdsLock.FAMILIES.forEach { family ->
                val inApk = ids.getValue(family)
                val locked = lock.family(family)
                if (inApk != locked) {
                    val unlocked = (inApk - locked).sorted().ifEmpty { "none" }
                    val gone = (locked - inApk).sorted().ifEmpty { "none" }
                    problems += "$name: the '$family' ids differ from ids.lock. " +
                        "Missing from ids.lock: $unlocked. In ids.lock but not in the APK: $gone."
                }
            }
        }
        updateProblem(manifest, wanted = true)?.let { problems += "$name: $it" }
        problems += markProblems(name, apk)
        problems += iconProblems(name, apk)
        if (problems.isEmpty()) {
            logger.lifecycle(
                "verifyApk: $name passes: ${exported.size} exported components, " +
                    (if (lock.isEmpty) "ids not compared, " else "ids as in ids.lock, ") +
                    "an update manifest, no process, no permission but those allowed, " +
                    "no kit_update_* string, " +
                    "no author mark, no animated icon of one frame.",
            )
        }
        problems
    }

    private fun checkDebug(file: File, lock: IdsLock): List<String> = Apk.open(file).use { apk ->
        val name = file.name
        val app = namespace.get()
        val exported = apk.exportedComponents(app)
        val allowed = releaseComponents(app) + DEBUG_TOOLS.map { "$app.debug.$it" }
        val problems = componentProblems(name, exported, allowed) +
            devIdProblems(apk.ids(lock), lock).map { "$name: $it" } +
            listOfNotNull(updateProblem(apk.manifest, wanted = false)?.let { "$name: $it" }) +
            markProblems(name, apk) + iconProblems(name, apk)
        if (problems.isEmpty()) {
            logger.lifecycle(
                "verifyApk: $name passes: ${exported.size} exported components as allowed, " +
                    "Doppio DEV with no id of ids.lock, no update manifest, no author mark, " +
                    "no animated icon of one frame.",
            )
        }
        problems
    }

    private fun componentProblems(apk: String, exported: Set<String>, allowed: Set<String>) =
        buildList {
            (exported - allowed).sorted().forEach {
                add("$apk: '$it' is exported but not allowed. Allowed: ${allowed.sorted()}.")
            }
            (allowed - exported).sorted().forEach {
                add("$apk: '$it' must be exported and is not.")
            }
        }

    private fun markProblems(apk: String, file: Apk): List<String> {
        val pools = buildList {
            file.dexNames.forEach { dex -> add(dex to file.dexStrings(dex)) }
            add("AndroidManifest.xml" to file.manifest.strings)
            add("resources.arsc" to file.resources.allStrings)
        }
        return pools.flatMap { (where, strings) ->
            strings.filter { s -> AUTHOR_MARKS.any { it.containsMatchIn(s) } }
                .distinct()
                .map { "$apk: the reference author's mark in $where: '${it.take(120)}'." }
        }
    }

    /** The extension XML's icons, in every configuration: the Karoo loads each of them. */
    private fun iconProblems(apk: String, file: Apk): List<String> {
        val icons = file.extensionInfo()?.all().orEmpty().mapNotNull { it.refAttr(null, "icon") }
        val files = icons.distinct().associateWith(file.resources::filesOf)
        val unread = files.filterValues { it.isEmpty() }.keys
            .map { "$apk: the icon 0x%08x is no file, so it cannot be checked.".format(it) }
        return unread + files.values.flatten().distinct()
            .filter { it.endsWith(".xml") }
            .flatMap { path -> file.xml(path).all().map { path to it } }
            .mapNotNull { (path, element) ->
                iconProblem(element) { id -> file.resources.filesOf(id).map(file::bytes) }
                    ?.let { "$apk: $path: $it" }
            }
    }

    private fun releaseComponents(app: String) = setOf(
        "$app.ui.MainActivity",
        "$app.ride.DoppioExtension",
        "com.alex.karoo.doppio.kit.UpdateCardActivity",
    )

    /** The ids of one APK, by `ids.lock` family. */
    private fun Apk.ids(lock: IdsLock): Map<String, Set<String>> {
        val root = manifest
        val application = root.attr(null, "package")
        val extension = extensionInfo()
        return mapOf(
            "application" to setOfNotNull(application),
            "extension" to setOfNotNull(extension?.attr(null, "id")),
            "type" to extension?.all()?.filter { it.name == "DataType" }
                ?.mapNotNull { it.attr(null, "typeId") }?.toSet().orEmpty(),
            "action" to ownActions(root, lock),
        )
    }

    /** The extension XML the extension service names in its meta-data. */
    private fun Apk.extensionInfo(): XmlElement? {
        val ids = manifest.all().filter { it.name == "meta-data" }
            .filter { it.attr(ANDROID_NAME, "name") == EXTENSION_INFO }
            .mapNotNull { it.refAttr(ANDROID_RESOURCE, "resource") }
            .distinct()
        if (ids.isEmpty()) return null
        val path = resources.fileOf(ids.first()) ?: throw GradleException(
            "verifyApk: no file for the resource 0x%08x".format(ids.first()),
        )
        return xml(path)
    }

    private fun Map<String, Set<String>>.describe(): String =
        entries.joinToString("; ") { (family, ids) -> "$family ${ids.sorted()}" }

    companion object {
        const val EXTENSION_INFO = "io.hammerhead.karooext.EXTENSION_INFO"
        const val MANIFEST_URL = "io.hammerhead.karooext.MANIFEST_URL"

        /** The debug tools the debug manifest exports, in the package `<namespace>.debug`. */
        val DEBUG_TOOLS = listOf(
            "GalleryActivity",
            "FieldLabActivity",
            "LabActivity",
            "HostSimActivity",
            "ScreenOpener",
            "SeedReceiver",
        )

        /** The reference apps' author: package names and the app-name prefix. */
        val AUTHOR_MARKS = listOf(
            Regex("dubadai", RegexOption.IGNORE_CASE),
            Regex("daviddokakis", RegexOption.IGNORE_CASE),
            Regex("DDB"),
        )

        val PERMISSION_ELEMENTS = setOf(
            "uses-permission",
            "uses-permission-sdk-23",
            "permission",
            "permission-group",
            "permission-tree",
        )

        /** The name of androidx.core's own permission, after the application id and a dot. */
        const val OWN_PERMISSION = "DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"

        /**
         * What Android asks of an app that reads the screen for a tap (KE-216): the service that
         * runs meanwhile. Both are granted at the installation without a question; the rider is
         * asked by Android's own dialog before a capture.
         */
        val CAPTURE_PERMISSIONS = setOf(
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION",
        )

        /**
         * What Android asks of an app that a phone can reach (KE-238). To listen for one, granted
         * at the installation without a question: it would let the app call out too, which Doppio
         * does not, as its update check goes through the Karoo. To make the Karoo's own Wi-Fi: two
         * granted the same way, and the location, which Android before 13 has the rider asked for,
         * though none is read.
         */
        val PHONE_PERMISSIONS = setOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_WIFI_STATE",
            "android.permission.CHANGE_WIFI_STATE",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_FINE_LOCATION",
        )

        /** Every permission of Android's that the release may use. */
        val USED_PERMISSIONS = CAPTURE_PERMISSIONS + PHONE_PERMISSIONS

        /** `android:protectionLevel="signature"`, as the compiled manifest carries it. */
        const val PROTECTION_SIGNATURE = 0x2
    }
}

/**
 * The actions [manifest] names that are the app's own: the ones that begin with its application id,
 * and any that is in [lock], so an app that answers to another one's action does not go unseen.
 */
internal fun ownActions(manifest: XmlElement, lock: IdsLock): Set<String> {
    val application = manifest.attr(null, "package")
    val locked = lock.family("action")
    return manifest.all().filter { it.name == "action" }
        .mapNotNull { it.attr(ANDROID_NAME, "name") }
        .filter { it in locked || application != null && it.startsWith("$application.") }
        .toSet()
}

/**
 * What is wrong with the [ids] of a Doppio DEV, by family of `ids.lock`. Its application id is the
 * locked one with its suffix, and it shares no id with the locked ones: a second app with one of
 * them could take the fields of a rider's Doppio, or its place.
 */
internal fun devIdProblems(ids: Map<String, Set<String>>, lock: IdsLock): List<String> = buildList {
    val expected = lock.family("application").map { it + AppKind.DEV.idSuffix }.toSet()
    val application = ids.getValue("application")
    if (expected.isNotEmpty() && application != expected) {
        add("the application id is $application, not $expected.")
    }
    IdsLock.FAMILIES.forEach { family ->
        val own = ids.getValue(family)
        if (own.isEmpty()) add("it has no '$family' id.")
        val shared = own intersect lock.family(family)
        if (shared.isNotEmpty()) {
            add("the '$family' ids ${shared.sorted()} are a rider's Doppio's, in ids.lock.")
        }
    }
}

/**
 * What is wrong with the update manifest that [manifest] names, or `null`: a rider's Doppio names
 * one ([wanted]), a Doppio DEV none, for the release in it is another app's.
 */
internal fun updateProblem(manifest: XmlElement, wanted: Boolean): String? {
    val named = manifest.all().any { it.attr(ANDROID_NAME, "name") == VerifyApk.MANIFEST_URL }
    return when {
        named == wanted -> null
        wanted -> "it names no update manifest (${VerifyApk.MANIFEST_URL})."
        else -> "it names an update manifest (${VerifyApk.MANIFEST_URL})."
    }
}

/**
 * Why one permission element of the release manifest is not allowed, or null when it is.
 *
 * The release uses those of [VerifyApk.USED_PERMISSIONS], by `<uses-permission>` alone. Beside them
 * it holds one permission only, androidx.core's
 * `<application id>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. androidx.core 1.9 and later
 * declares it with the protection level `signature` and uses it, so a receiver registered as not
 * exported stays closed to other apps below Android 13; the Karoo runs 12L. It is the app's own:
 * only an app signed with the same key can hold it, and the rider is never asked for it. So
 * exactly two elements may carry it: its `<permission>`, with the level `signature` and nothing
 * else, and its `<uses-permission>`. Any other permission element fails, and so does a manifest
 * without an application id.
 */
internal fun permissionProblem(element: XmlElement, applicationId: String?): String? {
    val name = element.attr(ANDROID_NAME, "name")
    val tag = "<${element.name} android:name=\"$name\">"
    val own = applicationId?.let { "$it.${VerifyApk.OWN_PERMISSION}" }
    if (own != null && element.name == "uses-permission" && name in VerifyApk.USED_PERMISSIONS) {
        return null
    }
    val allowed = own?.let {
        "only $it, the app's own signature permission, the two of a screen capture and the " +
            "five that let a phone in"
    } ?: "no permission"
    if (own == null || name != own || element.name !in OWN_PERMISSION_ELEMENTS) {
        return "$tag. The release holds $allowed."
    }
    if (element.name == "permission") {
        val level = element.intAttr(ANDROID_PROTECTION_LEVEL, "protectionLevel")
        if (level != VerifyApk.PROTECTION_SIGNATURE) {
            val shown = level?.let { "0x%x".format(it) } ?: "none"
            return "$tag has the protection level $shown. The app's own permission must be " +
                "signature (0x%x) and nothing else.".format(VerifyApk.PROTECTION_SIGNATURE)
        }
    }
    return null
}

/**
 * Why the Karoo cannot load an icon with this element, or null when it can.
 *
 * Android refuses an `<animated-image>` whose picture has one frame only. The Karoo loads the
 * icons of an extension without a net: a refused one takes its ride app and its services down,
 * at each start, until another version is installed (KE-198). [picturesOf] has the files of a
 * picture, one per configuration.
 */
internal fun iconProblem(element: XmlElement, picturesOf: (Int) -> List<ByteArray>): String? {
    if (element.name != "animated-image") return null
    val pictures = element.refAttr(ANDROID_SRC, "src")?.let(picturesOf).orEmpty()
    if (pictures.isEmpty()) return "the <animated-image> has no picture."
    val fewest = pictures.minOf(::webpFrames)
    return if (fewest >= 2) null else {
        "the picture of the <animated-image> must be a WebP of 2 frames or more, it has $fewest. " +
            "The Karoo's ride app would stop at each start."
    }
}

/** How many frames an animated WebP holds; 0 for a still one and for any other file. */
internal fun webpFrames(file: ByteArray): Int {
    fun tag(at: Int) = String(file, at, 4, Charsets.US_ASCII)
    if (file.size < 12 || tag(0) != "RIFF" || tag(8) != "WEBP") return 0
    val b = file.le()
    var frames = 0
    var at = 12
    while (at + 8 <= file.size) {
        val size = b.u32(at + 4)
        if (size < 0 || size > file.size - at - 8) break
        if (tag(at) == "ANMF") frames++
        at += 8 + size + size % 2
    }
    return frames
}

/** The two elements that may carry the app's own permission. */
private val OWN_PERMISSION_ELEMENTS = setOf("permission", "uses-permission")

/** The APKs a variant's build left in [folder]: at least one. */
internal fun builtApks(loader: BuiltArtifactsLoader, folder: Directory): List<File> =
    loader.load(folder)?.elements?.map { File(it.outputFile) }.orEmpty()
        .ifEmpty { throw GradleException("no APK in ${folder.asFile}") }

const val VERIFY_APK_TASK = "verifyApk"

/**
 * Registers `verifyApk` on `:app`, inside `withPlugin("com.android.application")`. Its inputs are
 * the APK folders of the debug and the release variant, so it builds them first. It is a release
 * when `releaseManifest` is in the task graph, which is known once the graph is ready, and
 * `releaseManifest` depends on it: no update manifest is written for unchecked APKs.
 */
fun registerVerifyApk(project: Project) {
    val task = project.tasks.register(VERIFY_APK_TASK, VerifyApk::class.java) {
        group = "verification"
        description =
            "Inspects the debug and release APKs: components, ids, permissions, marks, icons."
        idsLock.set(project.rootProject.layout.projectDirectory.file("ids.lock"))
        release.convention(false)
    }
    project.gradle.taskGraph.whenReady {
        val inGraph = allTasks.any { it.name == RELEASE_MANIFEST_TASK }
        task.configure { release.set(inGraph) }
    }
    project.tasks.withType(ReleaseManifest::class.java).configureEach { dependsOn(task) }
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.onVariants { variant ->
        if (variant.name != "debug" && variant.name != "release") return@onVariants
        val apks = variant.artifacts.get(SingleArtifact.APK)
        val loader = variant.artifacts.getBuiltArtifactsLoader()
        task.configure {
            if (variant.name == "debug") debugApks.set(apks) else releaseApks.set(apks)
            this.loader.set(loader)
            namespace.set(variant.namespace)
        }
    }
}

/** The families of `ids.lock` that `verifyApk` reads. */
internal class IdsLock(private val entries: Map<String, Set<String>>) {
    val isEmpty: Boolean get() = FAMILIES.all { entries[it].isNullOrEmpty() }

    fun family(name: String): Set<String> = entries[name].orEmpty()

    companion object {
        val FAMILIES = listOf("application", "extension", "type", "action")

        fun read(file: File): IdsLock {
            val entries = mutableMapOf<String, MutableSet<String>>()
            file.readLines().forEachIndexed { index, raw ->
                val line = raw.substringBefore('#').trim()
                if (line.isEmpty()) return@forEachIndexed
                val parts = line.split(Regex("\\s+"))
                if (parts.size != 2) {
                    throw GradleException(
                        "ids.lock:${index + 1} is not '<family> <id>': '$raw'",
                    )
                }
                entries.getOrPut(parts[0]) { mutableSetOf() } += parts[1]
            }
            return IdsLock(entries)
        }
    }
}

// Android attribute resource ids (android.R.attr), as the compiled manifest carries them.
private const val ANDROID_NAME = 0x01010003
private const val ANDROID_PROTECTION_LEVEL = 0x01010009
private const val ANDROID_EXPORTED = 0x01010010
private const val ANDROID_PROCESS = 0x01010011
private const val ANDROID_RESOURCE = 0x01010025
private const val ANDROID_SRC = 0x01010119

private val COMPONENTS = setOf("activity", "activity-alias", "service", "receiver", "provider")

/** One APK, opened as a zip. */
internal class Apk private constructor(private val zip: ZipFile) : AutoCloseable {
    val manifest: XmlElement by lazy { xml("AndroidManifest.xml") }
    val resources: ResourceTable by lazy { ResourceTable.parse(bytes("resources.arsc")) }
    val dexNames: List<String> = zip.entries().asSequence().map { it.name }
        .filter { Regex("classes[0-9]*\\.dex").matches(it) }
        .sorted()
        .toList()

    fun bytes(name: String): ByteArray {
        val entry = zip.getEntry(name) ?: throw GradleException("the APK has no $name")
        return zip.getInputStream(entry).use { it.readBytes() }
    }

    fun xml(name: String): XmlElement = BinaryXml.parse(bytes(name))

    fun dexStrings(name: String): List<String> = Dex.strings(bytes(name))

    /** The class names of the exported components, with relative names made full. */
    fun exportedComponents(namespace: String): Set<String> {
        val application = manifest.children.firstOrNull { it.name == "application" }
            ?: return emptySet()
        return application.children.filter { it.name in COMPONENTS }
            .filter { component ->
                when (val exported = exportedOf(component, resources::boolOf)) {
                    null -> component.name != "provider" &&
                        component.children.any { it.name == "intent-filter" }
                    else -> exported
                }
            }
            .mapNotNull { it.attr(ANDROID_NAME, "name") }
            .map { if (it.startsWith(".")) namespace + it else it }
            .toSet()
    }

    override fun close() = zip.close()

    companion object {
        fun open(file: File) = Apk(ZipFile(file))
    }
}

/**
 * `android:exported` of a component, or null when it is not set. A bool resource counts too, as
 * the package manager reads it at install time: exported when any configuration says true, and
 * when [boolOf] cannot read it, so a component is never missed.
 */
internal fun exportedOf(component: XmlElement, boolOf: (Int) -> Boolean?): Boolean? {
    component.refAttr(ANDROID_EXPORTED, "exported")?.let { return boolOf(it) ?: true }
    return component.boolAttr(ANDROID_EXPORTED, "exported")
}

/** An element of a binary XML file, with its attributes and children. */
internal class XmlElement(
    val name: String,
    val attributes: List<XmlAttribute>,
    val strings: List<String>,
) {
    val children = mutableListOf<XmlElement>()

    /** This element and every element below it. */
    fun all(): List<XmlElement> = listOf(this) + children.flatMap { it.all() }

    private fun find(resId: Int?, name: String): XmlAttribute? =
        attributes.firstOrNull { resId != null && it.resId == resId }
            ?: attributes.firstOrNull { it.name == name && (resId == null || it.resId == null) }

    /** A text attribute, by its android resource id or, without one, by its name. */
    fun attr(resId: Int?, name: String): String? = find(resId, name)?.text

    fun boolAttr(resId: Int?, name: String): Boolean? {
        val a = find(resId, name) ?: return null
        return when (a.type) {
            TYPE_BOOLEAN -> a.data != 0
            TYPE_STRING -> a.text == "true"
            else -> null
        }
    }

    fun refAttr(resId: Int?, name: String): Int? =
        find(resId, name)?.takeIf { it.type == TYPE_REFERENCE }?.data

    /** An integer attribute, decimal or hex (flags such as `protectionLevel` are hex). */
    fun intAttr(resId: Int?, name: String): Int? =
        find(resId, name)?.takeIf { it.type == TYPE_INT_DEC || it.type == TYPE_INT_HEX }?.data
}

internal class XmlAttribute(
    val name: String,
    val resId: Int?,
    val type: Int,
    val data: Int,
    val raw: String?,
) {
    /**
     * The value as text: the raw string when there is one, else a readable form. A resource
     * reference reads `@0x7f0a0001`, so an attribute set through a resource still counts as set.
     */
    val text: String?
        get() = raw ?: when (type) {
            TYPE_BOOLEAN -> (data != 0).toString()
            TYPE_INT_DEC -> data.toString()
            TYPE_INT_HEX -> "0x%x".format(data)
            TYPE_REFERENCE -> "@0x%08x".format(data)
            else -> null
        }
}

private const val TYPE_REFERENCE = 0x01
private const val TYPE_STRING = 0x03
private const val TYPE_INT_DEC = 0x10
private const val TYPE_INT_HEX = 0x11
private const val TYPE_BOOLEAN = 0x12

private fun ByteArray.le(): ByteBuffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)

private fun ByteBuffer.u16(at: Int): Int = getShort(at).toInt() and 0xFFFF

private fun ByteBuffer.u32(at: Int): Int = getInt(at)

/** A `ResStringPool` chunk: the strings of a binary XML file or of the resource table. */
private object StringPool {
    const val TYPE = 0x0001
    private const val UTF8 = 0x100

    fun read(b: ByteBuffer, start: Int): List<String> {
        require(b.u16(start) == TYPE) { "not a string pool at $start" }
        val headerSize = b.u16(start + 2)
        val count = b.u32(start + 8)
        val utf8 = b.u32(start + 16) and UTF8 != 0
        val stringsStart = start + b.u32(start + 20)
        return (0 until count).map { index ->
            var at = stringsStart + b.u32(start + headerSize + 4 * index)
            if (utf8) {
                at += if (b.get(at).toInt() and 0x80 != 0) 2 else 1 // length in characters
                var length = b.get(at).toInt() and 0xFF
                if (length and 0x80 != 0) {
                    length = (length and 0x7F shl 8) or (b.get(at + 1).toInt() and 0xFF)
                    at += 2
                } else {
                    at += 1
                }
                val bytes = ByteArray(length)
                b.duplicate().position(at).get(bytes)
                String(bytes, Charsets.UTF_8)
            } else {
                var length = b.u16(at)
                if (length and 0x8000 != 0) {
                    length = (length and 0x7FFF shl 16) or b.u16(at + 2)
                    at += 4
                } else {
                    at += 2
                }
                val chars = CharArray(length) { b.getChar(at + 2 * it) }
                String(chars)
            }
        }
    }
}

/** Android's binary XML, as in `AndroidManifest.xml` and `res/xml/` of an APK. */
private object BinaryXml {
    private const val XML = 0x0003
    private const val RESOURCE_MAP = 0x0180
    private const val START_ELEMENT = 0x0102
    private const val END_ELEMENT = 0x0103
    private const val NO_INDEX = -1

    fun parse(bytes: ByteArray): XmlElement {
        val b = bytes.le()
        require(b.u16(0) == XML) { "not a binary XML file" }
        var strings = emptyList<String>()
        var resourceIds = IntArray(0)
        val stack = ArrayDeque<XmlElement>()
        var root: XmlElement? = null
        var at = b.u16(2)
        val end = minOf(b.u32(4), bytes.size)
        while (at + 8 <= end) {
            val type = b.u16(at)
            val headerSize = b.u16(at + 2)
            val size = b.u32(at + 4)
            when (type) {
                StringPool.TYPE -> strings = StringPool.read(b, at)
                RESOURCE_MAP -> resourceIds =
                    IntArray((size - headerSize) / 4) { b.u32(at + headerSize + 4 * it) }
                START_ELEMENT -> {
                    val ext = at + headerSize
                    val name = strings[b.u32(ext + 4)]
                    val attrStart = ext + b.u16(ext + 8)
                    val attrSize = b.u16(ext + 10)
                    val attrCount = b.u16(ext + 12)
                    val attributes = (0 until attrCount).map { index ->
                        val a = attrStart + index * attrSize
                        val nameIndex = b.u32(a + 4)
                        val raw = b.u32(a + 8)
                        XmlAttribute(
                            name = strings.getOrElse(nameIndex) { "" },
                            resId = resourceIds.getOrNull(nameIndex),
                            type = b.get(a + 15).toInt() and 0xFF,
                            data = b.u32(a + 16),
                            raw = if (raw == NO_INDEX) null else strings.getOrNull(raw),
                        )
                    }
                    val element = XmlElement(name, attributes, strings)
                    stack.lastOrNull()?.children?.add(element) ?: run { root = element }
                    stack.addLast(element)
                }
                END_ELEMENT -> stack.removeLastOrNull()
            }
            if (size <= 0) break
            at += size
        }
        return root ?: throw GradleException("an empty binary XML file")
    }
}

/** The entries of `resources.arsc` that `verifyApk` needs, and its string pools. */
internal class ResourceTable(
    val entries: List<Entry>,
    val allStrings: List<String>,
    private val values: List<String>,
) {
    class Entry(val id: Int, val type: String, val name: String, val valueType: Int, val data: Int)

    /** A bool resource: true when any configuration holds true, null when it is no bool. */
    fun boolOf(id: Int): Boolean? {
        val values = entries.filter { it.id == id && it.valueType == TYPE_BOOLEAN }
        return if (values.isEmpty()) null else values.any { it.data != 0 }
    }

    /** The file path a resource id points at, such as `res/xml/extension_info.xml`. */
    fun fileOf(id: Int): String? =
        entries.firstOrNull { it.id == id && it.valueType == TYPE_STRING }
            ?.let { values.getOrNull(it.data) }

    /** Every file of a resource id: one per configuration that has its own. */
    fun filesOf(id: Int): List<String> =
        entries.filter { it.id == id && it.valueType == TYPE_STRING }
            .mapNotNull { values.getOrNull(it.data) }
            .distinct()

    companion object {
        private const val TABLE = 0x0002
        private const val PACKAGE = 0x0200
        private const val TYPE_CHUNK = 0x0201
        private const val FLAG_SPARSE = 0x01
        private const val FLAG_OFFSET16 = 0x02
        private const val FLAG_COMPLEX = 0x0001
        private const val FLAG_COMPACT = 0x0008

        fun parse(bytes: ByteArray): ResourceTable {
            val b = bytes.le()
            require(b.u16(0) == TABLE) { "not a resource table" }
            var values = emptyList<String>()
            val all = mutableListOf<String>()
            val entries = mutableListOf<Entry>()
            var at = b.u16(2)
            while (at + 8 <= bytes.size) {
                val type = b.u16(at)
                val size = b.u32(at + 4)
                when (type) {
                    StringPool.TYPE -> values = StringPool.read(b, at).also { all += it }
                    PACKAGE -> readPackage(b, at, entries, all)
                }
                if (size <= 0) break
                at += size
            }
            return ResourceTable(entries, all, values)
        }

        private fun readPackage(
            b: ByteBuffer,
            start: Int,
            out: MutableList<Entry>,
            all: MutableList<String>,
        ) {
            val headerSize = b.u16(start + 2)
            val size = b.u32(start + 4)
            val packageId = b.u32(start + 8)
            val typeNames = StringPool.read(b, start + b.u32(start + 268))
            val keyNames = StringPool.read(b, start + b.u32(start + 276))
            val typeIdOffset = if (headerSize >= 288) b.u32(start + 284) else 0
            all += typeNames
            all += keyNames
            var at = start + headerSize
            while (at + 8 <= start + size) {
                val chunkSize = b.u32(at + 4)
                if (b.u16(at) == TYPE_CHUNK) {
                    readType(b, at, packageId, typeIdOffset, typeNames, keyNames, out)
                }
                if (chunkSize <= 0) break
                at += chunkSize
            }
        }

        private fun readType(
            b: ByteBuffer,
            start: Int,
            packageId: Int,
            typeIdOffset: Int,
            typeNames: List<String>,
            keyNames: List<String>,
            out: MutableList<Entry>,
        ) {
            val headerSize = b.u16(start + 2)
            val typeId = b.get(start + 8).toInt() and 0xFF
            val flags = b.get(start + 9).toInt() and 0xFF
            val count = b.u32(start + 12)
            val entriesStart = start + b.u32(start + 16)
            val typeName = typeNames.getOrElse(typeId - 1 - typeIdOffset) { "?" }
            val offsets = start + headerSize
            val slots: List<Pair<Int, Int>> = when {
                flags and FLAG_SPARSE != 0 ->
                    (0 until count).map { k ->
                        b.u16(offsets + 4 * k) to b.u16(offsets + 4 * k + 2) * 4
                    }
                flags and FLAG_OFFSET16 != 0 ->
                    (0 until count).mapNotNull { index ->
                        b.u16(offsets + 2 * index).takeIf { it != 0xFFFF }?.let { index to it * 4 }
                    }
                else ->
                    (0 until count).mapNotNull { index ->
                        b.u32(offsets + 4 * index).takeIf { it != -1 }?.let { index to it }
                    }
            }
            slots.forEach { (index, offset) ->
                val e = entriesStart + offset
                val entryFlags = b.u16(e + 2)
                val id = (packageId shl 24) or (typeId shl 16) or index
                val (key, valueType, data) = when {
                    entryFlags and FLAG_COMPACT != 0 ->
                        Triple(b.u16(e), entryFlags ushr 8, b.u32(e + 4))
                    entryFlags and FLAG_COMPLEX != 0 -> Triple(b.u32(e + 4), -1, 0)
                    else -> {
                        val value = e + b.u16(e)
                        Triple(b.u32(e + 4), b.get(value + 3).toInt() and 0xFF, b.u32(value + 4))
                    }
                }
                out += Entry(id, typeName, keyNames.getOrElse(key) { "?" }, valueType, data)
            }
        }
    }
}

/** The string table of a dex file. */
private object Dex {
    fun strings(bytes: ByteArray): List<String> {
        val b = bytes.le()
        require(String(bytes, 0, 3, Charsets.US_ASCII) == "dex") { "not a dex file" }
        val count = b.u32(0x38)
        val idsOffset = b.u32(0x3C)
        return (0 until count).map { index ->
            var at = b.u32(idsOffset + 4 * index)
            while (bytes[at].toInt() and 0x80 != 0) at++ // the length, in UTF-16 units
            at++
            mutf8(bytes, at)
        }
    }

    /** Modified UTF-8 up to the terminating zero byte. */
    private fun mutf8(bytes: ByteArray, start: Int): String {
        val out = StringBuilder()
        var i = start
        while (true) {
            val a = bytes[i].toInt() and 0xFF
            when {
                a == 0 -> return out.toString()
                a < 0x80 -> {
                    out.append(a.toChar())
                    i += 1
                }
                a and 0xE0 == 0xC0 -> {
                    out.append(((a and 0x1F shl 6) or (bytes[i + 1].toInt() and 0x3F)).toChar())
                    i += 2
                }
                else -> {
                    val c = (a and 0x0F shl 12) or (bytes[i + 1].toInt() and 0x3F shl 6) or
                        (bytes[i + 2].toInt() and 0x3F)
                    out.append(c.toChar())
                    i += 3
                }
            }
        }
    }
}
