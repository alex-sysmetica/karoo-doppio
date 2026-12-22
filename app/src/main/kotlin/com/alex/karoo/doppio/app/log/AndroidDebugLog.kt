package com.alex.karoo.doppio.app.log

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import com.alex.karoo.doppio.app.BuildConfig
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import timber.log.Timber

/**
 * The debug log of [app]. [state] gives the lines each file begins with, after the build and the
 * Karoo ([DebugWatch.lines]). [stored] reads the switch from the store.
 *
 * The files go to the app's folder on shared storage, which needs no permission and which a
 * computer can read from a release build too:
 *
 * ```
 * adb pull /sdcard/Android/data/<application id>/files/logs
 * ```
 *
 * Without shared storage they go to `files/logs` in the app's own storage. Android removes both
 * with the app.
 *
 * A recording begins with a copy of the ride log beside it, as that one lies in the app's own
 * storage and may hold what made the rider turn the switch on, and with why the last processes
 * of Doppio ended.
 */
internal fun debugLog(
    app: Application,
    stored: () -> Boolean,
    state: () -> List<String>,
): DebugLog {
    val files = LogFiles(
        folders = { listOf(app.getExternalFilesDir(FOLDER), File(app.filesDir, FOLDER)) },
        header = {
            build() + try {
                state()
            } catch (e: RuntimeException) {
                // A crash while the graph is built: the build and the Karoo are still worth it.
                listOf("no state: $e")
            }
        },
        uptime = SystemClock::elapsedRealtime,
        onFailure = { Timber.w("log.files ${it.javaClass.simpleName}: ${it.message}") },
    )
    val opening = { folder: File? ->
        val copied = folder?.let { copyRideLogs(app.filesDir, it) }.orEmpty()
        val exits = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) exits(app) else emptyList()
        copied + exits
    }
    return DebugLog(files, opening, stored = stored)
}

private const val FOLDER = "logs"

/** The build and the Karoo it runs on. Never its serial number, nor an id that names it. */
private fun build(): List<String> = listOf(
    "Doppio ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) ${BuildConfig.BUILD_TYPE} " +
        "stamp=${BuildConfig.BUILD_STAMP}",
    "${Build.MODEL} Android ${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT} " +
        "system=${Build.DISPLAY}",
)

/** Copies the ride kit's log files from [from] over the copies in [to]. */
private fun copyRideLogs(from: File, to: File): List<String> =
    from.listFiles { file -> file.name.startsWith("ridelog") && file.name.endsWith(".txt") }
        .orEmpty()
        .map { file ->
            try {
                file.copyTo(File(to, file.name), overwrite = true)
                "copied ${file.name} bytes=${file.length()}"
            } catch (e: IOException) {
                "not copied ${file.name}: ${e.javaClass.simpleName}"
            }
        }

/** Why the last processes of the app ended, the newest first: a crash, no memory, an update. */
@RequiresApi(Build.VERSION_CODES.R)
private fun exits(app: Application): List<String> {
    val manager = app.getSystemService(ActivityManager::class.java) ?: return emptyList()
    return manager.getHistoricalProcessExitReasons(null, 0, EXITS).map { exit ->
        val at = Instant.ofEpochMilli(exit.timestamp).atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        "exit at=$at reason=${reason(exit.reason)} status=${exit.status} " +
            "importance=${exit.importance} pssKb=${exit.pss} rssKb=${exit.rss} " +
            "${exit.description?.take(EXIT_TEXT)}"
    }
}

private const val EXITS = 5
private const val EXIT_TEXT = 200

@RequiresApi(Build.VERSION_CODES.R)
private fun reason(reason: Int): String = when (reason) {
    ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
    ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
    ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
    ApplicationExitInfo.REASON_CRASH -> "CRASH"
    ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
    ApplicationExitInfo.REASON_ANR -> "ANR"
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
    ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
    ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
    ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
    ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
    ApplicationExitInfo.REASON_OTHER -> "OTHER"
    else -> "$reason"
}
