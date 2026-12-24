# Bell UI performance deep dive — 24 December 2026

## Scope and promise

This pass targets the Android UI hot path across navigation, retained pages, library/search lists, artwork, and the expanding player. The existing animation specifications are intentionally preserved: durations, easing curves, spring stiffness/damping, transition specs, drag thresholds, and gesture behavior were not changed.

This is a source-level optimization pass. It is **not** a claim of zero dropped frames or measured 120 FPS. No physical-device Perfetto FrameTimeline capture or Android Macrobenchmark run was available in this environment.

## Main findings

### 1. High-churn state was reaching too much of the UI

The navigation shell used to observe the full playback state. Engine revision/duration/mix/lyrics updates do not belong in every library or search page. The shell now observes a reduced mini-player projection with `distinctUntilChanged`; the full player subscribes to its full state only while visible/expanded.

Search results are now collected inside the search surface rather than in the navigation host. Search query projection is distinct, and search-only focus/query CompositionLocals are kept off unrelated retained pages.

### 2. Navigation 3 retains pages during transitions

A retained outgoing page previously received fresh root content/background callbacks while catalog/download state changed. Those callbacks close over broad application state. This pass keeps the active page current, but snapshots content/background/header callbacks for inactive retained pages until they become active again. The background CompositionLocal uses the retained callback too; it does not bypass the snapshot.

High-churn screen flows (Home, Search, Artists and relevant detail/player surfaces) are collected only while their page/surface is active. On activation, the latest `StateFlow.value` is used as the initial snapshot before collecting again.

### 3. Scroll-driven reads need to happen outside composition

The collapsing title blur was an outlier: it read animated collapse state in composition while scrolling. The read is deferred into a graphics-layer update, preserving the same blur range and animation progress. Library and Album explicitly disable their expensive top-bar blur; the navigation default is also off. The Home reflection blur is reduced from 48 dp to 8 dp to avoid a large blurred image surface during scrolling.

### 4. Repeated list/artwork work

The prior artwork pass introduced reusable lookup indexes and larger Coil caches, limited decode concurrency, and combined per-cover shadow/clipping layers. This pass adds stable content types to additional Lazy lists (Home cards, Songs rows, Search results, Artist album cards). Stable keys/content types let Compose reuse compatible lazy slots rather than treating each row type as unrelated.

Artists sorting/grouping and artwork-index construction are performed off the UI thread in the existing optimized paths. The Home reflection and artwork drawing paths were inspected for avoidable blur/layer cost.

### 5. Player transition competed with its own content

The player surface is kept composed for fast opening, but once premeasured it is not measured while fully collapsed. Full engine state collection is paused until the panel is fully expanded; the latest snapshot is refreshed as the panel starts opening. This prevents per-report engine updates from running concurrently with every drag/spring frame.

The Android transition glass no longer samples and blurs the live navigation backdrop on every drag frame. It uses a fixed tinted material while preserving the animated panel bounds, shape, and motion. This is a material/appearance trade-off, not an animation-spec change.

### 6. Frame-rate policy

`MainActivity` requests the highest supported display mode at the current resolution and sets both the refresh-rate preference and concrete mode ID. Android can still override this because refresh selection is system policy, not an unconditional app command.

The only explicit 30 FPS cadence found in the source was the expanded-player mesh renderer. It now schedules work with Compose `withFrameNanos` instead of a hard-coded 33.33 ms delay. The `delay(16)` in audio spectrum sampling is a sampling cadence; it is not a global rendering cap.

## Important remaining hotspots (not changed blindly)

1. `LibraryPinGrid` is a custom `Layout` that composes/measures every pinned tile in its single Library lazy-list item. This is intentional for the lookahead/reorder interaction. With a very large pin count it can be expensive; converting it safely requires redesigning the non-edit browsing representation while preserving the existing edit/reorder animation.
2. `recordPlayerSurface` records the full PlayerScreen into a `GraphicsLayer` while the sheet is moving. Dynamic chrome/ambient-artwork alpha still changes during that transition. Avoiding every re-record would require splitting those animated pieces out of the captured surface; freezing the whole surface would visibly break the existing player transition, so it was not done in this pass.
3. Artwork still needs GPU texture upload, scaling, clipping and compositing even on a warm cache. Cache tuning cannot fix a GPU-bound frame. The next step is to compare cold and warm scrolling in FrameTimeline and inspect RenderThread/GPU completion.
4. This repository has `profileable android:shell="true"`, but no app-specific Baseline Profile/Macrobenchmark journey was found. First-use route jitter may therefore include JIT compilation. A real Baseline Profile should be generated from repeatable journeys (cold launch, Library, Search, Albums, Artists, player open/close and scroll), not fabricated as a static list of guessed rules.

## How to verify like a performance team

Use a physical device in a release/profileable build, not the emulator or a debug build. Capture the same scripted journeys before and after with Perfetto FrameTimeline / Android Studio System Trace:

- cold launch → Library → scroll for 10 seconds;
- Search → scroll → type → clear;
- Albums → open album → scroll tracks;
- mini-player open → drag down → open again;
- repeat each scroll once warm.

For each trace, distinguish:

- UI thread / Compose: long composition or measure/layout slices;
- RenderThread: command recording, synchronization or upload waits;
- GPU: long GPU completion / fill / blur / overdraw;
- scheduling: runnable thread waiting for CPU, GC pauses, thermal throttling;
- first-use/JIT: cold-only stalls that disappear on the second run.

A refresh-rate label is not a frame-time measurement. At 120 Hz the frame budget is about 8.33 ms; at 90 Hz it is about 11.11 ms; at 60 Hz it is about 16.67 ms. The important metric is missed frame deadlines and their cause, not the nominal display mode.

Apple documents this same methodical approach with the Instruments **Animation Hitches** template and tracks for User Events, Commits, Renders, GPU, Frame Lifetimes and vsync. Android's equivalent is Perfetto FrameTimeline plus Macrobenchmark. Compose guidance likewise recommends deferring rapidly changing state reads into layout/draw, stable lazy keys/content types, caching expensive calculations and using Baseline Profiles for critical journeys.

References:

- Apple: https://developer.apple.com/documentation/xcode/improving-app-responsiveness/
- Android Compose performance: https://developer.android.com/develop/ui/compose/performance
- Compose phases: https://developer.android.com/develop/ui/compose/performance/phases
- Baseline Profiles: https://developer.android.com/topic/performance/baselineprofiles/overview

## Build status

The full Gradle compile was attempted but could not start because the environment could not resolve/download `services.gradle.org` for the project's Gradle 9.9.2 wrapper (`UnknownHostException`). Kotlin compilation and device runtime behavior therefore remain unverified here.
