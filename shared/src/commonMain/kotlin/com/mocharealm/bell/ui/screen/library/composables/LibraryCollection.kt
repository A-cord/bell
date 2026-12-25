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
import androidx.compose.runtime.produceState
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        // Keep callbacks stable so the layout actions and parent header context can be reused.
        val onGridChanged = remember(this) { { value: Boolean -> grid = value } }
        val layoutActions =
            if (allowsGrid) libraryLayoutMenu(grid, onGridChanged) else emptyList()
        val optionTitles = options.map { it to stringResource(it.label) }
        val oldestLabel = stringResource(Res.string.library_sort_oldest)
        val newestLabel = stringResource(Res.string.library_sort_newest)
        val descendingLabel = stringResource(Res.string.library_sort_z_to_a)
        val ascendingLabel = stringResource(Res.string.library_sort_a_to_z)

        return remember(
            grid,
            sort,
            reversed,
            layoutActions,
            optionTitles,
            oldestLabel,
            newestLabel,
            descendingLabel,
            ascendingLabel,
        ) {
            buildList {
                addAll(layoutActions)
                optionTitles.forEachIndexed { index, (option, title) ->
                    val active = sort == option
                    val subtitle =
                        if (active && option != LibrarySort.PlaylistType) {
                            if (option.usesDates) {
                                if (reversed) oldestLabel else newestLabel
                            } else {
                                if (reversed) descendingLabel else ascendingLabel
                            }
                        } else null
                    add(
                        MusicMenuAction(
                            title = title,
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
                    )
                }
            }
        }
    }

    @Composable
    fun sorted(items: List<Item>): List<Item> {
        val currentSort = sort
        val currentReversed = reversed
        // Sorting a large local library on the composition thread can miss frame deadlines.
        // Keep the current list visible while the new order is calculated on a worker.
        val sortedItems by
            produceState(
                initialValue = items,
                key1 = items,
                key2 = currentSort,
                key3 = currentReversed,
            ) {
                value =
                    withContext(Dispatchers.Default) {
                        val title =
                            compareBy<Item> {
                                it.sortName?.takeIf(String::isNotBlank)?.lowercase()
                                    ?: it.name.lowercase()
                            }
                        val order =
                            when (currentSort) {
                                LibrarySort.Title ->
                                    if (currentReversed) title.reversed() else title
                                LibrarySort.Added -> dateOrder({ it.created }, currentReversed)
                                LibrarySort.LastPlayed ->
                                    dateOrder({ it.userData.lastPlayed }, currentReversed)
                                LibrarySort.Updated ->
                                    dateOrder({ it.lastMediaAdded }, currentReversed)
                                LibrarySort.PlaylistType -> compareBy { it.mediaType.orEmpty() }
                                LibrarySort.Artist ->
                                    compareBy<Item> { it.artist.lowercase() }
                                        .let { if (currentReversed) it.reversed() else it }
                            }
                        items.sortedWith(order.then(title))
                    }
            }
        return sortedItems
    }

    private fun dateOrder(
        value: (Item) -> String?,
        reversed: Boolean,
    ): Comparator<Item> =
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
