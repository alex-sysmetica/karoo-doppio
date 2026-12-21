package com.alex.karoo.doppio.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import org.gradle.api.Project
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations

/**
 * Which sources a build was made from: the commit, with `-dirty` behind it when a tracked file
 * differs from it, such as `1a2b3c4-dirty`. `no-commit` where git knows nothing.
 */
abstract class BuildStamp : ValueSource<String, ValueSourceParameters.None> {
    @get:Inject
    abstract val processes: ExecOperations

    override fun obtain(): String {
        val out = ByteArrayOutputStream()
        val done = processes.exec {
            // No tag ever matches the pattern, so it is always the commit that is named.
            commandLine("git", "describe", "--always", "--dirty", "--abbrev=7", "--exclude=*")
            standardOutput = out
            errorOutput = ByteArrayOutputStream()
            isIgnoreExitValue = true
        }
        val commit = out.toString().trim()
        return if (done.exitValue == 0 && commit.isNotEmpty()) commit else "no-commit"
    }
}

/**
 * Gives every variant of `:app` its [BuildStamp] as `BuildConfig.BUILD_STAMP`. The app writes it
 * to its log and nowhere else: the version a rider sees does not change with it.
 */
fun stampBuilds(project: Project) {
    val stamp = project.providers.of(BuildStamp::class.java) {}
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.onVariants { variant ->
        val field = stamp.map { BuildConfigField("String", "\"$it\"", "the commit of this build") }
        variant.buildConfigFields?.put("BUILD_STAMP", field)
    }
}
