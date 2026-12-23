# Bell × Accord integration build audit

## Latest build-script correction

The four phonetics artifacts are declared inside `kotlin.sourceSets.commonMain.dependencies` using Maven string coordinates and the version read from `libs.versions.phonetics`. Each dependency excludes its published `lyrics-core` transitive dependency so Bell resolves the locally vendored `:accord-lyrics-core` module consistently.

The string coordinates are deliberate. The earlier version-catalog `Provider<MinimalExternalModuleDependency>` form could not be passed to the dependency-configuration overload used to attach `exclude(...)`; those minimal dependencies are immutable. The previous `add("implementation", ...)` form was also invalid inside the Kotlin source-set dependency collection. The current declarations use the source-set `implementation(String)` form with a per-dependency exclusion.

The Android host module's `DeviceMusicLibrary.kt` imports Compose Runtime, Foundation, Material 3 and Compose Resources directly. Those Compose dependencies are exposed from `shared` with `api(...)` so the Android host receives them on its compile classpath through `implementation(project(":shared"))`.

## Static checks completed

- All 16 XML files parsed successfully.
- `gradle/libs.versions.toml` parsed successfully.
- The default strings resource has 374 IDs with no duplicate IDs.
- String resource references across the Kotlin source tree were checked against the default strings resource; no missing IDs were found.
- All 574 Kotlin files were scanned for missing `Res.string` references and forbidden wildcard imports; no issues were found.
- The modified Kotlin files were passed through the standalone Kotlin parser. It reported no parser/syntax diagnostics; type checking is not possible without Bell's Android, Compose and Kotlin Multiplatform classpaths.
- The changed Kotlin call chains were checked: `PlayerScreen` → `PlayerPanelContent` → `PlayerLyricsPanel`; `PlayerScreen` → `PlayerArtworkHeader`; `BellPlayerOverlay` → `AmbientArtwork` → `MusicMeshBackground`.
- The new lyrics projects have build scripts, source files and retained license files, and are included in `settings.gradle.kts`.
- The four phonetics dependency coordinates and their `0.1.0` version were checked against published Maven Central metadata.
- The four phonetics artifacts use string-coordinate declarations with per-artifact exclusions. The Kotlin Gradle Plugin API explicitly provides `implementation(String, ExternalModuleDependency.() -> Unit)`, which is the form used here.
- Compose Runtime, Foundation, Material 3 and Compose Resources are exported from `shared` because the Android host references these APIs directly.
- The archive passed ZIP integrity validation.

## Not verified

A full Gradle configuration/build could not be run in this inspection environment. The Gradle 9.9.2 wrapper attempted to download from `services.gradle.org`, but DNS resolution failed with `UnknownHostException`. Standalone `kotlinc` does not have the Android, Compose, Kotlin Multiplatform or Gradle plugin classpaths and therefore cannot replace the project's Gradle compile.

Consequently this package is **statically audited but not build-verified**. I cannot guarantee that the exact GitHub Actions command will pass until that command runs with the repository's Android SDK/NDK, initialized Git submodules, Gradle 9.9.2 and dependency repositories available. Existing deprecation notices in Gradle are warnings, not the reported fatal error.

## Known runtime scope

The MediaStore device library is currently screen-scoped and uses `MediaPlayer` locally. It is not integrated into Bell's background playback service, notification controls, or server playback queue. This is a runtime feature limitation, not a Gradle validation result.
