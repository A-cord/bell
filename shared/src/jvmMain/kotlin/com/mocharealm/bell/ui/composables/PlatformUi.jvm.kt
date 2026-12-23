// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.back
import com.mocharealm.bell.ui.utils.musicTypography
import java.util.Locale
import org.jetbrains.compose.resources.stringResource

// Desktop host follows the sample's shared/desktop split. Android uses upstream Glasmio itself.
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable
actual fun BellTheme(dark: Boolean, content: @Composable () -> Unit) {
    val family =
        androidx.compose.runtime.remember {
            val file =
                java.io.File(
                    "E:/mocha/accompanist/lyrics-ui/sample/shared/src/commonMain/composeResources/font/sf_pro.ttf"
                )
            androidx.compose.ui.text.font.FontFamily(
                listOf(200, 300, 400, 500, 600, 700, 800).map { value ->
                    val weight = androidx.compose.ui.text.font.FontWeight(value)
                    androidx.compose.ui.text.platform.Font(
                        file = file,
                        weight = weight,
                        variationSettings =
                            androidx.compose.ui.text.font.FontVariation.Settings(
                                androidx.compose.ui.text.font.FontVariation.weight(value)
                            ),
                    )
                }
            )
        }
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
        typography = Typography().musicTypography(family),
    ) {
        CompositionLocalProvider(LocalMusicDark provides dark, content = content)
    }
}

private val systemLocaleAtStartup = Locale.getDefault()

@Composable
actual fun BellAppLocale(languageTag: String, content: @Composable () -> Unit) {
    val localeRevision = remember { mutableIntStateOf(0) }
    LaunchedEffect(languageTag) {
        val requestedLocale =
            if (languageTag == "system") systemLocaleAtStartup
            else Locale.forLanguageTag(languageTag)
        if (Locale.getDefault() != requestedLocale) {
            Locale.setDefault(requestedLocale)
            localeRevision.intValue++
        }
    }
    key(localeRevision.intValue) { content() }
}

actual fun artworkShape(): androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)

actual fun isVibrantPlusSupported(): Boolean = false

actual fun supportsDeviceMusicLibrary(): Boolean = false

@Composable actual fun BellBackHandler(enabled: Boolean, back: () -> Unit) {}

@Composable
actual fun BellPage(title: String, back: (() -> Unit)?, content: LazyListScope.() -> Unit) {
    val text_back = stringResource(Res.string.back)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                back?.let { BellButton(text_back, it) }
                Text(
                    title,
                    Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        content()
    }
}

@Composable
actual fun BellButton(label: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean) {
    FilledTonalButton(onClick, modifier, enabled) { Text(label) }
}

@Composable
actual fun BellField(
    value: String,
    change: (String) -> Unit,
    hint: String,
    secret: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onDone: (() -> Unit)?,
) {
    TextField(
        value,
        change,
        Modifier.fillMaxWidth().onFocusChanged { onFocusChanged(it.isFocused) },
        placeholder = { Text(hint) },
        singleLine = true,
        keyboardOptions =
            if (onDone != null) KeyboardOptions(imeAction = ImeAction.Done)
            else KeyboardOptions.Default,
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        visualTransformation =
            if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
actual fun BellSlider(
    value: Float,
    change: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    finished: () -> Unit,
) {
    Slider(value, change, valueRange = range, onValueChangeFinished = finished)
}

@Composable
actual fun BellGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

@Composable
actual fun BellRow(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    leading: @Composable (() -> Unit)?,
    trailing: @Composable (() -> Unit)?,
    showTopSeparator: Boolean,
    enabled: Boolean,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(onClick?.let { Modifier.clickable(enabled = enabled, onClick = it) } ?: Modifier)
            .heightIn(min = 68.dp)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
        }
        trailing?.invoke()
    }
}

@Composable
actual fun BellFormSurface(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
}

@Composable actual fun MusicSearchFieldGroup(content: @Composable () -> Unit) = content()
