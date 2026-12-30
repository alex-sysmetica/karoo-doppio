package com.alex.karoo.doppio.buildlogic

import com.android.build.api.dsl.ApkSigningConfig
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Properties
import org.gradle.api.GradleException
import org.gradle.api.Project

/** The git-ignored file at the root that names the release key. */
internal const val KEY_FILE = "keystore.properties"

/**
 * Signs `:app`: the rider's app with the release key, every other one with the debug key of this
 * machine.
 *
 * So Doppio DEV has one key in every checkout on a machine, with [KEY_FILE] or without it, and a
 * build of one installs over a build of another. And nothing but a `release` build can replace the
 * Doppio of a rider.
 *
 * Where [KEY_FILE] is not there, a release takes the debug key too: such a build runs, but does
 * not install over one that was signed with the release key. `releaseManifest` refuses it
 * ([hasReleaseKey]).
 *
 * It runs once the build script is read: a build type made with `initWith` has copied the key of
 * the one it started from.
 */
fun signApp(project: Project) {
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.finalizeDsl { android ->
        val debugKey = android.signingConfigs.getByName("debug")
        val riderKey = releaseKey(project, android) ?: debugKey
        android.buildTypes.forEach {
            it.signingConfig = if (AppKind.of(it.name) == AppKind.RIDER) riderKey else debugKey
        }
    }
}

private fun keyFile(project: Project): File = project.rootProject.file(KEY_FILE)

/** Whether [signApp] signs with the release key here: [KEY_FILE] is there. */
fun hasReleaseKey(project: Project): Boolean = keyFile(project).isFile

/**
 * The SHA-256 of the certificate of the key [KEY_FILE] names, as `apksigner` prints it: what
 * Android compares when a release is to be installed over the last one. `null` without that file.
 * It is no secret, every APK carries the certificate.
 */
fun releaseCertificate(project: Project): String? {
    if (!hasReleaseKey(project)) return null
    val entry = keyEntries(project)
    val store = project.rootProject.file(entry("storeFile"))
    return certificateOf(store, entry("storePassword"), entry("keyAlias"))
}

/** The SHA-256 of the certificate of [alias] in the key store [file], in lower-case hex. */
internal fun certificateOf(file: File, password: String, alias: String): String {
    val certificate = KeyStore.getInstance(file, password.toCharArray()).getCertificate(alias)
        ?: throw GradleException("the key store of $KEY_FILE has no such keyAlias")
    return MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
        .joinToString("") { "%02x".format(it) }
}

/** The entries of [KEY_FILE] by name. A name that is not there is an error. */
private fun keyEntries(project: Project): (String) -> String {
    val file = keyFile(project)
    val entries = Properties().also { entries -> file.reader().use(entries::load) }
    return { name ->
        entries.getProperty(name) ?: throw GradleException("$KEY_FILE has no $name")
    }
}

/** The key [KEY_FILE] names, `null` without that file. A file that lacks an entry is an error. */
private fun releaseKey(project: Project, android: ApplicationExtension): ApkSigningConfig? {
    if (!hasReleaseKey(project)) return null
    val root = project.rootProject
    val entry = keyEntries(project)
    return android.signingConfigs.create("release") {
        keyAlias = entry("keyAlias")
        keyPassword = entry("keyPassword")
        storeFile = root.file(entry("storeFile"))
        storePassword = entry("storePassword")
    }
}
