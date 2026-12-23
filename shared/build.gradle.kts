// SPDX-License-Identifier: LicenseRef-Mocha-1.0
import java.io.File

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
    id("com.android.kotlin.multiplatform.library")
    id("com.mocharealm.licenser")
}

thirdParty {
    projects {
        register("androidx") {
            include("androidx.*:*")
            name = "AndroidX"
            repository = "https://android.googlesource.com/platform/frameworks/support"
        }
        register("compose-multiplatform") {
            include("org.jetbrains.compose:*")
            include("org.jetbrains.compose.*:*")
            include("org.jetbrains.androidx.*:*")
            name = "Compose Multiplatform"
            repository = "https://github.com/JetBrains/compose-multiplatform"
        }
        register("patched-compose-ui") {
            val source = rootProject.file("vendor/androidx")
            name = "AndroidX Compose UI (Bell patch)"
            version =
                source.resolve("libraryversions.toml").useLines { lines ->
                    lines
                        .first { it.startsWith("COMPOSE = ") }
                        .substringAfter('"')
                        .substringBefore('"')
                }
            repository = "https://github.com/6xingyv/androidx"
            license("Apache-2.0")
            licenseFile = source.resolve("LICENSE.txt")
        }
        register("glasmio") {
            name = "Glasmio"
            version =
                rootProject.file("vendor/Glasmio/gradle.properties").useLines { lines ->
                    lines.first { it.startsWith("VERSION_NAME=") }.substringAfter('=')
                }
            repository = "https://github.com/NEORUAA/Glasmio"
            license("Apache-2.0")
            licenseFile = rootProject.file("vendor/Glasmio/LICENSE")
            noticeFile(rootProject.file("vendor/Glasmio/THIRD_PARTY_NOTICES.md"))
        }
        register("miniaudio") {
            name = "miniaudio"
            version =
                rootProject.file("vendor/foundation-audio/zig/vendor/miniaudio.h").useLines { lines
                    ->
                    lines
                        .filter { it.startsWith("#define MA_VERSION_") }
                        .take(3)
                        .joinToString(".") { it.trim().substringAfterLast(' ').trim() }
                }
            repository = "https://github.com/mackron/miniaudio"
            license("MIT-0 OR Unlicense")
            licenseFile = rootProject.file("vendor/foundation-audio/zig/vendor/MINIAUDIO-LICENSE")
        }
        register("ffmpeg") {
            val source = rootProject.file("vendor/foundation-audio/third_party/ffmpeg")
            name = "FFmpeg"
            version = source.resolve("RELEASE").readText().trim()
            repository = "https://github.com/FFmpeg/FFmpeg"
            license("LGPL-2.1-or-later")
            licenseFile = source.resolve("COPYING.LGPLv2.1")
            noticeFile(source.resolve("LICENSE.md"))
        }
    }
}

val generateThirdPartyLicenses =
    tasks.named<com.mocharealm.licenser.GenerateTask>("generateThirdPartyLicenses")
val prepareLicenseResources =
    tasks.register<Sync>("prepareLicenseResources") {
        from(layout.projectDirectory.dir("src/commonMain/composeResources"))
        from(generateThirdPartyLicenses.flatMap { it.noticesDirectory }) { into("files") }
        into(layout.buildDirectory.dir("generated/thirdParty/composeResources"))
    }

// Use string coordinates for phonetics artifacts so the per-dependency exclude
// action configures mutable external dependencies instead of immutable catalog objects.
val phoneticsVersion = libs.versions.phonetics.get()

tasks.withType<Test>().configureEach {
    val nativeDir =
        providers.gradleProperty("desktopAudioDir").orElse("vendor/foundation-audio").get()
    val audioDir = rootProject.file(nativeDir)
    jvmArgs(
        "-Djna.library.path=${audioDir.resolve("zig-out/bin")}${File.pathSeparator}${audioDir.resolve("ffmpeg-windows-shared/bin")}",
        "-Djellify.cacheDir=${temporaryDir.resolve("media")}",
    )
    environment(
        "PATH",
        audioDir.resolve("ffmpeg-windows-shared/bin").path +
            File.pathSeparator +
            System.getenv("PATH"),
    )
}

