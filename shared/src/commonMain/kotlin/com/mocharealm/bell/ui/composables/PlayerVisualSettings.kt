// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.composables

/** Presentation-only controls for the Accord-inspired player ambience. */
internal data class PlayerVisualSettings(
    val musicReaction: Boolean = true,
    val particles: Boolean = true,
    val backgroundIntensity: Float = 1f,
    val reactionSensitivity: Float = 1f,
    val particleSpeed: Float = 1f,
)
