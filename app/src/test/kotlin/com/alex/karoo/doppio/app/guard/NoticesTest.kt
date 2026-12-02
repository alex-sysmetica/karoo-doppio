package com.alex.karoo.doppio.app.guard

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import java.io.File
import java.lang.reflect.Modifier
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The notices entry for the Karoo's icon shapes names the numbers of `IconPaths.kt`: how many
 * icons are built on the Karoo's shapes, out of how many, and how many on Doppio's own. A new
 * drawing changes them, so the entry changes with it. It reads `THIRD_PARTY_NOTICES.md`, which
 * is not an input of the test task: the local check runs this task every time.
 */
class NoticesTest {
    @Test
    fun theIconEntryCountsTheKaroosShapesAndDoppiosOwn() {
        val paths = IconIds::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .mapNotNull { field ->
                field.isAccessible = true
                IconPathsGen.of(IconId(field.get(null) as String))
            }
        val karoo = paths.count { it.origin == IconOrigin.KAROO }
        val own = paths.count { it.origin == IconOrigin.OWN }
        val entry = root.resolve("THIRD_PARTY_NOTICES.md").readText()
            .substringAfter("## Icon shapes of the Karoo\n", missingDelimiterValue = "")
            .substringBefore("\n## ")
            .replace(Regex("""\s+"""), " ")
        for (words in listOf("$karoo of the ${paths.size} value icons", "The other $own ")) {
            assertTrue("The notices entry does not say \"$words\": $entry", words in entry)
        }
    }

    private companion object {
        /** The repository root: the test runs in the module's folder. */
        val root: File = checkNotNull(File("").absoluteFile.parentFile).also { root ->
            check(root.resolve("settings.gradle.kts").isFile) {
                "NoticesTest runs in a module folder of the repository, not in $root"
            }
        }
    }
}