kotlin {
    jvmToolchain(21)
    android {
        namespace = "com.mocharealm.bell.shared"
        compileSdk = 37
        minSdk = 33
        androidResources.enable = true
    }
    jvm()
    sourceSets {
        commonMain.dependencies {
            api(project(":core:domain"))
            api(project(":core:playback"))
            // The Android application module also hosts DeviceMusicLibrary and therefore
            // compiles against these Compose APIs and Compose Resources directly.
            api(compose.runtime)
            api(compose.foundation)
            implementation(compose.animation)
            api(compose.material3)
            api(compose.components.resources)
            implementation(libs.reorderable)
            implementation(libs.coroutines.core)
            implementation(libs.koin.core)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            api(project(":accord-lyrics-core"))
            api(project(":accord-lyrics-ui"))
            implementation("com.mocharealm.accompanist:lyrics-phonetics-runtime:$phoneticsVersion") {
                exclude(group = "com.mocharealm.accompanist", module = "lyrics-core")
            }
            implementation("com.mocharealm.accompanist:lyrics-phonetics-data-mandarin:$phoneticsVersion") {
                exclude(group = "com.mocharealm.accompanist", module = "lyrics-core")
            }
            implementation("com.mocharealm.accompanist:lyrics-phonetics-data-cantonese:$phoneticsVersion") {
                exclude(group = "com.mocharealm.accompanist", module = "lyrics-core")
            }
            implementation("com.mocharealm.accompanist:lyrics-phonetics-data-japanese:$phoneticsVersion") {
                exclude(group = "com.mocharealm.accompanist", module = "lyrics-core")
            }
        }
        androidMain {
            kotlin.srcDir("src/jvmSharedMain/kotlin")
            dependencies {
                implementation(libs.ktor.client.okhttp)
                implementation(libs.shapes)
                implementation(project(":glasmio-scaffold"))
                implementation(libs.androidx.activity.compose)
            }
        }
        jvmMain {
            kotlin.srcDir("src/jvmSharedMain/kotlin")
        }
        jvmMain.dependencies {
            implementation(libs.icu4j)
            implementation(libs.ktor.client.cio)
            implementation(libs.jna)
            implementation(libs.jna.platform)
        }
        jvmTest.dependencies {
            runtimeOnly(compose.desktop.currentOs)
            runtimeOnly(libs.coroutines.swing)
        }
        commonTest.dependencies {
            implementation(project(":core:data"))
            implementation(kotlin("test"))
            implementation(libs.ktor.client.mock)
            implementation(libs.coroutines.test)
        }
    }
}

compose.resources {
    customDirectory("commonMain", layout.dir(prepareLicenseResources.map { it.destinationDir }))
    publicResClass = true
    packageOfResClass = "com.mocharealm.bell.resources"
}

val generatedTranslationContributorsDir =
    layout.buildDirectory.dir("generated/translation-contributors/commonMain/kotlin")
val generatedTranslationContributorsFile = generatedTranslationContributorsDir.map {
    it.file("com/mocharealm/bell/ui/screen/settings/GeneratedTranslationContributors.kt")
}
val translationContributorsReport =
    layout.buildDirectory.file("reports/translation-contributors.txt")

kotlin.sourceSets.getByName("commonMain").kotlin.srcDir(generatedTranslationContributorsDir)

