package com.alex.karoo.doppio.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters

/**
 * Which sources a build was made from: the [describedCommit] of the checkout, such as
 * `1a2b3c4-dirty`. `no-commit` where git knows nothing.
 */
abstract class BuildStamp : ValueSource<String, BuildStamp.Parameters> {
    interface Parameters : ValueSourceParameters {
        /** The root of the checkout. */
        val checkout: DirectoryProperty
    }

    override fun obtain(): String =
        describedCommit(parameters.checkout.get().asFile) ?: "no-commit"
}

/**
 * The [currentBranch] of the checkout, empty on none. It goes into a line of Java, and git allows
 * quotes in a name: any character that is not a plain one becomes `_`.
 */
abstract class BuildBranch : ValueSource<String, BuildStamp.Parameters> {
    override fun obtain(): String = plainName(currentBranch(parameters.checkout.get().asFile))
}

internal fun plainName(branch: String?): String =
    branch.orEmpty().replace(Regex("[^A-Za-z0-9._/-]"), "_")

/**
 * The version code of every build of Doppio DEV. It never rises, so a build of any branch installs
 * over a build of any other: Android refuses only a lower code. Nothing offers updates of Doppio
 * DEV, so nothing compares it; which build it is, the app says itself (`BUILD_BRANCH`,
 * `BUILD_STAMP`).
 */
const val DEV_VERSION_CODE = 1

/**
 * Tells the variants of `:app` where they come from:
 * - `BuildConfig.BUILD_STAMP`, the [BuildStamp]. The rider's app writes it to its log and nowhere
 *   else: the version a rider sees does not change with it.
 * - `BuildConfig.DEV`: this is Doppio DEV. It shows [BuildBranch] and stamp on its screens. False
 *   with `-Pdoppio.devMark=false`, for pictures of the app: its screens are a rider's then, and its
 *   ids still its own.
 * - `BuildConfig.BUILD_BRANCH`: the branch, in Doppio DEV only. Empty in every other app.
 *
 * And gives Doppio DEV its [DEV_VERSION_CODE].
 */
fun stampBuilds(project: Project) {
    val root = project.rootProject.layout.projectDirectory
    val stamp = project.providers.of(BuildStamp::class.java) { parameters.checkout.set(root) }
    val branch = project.providers.of(BuildBranch::class.java) { parameters.checkout.set(root) }
    val marked = project.providers.gradleProperty("doppio.devMark").orNull != "false"
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.onVariants { variant ->
        val dev = AppKind.of(variant.buildType) == AppKind.DEV
        val from = if (dev) branch else project.providers.provider { "" }
        fun text(value: Provider<String>, comment: String) =
            value.map { BuildConfigField("String", "\"$it\"", comment) }
        variant.buildConfigFields?.apply {
            put("BUILD_STAMP", text(stamp, "the commit of this build"))
            put("BUILD_BRANCH", text(from, "the branch of this build, in Doppio DEV only"))
            put("DEV", BuildConfigField("boolean", dev && marked, "this is Doppio DEV"))
        }
        if (dev) variant.outputs.forEach { it.versionCode.set(DEV_VERSION_CODE) }
    }
}
