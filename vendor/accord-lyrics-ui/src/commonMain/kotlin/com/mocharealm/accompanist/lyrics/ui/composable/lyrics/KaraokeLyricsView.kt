package com.mocharealm.accompanist.lyrics.ui.composable.lyrics

import com.mocharealm.accompanist.lyrics.ui.internal.layout.lyricsAutoScroll
import com.mocharealm.accompanist.lyrics.ui.internal.layout.settledHeight
import com.mocharealm.accompanist.lyrics.ui.internal.layout.settledHeightWithoutNested
import com.mocharealm.accompanist.lyrics.ui.internal.rendering.PreparedLineText
import com.mocharealm.accompanist.lyrics.ui.internal.effects.PreparedBreathingDots
import com.mocharealm.accompanist.lyrics.ui.internal.effects.LYRICS_AUTO_SCROLL_DURATION_MS
import com.mocharealm.accompanist.lyrics.ui.internal.rendering.LyricsTexturePrefetch
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import com.mocharealm.accompanist.lyrics.ui.internal.effects.lyricsEdgeFade
import com.mocharealm.accompanist.lyrics.ui.internal.effects.LyricsCaptionTransitions
import com.mocharealm.accompanist.lyrics.ui.internal.effects.LocalLyricsCaptionTransitions
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocharealm.accompanist.lyrics.core.model.ISyncedLine
import com.mocharealm.accompanist.lyrics.core.model.SyncedLyrics
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeAlignment
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeLine
import com.mocharealm.accompanist.lyrics.core.model.synced.SyncedLine
import com.mocharealm.accompanist.lyrics.ui.composable.list.*
import com.mocharealm.accompanist.lyrics.ui.internal.layout.LyricsLazyColumn
import com.mocharealm.accompanist.lyrics.ui.internal.scene.rememberLyricsScene
import com.mocharealm.accompanist.lyrics.ui.profile.DefaultLyricsProfiles
import com.mocharealm.accompanist.lyrics.ui.profile.LyricsProfile
import com.mocharealm.accompanist.lyrics.ui.internal.scene.LyricsLayoutRequest
import com.mocharealm.accompanist.lyrics.ui.internal.text.isRtl

/**
 * Prepares a complete scene when content, profiles, typography or available width changes. Playback
 * writes only to the timeline and active row clocks; lazy items never measure karaoke text. Custom
 * profiles precede the defaults (first match wins).
 *
 * @param currentPosition Playback position in milliseconds. The provider must read Compose state
 * that changes with playback; plain player getters do not notify the timeline or request redraws.
 */
