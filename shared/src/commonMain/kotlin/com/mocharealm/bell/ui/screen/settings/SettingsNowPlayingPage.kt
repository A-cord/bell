// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Slider
import com.mocharealm.bell.ui.composables.MusicText
import kotlin.math.roundToInt
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.settings_always
import com.mocharealm.bell.resources.settings_audio_reactive_background
import com.mocharealm.bell.resources.settings_audio_reactive_help
import com.mocharealm.bell.resources.settings_music_reaction
import com.mocharealm.bell.resources.settings_particles
import com.mocharealm.bell.resources.settings_background_intensity
import com.mocharealm.bell.resources.settings_reaction_sensitivity
import com.mocharealm.bell.resources.settings_particle_speed
import com.mocharealm.bell.resources.settings_artwork_breathing
import com.mocharealm.bell.resources.settings_artwork_breathing_amount
import com.mocharealm.bell.resources.settings_player_effects
import com.mocharealm.bell.resources.settings_player_effects_help
import com.mocharealm.bell.resources.settings_automatic
import com.mocharealm.bell.resources.settings_background
import com.mocharealm.bell.resources.settings_blur_effect
import com.mocharealm.bell.resources.settings_dynamic_background
import com.mocharealm.bell.resources.settings_karaoke_lyrics
import com.mocharealm.bell.resources.settings_lyrics
import com.mocharealm.bell.resources.settings_lyrics_style
import com.mocharealm.bell.resources.settings_now_playing
import com.mocharealm.bell.resources.settings_off
import com.mocharealm.bell.resources.settings_phonetics_preference
import com.mocharealm.bell.resources.settings_plus
import com.mocharealm.bell.resources.settings_plus_effect
import com.mocharealm.bell.resources.settings_translation_language
import com.mocharealm.bell.resources.settings_vibrant
import com.mocharealm.bell.ui.composables.isVibrantPlusSupported
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.nav.Routes
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NowPlayingSettings(
    preferences: Map<String, String>,
    setPreference: (String, String) -> Unit,
    foreground: Color,
    secondary: Color,
    groupColor: Color,
    dark: Boolean,
) {
    val title = stringResource(Res.string.settings_now_playing)
    val plus = stringResource(Res.string.settings_plus_effect)
    val plusLabel = stringResource(Res.string.settings_plus)
    val vibrant = stringResource(Res.string.settings_vibrant)
    val lyrics = stringResource(Res.string.settings_lyrics)
    val style = stringResource(Res.string.settings_lyrics_style)
    val karaoke = stringResource(Res.string.settings_karaoke_lyrics)
    val blur = stringResource(Res.string.settings_blur_effect)
    val translationLanguage = stringResource(Res.string.settings_translation_language)
    val phonetics = stringResource(Res.string.settings_phonetics_preference)
    val automatic = stringResource(Res.string.settings_automatic)
    val always = stringResource(Res.string.settings_always)
    val off = stringResource(Res.string.settings_off)
    val background = stringResource(Res.string.settings_background)
    val dynamicBackground = stringResource(Res.string.settings_dynamic_background)
    val audioReactive = stringResource(Res.string.settings_audio_reactive_background)
    val audioReactiveHelp = stringResource(Res.string.settings_audio_reactive_help)
    val musicReaction = stringResource(Res.string.settings_music_reaction)
    val particles = stringResource(Res.string.settings_particles)
    val backgroundIntensity = stringResource(Res.string.settings_background_intensity)
    val reactionSensitivity = stringResource(Res.string.settings_reaction_sensitivity)
    val particleSpeed = stringResource(Res.string.settings_particle_speed)
    val artworkBreathing = stringResource(Res.string.settings_artwork_breathing)
    val artworkBreathingAmount = stringResource(Res.string.settings_artwork_breathing_amount)
    val playerEffectsHelp = stringResource(Res.string.settings_player_effects_help)

    MusicPage(title, largeTitle = false, horizontalInset = 20.dp, alwaysShowTopBarTitle = true) {
        item(key = "now-playing-settings-content") {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SettingsGroup(groupColor) {
                    SettingsChoiceRow(
                        title = plus,
                        value =
                            if (preferences["player.plusEffect"] == "vibrant") "vibrant"
                            else "plus",
                        options = listOf(plusLabel to "plus", vibrant to "vibrant"),
                        foreground = foreground,
                        secondary = secondary,
                        preferenceKey = "player.plusEffect",
                        enabled = isVibrantPlusSupported(),
                        showTopSeparator = false,
                    )
                }
                SettingsSection(lyrics, secondary) {
                    SettingsGroup(groupColor) {
                        val navigation = LocalSettingsNavigation.current
                        SettingsListRow(
                            title = style,
                            onClick = {
                                navigation.navigate(
                                    Routes.settingsPreference(navigation.route, "lyrics.style")
                                )
                            },
                            showDisclosure = true,
                            showTopSeparator = false,
                        )
                        SettingsDivider(dark)
                        SettingsToggleRow(
                            karaoke,
                            preferences["lyrics.karaokeWhenAvailable"] != "false",
                            foreground,
                            secondary,
                        ) {
                            setPreference("lyrics.karaokeWhenAvailable", it.toString())
                        }
                        SettingsDivider(dark)
                        SettingsToggleRow(
                            blur,
                            preferences["lyrics.blurEffect"] != "false",
                            foreground,
                            secondary,
                        ) {
                            setPreference("lyrics.blurEffect", it.toString())
                        }
                        SettingsDivider(dark)
                        SettingsLocaleChoiceRow(
                            title = translationLanguage,
                            value = preferences["lyrics.translationLanguage"] ?: "system",
                            displayLocaleTag = preferences["general.language"] ?: "system",
                            preferenceKey = "lyrics.translationLanguage",
                        )
                        SettingsDivider(dark)
                        SettingsChoiceRow(
                            title = phonetics,
                            value = preferences["lyrics.phonetics"] ?: "automatic",
                            options =
                                listOf(
                                    automatic to "automatic",
                                    off to "off",
                                    always to "always",
                                ),
                            foreground = foreground,
                            secondary = secondary,
                            preferenceKey = "lyrics.phonetics",
                        )
                    }
                }
                SettingsSection(background, secondary) {
                    SettingsGroup(groupColor) {
                        SettingsToggleRow(
                            dynamicBackground,
                            preferences["player.dynamicBackground"] != "false",
                            foreground,
                            secondary,
                            showTopSeparator = false,
                        ) {
                            setPreference("player.dynamicBackground", it.toString())
                        }
                        SettingsDivider(dark)
                        SettingsToggleRow(
                            audioReactive,
                            preferences["player.audioReactiveBackground"] != "false",
                            foreground,
                            secondary,
                            enabled = preferences["player.dynamicBackground"] != "false",
                        ) {
                            setPreference("player.audioReactiveBackground", it.toString())
                        }
                    }
                    SettingsFooter(audioReactiveHelp)
                }
                SettingsSection(stringResource(Res.string.settings_player_effects), secondary) {
                    SettingsGroup(groupColor) {
                        SettingsToggleRow(
                            musicReaction,
                            preferences["player.musicReaction"] != "false",
                            foreground,
                            secondary,
                            showTopSeparator = false,
                            enabled = preferences["player.dynamicBackground"] != "false",
                        ) {
                            setPreference("player.musicReaction", it.toString())
                        }
                        SettingsDivider(dark)
                        SettingsToggleRow(
                            particles,
                            preferences["player.particles"] != "false",
                            foreground,
                            secondary,
                            enabled = preferences["player.dynamicBackground"] != "false",
                        ) {
                            setPreference("player.particles", it.toString())
                        }
                        SettingsDivider(dark)
                        PlayerEffectSlider(
                            title = backgroundIntensity,
                            storedValue = preferences["player.backgroundIntensity"],
                            defaultValue = 100f,
                            range = 0f..200f,
                            foreground = foreground,
                            secondary = secondary,
                        ) { setPreference("player.backgroundIntensity", it.toString()) }
                        SettingsDivider(dark)
                        PlayerEffectSlider(
                            title = reactionSensitivity,
                            storedValue = preferences["player.reactionSensitivity"],
                            defaultValue = 100f,
                            range = 0f..200f,
                            foreground = foreground,
                            secondary = secondary,
                        ) { setPreference("player.reactionSensitivity", it.toString()) }
                        SettingsDivider(dark)
                        PlayerEffectSlider(
                            title = particleSpeed,
                            storedValue = preferences["player.particleSpeed"],
                            defaultValue = 100f,
                            range = 0f..300f,
                            foreground = foreground,
                            secondary = secondary,
                        ) { setPreference("player.particleSpeed", it.toString()) }
                        SettingsDivider(dark)
                        SettingsToggleRow(
                            artworkBreathing,
                            preferences["player.artworkBreathing"] == "true",
                            foreground,
                            secondary,
                        ) {
                            setPreference("player.artworkBreathing", it.toString())
                        }
                        SettingsDivider(dark)
                        PlayerEffectSlider(
                            title = artworkBreathingAmount,
                            storedValue = preferences["player.artworkBreathingAmount"],
                            defaultValue = 50f,
                            range = 0f..100f,
                            foreground = foreground,
                            secondary = secondary,
                        ) { setPreference("player.artworkBreathingAmount", it.toString()) }
                    }
                    SettingsFooter(playerEffectsHelp)
                }
            }
        }
    }
}


@Composable
private fun PlayerEffectSlider(
    title: String,
    storedValue: String?,
    defaultValue: Float,
    range: ClosedFloatingPointRange<Float>,
    foreground: Color,
    secondary: Color,
    onCommit: (Int) -> Unit,
) {
    val initial = (storedValue?.toFloatOrNull() ?: defaultValue).coerceIn(range.start, range.endInclusive)
    var value by remember(storedValue) { mutableFloatStateOf(initial) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MusicText(title, 14, foreground)
            MusicText("${value.roundToInt()}%", 13, secondary)
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            valueRange = range,
            onValueChangeFinished = { onCommit(value.roundToInt()) },
        )
    }
}
