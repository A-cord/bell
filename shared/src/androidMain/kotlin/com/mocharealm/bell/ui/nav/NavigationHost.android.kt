// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.back
import com.mocharealm.bell.resources.cancel
import com.mocharealm.bell.resources.favorites
import com.mocharealm.bell.resources.home
import com.mocharealm.bell.resources.library
import com.mocharealm.bell.resources.music_library
import com.mocharealm.bell.resources.search
import com.mocharealm.bell.resources.search_music
import com.mocharealm.bell.resources.search_placeholder
import com.mocharealm.bell.resources.voice_input_unavailable
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.LocalMusicGridColumns
import com.mocharealm.bell.ui.composables.LocalMusicNativeSearch
import com.mocharealm.bell.ui.composables.LocalMusicSearchFocusChange
import com.mocharealm.bell.ui.composables.LocalMusicSearchFocused
import com.mocharealm.bell.ui.composables.LocalMusicSearchQuery
import com.mocharealm.bell.ui.composables.LocalMusicTabletMode
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicHeader
import com.mocharealm.bell.ui.composables.MusicNativeMenu
import com.mocharealm.bell.ui.composables.NativeMusicPlayerBackdrop
import com.mocharealm.bell.ui.screen.search.SearchViewModel
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.rememberSharedGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioAdaptiveNavigationScaffold
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationLayout
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationOperation
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationPhase
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationScaffold
import io.github.neoruaa.glasmio.scaffold.GlasmioPageTitle
import io.github.neoruaa.glasmio.scaffold.GlasmioSidebarTransition
import io.github.neoruaa.glasmio.scaffold.glasmioAdaptiveContent
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationLayout
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationScrollHint
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavDisplay
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion
import io.github.neoruaa.glasmio.scaffold.navigation.iosPopTransitionSpec
import io.github.neoruaa.glasmio.scaffold.navigation.iosPredictivePopTransitionSpec
import io.github.neoruaa.glasmio.scaffold.navigation.iosTransitionSpec
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioAdaptiveNavigationState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioSearchTransition
import io.github.neoruaa.glasmio.ui.GlasmioTabBar
import io.github.neoruaa.glasmio.ui.GlasmioTabBarDefaults
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val NoopSearchFocusChange: (Boolean) -> Unit = {}

