package com.alex.karoo.doppio.buildlogic

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.w3c.dom.Element

/** The test tasks that read the recorded fixtures. `parityCheck` reads their results. */
val PARITY_TEST_TASKS = listOf(
    ":app-core:test",
    ":app-shell:test",
    ":app-field:testDebugUnitTest",
    ":app:testDebugUnitTest",
    ":app:testProbeUnitTest",
)

/** The two fixture folders, relative to the repository root. Both are git-ignored. */
val FIXTURE_FOLDERS = listOf(
    "app-core/src/testFixtures/resources/fixtures/field",
    "app-shell/src/test/resources/fixtures/screens",
)

/** How a test that reads fixtures starts its skip message when they are not there. */
const val FIXTURES_ABSENT = "fixtures absent"

/**
 * `parityCheck`: the JVM tests that read the fixtures recorded from the code, with the fixtures
 * present. It proves that the code still makes what was recorded: a difference is a change since
 * the recording, meant (record again) or not (fix the code). A local task: the fixtures are not
 * part of this repository.
 *
 * It fails when a fixture folder is missing or holds no file, when a test case was skipped with
 * a message that starts with `fixtures absent`, and when a test case failed. It prints one table
 * of the test tasks' results, a row per test class: run (every case, skipped ones included),
 * passed and skipped, also when cases failed: with `parityCheck` asked for, the test tasks go on
 * past a failure and this task fails after the table. The table is Markdown, ready for a pull
 * request.
 */
abstract class ParityCheck : DefaultTask() {
    @get:Internal
    abstract val repoRoot: DirectoryProperty

    /** The JUnit XML folder of each test task, by task path. */
    @get:Internal
    abstract val results: MapProperty<String, Directory>

    @TaskAction
    fun check() {
        val problems = mutableListOf<String>()
        FIXTURE_FOLDERS.forEach { path ->
            val folder = repoRoot.get().asFile.resolve(path)
            when {
                !folder.isDirectory -> problems += "the fixture folder $path/ is missing"
                !folder.holdsAFile() -> problems += "the fixture folder $path/ holds no file"
            }
        }

        val rows = mutableListOf<Row>()
        PARITY_TEST_TASKS.forEach { task ->
            val folder = results.get()[task]?.asFile
                ?: throw GradleException("parityCheck: no result folder wired for $task")
            val files = folder.listFiles { f -> f.isFile && f.name.matches(JUNIT_XML) }
                .orEmpty()
                .sortedBy { it.name }
            if (files.isEmpty()) rows += Row(task, "(no test results)", 0, 0, 0, 0)
            files.forEach { file ->
                val suite = readSuite(file)
                rows += Row(task, suite.name, suite.run, suite.passed, suite.skipped, suite.failed)
                suite.absent.forEach { (case, message) ->
                    problems += "$task: ${suite.name}.$case was skipped: '$message'"
                }
                if (suite.failed > 0) {
                    problems += "$task: ${suite.name} has ${suite.failed} failed case(s)"
                }
            }
        }

        logger.lifecycle(table(rows))
        if (problems.isNotEmpty()) {
            throw GradleException(
                "parityCheck: the code does not make the recorded fixtures, or they are not " +
                    "all here. ${problems.size} problem(s):\n" +
                    problems.joinToString("\n") { "  - $it" } +
                    "\nThe fixtures are not part of this repository: this check runs only " +
                    "where they are present, with no test skipped as '$FIXTURES_ABSENT'.",
            )
        }
    }

    private class Row(
        val task: String,
        val testClass: String,
        val run: Int,
        val passed: Int,
        val skipped: Int,
        val failed: Int,
    )

    private class Suite(
        val name: String,
        val run: Int,
        val skipped: Int,
        val failed: Int,
        val absent: List<Pair<String, String>>,
    ) {
        val passed: Int get() = run - skipped - failed
    }

