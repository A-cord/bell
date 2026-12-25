// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.composables

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.cache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.Image as CoilImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.MusicMix
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.artwork_description
import com.mocharealm.bell.ui.nav.DecodedPlayerArtwork
import com.mocharealm.bell.ui.nav.LocalArtworkNavigation
import com.mocharealm.bell.ui.nav.LocalMusicAnimatedScope
import com.mocharealm.bell.ui.nav.LocalMusicSharedScope
import com.mocharealm.bell.ui.nav.LocalPlayerArtworkRole
import com.mocharealm.bell.ui.nav.LocalPlayerMotion
import com.mocharealm.bell.ui.nav.PlayerArtworkRole
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.SharedArtworkImage
import com.mocharealm.bell.ui.nav.bellUiTrace
import com.mocharealm.bell.ui.nav.traceBellUi
import com.mocharealm.bell.ui.nav.musicCorners
import com.mocharealm.bell.ui.nav.musicSharedArtwork
import com.mocharealm.bell.ui.nav.musicSharedContainer
import com.mocharealm.bell.ui.screen.player.PlayerAudioUiState
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

// Artwork lookup maps are deliberately resolved by ArtworkLookupIndexCache on Dispatchers.Default,
// rather than by lazy properties that would group the complete library on the UI thread.
data class MusicArtworkState(
    val sessionAvailable: Boolean,
    val currentId: String? = null,
    val playerSession: Session? = null,
    val songs: List<Item> = emptyList(),
    val mixes: List<MusicMix> = emptyList(),
    val albums: List<Item> = emptyList(),
    val mediaRevision: Int = 0,
    val sessionRevision: Long = 0,
)

internal data class MeshArtworkKey(
    val session: Session?,
    val sessionRevision: Long,
    val mediaRevision: Int,
    val itemId: String,
    val albumId: String?,
    val imageTag: String?,
    val offline: Boolean,
)

private data class ArtworkLookupIndex(
    val firstSongByAlbumName: Map<String, Item>,
    val albumById: Map<String, Item>,
    val mixBySeedId: Map<String, MusicMix>,
)

private val EmptyArtworkLookupState =
    object : State<ArtworkLookupIndex?> {
        override val value: ArtworkLookupIndex? = null
    }

/**
 * A one-snapshot cache shared by all visible artwork tiles. Building the indexes is O(library
 * size), so it must happen on Dispatchers.Default and only once for a given immutable snapshot.
 */
private object ArtworkLookupIndexCache {
    private val mutex = Mutex()
    private var cachedSongs: List<Item>? = null
    private var cachedAlbums: List<Item>? = null
    private var cachedMixes: List<MusicMix>? = null
    private var cachedIndex: ArtworkLookupIndex? = null

    suspend fun get(
        songs: List<Item>,
        albums: List<Item>,
        mixes: List<MusicMix>,
    ): ArtworkLookupIndex = withContext(Dispatchers.Default) {
        mutex.withLock {
            cachedIndex?.takeIf {
                cachedSongs === songs && cachedAlbums === albums && cachedMixes === mixes
            } ?: traceBellUi({
                "Bell.Artwork.Index.Build songs=${songs.size} albums=${albums.size} mixes=${mixes.size}"
            }) {
                val firstSongByAlbumName = HashMap<String, Item>()
                for (song in songs) {
                    val albumName = song.album ?: continue
                    if (!firstSongByAlbumName.containsKey(albumName)) {
                        firstSongByAlbumName[albumName] = song
                    }
                }

                val albumById = HashMap<String, Item>()
                for (album in albums) {
                    if (!albumById.containsKey(album.id)) albumById[album.id] = album
                }

                val mixBySeedId = HashMap<String, MusicMix>()
                for (mix in mixes) {
                    if (!mixBySeedId.containsKey(mix.seed.id)) {
                        mixBySeedId[mix.seed.id] = mix
                    }
                }

                ArtworkLookupIndex(firstSongByAlbumName, albumById, mixBySeedId).also {
                    cachedSongs = songs
                    cachedAlbums = albums
                    cachedMixes = mixes
                    cachedIndex = it
                }
            }
        }
    }
}

