# Bell UI performance update

This update targets avoidable Compose work during normal playback. It does not change the visual design or animation behavior.

## Changes

- Replaced the full `PlayerState` passed into every retained page with a small page projection containing only the values pages actually read: current item, paused state, AutoMix, and manual queue count.
- Memoized the page and header contexts so playback-position updates do not recreate those contexts when page-relevant data has not changed.
- Stabilized the `LocalSearchResultMenu` provider. It is backed by a static CompositionLocal, so recreating its lambda on each playback update could invalidate consumers throughout the navigation subtree.
- Stabilized navigation callbacks, the page/header/background slots, the sidebar model, and the mini-player slot. The mini-player reads the latest playback state inside its own composition scope, so progress and controls remain live without passing the whole changing state into every page.
- Memoized route titles, collection menu models, and the recently-added layout menu; cached the artwork loader callback and player overlay actions.
- Replaced the queue's per-composition `(from until to).toList()` allocation with the lazy-list count overload and stable index mapping.
- Declared the unsynced lyric row content type while retaining its existing index identity.

## Preserved

- No animation durations, easing curves, spring parameters, alpha/scale curves, transition specs, drag thresholds, or gesture logic were changed.
- The frame-driven playback clock remains frame-driven so the progress indicator and timed lyrics retain their existing update cadence.
- The existing ARM64 default (`arm64-v8a`) and the existing refresh-rate preference code are unchanged.

## Validation limits

- Source-level parser check: no Kotlin syntax/parser diagnostics in the changed files.
- The Gradle compile could not be run here: the wrapper tried to download Gradle 9.9.2, but the environment could not resolve `services.gradle.org`.
- No physical-device Macrobenchmark/FrameMetrics/Perfetto run was available. This is therefore a source optimization, not a measured guarantee of zero dropped frames. Device performance still depends on GPU load, thermal state, Android scheduling, refresh-rate policy, and the specific device.
