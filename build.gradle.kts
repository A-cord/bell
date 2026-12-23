// SPDX-License-Identifier: LicenseRef-Mocha-1.0
plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.spotless)
}

subprojects {
    if (name.startsWith("glasmio-")) {
        // Keep vendored library build outputs under Bell's own build directory.
        layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("glasmio/${project.name}"))
        group = "io.github.neoruaa.glasmio"
        version = "0.1.3"
        plugins.withId("com.android.library") {
            extensions.configure<com.android.build.api.dsl.LibraryExtension> {
                compileSdk = 37
                defaultConfig {
                    minSdk = 33
                    ndk {
                        abiFilters +=
                            providers
                                .gradleProperty("bell.abis")
                                .orElse("arm64-v8a")
                                .get()
                                .split(",")
                    }
                }
                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_21
                    targetCompatibility = JavaVersion.VERSION_21
                }
                buildFeatures { compose = true }
            }
        }
    }
    if (name == "glasmio-glass")
        afterEvaluate {
            extensions.configure<com.android.build.api.dsl.LibraryExtension> {
                ndkVersion = "29.0.14206865"
            }
        }
}

spotless {
    kotlin {
        target(
            "shared/src/**/*.kt",
            "android-app/src/**/*.kt",
            "desktop-app/src/**/*.kt",
            "core/*/src/**/*.kt",
        )
        licenseHeader("// SPDX-License-Identifier: LicenseRef-Mocha-1.0")
        ktfmt("0.64").kotlinlangStyle()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target(
            "*.gradle.kts",
            "gradle/*.gradle.kts",
            "android-app/*.gradle.kts",
            "shared/*.gradle.kts",
            "desktop-app/*.gradle.kts",
            "core/*/build.gradle.kts",
        )
        licenseHeader(
            "// SPDX-License-Identifier: LicenseRef-Mocha-1.0",
            "^(plugins|pluginManagement|import)",
        )
        ktfmt("0.64").kotlinlangStyle()
        trimTrailingWhitespace()
        endWithNewline()
    }
    format("metadata") {
        target(
            ".github/**/*.yml",
            "gradle.properties",
            ".gitignore",
            ".editorconfig",
            "android-app/*.pro",
        )
        trimTrailingWhitespace()
        endWithNewline()
    }
}

tasks.named("check") {
    dependsOn(":shared:jvmTest", ":android-app:lintPerformance")
}

val bellSourceFiles =
    files(
        fileTree("android-app/src") { include("**/*.kt", "**/*.java", "**/*.xml") },
        fileTree("shared/src") { include("**/*.kt", "**/*.java", "**/*.xml") },
        fileTree("desktop-app/src") { include("**/*.kt", "**/*.java", "**/*.xml") },
        fileTree("core/domain/src") { include("**/*.kt", "**/*.java", "**/*.xml") },
        fileTree("core/data/src") { include("**/*.kt", "**/*.java", "**/*.xml") },
        fileTree("core/playback/src") { include("**/*.kt", "**/*.java", "**/*.xml") },
        file("build.gradle.kts"),
        file("settings.gradle.kts"),
        file("android-app/build.gradle.kts"),
        file("shared/build.gradle.kts"),
        file("desktop-app/build.gradle.kts"),
        file("core/domain/build.gradle.kts"),
        file("core/data/build.gradle.kts"),
        file("core/playback/build.gradle.kts"),
    )

