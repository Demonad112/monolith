// MONOLITH: Maven Central's CDN (Cloudflare, in front of repo.maven.apache.org and repo1.maven.org) answers
// HTTP 429 to roughly 1 request in 4 from the shared egress IP that cloud sessions use, which broke cold-cache
// builds (KSP / Kotlin plugin jars, Robolectric jars). Google's official Maven Central mirror on GCS served 0 of
// the same requests with 429, so it goes ahead of mavenCentral(), which stays as the fallback for anything the
// mirror lacks (a 404 falls through to the next repository). Dependency verification
// (gradle/verification-metadata.xml) checks every artifact's sha256 whichever repository serves it.
val mavenCentralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"
// pluginManagement {} is evaluated before the rest of this file, so it repeats the URL instead of using the val.

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "MavenCentralGoogleMirror" }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven(mavenCentralMirror) { name = "MavenCentralGoogleMirror" }
        mavenCentral()
    }
}

rootProject.name = "NOOP"
include(":app")
