/*
 * Adapted from karoo-common 1.9.1 (UpdateCheck.kt), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import timber.log.Timber

/**
 * Opened by a tap on the update card ([UpdateCheck]): hands over to the Karoo's own page for this
 * app, which shows the release notes and the update button, then closes. Without that page it
 * opens the app's launcher activity instead.
 *
 * The app's manifest declares it: exported, with the action `<applicationId>.UPDATE` and the
 * category `DEFAULT`. Without the category the tap resolves nothing.
 */
class UpdateActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val karooPage = Intent(ACTION_APP_INFO).putExtra(EXTRA_PACKAGE, packageName)
        runCatching { startActivity(karooPage) }.onFailure {
            Timber.w(it, "No Karoo app page; opening the app instead")
            packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
        }
        finish()
    }

    private companion object {
        /** The Karoo's page for one app. Not part of the SDK. */
        const val ACTION_APP_INFO = "io.hammerhead.action.APP_INFO"
        const val EXTRA_PACKAGE = "packageName"
    }
}
