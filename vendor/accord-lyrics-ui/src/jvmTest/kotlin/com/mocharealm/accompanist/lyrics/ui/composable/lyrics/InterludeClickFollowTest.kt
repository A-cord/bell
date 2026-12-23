package com.mocharealm.accompanist.lyrics.ui.composable.lyrics

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InterludeClickFollowTest {
    @Test
    fun activeInterludeKeepsPlaybackFollowActorInControl() {
        assertFalse(shouldResumeClickFollowImmediately(3))
    }

    @Test
    fun ordinaryLyricClickStillResumesImmediateFollow() {
        assertTrue(shouldResumeClickFollowImmediately(-1))
    }
}
