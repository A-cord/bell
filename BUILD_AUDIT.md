# Bell × Accord integration build audit

## Applied correction

The four phonetics artifacts are now declared through the project-level Gradle dependency handler, targeting `commonMainImplementation`:

- `lyrics-phonetics-runtime`
- `lyrics-phonetics-data-mandarin`
- `lyrics-phonetics-data-cantonese`
- `lyrics-phonetics-data-japanese`

Each dependency excludes the published `com.mocharealm.accompanist:lyrics-core` artifact because Bell includes the Accord lyrics-core source as `:accord-lyrics-core`.

This deliberately avoids calling `add("implementation", ...)` from inside a Kotlin Multiplatform source-set dependency block, where `add` resolves to the Kotlin source-set collection method rather than Gradle's dependency handler.

## Static checks completed

- All 16 XML files parsed successfully.
- `gradle/libs.versions.toml` parsed successfully.
- The default strings resource has 374 string IDs and no duplicate IDs.
- All string resources referenced by `DeviceMusicLibrary.kt` exist.
- Both vendored Accord modules have build scripts and are included in `settings.gradle.kts`.
- The incorrect source-set `add("implementation", ...)` declarations are absent.
- Exactly four project-level `commonMainImplementation` dependency declarations are present.
- The package archive was checked for ZIP integrity.

## Not verified

A Gradle build could not be run in the inspection environment because the Gradle 9.9.2 wrapper distribution could not be downloaded: DNS/network access to `services.gradle.org` was unavailable. Therefore this audit does not claim that Kotlin/Android compilation or the requested GitHub Actions tasks pass.

Run the repository's normal CI workflow after applying this archive. Any remaining compiler or dependency-resolution failures must be fixed against the actual CI output; static inspection cannot guarantee a clean build.

## Known runtime scope

The MediaStore device library is currently screen-scoped and uses `MediaPlayer` locally. It is not integrated into Bell's background playback service, notification controls, or server playback queue. This is a runtime feature limitation, not a Gradle validation result.