@Composable
private fun rememberArtworkLookupIndex(
    state: MusicArtworkState,
    enabled: Boolean,
): State<ArtworkLookupIndex?> {
    // Most visible tiles have their own image metadata and never need a catalogue lookup.
    // Do not launch a no-op producer or subscribe each of those tiles to the complete library
    // snapshots; this is especially important in album grids and track lists.
    if (!enabled) return EmptyArtworkLookupState

    val songs = state.songs
    val albums = state.albums
    val mixes = state.mixes
    return produceState<ArtworkLookupIndex?>(null, songs, albums, mixes) {
        value = ArtworkLookupIndexCache.get(songs, albums, mixes)
    }
}

@Composable
internal fun MusicArtwork(
    artworkState: MusicArtworkState,
    item: Item?,
    modifier: Modifier,
    loadArtwork: (Item, Int, Boolean) -> String?,
    radius: Dp = 9.dp,
    sharedKey: String? = null,
    shadowElevation: Dp = 0.dp,
    contentScale: ContentScale = ContentScale.Fit,
    showBorder: Boolean = true,
    resolutionHint: Int? = null,
    sharedDestination: Boolean = false,
    animateSharedArtwork: Boolean = true,
) {
    val offline = LocalMusicOffline.current

    if (sharedKey?.startsWith("container:") == true) {
        Box(modifier.then(musicSharedContainer(sharedKey, musicCorners(radius)))) {
            MusicArtwork(
                artworkState,
                item,
                Modifier.fillMaxSize(),
                loadArtwork,
                radius,
                sharedKey = "cover:$sharedKey",
                shadowElevation = shadowElevation,
                contentScale = contentScale,
                resolutionHint = resolutionHint,
                sharedDestination = sharedDestination,
                animateSharedArtwork = animateSharedArtwork,
            )
        }
        return
    }
    val dark = LocalMusicDark.current
    val motion = LocalPlayerMotion.current
    val role = LocalPlayerArtworkRole.current.takeIf { sharedKey?.startsWith("playing:") == true }
    val navigation = LocalArtworkNavigation.current.takeIf { role == null && sharedKey != null }
    // A list can contain hundreds of sharedKey-bearing tiles, but only the tapped artwork
    // participates in the current transition. Keep inactive tiles out of SharedTransitionLayout.
    val sharedArtworkEnabled by
        remember(navigation, sharedKey, sharedDestination, animateSharedArtwork) {
            derivedStateOf(structuralEqualityPolicy()) {
                animateSharedArtwork &&
                    (sharedDestination ||
                        navigation?.origin?.let {
                            it.animateCover && it.coverKey == sharedKey
                        } == true)
            }
        }
    val sharedSlot =
        remember(navigation, sharedKey) {
            sharedKey?.let { navigation?.artworkSlot(it) }
        }
    if (!sharedDestination && navigation != null && sharedKey != null) {
        DisposableEffect(navigation, sharedKey) {
            navigation.attachArtwork(sharedKey)
            onDispose { navigation.releaseArtwork(sharedKey) }
        }
    }
    val sharedScope = LocalMusicSharedScope.current.takeIf { sharedDestination }
    val visibility = LocalMusicAnimatedScope.current?.transition.takeIf { sharedDestination }
    val playerArtwork =
        if (role != null && motion != null)
            Modifier.onGloballyPositioned { coordinates ->
                    if (role == PlayerArtworkRole.Mini && item?.id == artworkState.currentId) {
                        motion.updateThumbnailBounds(coordinates)
                        motion.miniRadius = radius
                    } else if (role == PlayerArtworkRole.Expanded) {
                        motion.albumArtBounds = coordinates.boundsInRoot()
                        motion.albumArtRadius = radius
                    }
                }
                .drawWithContent {
                    if (
                        if (role == PlayerArtworkRole.Mini) motion.progress == 0f
                        else motion.progress == 1f
                    )
                        drawContent()
                }
        else Modifier
    val needsLookup =
        item?.id?.startsWith("jellify-album:") == true ||
            item?.id?.startsWith("jellify-mix:") == true ||
            (item?.primaryImageAspectRatio == null && item?.albumId != null)
    val artworkLookup by rememberArtworkLookupIndex(artworkState, needsLookup)
    val artItem =
        when {
            item?.id?.startsWith("jellify-album:") == true ->
                artworkLookup?.firstSongByAlbumName?.get(item.name)
            item?.id?.startsWith("jellify-mix:") == true ->
                artworkLookup?.mixBySeedId?.get(item.id.removePrefix("jellify-mix:"))?.seed
            else -> item
        }
    val ratioHint =
        artItem?.primaryImageAspectRatio
            ?: artItem?.albumId?.let { albumId ->
                artworkLookup?.albumById?.get(albumId)?.primaryImageAspectRatio
            }
    val artist = artItem?.type == "MusicArtist"
    val initialRatio = ratioHint?.takeIf { it.isFinite() && it > 0f }
    val session = artworkState.playerSession
    val artworkDescription = item?.let { stringResource(Res.string.artwork_description, it.name) }
    val wantsCrop = artist || contentScale == ContentScale.Crop
    val density = LocalDensity.current
    val shape = remember(radius) { musicShape(radius) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val displayedWidth =
            if (wantsCrop && initialRatio != null) maxOf(maxWidth, maxHeight * initialRatio)
            else maxWidth
        val shadowPixels = with(density) { shadowElevation.toPx() }
        val requestedWidth = resolutionHint?.takeIf { it > 0 }
        val measuredWidth = with(density) { artworkRequestWidth(displayedWidth.toPx()) }
        // A shared element can be measured at intermediate bounds. Keep the endpoint request.
        val sharedWidth = remember(sharedKey, artItem?.id, density) { measuredWidth }
        val requestWidth = requestedWidth ?: if (sharedKey != null) sharedWidth else measuredWidth
        val primaryTag = artItem?.imageTags?.get("Primary")
        val sharedImage =
            if (artItem != null) {
                sharedSlot?.value?.takeIf {
                    it.itemId == artItem.id &&
                        it.sessionRevision == artworkState.sessionRevision &&
                        it.primaryTag == primaryTag &&
                        it.offline == offline
                }
            } else null
        val playingImage =
            if (role == null) null
            else motion?.artwork(session, item?.id, artworkState.sessionRevision, offline)
        val deferDecode =
            sharedImage != null &&
                (sharedScope?.isTransitionActive == true ||
                    (visibility != null &&
                        (visibility.currentState != EnterExitState.Visible ||
                            visibility.targetState != EnterExitState.Visible)) ||
                    (sharedImage.width >= requestWidth &&
                        sharedImage.mediaRevision == artworkState.mediaRevision))
        val source =
            if (role != null || deferDecode) null
            else
                rememberArtworkSource(artworkState, artItem, requestWidth, offline, loadArtwork)
                    .value
        var loaded by remember(source) { mutableStateOf<CoilImage?>(null) }
        var destinationImage by
            remember(
                sharedKey,
                artItem?.id,
                session,
                artworkState.sessionRevision,
                artworkState.mediaRevision,
                primaryTag,
                offline,
                requestWidth,
            ) {
                mutableStateOf<CoilImage?>(null)
            }
        val decoded = playingImage ?: destinationImage ?: sharedImage?.image
        val ratioImage = loaded ?: decoded
        val ratio = initialRatio ?: 1f
        val displayRatio =
            if (
                initialRatio == null &&
                    ratioImage != null &&
                    ratioImage.width > 0 &&
                    ratioImage.height > 0
            )
                ratioImage.width.toFloat() / ratioImage.height
            else ratio
        val (artWidth, artHeight) =
            if (wantsCrop) maxWidth to maxHeight
            else fittedMusicArtwork(maxWidth, maxHeight, displayRatio)
        val imageContext = LocalPlatformContext.current
        val request =
            remember(
                imageContext,
                source,
                sharedKey,
                requestedWidth,
                requestWidth,
            ) {
                if ((sharedKey != null || requestedWidth != null) && source != null)
                    ImageRequest.Builder(imageContext)
                        .data(source)
                        .size(requestWidth)
                        .precision(Precision.INEXACT)
                        .build()
                else source
            }
        Box(
            Modifier.size(artWidth, artHeight)
                .bellUiTrace("Artwork")
                .then(playerArtwork)
                .then(musicSharedArtwork(sharedKey.takeIf { role == null && sharedArtworkEnabled }))
                // Shadow and clip used to allocate two nested graphics layers for every cover.
                // One layer can apply the same outline, elevation and clipping together.
                .graphicsLayer {
                    this.shape = shape
                    this.shadowElevation = shadowPixels
                    clip = true
                }
                .background(musicArtworkPlaceholderBackground(dark))
                .then(
                    if (showBorder)
                        Modifier.border(
                            .5.dp,
                            if (dark) Color.White.copy(alpha = .12f)
                            else Color.Black.copy(alpha = .05f),
                            shape,
                        )
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (decoded == null && loaded == null) {
                MusicArtworkPlaceholderIcon(
                    if (artist) "music.microphone" else "note",
                    if (dark) Color.White.copy(alpha = .55f) else Color(0xFFB6B6BA),
                    minOf(artWidth, artHeight),
                )
            }
            val imageScale = if (artist) ContentScale.Crop else contentScale
            if (decoded != null && (source == null || loaded == null)) {
                Image(
                    remember(decoded, imageContext) { decoded.asPainter(imageContext) },
                    artworkDescription,
                    Modifier.fillMaxSize(),
                    contentScale = imageScale,
                )
            }
            if (role == null && source != null) {
                AsyncImage(
                    request,
                    if (decoded == null || loaded != null) artworkDescription else null,
                    Modifier.fillMaxSize(),
                    contentScale = imageScale,
                    onSuccess = { result ->
                        val image = result.result.image
                        // Ordinary artwork with a known aspect ratio and no shared-element slot
                        // does not use this local image state. Avoid a redundant tile recomposition
                        // for those requests; retain it when an intrinsic ratio or shared fallback
                        // is needed for the existing layout/shared-element hand-off.
                        val needsIntrinsicRatio = initialRatio == null && !wantsCrop
                        if (
                            needsIntrinsicRatio || decoded != null || sharedDestination ||
                                sharedSlot != null
                        ) {
                            loaded = image
                        }
                        if (sharedDestination) destinationImage = image
                        else if (sharedSlot != null && artItem != null) {
                            sharedSlot.value =
                                SharedArtworkImage(
                                    artworkState.sessionRevision,
                                    artItem.id,
                                    primaryTag,
                                    artworkState.mediaRevision,
                                    offline,
                                    requestWidth,
                                    image,
                                )
                        }
                    },
                    onError = { if (decoded != null) loaded = null },
                )
            }
        }
    }
}

internal fun artworkRequestWidth(pixels: Float): Int {
    if (!pixels.isFinite()) return 600

    // Keep requests in reusable 32px buckets, with a small overscan for density/layout rounding.
    // The old 128/256/384/600 buckets could request 256px for a 56dp thumbnail and 600px for a
    // ~410px album tile. That wastes decode, memory-bandwidth, and GPU texture-upload time while
    // scrolling on high-density phones. Never request more than the previous quality buckets.
    val previousBucket =
        when {
            pixels <= 128f -> 128
            pixels <= 256f -> 256
            pixels <= 384f -> 384
            pixels <= 600f -> 600
            pixels <= 900f -> 900
            pixels <= 1200f -> 1200
            else -> 1600
        }
    val overscanned = (pixels.coerceAtLeast(1f) * 1.08f).toInt().let { value ->
        val roundedUp = ((value + 31) / 32) * 32
        roundedUp.coerceAtLeast(128)
    }
    return minOf(previousBucket, overscanned)
}

/** Resolve and decode independently of the mini and full player compositions. */
@Composable
internal fun LoadPlayerArtwork(
    motion: PlayerMotion,
    state: MusicArtworkState,
    item: Item?,
    width: Dp,
    height: Dp,
    offline: Boolean,
    loadArtwork: (Item, Int, Boolean) -> String?,
) {
    val session = state.playerSession
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val tabletLandscape = width >= 600.dp && width > height
    val maximumWidth = if (tabletLandscape) width * .42f - 48.dp else width - 48.dp
    val targetSide = minOf(maximumWidth.coerceAtLeast(1.dp), height * .405f)
    val requestWidth = with(density) { artworkRequestWidth(targetSide.toPx()) }
    val latestItem by rememberUpdatedState(item)
    val resolver by rememberUpdatedState(loadArtwork)
    val itemId = item?.id
    var source by
        remember(session, state.sessionRevision, itemId, offline, requestWidth) {
            mutableStateOf<String?>(null)
        }

    DisposableEffect(motion, session, state.sessionRevision, offline) {
        onDispose {
            motion.playingArtwork = null
            motion.previousArtwork = null
        }
    }
    LaunchedEffect(
        session,
        state.sessionRevision,
        itemId,
        item?.albumId,
        item?.type,
        item?.imageTags?.get("Primary"),
        offline,
        requestWidth,
        state.mediaRevision,
    ) {
        val current = latestItem
        source =
            if (current != null && session != null) {
                withContext(Dispatchers.IO) { resolver(current, requestWidth, offline) }
            } else null
    }
    LaunchedEffect(context, session, state.sessionRevision, itemId, offline, requestWidth, source) {
        val url = source ?: return@LaunchedEffect
        if (session == null || itemId == null) return@LaunchedEffect
        val request =
            ImageRequest.Builder(context)
                .data(url)
                .size(requestWidth)
                .precision(Precision.INEXACT)
                .build()
        val result =
            SingletonImageLoader.get(context).execute(request) as? SuccessResult
                ?: return@LaunchedEffect
        val previous = motion.playingArtwork
        if (previous?.itemId != itemId) motion.previousArtwork = previous
        motion.playingArtwork =
            DecodedPlayerArtwork(
                session,
                itemId,
                state.sessionRevision,
                offline,
                result.image,
            )
    }
}

internal fun fittedMusicArtwork(width: Dp, height: Dp, aspectRatio: Float): Pair<Dp, Dp> {
    val ratio = aspectRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
    val fittedWidth = minOf(width, height * ratio)
    return fittedWidth to fittedWidth / ratio
}

expect fun musicShape(radius: Dp): Shape

internal fun musicArtworkPlaceholderBackground(dark: Boolean): Color =
    if (dark) Color.White.copy(alpha = .12f) else Color(0xFFEEEEEF)

@Composable
internal fun MusicArtworkPlaceholderIcon(symbol: String, tint: Color, side: Dp) {
    MusicIcon(symbol, tint, side * .38f)
}

internal val DefaultMusicArtworkColor = Color(0xFF48484A)

@Composable
internal fun rememberArtworkSource(
    state: MusicArtworkState,
    item: Item?,
    width: Int,
    offline: Boolean,
    loadArtwork: (Item, Int, Boolean) -> String?,
): State<String?> =
    key(
        state.playerSession,
        state.sessionRevision,
        item?.id,
        item?.albumId,
        item?.type,
        item?.imageTags?.get("Primary"),
        width,
        offline,
    ) {
        val resolver by rememberUpdatedState(loadArtwork)
        val latestItem by rememberUpdatedState(item)
        produceState<String?>(null, state.sessionAvailable, state.mediaRevision) {
            val current = latestItem
            value =
                if (state.sessionAvailable && current != null) {
                    withContext(Dispatchers.IO) {
                        traceBellUi({ "Bell.Artwork.SourceResolve" }) {
                            resolver(current, width, offline)
                        }
                    }
                } else null
        }
    }

@Composable
internal fun rememberMusicArtworkColor(
    artworkState: MusicArtworkState,
    item: Item,
    offline: Boolean,
    loadArtwork: (Item, Int, Boolean) -> String?,
    loadArtworkPixels: suspend (String) -> ByteArray,
): State<Color> {
    val needsLookup =
        item.id.startsWith("jellify-album:") ||
            item.id.startsWith("jellify-mix:") ||
            (item.primaryImageAspectRatio == null && item.albumId != null)
    val artworkLookup by rememberArtworkLookupIndex(artworkState, needsLookup)
    val artItem =
        when {
            item.id.startsWith("jellify-album:") ->
                artworkLookup?.firstSongByAlbumName?.get(item.name)
            item.id.startsWith("jellify-mix:") ->
                artworkLookup?.mixBySeedId?.get(item.id.removePrefix("jellify-mix:"))?.seed
            else -> item
        }
    val url = rememberArtworkSource(artworkState, artItem, 64, offline, loadArtwork).value
    val cache = LocalMusicArtworkColors.current
    return produceState(cache[url] ?: DefaultMusicArtworkColor, url) {
        value =
            cache[url]
                ?: try {
                    if (url == null) DefaultMusicArtworkColor
                    else
                        withContext(Dispatchers.IO) {
                                dominantMusicColor(artworkPixels(loadArtworkPixels(url)))
                            }
                            .also { cache[url] = it }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    DefaultMusicArtworkColor
                }
    }
}

@Composable
internal fun AmbientArtwork(
    artworkState: MusicArtworkState,
    item: Item,
    offline: Boolean,
    loadArtwork: (Item, Int, Boolean) -> String?,
    loadArtworkPixels: suspend (String) -> ByteArray,
    player: Boolean = false,
    audio: PlayerAudioUiState = PlayerAudioUiState(),
    audioReactive: Boolean = true,
    showLyrics: Boolean = false,
    readVisualSpectrum: (FloatArray) -> Boolean = {
        it.fill(0f)
        false
    },
    modifier: Modifier = Modifier,
    animateColorChanges: Boolean = true,
) {
    if (player) {
        val motion = LocalPlayerMotion.current
        val source by rememberArtworkSource(artworkState, item, 600, offline, loadArtwork)
        MusicMeshBackground(
            item.id,
            MeshArtworkKey(
                artworkState.playerSession,
                artworkState.sessionRevision,
                artworkState.mediaRevision,
                item.id,
                item.albumId,
                item.imageTags?.get("Primary"),
                offline,
            ),
            source.takeIf { motion?.visible != false },
            audio,
            motion?.fullyExpanded != false,
            audioReactive,
            showLyrics,
            readVisualSpectrum,
            loadArtworkPixels,
            modifier,
        )
        return
    }
    val base by
        rememberMusicArtworkColor(
            artworkState,
            item,
            offline,
            loadArtwork,
            loadArtworkPixels,
        )
    MusicArtworkBackdrop(base, modifier, animateColorChanges)
}

@Composable
internal fun MusicArtworkBackdrop(
    base: Color = DefaultMusicArtworkColor,
    modifier: Modifier = Modifier,
    animateColorChanges: Boolean = true,
) {
    val bottomColor = lerp(base, Color.Black, .2f)
    val top = if (animateColorChanges) animateColorAsState(base, tween(650)).value else base
    val bottom =
        if (animateColorChanges) animateColorAsState(bottomColor, tween(650)).value else bottomColor
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, bottom))))
}

