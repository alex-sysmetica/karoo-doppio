package com.alex.karoo.doppio.kit

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat

/** The app this kit is built into, as it is installed. */
internal data class InstalledApp(
    val id: String,
    val versionName: String,
    val versionCode: Long,
    /** Where its update manifest is, from the app's own meta-data. `null`: it names none. */
    val manifestUrl: String? = null,
) {
    companion object {
        /** The meta-data the Karoo's app page reads too. */
        private const val MANIFEST_URL = "io.hammerhead.karooext.MANIFEST_URL"

        fun of(context: Context): InstalledApp {
            val info = context.packageManager
                .getPackageInfo(context.packageName, PackageManager.GET_META_DATA)
            return InstalledApp(
                id = context.packageName,
                versionName = info.versionName.orEmpty(),
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                manifestUrl = info.applicationInfo?.metaData?.getString(MANIFEST_URL)
                    ?.takeIf { it.isNotBlank() },
            )
        }
    }
}
