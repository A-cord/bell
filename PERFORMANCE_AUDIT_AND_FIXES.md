# Bell UI performance audit and targeted fixes

## Scope

Reviewed the supplied ARM64 project source (403 Kotlin files) with focused inspection of the Compose application shell, Android navigation host, player clock/lyrics/queue, artwork loading, and the Home, Library, Search, Albums, Album detail, Artists, Artist detail, Playlists, Songs, Downloaded, and Settings screen implementations. This is a source audit, not a device trace. No source-only inspection can prove a stable 120 FPS or zero dropped frames.

## Changes in this update

1. **Artwork lookup was doing repeated whole-library scans.** Every visible `MusicArtwork` for synthetic `jellify-album:` and `jellify-mix:` items could scan the complete songs/mixes list. Album aspect-ratio fallback could also scan all albums. These scans happened independently per artwork tile and could repeat during recomposition. `MusicArtworkState` now lazily builds first-match indexes once per state snapshot and uses O(1)-average map lookups. First-match behavior is preserved.
2. **Search results recreated artwork state per row.** `MusicSearchResults` previously called `searchState.toMusicArtworkState()` from inside every lazy row. That constructed a new wrapper for each composed result. It now creates one remembered artwork state per library/session snapshot and shares it with rows. `SearchScreen` also remembers its wrapper instead of rebuilding it on unrelated recompositions.
3. **Artist popular tracks did repeated linear index searches.** The first 30 tracks were chunked for the horizontal carousel, then each row called `tracks.indexOfFirst` to recover its index. The list is now built once per track/tablet-layout snapshot with `withIndex()`, so row creation no longer scans the track list. The lazy carousel also has stable page keys and a content type.

## Findings that remain important

- **The playback clock is deliberately frame-driven.** `rememberPlaybackPosition` and the remote equivalent write an `IntState` on every display frame while playing. This supports smooth lyric/progress timing, but any composable that directly reads that state can be invalidated at display refresh rate. Keep those reads isolated to drawing/very small scopes; do not reduce the clock frequency without checking karaoke highlighting and seek/progress behavior. This update does not alter the clock cadence.
- **The player contains expensive visual work by design.** Glass/backdrop effects, shared artwork transitions, offscreen compositing, large image surfaces, and animated gradient/lyrics elements can become GPU-bound on some devices. I have not disabled, simplified, or changed their animation specifications.
- **Navigation retains page entries.** Retained pages can preserve scroll/state, but broad state or CompositionLocal changes can cause work outside the visible page. The prior navigation/state-isolation work in this supplied source is retained. A Perfetto trace is needed to determine whether hidden retained pages are being measured/composed during the user's actual scroll.
- **Artwork decoding is delegated to Coil**, but large artwork, multiple visible image requests, and image upload/compositing can still create GPU/memory pressure. Device traces and memory data are needed before changing request sizes or cache policy.
- **Nested horizontal carousels inside vertical page lists** are used in Artist detail and other content surfaces. They are not inherently wrong, but item complexity and image density should be measured on-device.
- **Tracing modifiers are conditional.** `bellUiTrace` adds custom layout/draw trace sections only while Android tracing is enabled; it is not an always-on per-frame profiler in normal use.

## Explicitly preserved

No animation duration, easing, spring parameter, transition spec, alpha/scale curve, drag threshold, gesture behavior, refresh-rate preference, or ARM64 ABI setting was changed. The frame-driven playback clock was not throttled. No visual feature was removed or downgraded.

## Validation status

- Source-level checks: reviewed the changed call sites and confirmed the per-row `toMusicArtworkState()` and per-track `indexOfFirst` patterns are gone.
- Full Kotlin/Gradle compilation: **not verified**. `./gradlew :shared:compileAndroidMain --offline --no-daemon` could not start because this environment has no Gradle 9.9.2 distribution cached and cannot resolve `services.gradle.org`.
- Device frame pacing: **not measured**. A Perfetto System Trace / FrameTimeline capture while scrolling Library, Artists, Albums, and Search is required to distinguish UI-thread, RenderThread, GPU, image decode, and scheduler bottlenecks. A 120 Hz display setting alone does not establish 120 FPS app rendering.

## Refresh-rate follow-up

- Android now requests both the fastest supported refresh rate and its concrete display-mode ID. It first chooses the fastest mode at the currently active physical resolution, avoiding an unintended resolution downgrade just to reach a higher refresh rate.
- This is still a preference: Android, the device's variable-refresh policy, battery saver, thermal state, and user settings can override it. The actual active mode and app frame cadence must be measured on-device.
- The frame-driven playback clock is not an FPS limiter. `withFrameNanos` waits for the next Compose frame; it does not tell the display to run at a lower rate. In this project the local clock is only active while the expanded player is visible, and the `IntState` is consumed by the player timeline/lyrics rather than the library list. It is therefore not a credible explanation for library scrolling feeling like 30 Hz when the player is collapsed. Throttling it would risk lyric/progress synchronization and is intentionally avoided.
- The Android Library page is a `LazyColumn`. Its scroll path includes a dynamic large-title blur and Glasmio page/backdrop rendering. Those are plausible GPU/compositing costs, but cannot be diagnosed from source alone; they should be confirmed with a Perfetto FrameTimeline capture before visual changes are made.

## Artwork-heavy scrolling follow-up

- No app-wide 30 FPS limiter was found in the navigation or lazy-list scroll path. The Android window requests the fastest supported display mode; the system may still choose a different mode.
- `MusicArtwork` previously created a coroutine-backed catalogue-lookup state for every tile, even when ordinary item metadata meant no lookup was needed. Tiles that do not need an index now reuse a shared immutable null state and do not subscribe to the full songs/albums/mixes snapshots.
- Artwork request widths now use tighter reusable buckets with a small overscan and never exceed the previous bucket. This avoids requests such as 256px for a roughly 147px thumbnail and 600px for a roughly 410px album tile, reducing decode and texture-upload work without changing displayed layout or animation specs.
- These are source-level reductions. The actual frame-time improvement remains unmeasured until the same artwork-heavy scroll is captured with Perfetto FrameTimeline on the target device.

## Final artwork-heavy scroll pass (Dec 25)

- Compared the artwork path used by the Artists list (48dp artwork, no elevation, no shared-artwork source key) with the album-grid path (`AlbumTile`, large square artwork, shared-artwork source key, and a per-tile shadow elevation).
- Found a concrete rendering-cost difference: every regular album tile requested a 2dp shadow on its clipped artwork graphics layer. Several visible large covers therefore incur additional shadow rendering while the list scrolls. Normal album tiles now use zero elevation; the compact pinned-card variant retains its existing 5dp elevation. This does not change animation specs, image content, or navigation behavior.
- Rechecked the project for explicit 30 FPS/frame-delay caps in Kotlin/Java/XML/Kotlin Gradle sources. No app-wide navigation or LazyColumn 30 FPS limiter was found. The mesh renderer is vsync-driven; the audio-spectrum sampling comment is not a UI frame-rate cap.
- Rechecked `NativeMusicPage`: the large-title collapse/blur values are read in graphics-layer blocks rather than composition, and the standard page path has top-bar blur disabled unless a screen explicitly opts in. No additional animation changes were made.
- Build validation attempted with `./gradlew :shared:compileAndroidMain --no-daemon`; it could not start because this environment cannot resolve `services.gradle.org` to download the configured Gradle 9.9.2 distribution. ZIP integrity and source-level checks are run separately. No claim of a successful Gradle build or device FPS measurement is made.
