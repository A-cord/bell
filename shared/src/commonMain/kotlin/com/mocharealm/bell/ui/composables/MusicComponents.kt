// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.nav.rememberArtworkLink
import com.mocharealm.bell.ui.utils.LocalMusicPlayerPlus
import com.mocharealm.bell.ui.utils.drawMusicTextLayers
import com.mocharealm.bell.ui.utils.musicBackground
import com.mocharealm.bell.ui.utils.musicColorGlyphPath
import com.mocharealm.bell.ui.utils.musicColorGlyphRanges
import com.mocharealm.bell.ui.utils.musicTextStyle
import com.mocharealm.bell.ui.utils.rememberMusicPlusPaint

internal val LocalMusicArtworkColors =
    staticCompositionLocalOf<MutableMap<String, Color>> { mutableMapOf() }

internal val LocalMusicGridColumns = staticCompositionLocalOf { 2 }

internal val LocalMusicTabletMode = staticCompositionLocalOf { false }

object MusicMetrics {
    val pageInset = 20.dp
    val toolbar = 44.dp
    val miniPlayer = 48.dp
    val navigation = 60.dp
    val cardRadius = 9.dp
    val footerSpace = 164.dp
    internal val trackArtwork = 48.dp
    internal val trackArtworkGap = 12.dp
    internal val trackArtworkTextInset = trackArtwork + trackArtworkGap
}

@Composable
fun MusicText(
    text: String,
    size: Int = 17,
    color: Color = Color.Unspecified,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    align: TextAlign? = null,
    tabularNumbers: Boolean = false,
) {
    val foreground =
        if (color == Color.Unspecified) {
            if (LocalMusicDark.current) Color.White else Color.Black
        } else color
    val additive = LocalMusicPlayerPlus.current && foreground.alpha < 1f
    val layout = if (additive) remember { mutableStateOf<TextLayoutResult?>(null) } else null
    val blending =
        if (layout != null) {
            val ranges = remember(text) { musicColorGlyphRanges(text) }
            val colorGlyphs by
                remember(text, ranges, layout) {
                    derivedStateOf {
                        layout.value
                            ?.takeIf { it.layoutInput.text.text == text }
                            ?.let { musicColorGlyphPath(it, ranges) }
                    }
                }
            val plusPaint = rememberMusicPlusPaint()
            val normalPaint = remember { Paint() }
            Modifier.drawWithContent {
                drawMusicTextLayers(
                    Rect(0f, 0f, this.size.width, this.size.height),
                    plusPaint,
                    normalPaint,
                    colorGlyphs,
                    draw = { drawContent() },
                    additive = true,
                )
            }
        } else Modifier
    Text(
        text,
        modifier.then(blending),
        foreground,
        style =
            TextStyle(
                    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                    fontSize = size.sp,
                    lineHeight = (size * 1.18f).sp,
                    letterSpacing = (-.25).sp,
                    fontWeight = weight,
                    textAlign = align ?: TextAlign.Start,
                )
                .copy(fontFeatureSettings = if (tabularNumbers) "tnum" else null)
                .musicTextStyle(),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = if (layout == null) null else { result -> layout.value = result },
    )
}

@Composable
fun referenceTopInset(): Dp =
    maxOf(54.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

fun musicTime(ms: Long) =
    "${ms.coerceAtLeast(0) / 60000}:${(ms.coerceAtLeast(0) / 1000 % 60).toString().padStart(2, '0')}"

@Composable
fun IconTouch(
    name: String,
    label: String,
    click: () -> Unit,
    color: Color = Color.Black,
    iconSize: Dp = 24.dp,
    touchSize: Dp = 44.dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(touchSize)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = click)
            .semantics {
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        MusicIcon(name, color, iconSize)
    }
}

@Composable
fun GlassIcon(
    name: String,
    label: String,
    click: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val color = if (LocalMusicDark.current) Color.White else Color.Black
    MusicGlass(modifier.size(size).semantics { contentDescription = label }, size / 2, click) {
        MusicIcon(name, color, if (size > 40.dp) 24.dp else 20.dp)
    }
}

@Composable
internal fun AlbumTile(
    artworkState: MusicArtworkState,
    loadArtwork: (Item, Int, Boolean) -> String?,
    item: Item,
    modifier: Modifier,
    onOpen: () -> Unit,
    compact: Boolean = false,
    enabled: Boolean = true,
    showArtist: Boolean = !compact,
) {
    val link =
        rememberArtworkLink(item.id) {
            onOpen()
        }
    Column(if (enabled) modifier.clickable(onClick = link.open) else modifier) {
        MusicArtwork(
            artworkState,
            item,
            Modifier.fillMaxWidth().aspectRatio(1f),
            loadArtwork,
            9.dp,
            sharedKey = link.key,
            // Album grids can keep many large covers visible at once. Per-tile elevation
            // forces additional shadow rendering on every artwork layer while scrolling;
            // keep the compact pinned-card treatment, but avoid shadows on normal grid tiles.
            shadowElevation = if (compact) 5.dp else 0.dp,
        )
        Spacer(Modifier.height(5.dp))
        MusicText(
            item.name,
            if (compact) 13 else 14,
            weight = FontWeight.Medium,
            modifier = if (compact) Modifier.fillMaxWidth() else Modifier,
            align = if (compact) TextAlign.Center else TextAlign.Start,
        )
        if (showArtist) MusicText(item.artist, 13, Color(0xFF8A8A8E))
    }
}

