package com.alex.karoo.doppio.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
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
 * Gives every variant of `:app` its [BuildStamp] as `BuildConfig.BUILD_STAMP`. The app writes it
 * to its log and nowhere else: the version a rider sees does not change with it.
 */
fun stampBuilds(project: Project) {
    val stamp = project.providers.of(BuildStamp::class.java) {
        parameters.checkout.set(project.rootProject.layout.projectDirectory)
    }
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.onVariants { variant ->
        val field = stamp.map { BuildConfigField("String", "\"$it\"", "the commit of this build") }
        variant.buildConfigFields?.put("BUILD_STAMP", field)
    }
}
