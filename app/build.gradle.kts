plugins {
    alias(libs.plugins.android.application)
    // The signing key, the build stamp, generateExtensionInfo, the asset copies, verifyApk and
    // releaseManifest (build-logic/).
    id("doppio.app")
}

fun prop(name: String): String =
    providers.gradleProperty(name).orNull ?: error("gradle.properties has no $name")

android {
    namespace = "com.alex.karoo.doppio.app"
    compileSdk = libs.versions.compileSdk.get().toInt()

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.alex.karoo.doppio"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = prop("doppio.versionCode").toInt()
        versionName = prop("doppio.versionName")
        // A release build always opens Welcome or Home; only debug builds read this (below).
        buildConfigField("String", "DEBUG_START", "\"\"")
        // Frames a second the Home ride draws: 60, unless a trial build asks for fewer, e.g.
        // -Pdoppio.homeFps=30 to judge the look and the battery on the Karoo.
        val homeFpsText = (findProperty("doppio.homeFps") as String?) ?: "60"
        val homeFps = homeFpsText.toIntOrNull() ?: 0
        require(homeFps in 1..60) { "doppio.homeFps: $homeFpsText (1 to 60)" }
        buildConfigField("int", "HOME_FPS", "$homeFps")
        // The address of the newest release's manifest. A trial of the update card points a
        // release build at a file of its own with -PmanifestUrl=<address>; releaseManifest refuses
        // that. Doppio DEV has no manifest and offers no update (src/debug/AndroidManifest.xml).
        manifestPlaceholders["manifestUrl"] = (findProperty("manifestUrl") as String?)
            ?: "${prop("doppio.repoUrl")}/releases/latest/download/manifest.json"
    }

    // Three apps that can be on one Karoo, each with ids of its own (AppKind in build-logic).
    buildTypes {
        // Doppio DEV: Doppio for whoever works on it, beside the one they ride with.
        getByName("debug") {
            applicationIdSuffix = ".dev"
            // Not debuggable with -Pdoppio.debuggable=false: as fast as a release, for a ride. It
            // installs over a debuggable build and back.
            isDebuggable = (findProperty("doppio.debuggable") as String?) != "false"
            // The screen a debug build's cold start opens when it begins the first run again,
            // e.g. -Pdoppio.debugStart=lang for the setup pages; none opens Welcome.
            val debugStart = (findProperty("doppio.debugStart") as String?).orEmpty()
            require(debugStart.all { it.isLetterOrDigit() }) { "doppio.debugStart: $debugStart" }
            buildConfigField("String", "DEBUG_START", "\"$debugStart\"")
        }
        getByName("release") {
            isMinifyEnabled = false
        }
        // Ride build R0: installs beside Doppio with its own ids (doppio.probe.* in
        // gradle.properties).
        create("probe") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".probe"
            matchingFallbacks += "debug"
        }
    }

    androidResources {
        // Android maps a stored font from the APK and reads what it draws; a compressed one it
        // unpacks into memory whole, all nine files as the process starts (FontBook). The APK is
        // about 3 MB larger for it.
        noCompress += "ttf"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    }

    lint {
        abortOnError = true
        // targetSdk 34 is on purpose: from 35 on, an app that creates a PendingIntent must opt in
        // to background activity launches, and the Karoo runs Android 12.
        disable += "ExpiredTargetSdkVersion"
    }
}

dependencies {
    implementation(project(":karoo-ext"))
    implementation(project(":karoo-doppio-kit"))
    implementation(project(":karoo-doppio-ui"))
    implementation(project(":karoo-doppio-ui-android"))
    implementation(project(":app-core"))
    implementation(project(":app-shell"))
    implementation(project(":app-field"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)
    // The debug tools read the field fixtures on the emulator, and record the screen fixtures.
    debugImplementation(testFixtures(project(":app-core")))
    debugImplementation(testFixtures(project(":app-shell")))
    testImplementation(testFixtures(project(":app-core")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
