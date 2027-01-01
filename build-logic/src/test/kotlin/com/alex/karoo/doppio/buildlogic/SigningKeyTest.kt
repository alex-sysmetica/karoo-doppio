package com.alex.karoo.doppio.buildlogic

import java.io.File
import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The fingerprint a release's key is compared by, against what the JDK's `keytool` says of it. */
class SigningKeyTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val store: File get() = folder.root.resolve("test.p12")

    private fun keytool(vararg args: String): String {
        val tool = File(System.getProperty("java.home"), "bin/keytool").path
        val command = listOf(tool, *args, "-keystore", store.path, "-storepass", WORD)
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val said = process.inputStream.bufferedReader().readText()
        assertEquals(said, 0, process.waitFor())
        return said
    }

    private fun makeKey() = keytool(
        "-genkeypair", "-alias", "one", "-dname", "CN=Test", "-keyalg", "EC",
        "-storetype", "PKCS12",
    )

    @Test
    fun theFingerprintIsTheOneOfKeytool() {
        makeKey()
        val line = keytool("-list", "-v", "-alias", "one").lines().single { "SHA256: " in it }
        val told = line.substringAfter("SHA256: ").trim().replace(":", "").lowercase()
        assertEquals(64, told.length)
        assertEquals(told, certificateOf(store, WORD, "one"))
    }

    @Test
    fun anAliasThatIsNotThereIsAnError() {
        makeKey()
        assertThrows(GradleException::class.java) { certificateOf(store, WORD, "two") }
    }

    private companion object {
        const val WORD = "abcdef"
    }
}
