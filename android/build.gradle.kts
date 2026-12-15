// Root build file — declares plugin versions once; applied per-module in app/build.gradle.kts.
// Keep these versions aligned with the shared contract:
//   Android Gradle Plugin 8.x · Kotlin 2.0.x · KSP matched to the Kotlin version · Room 2.6.x.
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    // MONOLITH L2: since Kotlin 2.0 the Compose compiler ships with Kotlin as this Gradle plugin
    // (replaces composeOptions.kotlinCompilerExtensionVersion); its version is the Kotlin version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    // KSP version is <kotlinVersion>-<kspVersion>; must track the Kotlin version exactly.
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}
