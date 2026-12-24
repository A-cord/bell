// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.app_name
import com.mocharealm.bell.resources.back
import com.mocharealm.bell.resources.search
import com.mocharealm.bell.resources.user_avatar
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.LocalMusicGroupedPage
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicHeader
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.screen.library.librarySectionOptions
import com.mocharealm.bell.ui.screen.search.SearchViewModel
import com.mocharealm.bell.ui.screen.settings.SettingsAvatar
import org.jetbrains.compose.resources.stringResource

@Composable
internal actual fun MusicNavigationHost(
    route: String,
    backStack: List<String>,
    selectedTab: String,
    @Suppress("UNUSED_PARAMETER") searchModel: SearchViewModel,
    header: (String) -> MusicHeader,
    onBack: (String) -> Unit,
    onTab: (String) -> Unit,
    onSearch: () -> Unit,
    background: @Composable (String) -> Unit,
    miniPlayer: @Composable () -> Unit,
    sidebar: BellSidebar,
    content: @Composable (String) -> Unit,
) {
    val text_app_name = stringResource(Res.string.app_name)
    val text_back = stringResource(Res.string.back)
    val text_search = stringResource(Res.string.search)

    Box(Modifier.fillMaxSize()) {
        background(route)
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(200.dp).fillMaxHeight().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MusicText(text_app_name, 24, weight = FontWeight.Bold)
                LazyColumn(Modifier.weight(1f)) {
                    items(listOf(Routes.Home, Routes.Library), key = { it }) { label ->
                        TextButton({ onTab(label) }) { Text(routeTitle(label)) }
                    }
                    items(sidebar.pins, key = { "pin:${it.id}" }) { item ->
                        Row(
                            Modifier.fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable { sidebar.actions.openItem(item, false) }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MusicArtwork(
                                sidebar.artwork,
                                item,
                                Modifier.size(34.dp),
                                sidebar.actions.loadArtwork,
                                radius = 7.dp,
                                showBorder = false,
                                animateSharedArtwork = false,
                            )
                            Spacer(Modifier.width(12.dp))
                            MusicText(item.name, 14, weight = FontWeight.Medium)
                        }
                    }
                    items(
                        librarySectionOptions(sidebar.sections).filter {
                            it.shown && !it.section.sidebarOnly
                        },
                        key = { it.section.route },
                    ) { option ->
                        val section = option.section
                        val selected = route == section.route
                        val dark = LocalMusicDark.current
                        val foreground =
                            when {
                                selected -> MusicAccent
                                dark -> Color.White.copy(alpha = .72f)
                                else -> Color.Black.copy(alpha = .68f)
                            }
                        Row(
                            Modifier.fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (selected) MusicAccent.copy(alpha = .13f)
                                    else Color.Transparent
                                )
                                .clickable { sidebar.navigate(section.route) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MusicIcon(section.icon, foreground, 19.dp)
                            Spacer(Modifier.width(14.dp))
                            MusicText(
                                stringResource(section.title),
                                14,
                                foreground,
                                FontWeight.Medium,
                            )
                        }
                    }
                }
                TextButton(onSearch) { Text(text_search) }
                if (backStack.size > 1)
                    TextButton({ onBack(backStack[backStack.lastIndex - 1]) }) { Text(text_back) }
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { sidebar.navigate(Routes.Settings) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsAvatar(
                        sidebar.accountName,
                        sidebar.avatarUrl,
                        stringResource(Res.string.user_avatar),
                        42.dp,
                    )
                    Spacer(Modifier.width(11.dp))
                    MusicText(sidebar.accountName, 14, weight = FontWeight.SemiBold, lines = 1)
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalMusicPageActive provides true
                ) {
                    content(route)
                }
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp)) {
                    miniPlayer()
                }
            }
        }
    }
}

internal actual fun groupedMusicPageBackground(dark: Boolean): Color =
    if (dark) Color.Black else Color(0xFFF2F2F7)

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
actual fun MusicPage(
    title: String,
    largeTitle: Boolean,
    horizontalInset: Dp,
    underHeader: Boolean,
    refreshing: Boolean,
    onRefresh: (() -> Unit)?,
    scrollToTopKey: Any?,
    @Suppress("UNUSED_PARAMETER") alwaysShowTopBarTitle: Boolean,
    backgroundColor: Color?,
    @Suppress("UNUSED_PARAMETER") topBarBlurEnabled: Boolean,
    content: LazyListScope.() -> Unit,
) {
    val list = rememberLazyListState()
    LaunchedEffect(scrollToTopKey) {
        if (
            scrollToTopKey != null &&
                (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0)
        )
            list.animateScrollToItem(0)
    }
    val pageList: @Composable () -> Unit = {
        LazyColumn(
            Modifier.fillMaxSize()
                .background(
                    backgroundColor
                        ?: if (LocalMusicGroupedPage.current) {
                            groupedMusicPageBackground(LocalMusicDark.current)
                        } else {
                            Color.Transparent
                        }
                ),
            state = list,
            contentPadding =
                PaddingValues(
                    start = horizontalInset,
                    end = horizontalInset,
                    top = if (underHeader) 0.dp else 40.dp,
                    bottom = 96.dp,
                ),
        ) {
            if (largeTitle)
                item {
                    MusicText(
                        title,
                        34,
                        if (LocalMusicDark.current) Color.White else Color.Black,
                        androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier =
                            Modifier.padding(
                                horizontal = (20.dp - horizontalInset).coerceAtLeast(0.dp)
                            ),
                    )
                    Spacer(Modifier.height(20.dp))
                }
            content()
        }
    }
    if (onRefresh == null) pageList()
    else
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            pageList()
        }
}

@Composable actual fun MusicAlphabetIndex(sections: List<Pair<String, Int>>) {}
