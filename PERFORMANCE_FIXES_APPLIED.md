# Performance fixes applied

This pass targets avoidable CPU work and Compose invalidation. It deliberately does not change animation durations, easing, spring parameters, gestures, artwork effects, or player transition visuals.

## Changes

1. **Library collection sorting runs off the UI dispatcher.** Sorting large album/song collections now runs on `Dispatchers.Default`. The current list stays visible while the updated order is calculated, preventing the sort itself from blocking frame production.
2. **Library snapshot derivation runs off the UI dispatcher.** Building album indexes, resolving latest/recent albums, filtering recommendations/favorites, de-duplicating, and producing mix seeds now happens on `Dispatchers.Default`; network/repository calls and the existing IO-backed library save remain unchanged.
3. **Root header inputs are stabilized.** Route-title maps, collection menu action lists, the aggregate menu map, and mix-title maps now retain their identity when their actual content has not changed. Previously these containers were rebuilt during unrelated recompositions, which also invalidated the remembered header context.
4. **Artist page track filtering is memoized.** The artist's track list is recalculated only when the catalog song list or route changes, rather than on every page recomposition.

## Validation

- A lightweight delimiter/syntax-balance check passed for all modified Kotlin files.
- The Gradle wrapper could not download Gradle 9.9.2 because this environment could not resolve `services.gradle.org` (`UnknownHostException`). Therefore Kotlin/Android compilation and device performance measurements could not be completed here.
- Device-level validation should compare scroll frame timing and jank before/after on the target MTK device. A Perfetto FrameTimeline trace is needed to distinguish main-thread, RenderThread, and GPU bottlenecks.