    /** One `TEST-*.xml` file: its test cases, skips and failures. */
    private fun readSuite(file: File): Suite {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            isExpandEntityReferences = false
        }
        val root = factory.newDocumentBuilder().parse(file).documentElement
        val cases = root.getElementsByTagName("testcase").let { list ->
            (0 until list.length).map { list.item(it) as Element }
        }
        var skipped = 0
        var failed = 0
        val absent = mutableListOf<Pair<String, String>>()
        cases.forEach { case ->
            val skip = case.firstChild("skipped")
            if (skip != null) {
                skipped++
                val message = skipMessage(skip)
                if (message.startsWith(FIXTURES_ABSENT)) {
                    absent += case.getAttribute("name") to message
                }
            }
            if (case.firstChild("failure") != null || case.firstChild("error") != null) failed++
        }
        return Suite(root.getAttribute("name"), cases.size, skipped, failed, absent)
    }

    /**
     * The skip's message: its `message` attribute, else the first line of its text, without the
     * exception class that Gradle writes in front of it
     * ("org.junit.AssumptionViolatedException: fixtures absent (Q30)").
     */
    private fun skipMessage(skip: Element): String {
        val raw = skip.getAttribute("message").ifEmpty {
            skip.textContent.trim().lineSequence().firstOrNull().orEmpty()
        }
        return raw.trim().replace(EXCEPTION_PREFIX, "").trim()
    }

    private fun Element.firstChild(tag: String): Element? {
        val list = getElementsByTagName(tag)
        return if (list.length > 0) list.item(0) as Element else null
    }

    private fun File.holdsAFile(): Boolean =
        walkTopDown().any { it.isFile && !it.name.startsWith(".") }

    private fun table(rows: List<Row>): String {
        val lines = mutableListOf(
            "parityCheck: test results per class",
            "",
            "| Task | Test class | Run | Passed | Skipped |",
            "|---|---|---:|---:|---:|",
        )
        rows.forEach {
            val failed = if (it.failed > 0) " (${it.failed} failed)" else ""
            lines += "| `${it.task}` | `${it.testClass.substringAfterLast('.')}` | " +
                "${it.run} | ${it.passed}$failed | ${it.skipped} |"
        }
        val classes = rows.count { it.run > 0 }
        lines += "| **Total** | $classes classes | ${rows.sumOf { it.run }} | " +
            "${rows.sumOf { it.passed }} | ${rows.sumOf { it.skipped }} |"
        return lines.joinToString("\n")
    }

    private companion object {
        val JUNIT_XML = Regex("TEST-.*\\.xml")
        val EXCEPTION_PREFIX =
            Regex("""^([A-Za-z_][\w$]*\.)*[A-Za-z_][\w$]*(Exception|Error)\s*:\s*""")
    }
}

/**
 * Registers the root task `parityCheck`. It depends on [PARITY_TEST_TASKS] and reads the JUnit
 * XML folder of each, wired once every project is evaluated. When the build was asked for
 * `parityCheck`, those test tasks ignore failures, so every one of them runs and the table
 * prints; `parityCheck` itself then fails.
 */
fun registerParityCheck(root: Project) {
    val asked = root.gradle.startParameter.taskNames.any { it.substringAfterLast(':') == NAME }
    val task = root.tasks.register(NAME, ParityCheck::class.java) {
        group = "verification"
        description = "Runs the parity tests with the fixtures present and prints their counts."
        dependsOn(PARITY_TEST_TASKS)
        repoRoot.set(root.layout.projectDirectory)
    }
    root.gradle.projectsEvaluated {
        task.configure {
            PARITY_TEST_TASKS.forEach { path ->
                val test = root.project(path.substringBeforeLast(':')).tasks
                    .named(path.substringAfterLast(':'), Test::class.java)
                if (asked) test.configure { ignoreFailures = true }
                results.put(path, test.flatMap { it.reports.junitXml.outputLocation })
            }
        }
    }
}

private const val NAME = "parityCheck"
