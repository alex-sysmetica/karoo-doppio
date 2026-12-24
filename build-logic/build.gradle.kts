plugins {
    `kotlin-dsl`
}

dependencies {
    // AGP's public API, to compile against. At run time the build's own AGP provides it.
    compileOnly(libs.android.gradle.api)
    testImplementation(libs.junit)
}

tasks.test {
    // What ReleaseManifestTest reads outside this build: without them Gradle would call the tests
    // up to date after a change to a page picture or to the page's text alone.
    inputs.files(
        "../gradle.properties",
        fileTree("../docs/store"),
        "../karoo-ext/src/main/kotlin/io/hammerhead/karooext/models/KarooAppManifest.kt",
    ).withPathSensitivity(PathSensitivity.RELATIVE)
    // As keepTestsOutOfTheBuildCache does for the modules' tests: this build cannot apply it.
    outputs.doNotCacheIf("a test may read files that are no input of its task") { true }
}

gradlePlugin {
    plugins {
        register("doppioRoot") {
            id = "doppio.root"
            implementationClass = "com.alex.karoo.doppio.buildlogic.DoppioRootPlugin"
        }
        register("doppioApp") {
            id = "doppio.app"
            implementationClass = "com.alex.karoo.doppio.buildlogic.DoppioAppPlugin"
        }
    }
}
