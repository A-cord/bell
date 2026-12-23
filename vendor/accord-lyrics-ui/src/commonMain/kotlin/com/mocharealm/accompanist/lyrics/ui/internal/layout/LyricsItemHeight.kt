package com.mocharealm.accompanist.lyrics.ui.internal.layout

import com.mocharealm.accompanist.lyrics.ui.preparation.PreparedLine
import com.mocharealm.accompanist.lyrics.ui.internal.playback.LyricsPlaybackState

private fun PreparedLine.intrinsicSettledHeight(
    translationShown: Boolean,
    phoneticShown: Boolean,
    density: Float,
    nested: Boolean,
): Float {
    val geometry = variant(phoneticShown)
    var extent = geometry.height + if (nested) 16f * density else 0f
    if (!phoneticShown) for (row in geometry.rows)
        extent -= row.phoneticHeight + row.phoneticSpacingBefore
    if (translationShown) extent += translation?.size?.height ?: 0
    if (phoneticShown) extent += phonetic?.size?.height ?: 0
    if ((translationShown && translation != null) || (phoneticShown && phonetic != null))
        extent += 8f * density
    return extent
}

internal fun PreparedLine.settledHeight(
    playback: LyricsPlaybackState,
    translationShown: Boolean,
    phoneticShown: Boolean,
    density: Float,
    anticipateAccompaniment: Boolean = false,
    nested: Boolean = false,
): Float {
    if (nested && !playback.line(this).visible.value && !anticipateAccompaniment) return 0f
    var extent = intrinsicSettledHeight(translationShown, phoneticShown, density, nested)
    for (line in before) extent +=
        line.settledHeight(playback, translationShown, phoneticShown, density, anticipateAccompaniment, true)
    for (line in after) extent +=
        line.settledHeight(playback, translationShown, phoneticShown, density, anticipateAccompaniment, true)
    return extent
}

/** Height of the lyric band's own text and captions, excluding nested backing-vocal rows. */
internal fun PreparedLine.settledHeightWithoutNested(
    translationShown: Boolean,
    phoneticShown: Boolean,
    density: Float,
): Float = intrinsicSettledHeight(translationShown, phoneticShown, density, nested = false)