@Composable
internal fun DetailList(
    title: String,
    back: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    MusicPage(title, content = content)
}

@Composable
internal fun CoverListRow(
    title: String,
    subtitle: String?,
    cover: @Composable () -> Unit,
    click: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(80.dp).clickable(onClick = click),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            MusicText(title, 17)
            subtitle?.let { MusicText(it, 13, Color.Gray) }
        }
        MusicIcon("chevron", Color(0xFFC5C5C7), 20.dp)
    }
    Box(Modifier.padding(start = 76.dp).fillMaxWidth().height(.5.dp).background(Color(0xFFE4E4E6)))
}

@Composable
fun MusicTrackRow(
    artworkState: MusicArtworkState,
    loadArtwork: (Item, Int, Boolean) -> String?,
    item: Item,
    index: Int,
    tracks: List<Item>,
    downloaded: Boolean,
    onPlay: () -> Unit,
    menuActions: List<MusicMenuAction>,
    numbered: Boolean = false,
    subtitle: String? = null,
    numberLabel: Int? = null,
    fullWidthDivider: Boolean = false,
    swipeEnabled: Boolean = false,
    hasManualQueue: Boolean = false,
    canDelete: Boolean = false,
    onPlayNext: (Item) -> Unit = {},
    onPlayLast: (Item) -> Unit = {},
    onDownload: (Item) -> Unit = {},
    onDelete: (Item) -> Unit = {},
) {
    val dark = LocalMusicDark.current
    val primary = if (dark) Color.White else Color.Black
    val secondary = primary.copy(alpha = .5f)
    val hasSubtitle = !numbered || !subtitle.isNullOrBlank()
    val row: @Composable () -> Unit = {
        MusicTrackRowContent(
            item = item,
            index = index,
            numbered = numbered,
            subtitle = subtitle,
            numberLabel = numberLabel,
            primary = primary,
            secondary = secondary,
            hasSubtitle = hasSubtitle,
            artwork = {
                MusicArtwork(
                    artworkState,
                    item,
                    Modifier.size(MusicMetrics.trackArtwork),
                    loadArtwork,
                    5.dp,
                )
            },
            downloadMarker = { MusicDownloadMarker(item, downloaded, secondary) },
            onPlay = onPlay,
            menuActions = { menuActions },
        )
    }
    if (swipeEnabled)
        MusicSwipeRow(
            item,
            MusicSwipeRowState(downloaded, hasManualQueue, canDelete),
            MusicSwipeRowActions(onPlayNext, onPlayLast, onDownload, onDelete),
            row,
        )
    else row()
    MusicTrackDivider(item, index, tracks, numbered, fullWidthDivider, swipeEnabled)
}

@Composable
private fun MusicTrackRowContent(
    item: Item,
    index: Int,
    numbered: Boolean,
    subtitle: String?,
    numberLabel: Int?,
    primary: Color,
    secondary: Color,
    hasSubtitle: Boolean,
    artwork: @Composable () -> Unit,
    downloadMarker: @Composable () -> Unit,
    onPlay: () -> Unit,
    menuActions: @Composable () -> List<MusicMenuAction>,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = if (numbered) 52.dp else 56.dp)
            .clickable(onClick = onPlay)
            .padding(vertical = if (numbered && hasSubtitle) 10.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (numbered)
            MusicText(
                (numberLabel ?: item.number ?: index + 1).toString(),
                17,
                secondary,
                modifier = Modifier.width(31.dp),
            )
        else {
            artwork()
            Spacer(Modifier.width(MusicMetrics.trackArtworkGap))
        }
        Column(Modifier.weight(1f)) {
            MusicText(item.name, 17, primary)
            if (hasSubtitle)
                MusicText(
                    subtitle ?: item.artist,
                    14,
                    secondary,
                    lines = if (numbered) 2 else 1,
                )
        }
        downloadMarker()
        MusicMenu(
            modifier = Modifier.size(40.dp),
            style = MusicMenuStyle.Plain,
            expandedActions = menuActions,
        )
    }
}

@Composable
private fun MusicTrackDivider(
    item: Item,
    index: Int,
    tracks: List<Item>,
    numbered: Boolean,
    fullWidthDivider: Boolean,
    swipeEnabled: Boolean,
) {
    val dark = LocalMusicDark.current
    val primary = if (dark) Color.White else Color.Black
    Box(
        Modifier.padding(
                start =
                    when {
                        fullWidthDivider -> 0.dp
                        numbered -> 31.dp
                        else -> MusicMetrics.trackArtworkTextInset
                    }
            )
            .fillMaxWidth()
            .height(.5.dp)
            .then(
                if (swipeEnabled)
                    Modifier.musicSwipeDivider(
                        beforeId = item.id,
                        afterId = tracks.getOrNull(index + 1)?.id,
                    )
                else Modifier
            )
            .musicBackground(primary.copy(alpha = if (dark) .13f else .12f))
    )
}

@Composable
fun EmptyMusic(title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MusicText(title, 20, weight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        MusicText(subtitle, 14, Color.Gray, lines = 3, align = TextAlign.Center)
    }
}
