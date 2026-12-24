package com.alex.karoo.doppio.buildlogic

import java.io.File
import java.util.Properties
import org.gradle.api.internal.TaskInternal
import org.gradle.api.internal.TaskOutputsInternal
import org.gradle.api.tasks.testing.Test as TestTask
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The build cache is on, and no test task uses it. */
class BuildCacheTest {
    @Test
    fun theCacheIsOn() {
        val properties = Properties()
        File("../gradle.properties").inputStream().use(properties::load)
        assertEquals("true", properties.getProperty("org.gradle.caching"))
    }

    /** Whether a task was there before or comes later, as the Android plugin's do. */
    @Test
    fun noTestTaskIsCached() {
        val project = ProjectBuilder.builder().build()
        val early = project.tasks.register("early", TestTask::class.java)
        keepTestsOutOfTheBuildCache(project)
        val late = project.tasks.register("late", TestTask::class.java)
        listOf(early, late).map { it.get() }.forEach { task ->
            val refusals = (task.outputs as TaskOutputsInternal).doNotCacheIfSpecs
            assertTrue(task.name, refusals.any { it.isSatisfiedBy(task as TaskInternal) })
        }
    }
}
