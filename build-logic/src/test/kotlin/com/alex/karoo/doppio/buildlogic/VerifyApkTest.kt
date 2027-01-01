package com.alex.karoo.doppio.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of `verifyApk` that read one element: the release's permission rule (only the app's
 * own signature permission, the two of a screen capture and a phone's), `android:exported` and
 * `android:process` given as a resource reference, and the animated picture of an icon. And the ids
 * of a Doppio DEV, and who names an update manifest.
 */
class VerifyApkTest {
    private val app = "com.alex.karoo.doppio"
    private val own = "$app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"

    /** An attribute as the compiled manifest carries it: a string, or a hex integer. */
    private fun text(resId: Int, name: String, value: String) =
        XmlAttribute(name, resId, TYPE_STRING, 0, value)

    private fun hex(resId: Int, name: String, value: Int) =
        XmlAttribute(name, resId, TYPE_INT_HEX, value, null)

    private fun element(tag: String, name: String, level: Int? = null) = XmlElement(
        tag,
        listOfNotNull(
            text(ANDROID_NAME, "name", name),
            level?.let { hex(ANDROID_PROTECTION_LEVEL, "protectionLevel", it) },
        ),
        emptyList(),
    )

    private val lock = IdsLock(
        mapOf(
            "application" to setOf(app),
            "extension" to setOf("doppio"),
            "type" to setOf("doppio-1", "doppio-2"),
            "action" to setOf("$app.OPEN_STYLE"),
        ),
    )
    private val devIds = mapOf(
        "application" to setOf("$app.dev"),
        "extension" to setOf("doppiodev"),
        "type" to setOf("dev-1", "dev-2"),
        "action" to setOf("$app.dev.OPEN_STYLE"),
    )

    @Test
    fun allowsADoppioDevWithIdsOfItsOwn() {
        assertEquals(emptyList<String>(), devIdProblems(devIds, lock))
    }

    /** The build of a branch from before Doppio DEV: a debug build with a rider's ids. */
    @Test
    fun failsADoppioDevWithARidersIds() {
        val problems = devIdProblems(IdsLock.FAMILIES.associateWith(lock::family), lock)
        assertEquals(problems.toString(), 5, problems.size)
        for (family in IdsLock.FAMILIES) {
            assertTrue(family, problems.any { "the '$family' ids" in it })
        }
    }

    @Test
    fun failsADoppioDevWithOneSharedIdOrNone() {
        val shared = devIds + ("type" to setOf("dev-1", "doppio-2"))
        assertEquals(
            listOf("the 'type' ids [doppio-2] are a rider's Doppio's, in ids.lock."),
            devIdProblems(shared, lock),
        )
        val none = devIds + ("extension" to emptySet())
        assertEquals(listOf("it has no 'extension' id."), devIdProblems(none, lock))
    }

    /** An action written out in the main manifest, where the application id belongs. */
    @Test
    fun aDoppioDevThatAnswersARidersActionIsSeen() {
        val manifest = XmlElement(
            "manifest",
            listOf(XmlAttribute("package", null, TYPE_STRING, 0, "$app.dev")),
            emptyList(),
        )
        manifest.children += listOf("$app.dev.OPEN_FIELDS", "$app.OPEN_STYLE", "android.MAIN")
            .map { element("action", it) }
        val actions = ownActions(manifest, lock)
        assertEquals(setOf("$app.dev.OPEN_FIELDS", "$app.OPEN_STYLE"), actions)
        assertEquals(1, devIdProblems(devIds + ("action" to actions), lock).size)
    }

    @Test
    fun onlyARidersDoppioNamesAnUpdateManifest() {
        val silent = element("application", ".DoppioApp")
        val named = element("application", ".DoppioApp")
        named.children += element("meta-data", VerifyApk.MANIFEST_URL)
        assertNull(updateProblem(named, wanted = true))
        assertNull(updateProblem(silent, wanted = false))
        assertNotNull(updateProblem(silent, wanted = true))
        assertNotNull(updateProblem(named, wanted = false))
    }

    @Test
    fun allowsTheOwnPermissionWithTheLevelSignature() {
        assertNull(permissionProblem(element("permission", own, level = 0x2), app))
    }

