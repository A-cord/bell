# Bell × Accord player port — development notes

> This is an unofficial development fork for source review, testing, and contribution. It is not an official Bell release.

## What changed

### Startup source selection and device music

- `shared/src/commonMain/kotlin/com/mocharealm/bell/ui/screen/login/LoginScreen.kt` removes the standalone **Play music on this device** button. **Local music** is now an option in the Server type selector when the Android host provides the local-library callback; server protocols and API/session models remain unchanged.
- `android-app/src/main/kotlin/com/mocharealm/bell/ui/MainActivity.kt` requests `READ_MEDIA_AUDIO` only after **Local music** is selected. It requests Android's local-network permission only after a server connection is selected (on Android versions that require it).
- `android-app/src/main/kotlin/com/mocharealm/bell/ui/DeviceMusicLibrary.kt` reads the device audio library through MediaStore, loads MediaStore album art with folder/embedded-image fallbacks, and routes local files through Bell's registered `AudioPlayer` rather than Android `MediaPlayer`.
- `android-app/src/main/kotlin/com/mocharealm/bell/ui/LocalAudioLyrics.kt` reads adjacent `.lrc` files and common embedded ID3 USLT, FLAC Vorbis-comment, and MP4 `©lyr` lyric tags. Timestamped lyrics are mapped to Bell's lyric timing units.
- `shared/src/androidMain/kotlin/com/mocharealm/bell/ui/DeviceMusicUi.android.kt` presents local tracks inside Bell's music navigation, artwork cards, mini-player and expanded player UI. Local artwork is also preloaded for the shared mini/expanded-player artwork transition.

### Accord lyrics animation

- `vendor/accord-lyrics-core` and `vendor/accord-lyrics-ui` contain the Apache-2.0 licensed lyrics modules from the supplied Accord archive, with their upstream `LICENSE` files retained.
- `settings.gradle.kts` includes them as local projects; `shared/build.gradle.kts` now depends on those projects rather than a separately downloaded lyrics-core / lyrics-ui pair. The UI module retains the capsule dependency and JitPack repository required by its source.
- `shared/src/commonMain/kotlin/com/mocharealm/bell/ui/screen/player/PlayerLyricsPanel.kt` drives the karaoke view from a frame-interpolated playback clock, applies the Accord-style scroll chain, progress sweep, breathing dots, and scroll timing.
- `shared/src/commonMain/kotlin/com/mocharealm/bell/ui/screen/player/composables/LyricsTypography.kt` matches the supplied Accord Revision 10 host by disabling `kern`, `liga`, and `clig` substitutions during animated glyph reveal, preventing adjacent letters from visually fusing.

### Audio-reactive background, particles, and artwork breathing

- `shared/src/jvmSharedMain/kotlin/com/mocharealm/bell/ui/composables/MusicMesh.kt` draws the Bell-native ambient color fields, bass pulse, and floating particle layer using Bell's existing playback FFT bands. It does not use microphone input.
- `shared/src/commonMain/kotlin/com/mocharealm/bell/ui/screen/settings/SettingsNowPlayingPage.kt` adds independent controls for music reaction, particles, background intensity, reaction sensitivity, particle speed, artwork breathing, and breathing intensity.
- `shared/src/commonMain/kotlin/com/mocharealm/bell/ui/screen/player/PlayerArtworkHeader.kt` applies a low-amplitude breathing scale to the cover while playback is active.
- Settings are stored in Bell's existing client preferences under `player.*` keys. Existing player layout and controls remain in place.

## Build wiring

- Local lyrics projects are `:accord-lyrics-core` and `:accord-lyrics-ui`.
- The JVM lyrics UI source set uses the existing `icu4j` version-catalog dependency for word and line boundary handling.
- The Android target uses Bell's existing compile SDK / minimum SDK settings (37 / 33).
- No Accord exteraGram-derived GPL visualizer code was copied into Bell. The player ambience is a separate Bell-native Compose implementation based on Bell's own playback spectrum API.

## Known scope limits

- Local playback is routed through Bell's registered `AudioPlayer`, including its native file-path decoding path. ALAC decoding depends on the FFmpeg/native audio submodule and must be confirmed with an actual device build and ALAC test file; the supplied ZIP does not include that submodule.
- Local lyrics are read from sidecar LRC files or supported embedded tag containers. Other vendor-specific lyric formats are not guaranteed.
- Local media browsing is Android-only. Jellyfin / Emby / Plex protocol selection, login, and remote-library APIs remain separate and unchanged.
- The Gradle build must be run in an environment with the Gradle 9.9.2 wrapper distribution, Android SDK / NDK, and Bell's existing Git submodules available. The supplied project archive contains the Git submodule pointers but not the four submodule working trees; run `git submodule update --init --recursive` from the repository root before building.

## Third-party licensing and publishing

The vendored Accord lyrics modules retain their Apache License 2.0 notices and license files. The capsule dependency remains an external JitPack dependency. Review all third-party notices before redistribution.

Bell's root `LICENSE` distinguishes a public development fork from an independent modified application release. This repository is marked as an unofficial development fork for source review, testing, and contribution. Do not publish modified APKs, installers, update channels, or other end-user release artifacts without the separate authorization required by the Bell license.

## Particle animation refinement

The player particle layer has been upgraded from a simple upward-drifting dot field to a Bell-native, deterministic particle system with per-particle lifetimes, curved flow paths around the artwork, bass-driven radial kicks, transient sparkles, and soft fade-in/fade-out. It uses the existing live `MusicSpectrum` feed and the existing `player.particles` / `player.particleSpeed` preferences, so no new navigation, settings route, or playback dependency is introduced.

This reproduces the relevant visual behaviour of Accord's media-panel particle effect without copying the exteraGram-derived `RhythmBackground` implementation. That renderer is GPL-3.0-or-later with additional terms (`ADDITIONAL_TERMS.md`), while Bell's own source is under the Mocha License; directly combining those implementations would require a separate licensing review/authorization. The Bell implementation is independently written and remains under Bell's existing source license.
