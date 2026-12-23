// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player.composables

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.sp
import com.mocharealm.bell.ui.utils.MusicLineHeightStyle
import com.mocharealm.bell.ui.utils.musicPlatformTextStyle
import com.mocharealm.bell.ui.utils.musicPlus
import kotlin.math.roundToInt

internal const val DefaultLyricsContentSize = 34
internal const val DefaultLyricsTranslationSize = 18
internal const val DefaultLyricsPronunciationSize = 18

internal data class MusicLyricsTypography(
    val normal: TextStyle,
    val accompaniment: TextStyle,
    val translation: TextStyle,
    val phonetic: TextStyle,
)

@Composable
internal fun rememberMusicLyricsTypography(
    preferences: Map<String, String>
): MusicLyricsTypography {
    val base = LocalTextStyle.current
    val family = MaterialTheme.typography.bodyLarge.fontFamily
    val contentSize =
        preferences["lyrics.content.size"]?.toIntOrNull()?.coerceIn(12, 48)
            ?: DefaultLyricsContentSize
    val translationSize =
        preferences["lyrics.translation.size"]?.toIntOrNull()?.coerceIn(12, 48)
            ?: DefaultLyricsTranslationSize
    val pronunciationSize =
        preferences["lyrics.pronunciation.size"]?.toIntOrNull()?.coerceIn(12, 48)
            ?: DefaultLyricsPronunciationSize
    val contentWeight = lyricWeight(preferences["lyrics.content.weight"])
    val translationWeight = lyricWeight(preferences["lyrics.translation.weight"])
    val pronunciationWeight =
        preferences["lyrics.pronunciation.weight"]?.let(::lyricWeight) ?: FontWeight.SemiBold
    return remember(
        base,
        family,
        contentSize,
        translationSize,
        pronunciationSize,
        contentWeight,
        translationWeight,
        pronunciationWeight,
    ) {
        fun style(size: Int, weight: FontWeight, motion: TextMotion = TextMotion.Animated) =
            base.copy(
                fontFamily = family,
                fontSize = size.sp,
                lineHeight = TextUnit.Unspecified,
                fontWeight = weight,
                // Accord Revision 10 disables kerning and ligature substitution so letters
                // retain separate animated glyph positions instead of visually fusing.
                fontFeatureSettings = "'kern' 0, 'liga' 0, 'clig' 0",
                textMotion = motion,
                platformStyle = musicPlatformTextStyle(),
                lineHeightStyle = MusicLineHeightStyle,
            )
        MusicLyricsTypography(
            style(contentSize, contentWeight),
            style(((contentSize * (22f / 34f)).roundToInt()).coerceAtLeast(12), contentWeight),
            style(translationSize, translationWeight),
            style(pronunciationSize, pronunciationWeight, TextMotion.Static),
        )
    }
}

private fun lyricWeight(value: String?): FontWeight =
    when (value) {
        "regular" -> FontWeight.Normal
        "medium" -> FontWeight.Medium
        "semibold" -> FontWeight.SemiBold
        "heavy" -> FontWeight.ExtraBold
        else -> FontWeight.Bold
    }

@Composable
internal fun MusicStaticLyricText(text: String, style: TextStyle, alpha: Float = 1f) {
    androidx.compose.material3.Text(
        text,
        style = style,
        color = androidx.compose.ui.graphics.Color.White.copy(alpha = alpha),
        modifier =
            if (alpha < 1f) androidx.compose.ui.Modifier.musicPlus()
            else androidx.compose.ui.Modifier,
    )
}
