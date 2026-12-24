// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.home.composables

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.ui.composables.AlbumTile
import com.mocharealm.bell.ui.composables.MusicArtworkState
import com.mocharealm.bell.ui.composables.MusicText

@Composable
internal fun MusicShelf(
    title: String,
    artworkState: MusicArtworkState,
    loadArtwork: (Item, Int, Boolean) -> String?,
    items: List<Item>,
    onOpen: (Item) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    MusicText(title, 24, weight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
    Spacer(Modifier.height(4.dp))
    val list = rememberLazyListState()
    LazyRow(
        Modifier.fillMaxWidth(),
        state = list,
        flingBehavior = rememberSnapFlingBehavior(list, snapPosition = SnapPosition.Start),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.id }, contentType = { "music-shelf-item" }) { item ->
            AlbumTile(
                artworkState = artworkState,
                loadArtwork = loadArtwork,
                item = item,
                modifier = Modifier.width(156.dp),
                onOpen = { onOpen(item) },
            )
        }
    }
}
