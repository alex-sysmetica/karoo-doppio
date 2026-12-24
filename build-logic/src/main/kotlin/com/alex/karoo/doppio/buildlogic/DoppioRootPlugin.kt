package com.alex.karoo.doppio.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test

/**
 * The JVM test task of every module for the tested build type, debug: what `jvmTests` and a release
 * run. `:app:testProbeUnitTest` and the `testReleaseUnitTest` tasks are not in it; the local check
 * runs the probe one besides.
 */
val JVM_TEST_TASKS = listOf(
    ":app-core:test",
    ":karoo-doppio-ui:test",
    ":app-shell:test",
    ":karoo-doppio-kit:testDebugUnitTest",
    ":karoo-doppio-ui-android:testDebugUnitTest",
    ":app-field:testDebugUnitTest",
    ":app:testDebugUnitTest",
)

/** The three strict switches. A test reads one as `System.getProperty(name) == "true"`. */
val STRICT_SWITCHES = listOf("doppio.strictGen", "doppio.strictStrings", "doppio.strictTrust")

/**
 * The name of every module's build folder. macOS keeps a folder with this ending out of iCloud, so
 * a clone in a synced folder builds too.
 */
const val BUILD_FOLDER = "build.nosync"

/** The task that turns every strict switch on by being in the task graph. */
const val RELEASE_MANIFEST_TASK = "releaseManifest"

/**
 * Applied by the root build: names the build folders ([BUILD_FOLDER]), keeps the tests out of the
 * build cache, registers `checkModuleGraph`, `parityCheck` and `jvmTests`, and hands the strict
 * switches to every test task of every module.
 */
class DoppioRootPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        check(project == project.rootProject) { "doppio.root belongs to the root build only" }
        project.allprojects {
            layout.buildDirectory.set(layout.projectDirectory.dir(BUILD_FOLDER))
            keepTestsOutOfTheBuildCache(this)
        }
        registerCheckModuleGraph(project)
        registerParityCheck(project)
        registerJvmTests(project)
        wireStrictSwitches(project)
    }
}

/**
 * No test task takes its result from the build cache or puts one there.
 *
 * The cache (`org.gradle.caching`) is one folder for every checkout on this machine. Several tests
 * read files that are no input of their task: the sources of other modules, the generated files,
 * the notices. For those Gradle would find the green result of another checkout, where the file
 * was still right.
 */
fun keepTestsOutOfTheBuildCache(project: Project) {
    project.tasks.withType(Test::class.java).configureEach {
        outputs.doNotCacheIf("a test may read files that are no input of its task") { true }
    }
}

/**
 * `jvmTests`: every task of [JVM_TEST_TASKS] under one name, so the local check and a release run
 * one task instead of repeating the list.
 */
private fun registerJvmTests(root: Project) {
    root.tasks.register("jvmTests") {
        group = "verification"
        description = "Runs the debug JVM test task of every module."
        dependsOn(JVM_TEST_TASKS)
    }
}

/**
 * Sets each strict switch as a system property of every test task in the graph: "true" when the
 * Gradle property of that name is `true` or when `releaseManifest` is in the graph, else "false".
 * So `./gradlew :app:releaseManifest` runs the tests with all three on, with no `-P` flag.
 *
 * This edits the test tasks once the graph is known, which the configuration cache does not
 * allow: keep the cache off, or move this to a provider before turning it on.
 */
private fun wireStrictSwitches(root: Project) {
    val fromProperties = STRICT_SWITCHES.associateWith { name ->
        root.providers.gradleProperty(name).orNull == "true"
    }
    root.gradle.taskGraph.whenReady {
        val release = allTasks.any { it.name == RELEASE_MANIFEST_TASK }
        allTasks.filterIsInstance<Test>().forEach { test ->
            STRICT_SWITCHES.forEach { name ->
                test.systemProperty(name, (release || fromProperties.getValue(name)).toString())
            }
        }
    }
}