@Composable
fun KaraokeLyricsView(
    listState: LyricsLazyListState,
    lyrics: SyncedLyrics,
    currentPosition: () -> Int,
    onLineClicked: (ISyncedLine) -> Unit,
    onLinePressed: (ISyncedLine) -> Unit,
    modifier: Modifier = Modifier,
    normalLineTextStyle: TextStyle =
        LocalTextStyle.current.copy(
            fontSize = 34.sp,
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.Bold,
            // Keep normal shaping enabled. LatinProfile derives animation slices from the
            // shaped glyph bounds and keeps true multi-character ligature clusters together.
            fontFeatureSettings = "'kern' 1, 'liga' 1, 'clig' 1",
            letterSpacing = 0.12.sp,
            textMotion = TextMotion.Animated,
        ),
    translationTextStyle: TextStyle =
        LocalTextStyle.current.copy(
            fontSize = 18.sp,
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.Bold,
            textMotion = TextMotion.Animated,
        ),
    accompanimentLineTextStyle: TextStyle =
        LocalTextStyle.current.copy(
            fontSize = 22.sp,
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.Bold,
            textMotion = TextMotion.Animated,
        ),
    textColor: Color = Color.White,
    breathingDotsDefaults: KaraokeBreathingDotsDefaults = KaraokeBreathingDotsDefaults(),
    phoneticTextStyle: TextStyle =
        normalLineTextStyle.copy(
            fontSize = 18.sp,
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.SemiBold,
            textMotion = TextMotion.Static,
        ),
    blendMode: BlendMode = BlendMode.Plus,
    useBlurEffect: Boolean = true,
    showTranslation: Boolean = true,
    showPhonetic: Boolean = true,
    anchor: LyricsAnchor = LyricsAnchor.Fixed(64.dp),
    topFade: LyricsFade = LyricsFade.ToAnchor(16.dp),
    bottomFade: LyricsFade = LyricsFade.Fraction(0.5f),
    keepAliveZone: Dp = 100.dp,
    blurDelta: Float = 3f,
    showDebugRectangles: Boolean = false,
    renderProfiles: List<LyricsProfile> = DefaultLyricsProfiles,
    itemSpacing: Dp = 20.dp,
    scrollAnimationSpec: AnimationSpec<Float> = tween(LYRICS_AUTO_SCROLL_DURATION_MS, easing = FastOutSlowInEasing),
    autoScrollResumeDelayMillis: Long = 2500,
    scrollChain: LyricsScrollChain? = LyricsScrollChain(),
    /** 0 = no sweep, 1 = the default left-to-right sweep, 2 = top-to-bottom sweep. */
    progressMode: Int = 1,
) {
    val currentProvider by rememberUpdatedState(currentPosition)
    val timeProvider = remember { { currentProvider() } }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val profiles =
        remember(renderProfiles) {
            renderProfiles + DefaultLyricsProfiles.filter { it !in renderProfiles }
        }
    BoxWithConstraints(modifier.clipToBounds()) {
        val anchorOffset = when (anchor) {
            is LyricsAnchor.Fixed -> anchor.offset.coerceAtMost(maxHeight)
            is LyricsAnchor.Fraction -> maxHeight * anchor.fraction
        }
        val width = with(density) { (maxWidth - 32.dp).toPx() }.coerceAtLeast(1f)
        val scene = rememberLyricsScene(
            LyricsLayoutRequest(
                lyrics, profiles, measurer, normalLineTextStyle, accompanimentLineTextStyle,
                phoneticTextStyle, width, density, direction, translationTextStyle,
            ),
            textColor,
            timeProvider,
        ) ?: return@BoxWithConstraints
        val timeline = scene.timeline
        // A single main-vocal row, excluding phonetics, translation and nested vocals.
        // Reuse prepared metrics so font size, line height and font scale stay consistent.
        val breathingLineHeight = remember(scene.lyrics, density) {
            val height = scene.lyrics.lines.asSequence()
                .filterNotNull()
                .filter { it.source is KaraokeLine.MainKaraokeLine }
                .flatMap { it.rows.asSequence() }
                .map { it.height - it.phoneticHeight }
                .maxOrNull()
            if (height == null) 40.dp else with(density) { height.toDp() }
        }
        val captionTransitions = remember(timeline, listState) { LyricsCaptionTransitions() }
        LaunchedEffect(timeline, listState, showTranslation, showPhonetic) {
            // Subcomposed captions start their transitions during the next measure.
            withFrameNanos { }
            snapshotFlow { captionTransitions.idle }.first { it }
            listState.finishCaptionContentChange()
        }
        val previousCaptions =
            remember(timeline, listState) { booleanArrayOf(showTranslation, showPhonetic) }
        SideEffect {
            if (previousCaptions[0] != showTranslation || previousCaptions[1] != showPhonetic) {
                listState.preserveFollowAnchorForContentChange()
                previousCaptions[0] = showTranslation
                previousCaptions[1] = showPhonetic
            }
        }
        val focus by timeline.focus
        val mapping = scene.items
        SideEffect {
            // Intro and pauses each own a dedicated, stable row in the lyrics column.
            val activeInterludeSource =
                focus.activeInterludeIndex ?: if (focus.activeIntro) 0 else null
            if (activeInterludeSource != null) {
                listState.setInterludeItem(mapping.interludeItemIndex(activeInterludeSource))
            } else if (listState.interludeItemIndex >= 0) {
                listState.setInterludeItem(-1)
            }
        }
        var visualFocus by remember(timeline, listState) {
            mutableStateOf(
                if (focus.activeInterludeIndex != null || focus.activeIntro)
                    focus.copy(allIndices = emptyList())
                else focus
            )
        }
        LaunchedEffect(timeline, listState, mapping) {
            var wasInInterlude = focus.activeInterludeIndex != null || focus.activeIntro
            snapshotFlow { timeline.focus.value }.collect { nextFocus ->
                val activeInterludeSource =
                    nextFocus.activeInterludeIndex ?: if (nextFocus.activeIntro) 0 else null
                if (activeInterludeSource != null) {
                    wasInInterlude = true
                    listState.setInterludeItem(mapping.interludeItemIndex(activeInterludeSource))
                    // No lyric is highlighted while the dedicated interlude row owns the anchor.
                    visualFocus = nextFocus.copy(allIndices = emptyList())
                } else {
                    if (wasInInterlude) {
                        wasInInterlude = false
                        listState.setInterludeItem(-1)
                    }
                    // Retarget highlight immediately. The one existing auto-scroll actor retargets
                    // from the interlude item to this lyric in the same uninterrupted motion.
                    visualFocus = nextFocus
                }
            }
        }
        val translationShown = rememberUpdatedState(showTranslation)
        val phoneticShown = rememberUpdatedState(showPhonetic)
        val prefetchLines =
            remember(mapping, scene.lyrics, showPhonetic) {
                // Keep the prefetch index space identical to the expanded lazy-list timeline;
                // interlude rows are intentional null entries and must not shift lyric indices.
                mapping.displayItems.map { item ->
                    if (item.isInterlude) null
                    else scene.lyrics.lines[item.sourceIndex]?.variant(showPhonetic)
                }
            }
        LyricsTexturePrefetch(
            prefetchLines,
            scene.resources,
            listState,
        ) {
            mapping.itemIndex(timeline.focus.value.firstIndex)
        }
        // Long pauses are first-class rows in the exact same lazy lyrics column as lyric rows.
        // Their measured height grows and collapses on the playback clock, so auto-scroll sees
        // the row as part of the same timeline instead of a late decoration attached to a lyric.
        val slotTimelines =
            remember(timeline, mapping, breathingDotsDefaults) {
                mapping.displayItems.asSequence()
                    .filter { it.isInterlude }
                    .map { it.sourceIndex }
                    .distinct()
                    .associateWith { sourceIndex ->
                        val start = if (sourceIndex == 0) 0 else timeline.interludeStarts[sourceIndex]
                        val end = if (sourceIndex == 0) timeline.introEnd else timeline.interludeEnds[sourceIndex]
                        PreparedBreathingDots(start, end, breathingDotsDefaults)
                    }
            }
        val listItems =
            remember(
                scene.lyrics,
                timeline,
                mapping,
                breathingLineHeight,
                itemSpacing,
                density,
                slotTimelines,
            ) {
                mapping.displayItems.map { displayItem ->
                    val index = displayItem.sourceIndex
                    val line = scene.lyrics.lines[index]
                    if (displayItem.isInterlude) {
                        val start = if (index == 0) 0 else timeline.interludeStarts[index]
                        val end = if (index == 0) timeline.introEnd else timeline.interludeEnds[index]
                        LyricsListItem(
                            key = "interlude-$start-$end-$index",
                            estimatedHeightPx = 0,
                            preserveAnchorOnHeightChange = false,
                            // Dots already include their own animated trailing spacing.
                            spacingAfterPx = 0,
                        )
                    } else {
                        LyricsListItem(
                            key = "${lyrics.lines[index].start}-${lyrics.lines[index].end}-$index",
                            preserveAnchorOnHeightChange = false,
                            pushOnlyForwardOnHeightChange = line?.source is com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeLine.AccompanimentKaraokeLine,
                            settledHeightPx =
                                line?.let { prepared ->
                                    {
                                        prepared
                                            .settledHeight(
                                                timeline.state,
                                                translationShown.value,
                                                phoneticShown.value,
                                                density.density,
                                                index in timeline.focus.value.allIndices,
                                            ).toInt()
                                    }
                                },
                            baseHeightWithoutNestedPx =
                                line?.let { prepared ->
                                    if (prepared.before.isEmpty() && prepared.after.isEmpty()) null
                                    else {
                                        {
                                            prepared
                                                .settledHeightWithoutNested(
                                                    translationShown.value,
                                                    phoneticShown.value,
                                                    density.density,
                                                ).toInt()
                                        }
                                    }
                                },
                            estimatedHeightPx =
                                ((line?.height ?: 0f) +
                                        (if (line?.translation != null || line?.phonetic != null)
                                            8f * density.density
                                        else 0f) +
                                        (line?.translation?.size?.height ?: 0) +
                                        (line?.phonetic?.size?.height ?: 0))
                                    .toInt(),
                        )
                    }
                }
            }
        val followModifier =
            lyricsAutoScroll(
                listState,
                targetIndex = {
                    val current = timeline.focus.value
                    val interludeSource =
                        current.activeInterludeIndex ?: if (current.activeIntro) 0 else null
                    if (interludeSource != null) {
                        mapping.interludeItemIndex(interludeSource)
                            .takeIf { it >= 0 } ?: mapping.itemIndex(interludeSource)
                    } else mapping.itemIndex(current.firstIndex)
                },
                animationSpec = scrollAnimationSpec,
                resumeDelayMillis = autoScrollResumeDelayMillis,
                focusEndIndex = {
                    val current = timeline.focus.value
                    val interludeSource =
                        current.activeInterludeIndex ?: if (current.activeIntro) 0 else null
                    if (interludeSource != null) {
                        mapping.interludeItemIndex(interludeSource)
                            .takeIf { it >= 0 } ?: mapping.itemIndex(interludeSource)
                    } else {
                        val targetSource = current.allIndices.lastOrNull() ?: current.firstIndex
                        mapping.itemIndex(targetSource)
                    }
                },
                playbackPosition = timeProvider,
            )
        // Share one focus-blur animation across rows; graphics layers sample it without
        // creating a separate animation state for each lyric item.
        val focusBlurFactor =
            animateFloatAsState(
                targetValue = if (listState.isManualScrolling) 0f else 1f,
                animationSpec = tween(if (listState.isManualScrolling) 100 else 300),
                label = "manualScrollFocusBlur",
            )
        CompositionLocalProvider(LocalLyricsCaptionTransitions provides captionTransitions) {
            LyricsLazyColumn(
                items = listItems,
                state = listState,
                itemSpacing = itemSpacing,
                scrollChain = scrollChain,
                beyondBounds = keepAliveZone,
                contentPadding = PaddingValues(top = anchorOffset, bottom = maxHeight + keepAliveZone),
                modifier =
                    Modifier.fillMaxSize()
                        .then(followModifier)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            this.blendMode = blendMode
                        }
                        .lyricsEdgeFade(topFade, bottomFade, anchorOffset),
            ) { itemIndex ->
                val displayItem = mapping.displayItems[itemIndex]
                val index = displayItem.sourceIndex
                val prepared = scene.lyrics.lines[index]
                if (displayItem.isInterlude) {
                    KaraokeBreathingDots(
                        alignment =
                            if (prepared?.rightAligned == true)
                                KaraokeAlignment.End
                            else KaraokeAlignment.Start,
                        startTimeMs = if (index == 0) 0 else timeline.interludeStarts[index],
                        endTimeMs = if (index == 0) timeline.introEnd else timeline.interludeEnds[index],
                        currentTimeProvider = timeProvider,
                        defaults = breathingDotsDefaults,
                        trailingSpacing = itemSpacing,
                        lineHeight = breathingLineHeight,
                    )
                } else {
                    val line = lyrics.lines[index]
                    val focused = index in visualFocus.allIndices
                    val distance =
                        maxOf(
                            0,
                            (visualFocus.allIndices.firstOrNull() ?: visualFocus.firstIndex) - index,
                            index - (visualFocus.allIndices.lastOrNull() ?: visualFocus.firstIndex),
                        )
                    val blur by
                        animateFloatAsState(if (useBlurEffect) distance * blurDelta else 0f, tween(300))
                    LyricsLineItem(
                        isFocused = focused,
                        isRightAligned =
                            prepared?.rightAligned
                                ?: ((line as? SyncedLine)?.content?.isRtl() == true),
                        onLineClicked = {
                            // itemIndex is the real display-list index (not the source lyric index).
                            if (shouldResumeClickFollowImmediately(listState.interludeItemIndex)) {
                                listState.resumeAutoScroll(line.start, itemIndex)
                            }
                            onLineClicked(line)
                        },
                        onLinePressed = { onLinePressed(line) },
                        blurRadius = { blur * focusBlurFactor.value },
                    ) {
                        if (prepared != null && prepared !in scene.lyrics.embeddedLines)
                            PreparedLineText(
                                prepared,
                                timeline.state,
                                scene.resources,
                                currentTimeProvider = timeProvider,
                                verticalPadding = 0.dp,
                                modifier =
                                    if (line is KaraokeLine.AccompanimentKaraokeLine)
                                        Modifier.padding(horizontal = 16.dp)
                                    else Modifier,
                                showTranslation = showTranslation,
                                showPhonetic = showPhonetic,
                                showDebugRectangles = showDebugRectangles,
                                progressMode = progressMode,
                            )
                    }
                }
            }
        }
    }
}