    @Test
    fun allowsTheUsesPermissionOfTheOwnPermission() {
        assertNull(permissionProblem(element("uses-permission", own), app))
    }

    @Test
    fun failsAnyOtherPermission() {
        val problem = permissionProblem(
            element("uses-permission", "android.permission.READ_EXTERNAL_STORAGE"),
            app,
        )
        assertEquals(
            "<uses-permission android:name=\"android.permission.READ_EXTERNAL_STORAGE\">. The " +
                "release holds only $own, the app's own signature permission, the two of a " +
                "screen capture and the five that let a phone in.",
            problem,
        )
    }

    /** KE-216 and KE-238: used, never declared, and none of their neighbours. */
    @Test
    fun allowsThePermissionsOfACaptureAndOfAPhoneAndNoOtherForegroundService() {
        for (name in VerifyApk.USED_PERMISSIONS) {
            assertNull(name, permissionProblem(element("uses-permission", name), app))
            assertNotNull(name, permissionProblem(element("permission", name, level = 0x2), app))
            assertNotNull(name, permissionProblem(element("uses-permission-sdk-23", name), app))
            assertNotNull(name, permissionProblem(element("uses-permission", name), null))
        }
        val location = "android.permission.FOREGROUND_SERVICE_LOCATION"
        assertNotNull(permissionProblem(element("uses-permission", location), app))
    }

    @Test
    fun failsTheOwnNameOfAnotherApplicationId() {
        val other = "com.example.other.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        assertNotNull(permissionProblem(element("uses-permission", other), app))
        assertNotNull(permissionProblem(element("permission", other, level = 0x2), app))
    }

    @Test
    fun failsTheOwnNameOnTheOtherPermissionElements() {
        listOf("uses-permission-sdk-23", "permission-group", "permission-tree").forEach {
            assertNotNull(it, permissionProblem(element(it, own), app))
        }
    }

    @Test
    fun failsTheOwnPermissionWithAnotherLevelOrNone() {
        // normal, dangerous, signature|privileged, and no level at all.
        listOf(0x0, 0x1, 0x12).forEach { level ->
            val problem = permissionProblem(element("permission", own, level), app)
            assertNotNull("level 0x%x".format(level), problem)
            assertTrue(problem!!, problem.contains("0x%x".format(level)))
        }
        val none = permissionProblem(element("permission", own), app)
        assertNotNull(none)
        assertTrue(none!!, none.contains("protection level none"))
    }

    @Test
    fun failsEveryPermissionWithoutAnApplicationId() {
        val problem = permissionProblem(element("uses-permission", own), null)
        assertEquals(
            "<uses-permission android:name=\"$own\">. The release holds no permission.",
            problem,
        )
    }

    private fun receiver(exported: XmlAttribute?) = XmlElement(
        "receiver",
        listOfNotNull(text(ANDROID_NAME, "name", "x.Y"), exported),
        emptyList(),
    )

    private val boolTrue = 0x7f020001
    private val boolFalse = 0x7f020002
    private val boolNotABool = 0x7f030001

    /** Two bool resources, the second true in one configuration only, and a string. */
    private val table = ResourceTable(
        entries = listOf(
            ResourceTable.Entry(boolTrue, "bool", "on", TYPE_BOOLEAN, 1),
            ResourceTable.Entry(boolFalse, "bool", "off", TYPE_BOOLEAN, 0),
            ResourceTable.Entry(boolFalse, "bool", "off", TYPE_BOOLEAN, -1),
            ResourceTable.Entry(boolNotABool, "string", "s", TYPE_STRING, 0),
        ),
        allStrings = emptyList(),
        values = emptyList(),
    )

    private fun exportedRef(id: Int) =
        XmlAttribute("exported", ANDROID_EXPORTED, TYPE_REFERENCE, id, null)

    @Test
    fun readsALiteralExported() {
        val on = XmlAttribute("exported", ANDROID_EXPORTED, TYPE_BOOLEAN, -1, null)
        val off = XmlAttribute("exported", ANDROID_EXPORTED, TYPE_BOOLEAN, 0, null)
        assertEquals(true, exportedOf(receiver(on), table::boolOf))
        assertEquals(false, exportedOf(receiver(off), table::boolOf))
        assertNull(exportedOf(receiver(null), table::boolOf))
    }