val applyBellSourceHeaders =
    tasks.register("applyBellSourceHeaders") {
        group = "formatting"
        description = "Adds Bell SPDX headers to Bell-owned source files."
        inputs.files(bellSourceFiles)
        outputs.upToDateWhen { false }
        doLast {
            bellSourceFiles.files.forEach { sourceFile ->
                val isXml = sourceFile.extension.equals("xml", ignoreCase = true)
                val header =
                    if (isXml) "<!-- SPDX-License-Identifier: LicenseRef-Mocha-1.0 -->"
                    else "// SPDX-License-Identifier: LicenseRef-Mocha-1.0"
                val original = sourceFile.readText(Charsets.UTF_8)
                val bom = if (original.startsWith('\uFEFF')) "\uFEFF" else ""
                val body = original.removePrefix(bom)
                val hasHeader =
                    if (isXml) {
                        body.startsWith(header) ||
                            Regex(
                                    "^<\\?xml\\b[^?]*\\?>\\r?\\n" +
                                        Regex.escape(header) +
                                        "(?:\\r?\\n|$)"
                                )
                                .containsMatchIn(body)
                    } else {
                        body.startsWith(header)
                    }
                if (hasHeader) return@forEach

                val lineEnding =
                    when {
                        body.contains("\r\n") -> "\r\n"
                        body.contains('\n') -> "\n"
                        body.contains('\r') -> "\r"
                        else -> System.lineSeparator()
                    }
                val updated =
                    if (isXml) {
                        val declaration = Regex("^<\\?xml\\b[^?]*\\?>").find(body)
                        if (declaration == null) {
                            header + lineEnding + body
                        } else {
                            val newlineIndex = body.indexOf('\n', declaration.range.last + 1)
                            if (newlineIndex < 0) {
                                body.substring(0, declaration.range.last + 1) +
                                    lineEnding +
                                    header +
                                    lineEnding +
                                    body.substring(declaration.range.last + 1)
                            } else {
                                val declarationEnd =
                                    if (newlineIndex > 0 && body[newlineIndex - 1] == '\r')
                                        newlineIndex - 1
                                    else newlineIndex
                                body.substring(0, declarationEnd) +
                                    lineEnding +
                                    header +
                                    lineEnding +
                                    body.substring(newlineIndex + 1)
                            }
                        }
                    } else {
                        header + lineEnding + body
                    }
                sourceFile.writeText(bom + updated, Charsets.UTF_8)
            }
        }
    }

val checkBellSourceHeaders =
    tasks.register("checkBellSourceHeaders") {
        group = "verification"
        description = "Checks Bell-owned source headers without modifying files."
        inputs.files(bellSourceFiles)
        doLast {
            val missing =
                bellSourceFiles.files.filter { sourceFile ->
                    val isXml = sourceFile.extension.equals("xml", ignoreCase = true)
                    val header =
                        if (isXml) "<!-- SPDX-License-Identifier: LicenseRef-Mocha-1.0 -->"
                        else "// SPDX-License-Identifier: LicenseRef-Mocha-1.0"
                    val body = sourceFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
                    val hasHeader =
                        if (isXml) {
                            body.startsWith(header) ||
                                Regex(
                                        "^<\\?xml\\b[^?]*\\?>\\r?\\n" +
                                            Regex.escape(header) +
                                            "(?:\\r?\\n|$)"
                                    )
                                    .containsMatchIn(body)
                        } else {
                            body.startsWith(header)
                        }
                    !hasHeader
                }
            if (missing.isNotEmpty()) {
                throw GradleException(
                    "Missing Bell SPDX headers:\n" +
                        missing.joinToString("\n") {
                            " - ${rootDir.toPath().relativize(it.toPath())}"
                        }
                )
            }
        }
    }

val checkBellWildcardImports =
    tasks.register("checkBellWildcardImports") {
        group = "verification"
        description = "Checks Bell-owned Kotlin sources for wildcard imports."
        inputs.files(bellSourceFiles)
        doLast {
            val wildcardImport = Regex("(?m)^\\s*import\\s+[^\\s;]+\\.\\*\\s*$")
            val violations =
                bellSourceFiles.files
                    .filter { it.extension == "kt" }
                    .flatMap { sourceFile ->
                        val source = sourceFile.readText(Charsets.UTF_8)
                        wildcardImport
                            .findAll(source)
                            .map { match ->
                                val line = source.take(match.range.first).count { it == '\n' } + 1
                                "${rootDir.toPath().relativize(sourceFile.toPath())}:$line"
                            }
                            .toList()
                    }
            if (violations.isNotEmpty()) {
                throw GradleException(
                    "Wildcard imports are not allowed in Bell-owned Kotlin sources:\n" +
                        violations.joinToString("\n") { " - $it" }
                )
            }
        }
    }

tasks
    .matching { name.startsWith("spotless") && name.endsWith("Check") }
    .configureEach {
        dependsOn(checkBellSourceHeaders)
    }

tasks.named("check") { dependsOn(checkBellSourceHeaders) }

tasks
    .matching { name.startsWith("spotless") && name.endsWith("Check") }
    .configureEach {
        dependsOn(checkBellWildcardImports)
    }

tasks.named("check") {
    dependsOn(checkBellWildcardImports, ":core:data:jvmTest")
}