@Composable
internal actual fun MusicNavigationHost(
    route: String,
    backStack: List<String>,
    selectedTab: String,
    searchModel: SearchViewModel,
    header: (String) -> MusicHeader,
    onBack: (String) -> Unit,
    onTab: (String) -> Unit,
    onSearch: () -> Unit,
    background: @Composable (String) -> Unit,
    miniPlayer: @Composable () -> Unit,
    sidebar: BellSidebar,
    content: @Composable (String) -> Unit,
) {
    val text_cancel = stringResource(Res.string.cancel)
    val text_favorites = stringResource(Res.string.favorites)
    val text_home = stringResource(Res.string.home)
    val text_library = stringResource(Res.string.library)
    val text_back = stringResource(Res.string.back)
    val text_voice_input_unavailable = stringResource(Res.string.voice_input_unavailable)
    val text_music_library = stringResource(Res.string.music_library)
    val text_search = stringResource(Res.string.search)
    val text_search_music = stringResource(Res.string.search_music)
    val text_search_placeholder = stringResource(Res.string.search_placeholder)

    val cardSources = remember { mutableMapOf<String, String>() }
    val artworkNavigation = LocalArtworkNavigation.current
    val screenCorners = playerWindowCorners()
    fun cardRoute(key: Any?) =
        key is String &&
            key.startsWith("album:") &&
            artworkNavigation
                ?.origins
                ?.get(key.removePrefix("album:").removeSuffix(":offline"))
                ?.token
                ?.startsWith("container:") == true
    var previousStack by remember { mutableStateOf(backStack) }
    LaunchedEffect(backStack) {
        val previous = previousStack.lastOrNull()
        val current = backStack.lastOrNull()
        if (
            current != null &&
                current != previous &&
                current !in previousStack &&
                cardRoute(current)
        )
            cardSources[current] = previous.orEmpty()
        previousStack = backStack
    }
    fun AnimatedContentTransitionScope<Scene<String>>.cardChange(): Boolean {
        val from = initialState.entries.lastOrNull()?.contentKey
        val to = targetState.entries.lastOrNull()?.contentKey
        return (cardRoute(to) && cardSources[to] == from) ||
            (cardRoute(from) && cardSources[from] == to)
    }
    val entries = remember { mutableMapOf<String, NativeMusicEntry>() }
    DisposableEffect(entries) {
        onDispose {
            entries.values.forEach { page -> page.menus.values.forEach { it.anchor.release() } }
        }
    }
    fun entry(key: String) = entries.getOrPut(key) { NativeMusicEntry() }
    val currentBack by rememberUpdatedState(onBack)
    val motion = remember {
        GlasmioNavHeaderMotion(backStack.last()) { from, to, pop ->
            if (
                (from in rootPages && to in rootPages) ||
                    to == Routes.Search ||
                    (pop && from == Routes.Search)
            )
                GlasmioNavigationOperation.Tab
            else if (pop) GlasmioNavigationOperation.Pop else GlasmioNavigationOperation.Push
        }
    }
    val transition by
        remember(motion) {
            derivedStateOf(structuralEqualityPolicy()) {
                val frame = motion.frame.value
                frame.transitionId to frame.phase
            }
        }
    var backTransitionId by remember { mutableLongStateOf(-1L) }
    var pendingBackTarget by remember { mutableStateOf<String?>(null) }
    fun goBack() {
        if (pendingBackTarget == null && backTransitionId < 0L && backStack.size > 1) {
            val target = backStack[backStack.lastIndex - 1]
            pendingBackTarget = target
            backTransitionId = motion.frame.value.transitionId + 1
            currentBack(target)
        }
    }
    fun requestHeaderBack() {
        if (pendingBackTarget == null && backTransitionId < 0L && backStack.size > 1) {
            val target = backStack[backStack.lastIndex - 1]
            pendingBackTarget = target
            backTransitionId = motion.frame.value.transitionId + 1
            currentBack(target)
        }
    }
    LaunchedEffect(transition) {
        if (
            backTransitionId >= 0L &&
                transition.first >= backTransitionId &&
                transition.second == GlasmioNavigationPhase.Idle
        )
            backTransitionId = -1L
    }
    LaunchedEffect(route, pendingBackTarget) {
        if (route == pendingBackTarget) pendingBackTarget = null
    }
    val active = backStack.lastOrNull() ?: route
    val activeRouteState = rememberUpdatedState(active)
    val tabletMode = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val adaptive = rememberGlasmioAdaptiveNavigationState()
    val layout = if (tabletMode) GlasmioNavigationLayout.TopTabs else glasmioNavigationLayout()
    val sidebarVisible = layout == GlasmioNavigationLayout.TopTabs && adaptive.sidebarExpanded
    fun pageHeader(route: String): MusicHeader {
        val spec = header(route)
        return if (sidebarVisible)
            spec.copy(actions = spec.actions.filterNot { it.id == "account" })
        else spec
    }
    val activeHeader = pageHeader(active)
    var sidebarEditing by remember { mutableStateOf(false) }
    val rootTabIconsSelected = active != Routes.Search
    val navScroll =
        rememberGlasmioNavigationScrollState(
            entry(active).list,
            enabled = !tabletMode && active != Routes.Search,
        )
    var pageSharedScope by remember { mutableStateOf<SharedTransitionScope?>(null) }
    val navigationBackdrop = rememberLayerBackdrop()
    val sharedBackdrop = rememberSharedGlassBackdrop(navigationBackdrop, navigationBackdrop)
    val playerBackdrop = LocalMusicPlayerBackdropHost.current
    val livePlayerBackdrop =
        remember(sharedBackdrop) { NativeMusicPlayerBackdrop(sharedBackdrop) }
    SideEffect {
        livePlayerBackdrop.dark = activeHeader.dark
        playerBackdrop?.source = livePlayerBackdrop
    }
    val topTabs = layout == GlasmioNavigationLayout.TopTabs
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current.density
    val selected = if (active == Routes.Search) text_search else selectedTab
    val searchQueryFlow =
        remember(searchModel) { searchModel.state.map { it.query }.distinctUntilChanged() }
    val observedSearchQuery by
        searchQueryFlow.collectAsState(initial = searchModel.state.value.query)
    var searchQuery by remember(searchModel) { mutableStateOf(TextFieldValue(observedSearchQuery)) }
    LaunchedEffect(observedSearchQuery) {
        if (searchQuery.text != observedSearchQuery)
            searchQuery = TextFieldValue(observedSearchQuery)
    }
    var searchBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var searchEditing by remember { mutableStateOf(false) }
    // Stable callback: changing root navigation/search state must not replace this CompositionLocal
    // value in every retained page.
    val searchFocusChange = remember {
        { focused: Boolean ->
            if (activeRouteState.value == Routes.Search) searchEditing = focused
        }
    }
    var searchEntryCompact by remember { mutableFloatStateOf(0f) }
    val searchFocused = active == Routes.Search && searchEditing
    LaunchedEffect(active) {
        traceBellUi({ "Bell.Route.${active.substringBefore(':')}" }) {}
        if (active in rootPages && active != Routes.Search) {
            searchEditing = false
            searchQuery = TextFieldValue()
            searchModel.search("")
        }
    }
    val searching = searchFocused && !tabletMode
    val searchTransition = rememberGlasmioSearchTransition(searching)
    val landingTransition = rememberGlasmioSearchTransition(active == Routes.Search)
    fun openSearchPage() {
        searchEntryCompact = navScroll.compactProgress.value
        onSearch()
    }
    fun selectTabPage(target: String) {
        onTab(target)
    }
    val voice =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result
            ->
            if (result.resultCode == Activity.RESULT_OK)
                result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.let {
                        searchQuery = TextFieldValue(it)
                        searchEditing = true
                        searchModel.search(it)
                    }
        }
    val context = LocalContext.current
    val tabs =
        listOf(
            GlasmioTabItem(
                Routes.Home,
                text_home,
                if (rootTabIconsSelected && selectedTab == Routes.Home) SfSymbol.MusicHouseFilled
                else SfSymbol.MusicHouse,
            ),
            GlasmioTabItem(
                Routes.Library,
                text_library,
                if (rootTabIconsSelected && selectedTab == Routes.Library)
                    SfSymbol.SquareStackFilled
                else SfSymbol.SquareStack,
            ),
        )
    GlasmioAdaptiveNavigationScaffold(
        state = adaptive,
        layout = layout,
        sidebarTransition = GlasmioSidebarTransition.Automatic,
        contentBackdrop = navigationBackdrop,
        sidebar = {
            BellTabletSidebar(
                sidebar = sidebar,
                active = active,
                dark = activeHeader.dark,
                visible = sidebarVisible,
                onSearch = ::openSearchPage,
                onTab = ::selectTabPage,
                onClose = adaptive::toggleSidebar,
                onEditingChange = { sidebarEditing = it },
            )
        },
        overlay = {
            if (topTabs) {
                val dark = activeHeader.dark
                CompositionLocalProvider(
                    LocalGlassColors provides defaultGlassColors(dark, MusicAccent),
                    LocalMusicDark provides dark,
                ) {
                    GlasmioBackdropProvider(sharedBackdrop) {
                        val dockModifier =
                            Modifier.align(Alignment.BottomCenter)
                                .then(
                                    if (tabletMode) Modifier.glasmioAdaptiveContent() else Modifier
                                )
                                .then(
                                    if (tabletMode) Modifier.fillMaxWidth(.8f).widthIn(max = 560.dp)
                                    else Modifier.fillMaxWidth()
                                )
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 8.dp)
                                .glasmioNavigationScrollHint(navScroll.scrollHintProgress)
                                .navigationBarsPadding()
                        Box(dockModifier) { miniPlayer() }
                    }
                }
            }
        },
    ) {
        NativeMusicSearchSurface(
            activeRoute = active,
            tabletMode = tabletMode,
            topTabs = topTabs,
            searchFocused = searchFocused,
            searchModel = searchModel,
            searchQuery = searchQuery,
            onSearchQueryChange = {
                searchQuery = it
                searchModel.search(it.text)
            },
            onSearchEditingChange = { searchEditing = it },
            searchTransition = searchTransition,
            sourceBoundsInWindow = searchBounds,
            navigationBackdrop = sharedBackdrop,
            pageSharedScope = pageSharedScope,
            searchAnimation = entry(Routes.Search).animation,
            tabletDark = activeHeader.dark,
        ) {
            Box(Modifier.fillMaxSize().nestedScroll(navScroll.nestedScrollConnection)) {
                GlasmioNavigationScaffold(
                    motion = motion,
                    contentBackdrop = navigationBackdrop,
                    headerBackdrop = sharedBackdrop,
                    topBarPreferredWidth =
                        if (tabletMode)
                            GlasmioTabBarDefaults.preferredWidth(tabs, showsSidebar = true)
                                .coerceAtMost(560.dp)
                        else null,
                    header = { key ->
                        val name = key as String
                        nativeMusicHeaderSpec(
                            name = name,
                            spec = if (name == active) activeHeader else pageHeader(name),
                            page = entry(name),
                            searchFocused = searchFocused,
                            tabletMode = tabletMode,
                            onBack = ::requestHeaderBack,
                        )
                    },
                    topBar =
                        if (topTabs)
                            ({ availableWidth ->
                                GlasmioTabBar(
                                    tabs,
                                    selected,
                                    { selectTabPage(it) },
                                    { openSearchPage() },
                                    text_search,
                                    searchLabel = text_search,
                                    onSidebarToggle = adaptive::toggleSidebar,
                                    onSearchBoundsChanged = { searchBounds = it },
                                    modifier =
                                        Modifier.widthIn(max = minOf(560.dp, availableWidth))
                                            .onGloballyPositioned {
                                                adaptive.tabBarBounds.value = it.boundsInWindow()
                                            },
                                )
                            })
                        else null,
                ) { padding ->
                    // Keep the lifted page surfaces inside the content plane. Header,
                    // dock and menus remain above them and sample the moving page.
                    SharedTransitionLayout(Modifier.fillMaxSize().bellUiTrace("Navigation")) {
                        val pageScope = this
                        SideEffect { pageSharedScope = pageScope }
                        CompositionLocalProvider(
                            LocalMusicSharedScope provides pageScope,
                            LocalNativeMusicPadding provides padding,
                        ) {
                            GlasmioNavDisplay(
                                backStack = backStack,
                                motion = motion,
                                onBack = { goBack() },
                                transitionSpec = {
                                    if (cardChange())
                                        fadeIn(
                                            tween(AlbumNavigationDurationMillis),
                                            initialAlpha = 1f,
                                        ) togetherWith
                                            fadeOut(
                                                tween(AlbumNavigationDurationMillis),
                                                targetAlpha = 1f,
                                            )
                                    else if (rootTabChange()) fadeIn() togetherWith fadeOut()
                                    else iosTransitionSpec<String>(direction, density).invoke(this)
                                },
                                popTransitionSpec = {
                                    if (cardChange())
                                        fadeIn(
                                            tween(AlbumNavigationDurationMillis),
                                            initialAlpha = 1f,
                                        ) togetherWith
                                            fadeOut(
                                                tween(AlbumNavigationDurationMillis),
                                                targetAlpha = 1f,
                                            )
                                    else if (rootTabChange(searchReturn = true))
                                        fadeIn() togetherWith fadeOut()
                                    else
                                        iosPopTransitionSpec<String>(direction, density)
                                            .invoke(this)
                                },
                                predictivePopTransitionSpec = { edge ->
                                    if (cardChange())
                                        fadeIn(
                                            tween(AlbumNavigationDurationMillis),
                                            initialAlpha = 1f,
                                        ) togetherWith
                                            fadeOut(
                                                tween(AlbumNavigationDurationMillis),
                                                targetAlpha = 1f,
                                            )
                                    else if (rootTabChange(searchReturn = true))
                                        fadeIn() togetherWith fadeOut()
                                    else
                                        iosPredictivePopTransitionSpec<String>(
                                                direction,
                                                density,
                                            )
                                            .invoke(this, edge)
                                },
                                entryProvider = { key ->
                                    NavEntry(key = key, contentKey = key) {
                                        // Nav3 retains outgoing entries for their exit transition.
                                        // Do not feed every retained page fresh root lambdas when
                                        // catalog/download state changes. An inactive page keeps
                                        // the last snapshot from when it was foregrounded; the
                                        // active page always receives the latest callbacks.
                                        val latestPageContent = rememberUpdatedState(content)
                                        val latestPageBackground = rememberUpdatedState(background)
                                        var retainedPageContent by
                                            remember(key) { mutableStateOf(content) }
                                        var retainedPageBackground by
                                            remember(key) { mutableStateOf(background) }
                                        SideEffect {
                                            if (key == active) {
                                                retainedPageContent = latestPageContent.value
                                                retainedPageBackground = latestPageBackground.value
                                            }
                                        }
                                        val renderPageContent =
                                            if (key == active) latestPageContent.value
                                            else retainedPageContent
                                        val renderPageBackground =
                                            if (key == active) latestPageBackground.value
                                            else retainedPageBackground
                                        val latestActiveHeader = rememberUpdatedState(activeHeader)
                                        var retainedHeader by
                                            remember(key) { mutableStateOf(pageHeader(key)) }
                                        SideEffect {
                                            if (key == active) retainedHeader = latestActiveHeader.value
                                        }
                                        val spec =
                                            if (key == active) latestActiveHeader.value
                                            else retainedHeader
                                        val pageBackground: @Composable () -> Unit =
                                            remember(key, renderPageBackground) {
                                                { renderPageBackground(key) }
                                            }
                                        val animation = LocalNavAnimatedContentScope.current
                                        entry(key).animation = animation
                                        CompositionLocalProvider(
                                            LocalMusicPageActive provides (key == active),
                                            LocalMusicAnimatedScope provides animation,
                                            LocalNativeMusicEntry provides entry(key),
                                            LocalMusicDark provides spec.dark,
                                            LocalMusicNativeSearch provides
                                                !(tabletMode && key == Routes.Search),
                                            LocalMusicTabletMode provides tabletMode,
                                            LocalNativeMusicPadding provides
                                                if (tabletMode && topTabs && key == Routes.Search)
                                                    PaddingValues(
                                                        start =
                                                            padding.calculateStartPadding(
                                                                direction
                                                            ),
                                                        top = padding.calculateTopPadding() + 56.dp,
                                                        end =
                                                            padding.calculateEndPadding(direction),
                                                        bottom = padding.calculateBottomPadding(),
                                                    )
                                                else padding,
                                            LocalMusicSearchFocused provides
                                                (key == Routes.Search && searchFocused),
                                            LocalMusicSearchFocusChange provides
                                                if (key == Routes.Search) searchFocusChange
                                                else NoopSearchFocusChange,
                                            LocalMusicSearchQuery provides
                                                if (key == Routes.Search) searchQuery.text else "",
                                            LocalNativeMusicBackground provides pageBackground,
                                            LocalNativeMusicBottom provides
                                                (WindowInsets.navigationBars
                                                    .asPaddingValues()
                                                    .calculateBottomPadding() +
                                                    if (topTabs) 80.dp else 150.dp),
                                        ) {
                                            val containerKey =
                                                artworkNavigation
                                                    ?.origins
                                                    ?.get(
                                                        key.removePrefix("album:")
                                                            .removeSuffix(":offline")
                                                    )
                                                    ?.token
                                                    ?.takeIf {
                                                        key.startsWith("album:") &&
                                                            it.startsWith("container:")
                                                    }
                                            GlasmioBackdropHost(
                                                Modifier.fillMaxSize()
                                                    .bellUiTrace("Page.${key.substringBefore(':')}")
                                                    .then(
                                                        musicSharedContainer(
                                                            containerKey,
                                                            screenCorners,
                                                            isDestination = true,
                                                        )
                                                    ),
                                                sampledContent = { renderPageBackground(key) },
                                                overlayContent = {
                                                    BoxWithConstraints(
                                                        Modifier.fillMaxSize()
                                                            .glasmioAdaptiveContent()
                                                    ) {
                                                        val gridColumns =
                                                            ((maxWidth - 40.dp + 12.dp) / 176.dp)
                                                                .toInt()
                                                                .coerceAtLeast(2)
                                                        CompositionLocalProvider(
                                                            LocalMusicGridColumns provides
                                                                gridColumns
                                                        ) {
                                                            renderPageContent(key)
                                                            GlasmioPageTitle(key)
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                if (!topTabs) {
                    val dark = activeHeader.dark
                    val navigationColors =
                        defaultGlassColors(dark, MusicAccent).let { colors ->
                            if (dark) {
                                colors.copy(
                                    groupedBackground =
                                        Color.Black.copy(alpha = 0.10f)
                                            .compositeOver(colors.groupedBackground),
                                    elevatedBackground =
                                        Color.Black.copy(alpha = 0.10f)
                                            .compositeOver(colors.elevatedBackground),
                                )
                            } else colors
                        }
                    CompositionLocalProvider(
                        LocalGlassColors provides navigationColors,
                        LocalMusicDark provides dark,
                    ) {
                        GlasmioBackdropProvider(sharedBackdrop) {
                            val dockModifier =
                                Modifier.align(Alignment.BottomCenter)
                                    .padding(horizontal = 20.dp)
                                    .padding(bottom = 8.dp)
                                    .glasmioNavigationScrollHint(navScroll.scrollHintProgress)
                                    .navigationBarsPadding()
                            MusicBottomDock(
                                tabs,
                                selectedTab,
                                navScroll.compactProgress,
                                landingTransition.progressState,
                                searchEntryCompact,
                                searchPage = active == Routes.Search,
                                searchEditing = searchFocused,
                                focusTransition = searchTransition.progressState,
                                onFocusSearch = { searchEditing = true },
                                onSearchPage = ::openSearchPage,
                                onReturnFromSearch = { goBack() },
                                onTab = { selectTabPage(it) },
                                onExpand = navScroll::expand,
                                onSearchBounds = { searchBounds = it },
                                backdrop = sharedBackdrop,
                                modifier = dockModifier,
                                onVoice = {
                                    try {
                                        voice.launch(
                                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                                .putExtra(
                                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                                )
                                                .putExtra(
                                                    RecognizerIntent.EXTRA_PROMPT,
                                                    text_search_music,
                                                )
                                        )
                                    } catch (_: android.content.ActivityNotFoundException) {
                                        android.widget.Toast.makeText(
                                                context,
                                                text_voice_input_unavailable,
                                                android.widget.Toast.LENGTH_SHORT,
                                            )
                                            .show()
                                    }
                                },
                                miniPlayer = miniPlayer,
                            )
                        }
                    }
                }
                entries.values
                    .flatMap { it.menus.values }
                    .forEach { menu ->
                        key(menu) {
                            if (menu.expanded) {
                                CompositionLocalProvider(
                                    LocalGlassColors provides
                                        defaultGlassColors(menu.dark, MusicAccent),
                                    LocalMusicDark provides menu.dark,
                                ) {
                                    MusicNativeMenu(
                                        menu.items,
                                        menu.anchor,
                                        navigationBackdrop,
                                    ) {
                                        menu.expanded = false
                                    }
                                }
                            }
                        }
                    }
            }
        }
        if (sidebarVisible && sidebarEditing) {
            Box(
                Modifier.fillMaxSize()
                    .glasmioAdaptiveContent()
                    .background(Color.Black.copy(alpha = .22f))
                    .clickable(interactionSource = null, indication = null, onClick = {})
                    .clearAndSetSemantics {}
            )
        }
    }
}
