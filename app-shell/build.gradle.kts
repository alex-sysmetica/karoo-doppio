// Doppio's screens as pure functions on the UI kit: plain Kotlin, tested on the JVM.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
}

java {
    sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(libs.versions.java.get()))
    }
}

dependencies {
    api(project(":app-core"))
    api(project(":karoo-doppio-ui"))
    testImplementation(libs.junit)
    // The recorder writes and the screen tests read fixture JSON: the library only, no plugin.
    testFixturesImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.serialization.json)
}

// `-Pdoppio.recordTo=<folder>`: ScreenRecorderTest writes a recording made with stand-in
// measurements there, for work on the harness. The fixtures come from the emulator alone.
// `-Pdoppio.fixturesFrom=<folder>`: the screen tests read the fixtures from that folder instead
// of the synced test resources, to try a recording before it is synced.
tasks.test {
    providers.gradleProperty("doppio.recordTo").orNull
        ?.let { systemProperty("doppio.record.out", it) }
    providers.gradleProperty("doppio.fixturesFrom").orNull
        ?.let { systemProperty("doppio.fixtures.screens", it) }
}

// `./gradlew fixtureDiff -Pold=<folder> -Pnew=<folder>`: what changed between two screen
// recordings, as Markdown for a pull request (record.FixtureDiff). Ids and counts only.
tasks.register<JavaExec>("fixtureDiff") {
    group = "verification"
    description = "Prints what changed between two screen fixture recordings."
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass.set("com.alex.karoo.doppio.app.shell.record.FixtureDiff")
    args(
        providers.gradleProperty("old").orElse("").get(),
        providers.gradleProperty("new").orElse("").get(),
    )
}
