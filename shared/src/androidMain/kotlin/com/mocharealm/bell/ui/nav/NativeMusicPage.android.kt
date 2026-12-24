// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.LocalMusicGroupedPage
import com.mocharealm.bell.ui.composables.LocalMusicSearchFocused
import com.mocharealm.bell.ui.composables.LocalMusicTabletMode
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicText
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.CrossWindowBackdrop
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderScrollState
import io.github.neoruaa.glasmio.scaffold.GlasmioPageBody
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderCollapseState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdgeState

internal actual fun groupedMusicPageBackground(dark: Boolean): Color =
    defaultGlassColors(dark, MusicAccent).groupedBackground

@Composable
actual fun MusicPage(
    title: String,
    largeTitle: Boolean,
    horizontalInset: Dp,
    underHeader: Boolean,
    refreshing: Boolean,
    onRefresh: (() -> Unit)?,
    scrollToTopKey: Any?,
    alwaysShowTopBarTitle: Boolean,
    backgroundColor: Color?,
    topBarBlurEnabled: Boolean,
    content: LazyListScope.() -> Unit,
) {
    val page = LocalNativeMusicEntry.current
    val list = page?.list ?: rememberLazyListState()
    LaunchedEffect(scrollToTopKey) {
        if (
            scrollToTopKey != null &&
                (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0)
        )
            list.animateScrollToItem(0)
    }
    val collapse = rememberGlasmioHeaderCollapseState(list)
    val edge = rememberGlasmioHeaderScrollEdgeState(list)
    val edgeProgress = remember(edge) { { edge.value } }
    val pageTopBarBlurProgress =
        remember(edgeProgress, topBarBlurEnabled) {
            if (topBarBlurEnabled) edgeProgress else ({ 0f })
        }
    val scroll =
        remember(alwaysShowTopBarTitle, collapse, edgeProgress) {
            GlasmioHeaderScrollState(
                { if (alwaysShowTopBarTitle) 1f else collapse.value },
                edgeProgress,
            )
        }
    SideEffect { page?.scroll = scroll }
    val host = LocalNativeMusicPadding.current
    val groupedPage = LocalMusicGroupedPage.current
    val background = LocalNativeMusicBackground.current
    val pageBackground: (@Composable BoxScope.() -> Unit)? =
        if (groupedPage || backgroundColor != null) null else ({ background() })
    val pageBackdrop = rememberLayerBackdrop()
    val modalConsumers = remember { mutableIntStateOf(0) }
    val modalBackdrop =
        remember(pageBackdrop, modalConsumers) {
            CrossWindowBackdrop(
                pageBackdrop,
                onObserveSource = {
                    Snapshot.withoutReadObservation { modalConsumers.intValue++ }
                    val release: () -> Unit = {
                        Snapshot.withoutReadObservation { modalConsumers.intValue-- }
                    }
                    release
                },
            )
        }
    val searchLanding = title == Routes.Search && !LocalMusicSearchFocused.current
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val padding =
        PaddingValues(
            start = horizontalInset,
            end = horizontalInset,
            top =
                if (underHeader) 0.dp
                else if (searchLanding && !LocalMusicTabletMode.current) status + 9.dp
                else host.calculateTopPadding(),
            bottom = LocalNativeMusicBottom.current,
        )
    CompositionLocalProvider(LocalBlurBackdrop provides modalBackdrop) {
        GlasmioPageBody(
            contentPadding = padding,
            modifier = Modifier.bellUiTrace("PageBody"),
            backdrop = pageBackdrop,
            backgroundColor =
                backgroundColor
                    ?: if (groupedPage) groupedMusicPageBackground(LocalMusicDark.current)
                    else if (LocalMusicDark.current) Color.Transparent else Color.White,
            topBarBlurProgress = pageTopBarBlurProgress,
            background = pageBackground,
            captureFullBackdrop = modalConsumers.intValue > 0,
        ) { bodyPadding ->
            val pageList: @Composable () -> Unit = {
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(bodyPadding),
                    contentPadding = bodyPadding,
                ) {
                    if (largeTitle)
                        item(key = "native-large-title") {
                            androidx.compose.material3.Text(
                                title,
                                style = IosTypography.largeTitle,
                                fontWeight = FontWeight.Bold,
                                color = if (LocalMusicDark.current) Color.White else Color.Black,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = 1f - collapse.value
                                            scaleX = 1f - .04f * collapse.value
                                            scaleY = scaleX
                                            transformOrigin = TransformOrigin(0f, .5f)
                                        }
                                        // Read collapse from the graphics-layer block rather than
                                        // composition. Modifier.blur(radius) reads the animated
                                        // state while composing MusicPage, which invalidates the
                                        // page and its LazyColumn on every scroll/collapse frame.
                                        // Keeping the exact same 6dp * progress blur in the layer
                                        // preserves its appearance while avoiding that recomposition.
                                        .graphicsLayer {
                                            val blurRadius = 6.dp.toPx() * collapse.value
                                            shape = androidx.compose.ui.graphics.RectangleShape
                                            clip = true
                                            renderEffect =
                                                if (topBarBlurEnabled && blurRadius > 0f)
                                                    BlurEffect(
                                                        blurRadius,
                                                        blurRadius,
                                                        TileMode.Clamp,
                                                    )
                                                else null
                                        }
                                        .offset(y = if (searchLanding) 0.dp else (-10).dp)
                                        .padding(
                                            horizontal =
                                                (20.dp - horizontalInset).coerceAtLeast(0.dp),
                                            vertical = 6.dp,
                                        ),
                            )
                        }
                    content()
                }
            }
            if (onRefresh != null) {
                io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                    indicatorPadding = PaddingValues(top = bodyPadding.calculateTopPadding()),
                ) {
                    pageList()
                }
            } else pageList()
        }
    }
}

@Composable
actual fun MusicAlphabetIndex(sections: List<Pair<String, Int>>) {
    val list = LocalNativeMusicEntry.current?.list ?: return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier.width(20.dp)
                .padding(end = 2.dp)
                .pointerInput(sections) {
                    fun jump(y: Float) {
                        if (sections.isNotEmpty()) {
                            val index =
                                (y / size.height * sections.size).toInt().coerceIn(sections.indices)
                            list.requestScrollToItem(sections[index].second)
                        }
                    }
                    detectTapGestures { jump(it.y) }
                }
                .pointerInput(sections) {
                    var lastSection = -1
                    fun jump(y: Float) {
                        if (sections.isEmpty() || size.height == 0) return
                        val index =
                            (y / size.height * sections.size).toInt().coerceIn(sections.indices)
                        if (index == lastSection) return
                        lastSection = index
                        list.requestScrollToItem(sections[index].second)
                    }
                    detectDragGestures(
                        onDragStart = { position ->
                            lastSection = -1
                            jump(position.y)
                        }
                    ) { change, _ ->
                        change.consume()
                        jump(change.position.y)
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            sections.forEach { (letter, _) ->
                MusicText(letter, 10, MusicAccent, FontWeight.SemiBold, Modifier.height(14.dp))
            }
        }
    }
}
