// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.mocharealm.bell.domain.model.SearchScope
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.cancel
import com.mocharealm.bell.resources.favorites
import com.mocharealm.bell.resources.music_library
import com.mocharealm.bell.resources.search_placeholder
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.screen.search.SearchState
import com.mocharealm.bell.ui.screen.search.SearchViewModel
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.ui.screen.search.composables.MusicSearchResults
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.BottomNavigationContact
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import io.github.neoruaa.glasmio.glass.LocalBottomControlContact
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.scaffold.GlasmioFloatingSearch
import io.github.neoruaa.glasmio.scaffold.GlasmioSearchTransition
import io.github.neoruaa.glasmio.scaffold.glasmioAdaptiveContent
import io.github.neoruaa.glasmio.ui.GlasmioSearchToolbar
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NativeMusicSearchSurface(
    activeRoute: String,
    tabletMode: Boolean,
    topTabs: Boolean,
    searchFocused: Boolean,
    searchModel: SearchViewModel,
    searchQuery: TextFieldValue,
    onSearchQueryChange: (TextFieldValue) -> Unit,
    onSearchEditingChange: (Boolean) -> Unit,
    searchTransition: GlasmioSearchTransition,
    sourceBoundsInWindow: Rect?,
    navigationBackdrop: Backdrop,
    pageSharedScope: SharedTransitionScope?,
    searchAnimation: AnimatedVisibilityScope?,
    tabletDark: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val cancelLabel = stringResource(Res.string.cancel)
    // Search results/history are high-churn state. Keep that subscription inside this surface
    // instead of the navigation host so result updates cannot recompose every retained page.
    val searchState by searchModel.state.collectAsStateWhile(activeRoute == Routes.Search)
    val placeholder = stringResource(Res.string.search_placeholder)
    val libraryLabel = stringResource(Res.string.music_library)
    val favoritesLabel = stringResource(Res.string.favorites)
    val searching = searchFocused && !tabletMode
    GlasmioFloatingSearch(
        active = searching,
        autoFocus = true,
        query = searchQuery,
        onQueryChange = onSearchQueryChange,
        onSearch = searchModel::search,
        onDismiss = {
            onSearchEditingChange(false)
            onSearchQueryChange(TextFieldValue())
            searchModel.search("")
        },
        placeholder = placeholder,
        cancelLabel = cancelLabel,
        handleBack = true,
        backdrop = navigationBackdrop,
        transition = searchTransition,
        sourceBoundsInWindow = sourceBoundsInWindow,
        results = { padding ->
            CompositionLocalProvider(
                LocalMusicSharedScope provides pageSharedScope,
                LocalMusicAnimatedScope provides searchAnimation,
            ) {
                MusicSearchResults(
                    searchState,
                    searchModel,
                    androidx.compose.foundation.layout.PaddingValues(
                        top = padding.calculateTopPadding() + 56.dp,
                        bottom = padding.calculateBottomPadding(),
                    ),
                )
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (searching)
                CompositionLocalProvider(
                    LocalGlassColors provides
                        defaultGlassColors(LocalMusicDark.current, MusicAccent)
                ) {
                    GlasmioSegmentedControl(
                        listOf(
                            SearchScope.Library to libraryLabel,
                            SearchScope.Favorites to favoritesLabel,
                        ),
                        searchState.searchScope,
                        searchModel::setSearchScope,
                        modifier =
                            Modifier.align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .fillMaxWidth(),
                        height = 44.dp,
                        backdrop = navigationBackdrop,
                    )
                }
            AnimatedVisibility(
                visible = tabletMode && activeRoute == Routes.Search,
                modifier = Modifier.align(Alignment.TopCenter),
                enter =
                    fadeIn(tween(220, delayMillis = 35)) +
                        slideInVertically(tween(260)) { -it / 3 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 4 },
            ) {
                TabletMusicSearchControls(
                    topTabs = topTabs,
                    searchState = searchState,
                    searchModel = searchModel,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchEditingChange = onSearchEditingChange,
                    placeholder = placeholder,
                    cancelLabel = cancelLabel,
                    libraryLabel = libraryLabel,
                    favoritesLabel = favoritesLabel,
                    navigationBackdrop = navigationBackdrop,
                    dark = tabletDark,
                )
            }
        }
    }
}

@Composable
private fun TabletMusicSearchControls(
    topTabs: Boolean,
    searchState: SearchState,
    searchModel: SearchViewModel,
    searchQuery: TextFieldValue,
    onSearchQueryChange: (TextFieldValue) -> Unit,
    onSearchEditingChange: (Boolean) -> Unit,
    placeholder: String,
    cancelLabel: String,
    libraryLabel: String,
    favoritesLabel: String,
    navigationBackdrop: Backdrop,
    dark: Boolean,
) {
    val chooserGlassBackdrop = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    val chooserPress = remember(scope) { InteractiveHighlight(scope) }
    CompositionLocalProvider(
        LocalGlassColors provides defaultGlassColors(dark, MusicAccent),
        LocalMusicDark provides dark,
    ) {
        GlasmioBackdropProvider(navigationBackdrop) {
            BottomNavigationContact(
                backdrop = navigationBackdrop,
                modifier =
                    Modifier.glasmioAdaptiveContent()
                        .statusBarsPadding()
                        .padding(top = if (topTabs) 64.dp else 4.dp)
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .height(48.dp),
                joinNearbyControls = true,
            ) {
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlasmioSearchToolbar(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        onSearch = searchModel::search,
                        onCancel = {},
                        cancelLabel = cancelLabel,
                        placeholder = placeholder,
                        modifier =
                            Modifier.weight(1f).onFocusChanged {
                                onSearchEditingChange(it.isFocused)
                            },
                        autoFocus = false,
                        morphProgress = 1f,
                        enabled = true,
                        showCancel = false,
                        observeChildPress = true,
                    )
                    Box(
                        Modifier.widthIn(min = 154.dp, max = 210.dp)
                            .height(48.dp)
                            .then(chooserPress.gestureModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        val contact = LocalBottomControlContact.current
                        val sharedMaterial =
                            contact?.takeIf { it.surface.value != null }?.materialBackdrop
                        val chooserBackdrop =
                            rememberCombinedBackdrop(
                                navigationBackdrop,
                                sharedMaterial ?: chooserGlassBackdrop,
                            )
                        GlassSurface(
                            modifier = Modifier.matchParentSize(),
                            backdrop = navigationBackdrop,
                            shape = Capsule(),
                            exportedBackdrop = chooserGlassBackdrop,
                            pressInteraction = chooserPress,
                        ) {}
                        GlasmioSegmentedControl(
                            listOf(
                                SearchScope.Library to libraryLabel,
                                SearchScope.Favorites to favoritesLabel,
                            ),
                            searchState.searchScope,
                            searchModel::setSearchScope,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            height = 40.dp,
                            backdrop = chooserBackdrop,
                        )
                    }
                }
            }
        }
    }
}
