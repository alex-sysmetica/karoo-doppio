// The Karoo SDK by Hammerhead: src/ is the folder lib/src of hammerheadnav/karoo-ext on GitHub, at
// the tag 1.1.9, under its own licence (LICENSE, Apache 2.0). Two files are changed and say so
// at their top: internal/Emitter.kt and KarooSystemService.kt.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.hammerhead.karooext"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        buildConfigField("String", "LIB_VERSION", "\"1.1.9\"")
    }

    buildFeatures {
        buildConfig = true
        aidl = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    }

    lint {
        abortOnError = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.timber)
}