val generateTranslationContributors =
    tasks.register("generateTranslationContributors") {
        val resourceFiles = fileTree("src/commonMain/composeResources") {
            include("values*/strings.xml")
        }
        inputs.files(resourceFiles)
        outputs.file(generatedTranslationContributorsFile)
        outputs.file(translationContributorsReport)
        outputs.upToDateWhen { false }

        doLast {
            data class CommitChanges(
                val hash: String,
                val author: String,
                val email: String,
                val subject: String,
                val paths: MutableList<String> = mutableListOf(),
            )

            fun normalizeLocale(locale: String): String =
                locale.replace('+', '-').replace(Regex("-r([A-Z]{2})$"), "-$1")

            fun localeForResource(path: String): String? {
                val match =
                    Regex("(?:^|/)values(?:-([^/]+))?/strings\\.xml$").find(path.replace('\\', '/'))
                        ?: return null
                val suffix = match.groups[1]?.value.orEmpty()
                if (suffix.isEmpty()) return "en"
                val locale = normalizeLocale(suffix)
                val language = locale.substringBefore('-')
                return locale.takeIf { language.length in 2..3 && language.all(Char::isLetter) }
            }

            val contributors = sortedMapOf<String, MutableMap<String, String>>()
            val localizationCommits =
                sortedMapOf<String, MutableMap<String, MutableList<CommitChanges>>>()
            val authorCommits = sortedMapOf<String, String>()
            var currentCommit: CommitChanges? = null

            fun record(commit: CommitChanges?) {
                if (commit == null || commit.author.isBlank()) return
                if (
                    commit.author.equals("Locus", ignoreCase = true) ||
                        commit.email.contains("locus.mocharealm.com", ignoreCase = true)
                )
                    return
                val pathLocales = commit.paths.mapNotNull(::localeForResource).toSet()
                val explicitLocale =
                    Regex("^l10n\\(([^)]+)\\):")
                        .find(commit.subject)
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.let(::normalizeLocale)
                if (explicitLocale != null) {
                    val identity =
                        commit.email.trim().lowercase().ifBlank { commit.author.lowercase() }
                    localizationCommits
                        .getOrPut(explicitLocale) { sortedMapOf() }
                        .getOrPut(identity) { mutableListOf() }
                        .add(commit)
                }
                // Translation updates can be committed alongside code or other assets.
                // Count each locale whose strings file changed in the commit.
                val locales = pathLocales + listOfNotNull(explicitLocale)
                if (locales.isEmpty()) return
                val identity = commit.email.trim().lowercase().ifBlank { commit.author.lowercase() }
                authorCommits.putIfAbsent(identity, commit.hash)
                locales.forEach { locale ->
                    val authors = contributors.getOrPut(locale) { sortedMapOf() }
                    if (identity !in authors) authors[identity] = commit.author.trim()
                }
            }

            val gitLog = runCatching {
                val process =
                    ProcessBuilder(
                            "git",
                            "log",
                            "HEAD",
                            "--format=@@@%H%x09%aN%x09%aE%x09%s",
                            "--name-only",
                            "--diff-filter=ACMR",
                        )
                        .directory(rootProject.projectDir)
                        .redirectErrorStream(true)
                        .start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                check(process.waitFor() == 0) { output }
                output
            }
                .onFailure {
                    logger.warn("Could not read translation history from Git: ${it.message}")
                }
                .getOrDefault("")

            gitLog.lineSequence().forEach { line ->
                if (line.startsWith("@@@")) {
                    record(currentCommit)
                    val fields = line.removePrefix("@@@").split('\t', limit = 4)
                    currentCommit =
                        if (fields.size == 4) {
                            CommitChanges(fields[0], fields[1], fields[2], fields[3])
                        } else {
                            null
                        }
                } else if (line.isNotBlank()) {
                    currentCommit?.paths?.add(line.trim())
                }
            }
            record(currentCommit)

            val remoteUrl = runCatching {
                val process =
                    ProcessBuilder("git", "remote", "get-url", "origin")
                        .directory(rootProject.projectDir)
                        .redirectErrorStream(true)
                        .start()
                val output = process.inputStream.bufferedReader().use { it.readText().trim() }
                check(process.waitFor() == 0) { output }
                output
            }
                .getOrDefault("")
            val githubRepository =
                remoteUrl
                    .substringAfter("github.com/", remoteUrl.substringAfter("github.com:", ""))
                    .removeSuffix(".git")
                    .trimEnd('/')
                    .takeIf { it.count { character -> character == '/' } == 1 }

            fun githubUsername(commitHash: String): String? {
                val repository = githubRepository ?: return null
                return runCatching {
                    val process =
                        ProcessBuilder(
                                "gh",
                                "api",
                                "repos/$repository/commits/$commitHash",
                                "--jq",
                                ".author.login // empty",
                            )
                            .directory(rootProject.projectDir)
                            .redirectErrorStream(true)
                            .start()
                    val output = process.inputStream.bufferedReader().use { it.readText().trim() }
                    check(process.waitFor() == 0) { output }
                    output.takeIf(String::isNotBlank)
                }
                    .getOrNull()
            }

            fun usernameFromNoreplyEmail(identity: String): String? =
                Regex("""(?:\d+\+)?([^@]+)@users\.noreply\.github\.com""")
                    .find(identity)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.takeIf(String::isNotBlank)

            val usernamesByIdentity = authorCommits.mapValues { (identity, hash) ->
                githubUsername(hash)
                    ?: usernameFromNoreplyEmail(identity)
                    ?: contributors.values.firstNotNullOfOrNull { it[identity] }
                    ?: identity
            }
            contributors.values.forEach { authors ->
                authors.replaceAll { identity, author -> usernamesByIdentity[identity] ?: author }
            }

            val supportedLocales = resourceFiles.files
                .mapNotNull { localeForResource(it.invariantSeparatorsPath) }
                .distinct()
                .sorted()
            val reportLocales = (supportedLocales + contributors.keys).distinct()
            val source = buildString {
                appendLine("// SPDX-License-Identifier: LicenseRef-Mocha-1.0")
                appendLine("package com.mocharealm.bell.ui.screen.settings")
                appendLine()
                appendLine("internal object GeneratedTranslationContributors {")
                appendLine("    val byLocale: Map<String, List<String>> = mapOf(")
                contributors.forEach { (locale, authors) ->
                    val names =
                        authors.values.distinct().sorted().joinToString(", ") { name ->
                            "\"${name.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\${'$'}")}\""
                        }
                    appendLine("        \"$locale\" to listOf($names),")
                }
                appendLine("    )")
                appendLine("}")
            }
            generatedTranslationContributorsFile.get().asFile.apply {
                parentFile.mkdirs()
                if (!exists() || readText() != source) writeText(source)
            }
            translationContributorsReport.get().asFile.apply {
                parentFile.mkdirs()
                writeText(
                    buildString {
                        appendLine("Translation contributors from reachable Git history")
                        reportLocales.forEach { locale ->
                            val authors = contributors[locale].orEmpty()
                            val names = authors.values.distinct().sorted()
                            appendLine("$locale (${authors.size}): ${names.joinToString(", ")}")
                        }
                        appendLine()
                        appendLine("Explicit l10n commits by language and author")
                        localizationCommits.forEach { (locale, authors) ->
                            authors.forEach { (identity, commits) ->
                                val author = contributors[locale]?.get(identity) ?: identity
                                appendLine("$locale / $author (${commits.size} commits)")
                                commits
                                    .sortedBy { it.hash }
                                    .forEach { commit ->
                                        appendLine("  ${commit.hash} ${commit.subject}")
                                    }
                            }
                        }
                    }
                )
            }
            logger.lifecycle(
                "Generated translation contributor records for ${contributors.size} languages"
            )
            reportLocales.forEach { locale ->
                logger.lifecycle(
                    "Translation contributors [$locale]: ${contributors[locale]?.size ?: 0}"
                )
            }
        }
    }

tasks.configureEach {
    if (name.startsWith("compile") && (!name.contains("Java") || name.contains("Kotlin"))) {
        dependsOn(generateTranslationContributors)
    }
}
