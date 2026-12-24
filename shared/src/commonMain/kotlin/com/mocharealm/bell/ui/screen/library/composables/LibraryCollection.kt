// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.library.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.columns
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.artists
import com.mocharealm.bell.resources.library_grid
import com.mocharealm.bell.resources.library_list
import com.mocharealm.bell.resources.library_sort_a_to_z
import com.mocharealm.bell.resources.library_sort_date_added
import com.mocharealm.bell.resources.library_sort_last_played
import com.mocharealm.bell.resources.library_sort_newest
import com.mocharealm.bell.resources.library_sort_oldest
import com.mocharealm.bell.resources.library_sort_playlist_type
import com.mocharealm.bell.resources.library_sort_title
import com.mocharealm.bell.resources.library_sort_updated
import com.mocharealm.bell.resources.library_sort_z_to_a
import com.mocharealm.bell.ui.composables.MusicMenuAction
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal enum class LibrarySort(val label: StringResource, val usesDates: Boolean = false) {
    Title(Res.string.library_sort_title),
    Added(Res.string.library_sort_date_added, usesDates = true),
    LastPlayed(Res.string.library_sort_last_played, usesDates = true),
    Updated(Res.string.library_sort_updated, usesDates = true),
    PlaylistType(Res.string.library_sort_playlist_type),
    Artist(Res.string.artists),
}

internal class LibraryCollection(
    private val options: List<LibrarySort>,
    initialSort: LibrarySort = LibrarySort.Title,
    private val allowsGrid: Boolean = true,
) {
    var grid by mutableStateOf(allowsGrid)
        private set

    private var sort by mutableStateOf(initialSort)
    private var reversed by mutableStateOf(false)

    @Composable
    fun menu(): List<MusicMenuAction> {
        val actions = mutableListOf<MusicMenuAction>()
        if (allowsGrid) actions += libraryLayoutMenu(grid) { grid = it }
        options.forEachIndexed { index, option ->
            val active = sort == option
            val subtitle =
                if (active && option != LibrarySort.PlaylistType) {
                    stringResource(
                        if (option.usesDates) {
                            if (reversed) Res.string.library_sort_oldest
                            else Res.string.library_sort_newest
                        } else {
                            if (reversed) Res.string.library_sort_z_to_a
                            else Res.string.library_sort_a_to_z
                        }
                    )
                } else null
            actions +=
                MusicMenuAction(
                    title = stringResource(option.label),
                    icon = "",
                    selected = active,
                    subtitle = subtitle,
                    separatorBefore = allowsGrid && index == 0,
                ) {
                    if (sort == option && option != LibrarySort.PlaylistType) {
                        reversed = !reversed
                    } else {
                        sort = option
                        reversed = false
                    }
                }
        }
        return actions
    }

    @Composable
    fun sorted(items: List<Item>): List<Item> =
        remember(items, sort, reversed) {
            val title =
                compareBy<Item> {
                    it.sortName?.takeIf(String::isNotBlank)?.lowercase() ?: it.name.lowercase()
                }
            val order =
                when (sort) {
                    LibrarySort.Title -> if (reversed) title.reversed() else title
                    LibrarySort.Added -> dateOrder { it.created }
                    LibrarySort.LastPlayed -> dateOrder { it.userData.lastPlayed }
                    LibrarySort.Updated -> dateOrder { it.lastMediaAdded }
                    LibrarySort.PlaylistType -> compareBy { it.mediaType.orEmpty() }
                    LibrarySort.Artist ->
                        compareBy<Item> { it.artist.lowercase() }
                            .let {
                                if (reversed) it.reversed() else it
                            }
                }
            items.sortedWith(order.then(title))
        }

    private fun dateOrder(value: (Item) -> String?): Comparator<Item> =
        compareBy(nullsLast(if (reversed) naturalOrder<String>() else reverseOrder<String>())) {
            value(it)?.takeUnless { date -> date.startsWith("0001-") }
        }
}

internal const val RecentlyAddedLayoutPreference = "library.recentlyAdded.layout"

@Composable
internal fun libraryLayoutMenu(
    grid: Boolean,
    onGridChanged: (Boolean) -> Unit,
): List<MusicMenuAction> {
    val gridLabel = stringResource(Res.string.library_grid)
    val listLabel = stringResource(Res.string.library_list)
    return remember(grid, onGridChanged, gridLabel, listLabel) {
        listOf(
            MusicMenuAction(gridLabel, "square.grid.2x2", selected = grid) {
                onGridChanged(true)
            },
            MusicMenuAction(listLabel, "list.bullet", selected = !grid) {
                onGridChanged(false)
            },
        )
    }
}

internal fun LazyListScope.libraryCollectionGrid(
    items: List<Item>,
    columns: Int,
    tile: @Composable (Item, Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    val rowCount = (items.size - 1) / columns + 1
    items(
        count = rowCount,
        key = { items[it * columns].id },
        contentType = { "collection-grid-row" },
    ) { row ->
        val first = row * columns
        val end = minOf(first + columns, items.size)
        Row(
            Modifier.fillMaxWidth().padding(bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (index in first until end) {
                val item = items[index]
                key(item.id) { tile(item, Modifier.weight(1f)) }
            }
            repeat(columns - (end - first)) { Spacer(Modifier.weight(1f)) }
        }
    }
}
