// SPDX-License-Identifier: LicenseRef-Mocha-1.0
pluginManagement {
    includeBuild("vendor/licenser")

    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        if (providers.gradleProperty("localMavenRepo").isPresent) {
            maven {
                url = uri(providers.gradleProperty("localMavenRepo").get())
                content { includeGroupByRegex("com\\.mocharealm.*") }
            }
        }
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "Bell"

// Kotlin LSP resolves all included AndroidX subprojects, including unpublished tooling artifacts.
if (!providers.gradleProperty("bell.usePublishedComposeUi").map(String::toBoolean).getOrElse(false)) {
    includeBuild("vendor/androidx") {
        dependencySubstitution {
            listOf("ui", "ui-graphics").forEach { artifact ->
                substitute(module("androidx.compose.ui:$artifact"))
                    .using(project(":compose:ui:$artifact"))
                substitute(module("androidx.compose.ui:$artifact-android"))
                    .using(project(":compose:ui:$artifact"))
            }
        }
    }
}

include(":core:domain", ":core:data", ":core:playback")

project(":core:domain").projectDir = file("core/domain")

project(":core:data").projectDir = file("core/data")

project(":core:playback").projectDir = file("core/playback")

include(":shared", ":android-app", ":desktop-app")

listOf("core", "glass", "icons", "ui", "scaffold").forEach {
    include(":glasmio-$it")
    project(":glasmio-$it").projectDir = file("vendor/Glasmio/glasmio-$it")
}

include(":accord-lyrics-core", ":accord-lyrics-ui")
project(":accord-lyrics-core").projectDir = file("vendor/accord-lyrics-core")
project(":accord-lyrics-ui").projectDir = file("vendor/accord-lyrics-ui")
