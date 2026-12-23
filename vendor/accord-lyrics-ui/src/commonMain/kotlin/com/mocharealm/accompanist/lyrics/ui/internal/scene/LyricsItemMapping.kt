package com.mocharealm.accompanist.lyrics.ui.internal.scene

import com.mocharealm.accompanist.lyrics.ui.internal.playback.LyricsPlaybackTimeline
import com.mocharealm.accompanist.lyrics.ui.preparation.PreparedLine
import com.mocharealm.accompanist.lyrics.ui.preparation.PreparedLyrics

/** One entry in the actual lyrics column. Interludes are first-class rows, not lyric decorations. */
internal data class LyricsDisplayItem(
    val sourceIndex: Int,
    val isInterlude: Boolean,
)

/** Source indices belong to the timeline; displayed indices belong to the lazy list. */
internal class LyricsItemMapping(
    prepared: PreparedLyrics,
    timeline: LyricsPlaybackTimeline,
) {
    val sourceIndices = prepared.lines.indices.filter {
        prepared.lines[it] !in prepared.embeddedLines
    }
    val lines = sourceIndices.map { prepared.lines[it] }
    val displayItems: List<LyricsDisplayItem>
    private val sourceToItem: IntArray
    private val sourceToInterludeItem: IntArray

    init {
        val owners = mutableMapOf<PreparedLine, Int>()
        fun register(line: PreparedLine, item: Int) {
            owners[line] = item
            line.before.forEach { register(it, item) }
            line.after.forEach { register(it, item) }
        }

        val entries = ArrayList<LyricsDisplayItem>(sourceIndices.size * 2)
        sourceToItem = IntArray(prepared.lines.size) { -1 }
        sourceToInterludeItem = IntArray(prepared.lines.size) { -1 }
        val firstVisibleSource = sourceIndices.firstOrNull()
        sourceIndices.forEach { source ->
            val hasIntro = source == firstVisibleSource && timeline.introEnd.toLong() > 5000L
            val hasInterlude = source > 0 &&
                timeline.interludeEnds[source].toLong() - timeline.interludeStarts[source] > 5000L
            if (hasIntro) {
                // Intro focus is represented by source index 0 even when that source line is an
                // embedded accompaniment row and the first visible main line has another index.
                sourceToInterludeItem[0] = entries.size
                entries += LyricsDisplayItem(0, isInterlude = true)
            } else if (hasInterlude) {
                sourceToInterludeItem[source] = entries.size
                entries += LyricsDisplayItem(source, isInterlude = true)
            }
            sourceToItem[source] = entries.size
            entries += LyricsDisplayItem(source, isInterlude = false)
        }
        displayItems = entries

        sourceIndices.forEach { source ->
            val item = sourceToItem[source]
            prepared.lines[source]?.let { register(it, item) }
        }
        prepared.lines.forEachIndexed { source, line ->
            owners[line]?.let { sourceToItem[source] = it }
        }
    }

    /** Item containing the lyric itself. */
    fun itemIndex(sourceIndex: Int): Int = sourceToItem.getOrElse(sourceIndex) { -1 }

    /** Dedicated interlude row immediately before [sourceIndex], or -1 when none exists. */
    fun interludeItemIndex(sourceIndex: Int): Int =
        sourceToInterludeItem.getOrElse(sourceIndex) { -1 }
}
