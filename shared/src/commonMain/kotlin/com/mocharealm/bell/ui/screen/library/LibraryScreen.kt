// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.visible
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.downloads_empty_description
import com.mocharealm.bell.resources.downloads_empty_title
import com.mocharealm.bell.resources.library
import com.mocharealm.bell.resources.library_empty_description
import com.mocharealm.bell.resources.library_empty_title
import com.mocharealm.bell.resources.move_song_down
import com.mocharealm.bell.resources.move_song_up
import com.mocharealm.bell.resources.recently_added
import com.mocharealm.bell.resources.reorder_section
import com.mocharealm.bell.ui.composables.AlbumTile
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.LocalMusicGridColumns
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import com.mocharealm.bell.ui.utils.displayText
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableColumn

@Composable
internal fun LibraryScreen(
    state: LibraryScreenState,
    actions: LibraryActions,
    navigate: (String) -> Unit,
    title: String? = null,
    showDownloadedEntry: Boolean = true,
    preserveLatestGridCellSize: Boolean = false,
    editing: LibraryEditing? = null,
) {
    val text_library = stringResource(Res.string.library)
    val text_library_empty_title = stringResource(Res.string.library_empty_title)
    val text_library_empty_description = stringResource(Res.string.library_empty_description)
    val text_recently_added = stringResource(Res.string.recently_added)
    val emptyDownloaded = stringResource(Res.string.downloads_empty_title)
    val emptyDownloadedDescription = stringResource(Res.string.downloads_empty_description)
    val gridColumns = LocalMusicGridColumns.current
    val pinGridColumns = maxOf(gridColumns, 3)
    val offline = LocalMusicOffline.current

    val pins = state.pins
    val latest = state.latest
    val errorText = state.error?.displayText()
    val editingSections = editing?.mode == LibraryEditMode.Sections
    val latestRows = remember(latest, gridColumns) { latest.chunked(gridColumns) }
    val sections =
        remember(showDownloadedEntry, state.librarySections) {
            if (showDownloadedEntry) {
                librarySectionOptions(state.librarySections)
                    .filter { it.shown && !it.section.sidebarOnly }
                    .map { it.section }
            } else {
                LibrarySection.entries.filter { !it.sidebarOnly && it != LibrarySection.Downloaded }
            }
        }

    MusicPage(
        title ?: text_library,
        scrollToTopKey = editing?.mode,
        topBarBlurEnabled = false,
    ) {
        item("library-pins") {
            LibraryBrowseContent(!editingSections) {
                LibraryPinGrid(
                    artworkState = state.artwork,
                    loadArtwork = actions.loadArtwork,
                    onOpen = { actions.openItem(it, offline) },
                    pins = pins,
                    columns = pinGridColumns,
                    editing = editing,
                )
            }
        }
        item("library-sections") {
            AnimatedContent(
                targetState = editingSections,
                transitionSpec = {
                    (fadeIn(tween(180, delayMillis = 45)) +
                            slideInHorizontally(tween(220)) {
                                if (targetState) it / 16 else -it / 16
                            })
                        .togetherWith(fadeOut(tween(100)))
                        .using(SizeTransform(clip = false) { _, _ -> tween(230) })
                },
                label = "Library sections",
            ) { showEditor ->
                if (showEditor && editing != null) {
                    LibrarySectionEditor(editing)
                } else {
                    Column {
                        sections.forEach { section ->
                            LibrarySectionRow(
                                section,
                                Modifier.clickable(enabled = !editingSections) {
                                    navigate(section.route)
                                },
                            ) {
                                MusicIcon("chevron", libraryControlColor(), 19.dp)
                            }
                        }
                    }
                }
            }
        }
        item("library-latest-title") {
            LibraryBrowseContent(!editingSections) {
                Column {
                    Spacer(Modifier.height(28.dp))
                    MusicText(text_recently_added, 22, weight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
        if (latest.isEmpty())
            item("library-latest-empty") {
                LibraryBrowseContent(!editingSections) {
                    EmptyMusic(
                        if (showDownloadedEntry) text_library_empty_title else emptyDownloaded,
                        if (showDownloadedEntry) text_library_empty_description
                        else emptyDownloadedDescription,
                    )
                }
            }
        items(
            latestRows,
            key = { "latest:${it.first().id}" },
            contentType = { "album-grid-row" },
        ) { row ->
            LibraryBrowseContent(!editingSections) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach {
                        AlbumTile(
                            artworkState = state.artwork,
                            loadArtwork = actions.loadArtwork,
                            item = it,
                            modifier = Modifier.weight(1f),
                            onOpen = { actions.openItem(it, offline) },
                            enabled = !editingSections,
                        )
                    }
                    if (preserveLatestGridCellSize)
                        repeat(gridColumns - row.size) { Spacer(Modifier.weight(1f)) }
                    else if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        errorText?.let {
            item {
                LibraryBrowseContent(!editingSections) { MusicText(it, 14, MusicAccent, lines = 3) }
            }
        }
    }
}

@Composable
private fun LibraryBrowseContent(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter =
            expandVertically(tween(260), expandFrom = Alignment.Top, clip = false) +
                fadeIn(tween(180, delayMillis = 50)),
        exit =
            shrinkVertically(tween(230), shrinkTowards = Alignment.Top, clip = false) +
                fadeOut(tween(100)),
    ) {
        content()
    }
}

@Composable
private fun libraryControlColor() =
    if (LocalMusicDark.current) Color(0xFF636366) else Color(0xFFC5C5C7)

@Composable
private fun LibrarySectionRow(
    section: LibrarySection,
    modifier: Modifier = Modifier,
    selection: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val separator = if (LocalMusicDark.current) Color(0xFF38383A) else Color(0xFFE4E4E6)
    Row(modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selection != null) {
            selection()
            Spacer(Modifier.width(19.dp))
        }
        Box(Modifier.width(25.dp), contentAlignment = Alignment.Center) {
            MusicIcon(section.icon, MusicAccent, 25.dp)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicText(stringResource(section.title), 17, modifier = Modifier.weight(1f))
                trailing()
            }
            Canvas(Modifier.fillMaxWidth().height(1.dp)) {
                drawRect(separator, size = Size(size.width + 4.dp.toPx(), size.height))
            }
        }
    }
}

@Composable
internal fun LibrarySelectionCheck(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Box(
        Modifier.size(25.dp)
            .toggleable(
                value = checked,
                interactionSource = null,
                indication = null,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        MusicIcon(
            if (checked) "checkmark.circle.fill" else "circle",
            if (checked) MusicAccent else libraryControlColor(),
            23.dp,
            label,
        )
    }
}

@Composable
private fun LibrarySectionEditor(editing: LibraryEditing) {
    val options = editing.sections.filterNot { it.section.sidebarOnly }
    val haptics = LocalHapticFeedback.current
    val moveUp = stringResource(Res.string.move_song_up)
    val moveDown = stringResource(Res.string.move_song_down)
    val reorder = stringResource(Res.string.reorder_section)
    val liftColor = if (LocalMusicDark.current) Color(0xFF252527) else Color(0xFFF7F7F8)
    fun move(from: Int, to: Int): Boolean {
        if (from !in options.indices || to !in options.indices) return false
        return editing.moveSection(options[from].section.route, options[to].section.route)
    }

    ReorderableColumn(
        list = options,
        onSettle = { from, to -> move(from, to) },
        onMove = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, option, dragging ->
        ReorderableItem(modifier = Modifier.fillMaxWidth()) {
            LibrarySectionRow(
                option.section,
                Modifier.background(if (dragging) liftColor else Color.Transparent)
                    .longPressDraggableHandle(
                        onDragStarted = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    ),
                selection = {
                    LibrarySelectionCheck(
                        checked = option.shown,
                        label = stringResource(option.section.title),
                        onCheckedChange = { editing.setSectionShown(option.section, it) },
                    )
                },
            ) {
                Box(
                    Modifier.width(32.dp)
                        .fillMaxHeight()
                        .draggableHandle(
                            onDragStarted = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        )
                        .semantics {
                            contentDescription = reorder
                            customActions = buildList {
                                if (index > 0)
                                    add(
                                        CustomAccessibilityAction(moveUp) {
                                            move(index, index - 1)
                                        }
                                    )
                                if (index < options.lastIndex)
                                    add(
                                        CustomAccessibilityAction(moveDown) {
                                            move(index, index + 1)
                                        }
                                    )
                            }
                        },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    MusicIcon("grabber", libraryControlColor(), 22.dp)
                }
            }
        }
    }
}
