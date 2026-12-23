package com.mocharealm.accompanist.lyrics.ui.composable.lyrics

/**
 * A lyric click during an active interlude must not replace the playback-follow actor with an
 * immediate click scroll. The playback timeline will retarget that same actor to the selected
 * lyric after the seek is applied.
 */
internal fun shouldResumeClickFollowImmediately(interludeItemIndex: Int): Boolean =
    interludeItemIndex < 0
