# Bell Android UI performance pass

Baseline: `bell-artwork-and-scroll-stutter-fix-arm64.zip` supplied in this conversation.

## Changes in this pass

1. **Library and album top blur disabled.** `MusicPage(topBarBlurEnabled = false)` now disables both the Glasmio top-bar blur progress and the collapsing large-title blur. Library and album detail opt out; other pages retain the previous default. Title fade/scale and all page transitions remain unchanged.
2. **Playback clock no longer competes with the player morph.** The full player remains composed/visible through the transition, but the lyric/progress clock now runs only when `PlayerMotion.fullyExpanded` is true. It resumes from the latest native playback sample when the sheet settles, so the clock is not throttled while the user is actually using the expanded player.
3. **Player transition no longer recomposes its GlassSurface on every animation frame.** `PlayerTransitionGlass` previously read `motion.progress` in its composable body and constructed a new panel `Shape` each frame. It now passes a stable `liveShape` whose outline reads the current progress when drawn. This keeps the corner morph live without invalidating the GlassSurface composition at 60/90/120 Hz.
4. **Player transition glass is half-resolution for the whole transition.** The surface only exists while the mini/full player morph is in progress. Its sampling/output pixel workload is reduced while panel bounds, shape interpolation, spring, drag tracking, and transition timing remain live and unchanged. The trade-off is slightly softer glass detail during the morph; it does not affect artwork or the settled player surface.
5. **Normal library browsing avoids edit-only lookahead animation wrappers.** `LibraryPinGrid` now attaches `animateBounds` only while pin editing is active. The non-editing path previously attached this modifier even when there was no reordering animation to run. Pin IDs are also memoized against the actual pin/edit state.
6. **Album track rows declare a stable lazy-list content type.** This allows the lazy list to reuse item composition/layout work for the repeated track-row structure.

## Source findings (not guesses)

- `rememberPlaybackPosition` is frame-driven. It was inactive while collapsed, but `motion.visible` becomes true as soon as the mini-player starts opening or being dragged, so the lyric/progress state could update every display frame during the morph. It is not a plausible cause of ordinary Library scrolling jank; this pass additionally gates that clock on `motion.fullyExpanded` so it does not compete with the transition animation.
- Artwork URL resolution in `rememberArtworkSource` runs inside `withContext(Dispatchers.IO)`, and the Android Coil loader limits concurrent bitmap factory decoding to two. Image decoding is not intentionally performed by that resolver on the Compose UI thread.
- Every album tile still has a shared-artwork transition slot, an `AsyncImage`, clipping and a shadow. These are intentional visual features, but their per-visible-tile GPU cost remains a candidate for the artwork-heavy list after CPU-side decode bursts are controlled.
- The player transition still displays the live navigation backdrop behind its glass. This preserves the live glass effect, but its backdrop source and the rest of the navigation tree can still be GPU-expensive on weaker devices. This pass reduces transition glass sampling/composition cost; it does not remove the visual effect.
- The animated player mesh background calls `runMeshFrames(33_333_333L)`, an explicit 30 FPS cap for that background only. It does not cap Compose scrolling or the mini-player transition: `MusicMeshBackground` is told `animate = motion?.fullyExpanded != false`, so it is not continuously animated during the open/close morph. I left this cap intact because `FengScene` rasterizes and blurs an image on a worker each frame; blindly increasing it could steal CPU time from UI rendering.
- The Library pinned area uses a custom non-lazy `Layout` that composes and measures all pinned tiles together. The edit-only lookahead modifier is no longer attached during normal browsing, but a very large number of pinned items can still create a first-entry artwork burst.

## Validation limits

This environment does not have the Gradle 9.9.2 distribution cached, and the wrapper distribution host has been unreachable in previous attempts. Source-level assertions and archive integrity can be checked here, but Kotlin/Android compilation and device frame pacing require CI/device testing. A Perfetto FrameTimeline trace is still required to distinguish UI-thread, RenderThread, and GPU deadline misses.
