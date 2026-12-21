package com.alex.karoo.doppio.buildlogic

import com.android.build.api.dsl.ApkSigningConfig
import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties
import org.gradle.api.GradleException
import org.gradle.api.Project

/** The git-ignored file at the root that names the release key. */
private const val KEY_FILE = "keystore.properties"

/**
 * Signs debug and release builds of `:app` with one key, so that either installs over the other
 * and the rider's settings stay.
 *
 * It is the release key where [KEY_FILE] is there. Anyone else builds with the debug key of their
 * own machine: such a build runs, but does not install over one that was signed with the release
 * key.
 */
fun signApp(project: Project) {
    val android = project.extensions.getByType(ApplicationExtension::class.java)
    val key = releaseKey(project, android) ?: android.signingConfigs.getByName("debug")
    android.buildTypes.matching { it.name in setOf("debug", "release") }
        .configureEach { signingConfig = key }
}

/** The key [KEY_FILE] names, `null` without that file. A file that lacks an entry is an error. */
private fun releaseKey(project: Project, android: ApplicationExtension): ApkSigningConfig? {
    val root = project.rootProject
    val file = root.file(KEY_FILE).takeIf { it.isFile } ?: return null
    val entries = Properties().also { entries -> file.reader().use(entries::load) }
    fun entry(name: String): String =
        entries.getProperty(name) ?: throw GradleException("$KEY_FILE has no $name")
    return android.signingConfigs.create("release") {
        keyAlias = entry("keyAlias")
        keyPassword = entry("keyPassword")
        storeFile = root.file(entry("storeFile"))
        storePassword = entry("storePassword")
    }
}
