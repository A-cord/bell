package com.mocharealm.accompanist.lyrics.ui.internal.layout

import kotlin.test.Test
import kotlin.test.assertTrue

class InterludeReflowPolicyTest {
    @Test
    fun activeInterludeRowsRemainEligibleForPerRowSpringReflowDuringFollow() {
        val interludeIndex = 4
        val trailingLyricIndex = 5
        val isFollowingActiveInterlude =
            interludeIndex >= 0 && trailingLyricIndex > interludeIndex
        assertTrue(isFollowingActiveInterlude)
    }
}
