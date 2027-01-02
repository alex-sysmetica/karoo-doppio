package com.alex.karoo.doppio.buildlogic

import java.io.File
import java.io.IOException

/**
 * The variables with which a git command tells its children which checkout is meant. They are set
 * in a hook, in an alias and in `git rebase --exec`, and they outrank the folder git starts in.
 */
private val CHECKOUT_VARIABLES = setOf(
    "GIT_DIR",
    "GIT_WORK_TREE",
    "GIT_IMPLICIT_WORK_TREE",
    "GIT_COMMON_DIR",
    "GIT_INDEX_FILE",
    "GIT_OBJECT_DIRECTORY",
    "GIT_ALTERNATE_OBJECT_DIRECTORIES",
)

/**
 * What git answers about the checkout at [root], line by line, and about no other: a build that
 * runs inside a git command does not take over that command's checkout ([CHECKOUT_VARIABLES]).
 * `null` where git cannot say: it is not installed, or [root] is no checkout.
 */
private fun askGit(
    root: File,
    environment: Map<String, String>,
    vararg question: String,
): List<String>? = try {
    val command = ProcessBuilder("git", *question)
        .directory(root)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
    command.environment().apply {
        clear()
        putAll(environment - CHECKOUT_VARIABLES)
    }
    val git = command.start()
    val lines = git.inputStream.bufferedReader().readLines()
    if (git.waitFor() == 0) lines else null
} catch (_: IOException) {
    null
}

/**
 * The commit of the checkout at [root], in short, with `-dirty` behind it when a tracked file
 * differs from it: `1a2b3c4-dirty`. `null` where git cannot say. A new file is built too and
 * leaves no trace here: a release asks [uncommittedFiles] instead.
 */
fun describedCommit(root: File, environment: Map<String, String> = System.getenv()): String? =
    // No tag ever matches the pattern, so it is always the commit that is named.
    askGit(root, environment, "describe", "--always", "--dirty", "--abbrev=7", "--exclude=*")
        ?.singleOrNull()

/**
 * The branch the checkout at [root] is on. `null` on none, as while a commit is checked out, and
 * where git cannot say.
 */
fun currentBranch(root: File, environment: Map<String, String> = System.getenv()): String? =
    askGit(root, environment, "symbolic-ref", "--quiet", "--short", "HEAD")?.singleOrNull()

/** The full name of the commit the checkout at [root] is at. `null` where git cannot say. */
fun headCommit(root: File, environment: Map<String, String> = System.getenv()): String? =
    askGit(root, environment, "rev-parse", "--verify", "--quiet", "HEAD")?.singleOrNull()

/**
 * Whether the checkout at [root] has the [tag]. A tag that was never fetched is not seen. `null`
 * where git cannot say.
 */
fun hasTag(
    root: File,
    tag: String,
    environment: Map<String, String> = System.getenv(),
): Boolean? = askGit(root, environment, "tag", "--list", tag)?.contains(tag)

/**
 * What the checkout at [root] has that its commit does not: the changed, deleted and new files, a
 * line each as `git status` writes them (`?? app/New.kt`). The files git ignores are left out.
 * `null` where git cannot say.
 */
fun uncommittedFiles(
    root: File,
    environment: Map<String, String> = System.getenv(),
): List<String>? =
    // New files are named whatever the machine's git settings say, and the index is only read:
    // another git command may be at work in this checkout.
    askGit(
        root,
        environment,
        "--no-optional-locks", "status", "--porcelain", "--untracked-files=normal",
    )

/**
 * The files git ignores among the sources of a release in the checkout at [root]: they are built
 * into the APK and [uncommittedFiles] does not name them. Not the Finder's `.DS_Store`, which it
 * puts into any folder it shows and no APK holds. Nor another checkout inside this one, which git
 * names as a folder whatever it is asked for. `null` where git cannot say.
 */
fun ignoredSources(
    root: File,
    environment: Map<String, String> = System.getenv(),
): List<String>? = askGit(
    root,
    environment,
    "ls-files", "--others", "--ignored", "--exclude-standard",
    "--", ":(glob)*/src/main/**", ":(glob)*/src/release/**",
)?.filterNot { it.endsWith('/') || it.substringAfterLast('/') == ".DS_Store" }
