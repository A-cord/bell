// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.mocharealm.accompanist.lyrics.ui.composable.list.LyricsScrollChain
import com.mocharealm.accompanist.lyrics.ui.composable.list.rememberLyricsLazyListState
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.KaraokeLyricsView
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.KaraokeBreathingDotsDefaults
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.LyricsAnchor
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.LyricsFade
import com.mocharealm.bell.domain.model.LyricKind
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.screen.player.composables.LyricsExcerpt
import com.mocharealm.bell.ui.screen.player.composables.MusicLyricsTypography
import com.mocharealm.bell.ui.screen.player.composables.MusicStaticLyricText
import com.mocharealm.bell.ui.screen.player.composables.excerptFrom
import com.mocharealm.bell.ui.screen.player.composables.lyricExcerptAt
import com.mocharealm.bell.ui.utils.musicPlus

@Composable
internal fun PlayerLyricsPanel(
    modifier: Modifier,
    lyric: DisplayLyrics?,
    typography: MusicLyricsTypography,
    useLyricsBlur: Boolean,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    noLyricsText: String,
    tabletLandscape: Boolean,
    pressedOnScreen: Offset?,
    currentPosition: () -> Int,
    isPlaying: Boolean,
    onToggleControls: () -> Unit,
    onRevealControls: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenLyricsShare: (LyricsExcerpt, Rect?) -> Unit,
) {
    val density = LocalDensity.current
    val sourcePosition = currentPosition().coerceAtLeast(0)
    var interpolatedPosition by remember { mutableIntStateOf(sourcePosition) }
    // Bell's playback state reports position at a coarser cadence. Interpolate on
    // display frames so Accompanist's per-glyph timing remains continuous like Accord.
    LaunchedEffect(sourcePosition, isPlaying) {
        if (!isPlaying) {
            interpolatedPosition = sourcePosition
        } else {
            val anchor = withFrameNanos { it }
            while (true) {
                withFrameNanos { frame ->
                    val elapsedMs = ((frame - anchor).coerceAtLeast(0L) / 1_000_000L)
                    interpolatedPosition =
                        (sourcePosition.toLong() + elapsedMs)
                            .coerceAtMost(Int.MAX_VALUE.toLong())
                            .toInt()
                }
            }
        }
    }
    val lyricsList = rememberLyricsLazyListState()
    val textLyricsList = rememberLazyListState()
    val lyricTextMeasurer = rememberTextMeasurer()
    var timedLyricsCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier.pointerInput(Unit) {
            detectTapGestures { onToggleControls() }
        }
    ) {
        when {
            lyric == null -> Unit
            lyric.lines.isEmpty() ->
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    MusicText(
                        noLyricsText,
                        20,
                        Color.White.copy(alpha = .55f),
                    )
                }
            lyric.kind == LyricKind.Unsynced ->
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    state = textLyricsList,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(lyric.lines) { index, row ->
                        val (original, translation) = row
                        var rowBounds by remember {
                            mutableStateOf<Rect?>(null)
                        }
                        Column(
                            Modifier.fillMaxWidth()
                                .onGloballyPositioned { coordinates ->
                                    val origin = coordinates.localToScreen(Offset.Zero)
                                    rowBounds =
                                        if (origin.isFinite)
                                            Rect(
                                                origin,
                                                coordinates.size.toSize(),
                                            )
                                        else null
                                }
                                .combinedClickable(
                                    onClick = {
                                        onRevealControls()
                                    },
                                    onLongClick = {
                                        lyricExcerptAt(
                                                lyric.lines.map {
                                                    it.first
                                                },
                                                index,
                                            )
                                            ?.let {
                                                onOpenLyricsShare(
                                                    it,
                                                    rowBounds,
                                                )
                                            }
                                    },
                                )
                        ) {
                            MusicStaticLyricText(
                                original,
                                if (index in lyric.backgroundIndices) typography.accompaniment
                                else typography.normal,
                            )
                            lyric.phonetics
                                .getOrNull(index)
                                ?.takeIf { showPronunciation }
                                ?.let {
                                    Spacer(Modifier.height(6.dp))
                                    MusicStaticLyricText(
                                        it,
                                        typography.phonetic,
                                        .7f,
                                    )
                                }
                            translation
                                ?.takeIf { showTranslation }
                                ?.let {
                                    Spacer(Modifier.height(8.dp))
                                    MusicStaticLyricText(
                                        it,
                                        typography.translation,
                                        .6f,
                                    )
                                }
                        }
                    }
                }
            else ->
                KaraokeLyricsView(
                    lyricsList,
                    lyric.timed,
                    currentPosition = { interpolatedPosition },
                    onLineClicked = {
                        onSeek(it.start.toLong())
                    },
                    onLinePressed = { line ->
                        lyric.timed.lines.excerptFrom(line)?.let { excerpt ->
                            val coordinates = timedLyricsCoordinates?.takeIf {
                                it.isAttached
                            }
                            val press = pressedOnScreen
                            val source =
                                if (coordinates == null || press == null) null
                                else {
                                    val start = coordinates.localToScreen(Offset.Zero)
                                    val gutter =
                                        with(density) {
                                            16.dp.toPx()
                                        }
                                    val textWidth =
                                        (coordinates.size.width - 2 * gutter)
                                            .toInt()
                                            .coerceAtLeast(1)
                                    val textHeight =
                                        lyricTextMeasurer
                                            .measure(
                                                excerpt.lines[excerpt.initialIndex],
                                                style = typography.normal,
                                                constraints = Constraints(maxWidth = textWidth),
                                            )
                                            .size
                                            .height + gutter
                                    val top =
                                        (press.y - textHeight / 2f).coerceIn(
                                            start.y,
                                            start.y +
                                                (coordinates.size.height - textHeight)
                                                    .coerceAtLeast(0f),
                                        )
                                    if (start.isFinite)
                                        Rect(
                                            start.x + gutter,
                                            top,
                                            start.x + coordinates.size.width - gutter,
                                            top + textHeight,
                                        )
                                    else null
                                }
                            onOpenLyricsShare(excerpt, source)
                        }
                    },
                    modifier =
                        Modifier.fillMaxSize().musicPlus().onGloballyPositioned {
                            timedLyricsCoordinates = it
                        },
                    anchor =
                        if (tabletLandscape) LyricsAnchor.Fraction(.25f)
                        else LyricsAnchor.Fixed(64.dp),
                    bottomFade =
                        if (tabletLandscape) LyricsFade.Fraction(.2f) else LyricsFade.Fraction(.5f),
                    textColor = Color.White,
                    blendMode = BlendMode.SrcOver,
                    useBlurEffect = useLyricsBlur,
                    breathingDotsDefaults = KaraokeBreathingDotsDefaults(size = 11.dp, margin = 8.dp),
                    scrollAnimationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 907,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing,
                    ),
                    showTranslation = showTranslation,
                    showPhonetic = showPronunciation,
                    normalLineTextStyle = typography.normal,
                    translationTextStyle = typography.translation,
                    phoneticTextStyle = typography.phonetic,
                    accompanimentLineTextStyle = typography.accompaniment,
                    scrollChain =
                        LyricsScrollChain(
                            stiffness = 173.12947f,
                            damping = 17.013569f,
                            coupling = 0.30779904f,
                            distanceFalloff = 0.05389939f,
                            minResponse = 0.05f,
                        ),
                    progressMode = 1,
                )
        }
    }
}