    @Test
    fun readsAnExportedBoolResourceTrueWhenAnyConfigurationSaysTrue() {
        assertEquals(true, exportedOf(receiver(exportedRef(boolTrue)), table::boolOf))
        // false in the default configuration, true in another: exported on some device.
        assertEquals(true, exportedOf(receiver(exportedRef(boolFalse)), table::boolOf))
    }

    @Test
    fun countsAnExportedReferenceItCannotReadAsExported() {
        assertEquals(true, exportedOf(receiver(exportedRef(boolNotABool)), table::boolOf))
        assertEquals(true, exportedOf(receiver(exportedRef(0x7f099999)), table::boolOf))
    }

    @Test
    fun aProcessGivenAsAResourceCountsAsSet() {
        val service = XmlElement(
            "service",
            listOf(XmlAttribute("process", ANDROID_PROCESS, TYPE_REFERENCE, 0x7f0a0001, null)),
            emptyList(),
        )
        assertEquals("@0x7f0a0001", service.attr(ANDROID_PROCESS, "process"))
    }

    /** A WebP of these chunks, each with one byte of data and the byte that pads it. */
    private fun webp(vararg chunks: String): ByteArray =
        "RIFF----WEBP".toByteArray() +
            chunks.map { it.toByteArray() + byteArrayOf(1, 0, 0, 0, 7, 0) }
                .fold(ByteArray(0), ByteArray::plus)

    private fun animated(src: Int?) = XmlElement(
        "animated-image",
        listOfNotNull(src?.let { XmlAttribute("src", ANDROID_SRC, TYPE_REFERENCE, it, null) }),
        emptyList(),
    )

    @Test
    fun countsTheFramesOfAnAnimatedWebp() {
        assertEquals(2, webpFrames(webp("VP8X", "ANIM", "ANMF", "ANMF")))
        assertEquals(1, webpFrames(webp("VP8X", "ANIM", "ANMF")))
        assertEquals(0, webpFrames(webp("VP8L")))
        assertEquals(0, webpFrames("GIF89a and more".toByteArray()))
        assertEquals(0, webpFrames(ByteArray(0)))
    }

    /** A frame that is cut off is no frame, and a size that cannot be ends the count. */
    @Test
    fun countsNoFrameThatIsNotWhole() {
        val cut = webp("ANMF", "ANMF").dropLast(2).toByteArray()
        assertEquals(1, webpFrames(cut))
        val huge = "RIFF----WEBPANMF".toByteArray() + byteArrayOf(-1, -1, -1, 0x7F)
        assertEquals(0, webpFrames(huge))
    }

    @Test
    fun failsAnAnimatedIconWithoutTwoFramesInEveryConfiguration() {
        val two = webp("VP8X", "ANIM", "ANMF", "ANMF")
        val one = webp("VP8X", "ANIM", "ANMF")
        assertNull(iconProblem(animated(7)) { listOf(two) })
        assertNotNull(iconProblem(animated(7)) { listOf(one) })
        assertNotNull(iconProblem(animated(7)) { listOf(two, one) })
        assertNotNull(iconProblem(animated(7)) { emptyList() })
        assertNotNull(iconProblem(animated(null)) { listOf(two) })
    }

    @Test
    fun readsNoPictureOfAnotherIcon() {
        val vector = XmlElement("vector", emptyList(), emptyList())
        assertNull(iconProblem(vector) { error("not to be read") })
    }

    private companion object {
        const val ANDROID_SRC = 0x01010119
        const val ANDROID_NAME = 0x01010003
        const val ANDROID_PROTECTION_LEVEL = 0x01010009
        const val ANDROID_EXPORTED = 0x01010010
        const val ANDROID_PROCESS = 0x01010011
        const val TYPE_REFERENCE = 0x01
        const val TYPE_STRING = 0x03
        const val TYPE_INT_HEX = 0x11
        const val TYPE_BOOLEAN = 0x12
    }
}