internal fun dominantMusicColor(pixels: IntArray): Color {
    if (pixels.isEmpty()) return Color(0xFF48484A)
    data class Bucket(
        var weight: Float = 0f,
        var r: Float = 0f,
        var g: Float = 0f,
        var b: Float = 0f,
    )
    val buckets = mutableMapOf<Int, Bucket>()
    var neutralWeight = 0f
    var neutralLuminance = 0f
    var chromaticWeight = 0f
    pixels.forEach { argb ->
        val alpha = (argb ushr 24 and 255) / 255f
        if (alpha < .5f) return@forEach
        val r = (argb ushr 16 and 255) / 255f
        val g = (argb ushr 8 and 255) / 255f
        val b = (argb and 255) / 255f
        val hi = maxOf(r, g, b)
        val lo = minOf(r, g, b)
        val saturation = (hi - lo) / hi.coerceAtLeast(.001f)
        val luminance = .2126f * r + .7152f * g + .0722f * b
        if (saturation <= .12f || hi < .12f) {
            neutralWeight += alpha
            neutralLuminance += luminance * alpha
        } else chromaticWeight += alpha
        if (hi in 0.12f..0.95f && saturation > .12f) {
            val w = .4f + saturation
            val key = ((r * 7).toInt() shl 6) or ((g * 7).toInt() shl 3) or (b * 7).toInt()
            val bucket = buckets.getOrPut(key) { Bucket() }
            bucket.weight += w
            bucket.r += r * w
            bucket.g += g * w
            bucket.b += b * w
        }
    }
    if (neutralWeight > 0f && (chromaticWeight < neutralWeight * .15f || buckets.isEmpty())) {
        val gray = (neutralLuminance / neutralWeight).coerceIn(.18f, .5f)
        return Color(gray, gray, gray)
    }
    val selected = buckets.values.maxByOrNull { it.weight } ?: return Color(0xFF48484A)
    val r = selected.r / selected.weight
    val g = selected.g / selected.weight
    val b = selected.b / selected.weight
    val hi = maxOf(r, g, b)
    val scale = hi.coerceIn(.3f, .8f) / hi.coerceAtLeast(.001f)
    return Color(
        (r * scale).coerceIn(0f, 1f),
        (g * scale).coerceIn(0f, 1f),
        (b * scale).coerceIn(0f, 1f),
    )
}

@Composable
internal expect fun MusicMeshBackground(
    itemId: String,
    artworkKey: MeshArtworkKey,
    source: String?,
    audio: PlayerAudioUiState,
    animate: Boolean,
    audioReactive: Boolean,
    showLyrics: Boolean,
    readVisualSpectrum: (FloatArray) -> Boolean,
    loadArtworkPixels: suspend (String) -> ByteArray,
    modifier: Modifier,
)
