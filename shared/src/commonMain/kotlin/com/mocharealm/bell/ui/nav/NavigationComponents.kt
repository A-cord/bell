// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.ui.composables.MusicHeader
import com.mocharealm.bell.ui.screen.search.SearchViewModel

/** Whether a retained navigation entry is the foreground page. Hidden pages keep their state
 * but pause high-churn collectors until they become visible again. */
internal val LocalMusicPageActive = staticCompositionLocalOf { true }

@Composable
internal expect fun MusicNavigationHost(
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
)

internal expect fun groupedMusicPageBackground(dark: Boolean): Color

@Composable
expect fun MusicPage(
    title: String,
    largeTitle: Boolean = true,
    horizontalInset: Dp = 20.dp,
    underHeader: Boolean = false,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    scrollToTopKey: Any? = null,
    alwaysShowTopBarTitle: Boolean = false,
    backgroundColor: Color? = null,
    topBarBlurEnabled: Boolean = false,
    content: LazyListScope.() -> Unit,
)

@Composable expect fun MusicAlphabetIndex(sections: List<Pair<String, Int>>)
