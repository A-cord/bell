// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.home_empty_description
import com.mocharealm.bell.resources.made_for_you
import com.mocharealm.bell.resources.mix_description
import com.mocharealm.bell.resources.mix_title
import com.mocharealm.bell.resources.music_recommendations
import com.mocharealm.bell.resources.no_music
import com.mocharealm.bell.resources.recently_added
import com.mocharealm.bell.resources.recently_played
import com.mocharealm.bell.resources.recommended_for_you
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.musicShape
import com.mocharealm.bell.ui.nav.LocalMusicPageActive
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.nav.coverKey
import com.mocharealm.bell.ui.nav.musicCorners
import com.mocharealm.bell.ui.nav.musicSharedContainer
import com.mocharealm.bell.ui.nav.rememberArtworkLink
import com.mocharealm.bell.ui.screen.home.composables.MusicShelf
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.ui.utils.LocalMusicPlayerPlus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HomeScreen(
    title: String,
    viewModel: HomeViewModel,
) {
    val text_made_for_you = stringResource(Res.string.made_for_you)
    val text_home_empty_description = stringResource(Res.string.home_empty_description)
    val text_no_music = stringResource(Res.string.no_music)
    val text_music_recommendations = stringResource(Res.string.music_recommendations)
    val text_recently_added = stringResource(Res.string.recently_added)
    val text_recently_played = stringResource(Res.string.recently_played)
    val text_recommended_for_you = stringResource(Res.string.recommended_for_you)
    val mixDescription = stringResource(Res.string.mix_description)

    val pageActive = LocalMusicPageActive.current
    val observedState by viewModel.state.collectAsStateWhile(pageActive)
    val screenState = observedState
    val loadArtwork = remember(viewModel) { viewModel::loadArtwork }
    val genreShelves by
        key(screenState.artwork.sessionRevision) {
            produceState(
                emptyList<Pair<Item, List<Item>>>(),
                screenState.genres,
                screenState.albums,
            ) {
                value =
                    withContext(Dispatchers.Default) {
                        if (screenState.genres.isEmpty()) return@withContext emptyList()
                        val albumsByGenre =
                            screenState.genres.associate {
                                it.name.lowercase() to mutableListOf<Item>()
                            }
                        for (album in screenState.albums) {
                            ensureActive()
                            if (album.type != "MusicAlbum") continue
                            for (genre in album.genres) {
                                val shelf = albumsByGenre[genre.lowercase()] ?: continue
                                if (shelf.size < 12 && shelf.lastOrNull() !== album)
                                    shelf.add(album)
                            }
                        }
                        screenState.genres
                            .asSequence()
                            .mapNotNull { genre ->
                                albumsByGenre[genre.name.lowercase()]
                                    ?.takeIf { it.isNotEmpty() }
                                    ?.let { genre to it }
                            }
                            .take(4)
                            .toList()
                    }
            }
        }

    val recommendationList = rememberLazyListState()
    val mixList = rememberLazyListState()
    // The row owns its gutters so scrolling cards reach the window edge, not a padded clip.
    MusicPage(
        title,
        horizontalInset = 0.dp,
        refreshing = screenState.refreshing,
        onRefresh = { viewModel.accept(HomeIntent.Refresh) },
    ) {
        if (screenState.recommendations.isNotEmpty())
            item(key = "recommendations", contentType = "recommendations") {
                Spacer(Modifier.height(24.dp))
                MusicText(
                    text_music_recommendations,
                    24,
                    weight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(4.dp))
                LazyRow(
                    Modifier.fillMaxWidth(),
                    state = recommendationList,
                    flingBehavior =
                        rememberSnapFlingBehavior(
                            recommendationList,
                            snapPosition = SnapPosition.Start,
                        ),
                    contentPadding =
                        PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        screenState.recommendations,
                        key = { it.id },
                        contentType = { "recommendation-card" },
                    ) { item ->
                        val link =
                            rememberArtworkLink(item.id, animateCover = false) {
                                viewModel.accept(HomeIntent.OpenItem(item))
                            }
                        val cardShape = remember { musicShape(9.dp) }
                        val reflectionColorFilter = remember {
                            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })
                        }
                        Box(Modifier.width(240.dp).padding(top = 10.dp).height(320.dp)) {
                            Box(
                                Modifier.fillMaxSize()
                                    .shadow(
                                        22.dp,
                                        cardShape,
                                        clip = false,
                                        ambientColor = Color.Black.copy(alpha = .125f),
                                        spotColor = Color.Black.copy(alpha = .125f),
                                    )
                            ) {
                                Box(
                                    Modifier.fillMaxSize()
                                        .then(musicSharedContainer(link.key, musicCorners(9.dp)))
                                        .graphicsLayer {
                                            compositingStrategy = CompositingStrategy.Offscreen
                                            clip = true
                                            shape = cardShape
                                        }
                                        .drawWithCache {
                                            val outline =
                                                cardShape.createOutline(size, layoutDirection, this)
                                            onDrawWithContent {
                                                drawContent()
                                                drawOutline(
                                                    outline,
                                                    Color.DarkGray.copy(alpha = .6f),
                                                    style = Stroke(width = 5f),
                                                    blendMode = BlendMode.Overlay,
                                                )
                                                drawOutline(
                                                    outline,
                                                    Color.DarkGray.copy(alpha = .08f),
                                                    style = Stroke(width = 5f),
                                                )
                                            }
                                        }
                                        .clickable(onClick = link.open)
                                ) {
                                    MusicArtwork(
                                        screenState.artwork,
                                        item,
                                        Modifier.align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .height(240.dp),
                                        loadArtwork,
                                        0.dp,
                                        sharedKey = link.key.coverKey(),
                                        animateSharedArtwork = false,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        showBorder = false,
                                    )
                                    Box(
                                        Modifier.align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(200.dp)
                                            .graphicsLayer {
                                                compositingStrategy = CompositingStrategy.Offscreen
                                                clip = true
                                            }
                                            .drawWithCache {
                                                val reflectionFade =
                                                    Brush.verticalGradient(
                                                        colors =
                                                            listOf(
                                                                Color.Transparent,
                                                                Color(0x4D000000),
                                                                Color(0xCC000000),
                                                                Color.Black,
                                                            ),
                                                        startY = size.height * .2f,
                                                        endY = size.height * .6f,
                                                    )
                                                val shade = Color.Black.copy(alpha = .3f)
                                                onDrawWithContent {
                                                    drawContent()
                                                    drawRect(shade, blendMode = BlendMode.Overlay)
                                                    drawRect(shade)
                                                    drawRect(
                                                        reflectionFade,
                                                        blendMode = BlendMode.DstIn,
                                                    )
                                                }
                                            }
                                    ) {
                                        MusicArtwork(
                                            screenState.artwork,
                                            item,
                                            Modifier.align(Alignment.TopCenter)
                                                .offset(y = 40.dp)
                                                .fillMaxWidth()
                                                .height(240.dp)
                                                .graphicsLayer {
                                                    scaleY = -1f
                                                    colorFilter = reflectionColorFilter
                                                }
                                                .blur(8.dp),
                                            loadArtwork,
                                            0.dp,
                                            contentScale =
                                                androidx.compose.ui.layout.ContentScale.Crop,
                                            showBorder = false,
                                            resolutionHint = 96,
                                        )
                                    }
                                    CompositionLocalProvider(LocalMusicPlayerPlus provides false) {
                                        Column(
                                            Modifier.align(Alignment.BottomStart)
                                                .padding(16.dp)
                                                .graphicsLayer { blendMode = BlendMode.Plus }
                                        ) {
                                            MusicText(
                                                text_recommended_for_you,
                                                13,
                                                Color.White.copy(alpha = .4f),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            MusicText(
                                                item.name,
                                                18,
                                                Color.White,
                                                FontWeight.SemiBold,
                                                lines = 2,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            MusicText(
                                                item.artist,
                                                14,
                                                Color.White.copy(alpha = .5f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        if (screenState.recentlyPlayed.isNotEmpty())
            item(key = "recently-played", contentType = "album-shelf") {
                MusicShelf(
                    text_recently_played,
                    screenState.artwork,
                    loadArtwork,
                    screenState.recentlyPlayed,
                    onOpen = { viewModel.accept(HomeIntent.OpenItem(it)) },
                )
            }
        if (screenState.mixes.isNotEmpty())
            item(key = "mixes", contentType = "mixes") {
                Spacer(Modifier.height(16.dp))
                MusicText(
                    text_made_for_you,
                    24,
                    weight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(4.dp))
                LazyRow(
                    Modifier.fillMaxWidth(),
                    state = mixList,
                    flingBehavior =
                        rememberSnapFlingBehavior(mixList, snapPosition = SnapPosition.Start),
                    contentPadding =
                        PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        screenState.mixes,
                        key = { it.seed.id },
                        contentType = { "mix-card" },
                    ) { mix ->
                        val link =
                            rememberArtworkLink("jellify-mix:${mix.seed.id}") {
                                viewModel.accept(HomeIntent.OpenMix(mix))
                            }
                        Column(Modifier.width(240.dp).clickable(onClick = link.open)) {
                            Box(
                                Modifier.height(240.dp)
                                    .fillMaxWidth()
                                    .then(musicSharedContainer(link.key, musicCorners(12.dp)))
                                    .clip(musicShape(12.dp))
                            ) {
                                MusicArtwork(
                                    screenState.artwork,
                                    mix.seed,
                                    Modifier.fillMaxSize(),
                                    loadArtwork,
                                    12.dp,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                )
                                Box(
                                    Modifier.fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = .7f),
                                                )
                                            )
                                        )
                                )
                                MusicText(
                                    text_made_for_you,
                                    32,
                                    Color.White,
                                    FontWeight.Bold,
                                    Modifier.align(Alignment.BottomStart).padding(16.dp),
                                    lines = 2,
                                )
                            }
                            Spacer(Modifier.height(7.dp))
                            MusicText(
                                stringResource(Res.string.mix_title, mix.seed.name),
                                16,
                                weight = FontWeight.SemiBold,
                            )
                            MusicText(mixDescription, 13, Color.Gray)
                        }
                    }
                }
            }
        if (screenState.latest.isNotEmpty())
            item(key = "recently-added", contentType = "album-shelf") {
                MusicShelf(
                    text_recently_added,
                    screenState.artwork,
                    loadArtwork,
                    screenState.latest,
                    onOpen = { viewModel.accept(HomeIntent.OpenItem(it)) },
                )
            }
        genreShelves.forEach { (genre, matching) ->
            item(key = "genre:${genre.id}", contentType = "album-shelf") {
                MusicShelf(
                    genre.name,
                    screenState.artwork,
                    loadArtwork,
                    matching,
                    onOpen = { viewModel.accept(HomeIntent.OpenItem(it)) },
                )
            }
        }
        if (
            screenState.recommendations.isEmpty() &&
                screenState.latest.isEmpty() &&
                !screenState.loading
        )
            item(key = "home-empty", contentType = "empty") {
                EmptyMusic(text_no_music, text_home_empty_description)
            }
    }
}
