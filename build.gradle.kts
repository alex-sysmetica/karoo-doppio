plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    // The build folders, checkModuleGraph, parityCheck and the strict test switches (build-logic/).
    id("doppio.root")
}
