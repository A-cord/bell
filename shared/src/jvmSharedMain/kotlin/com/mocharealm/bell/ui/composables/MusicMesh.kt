// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.composables

import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mocharealm.bell.domain.playback.MusicSpectrum
import com.mocharealm.bell.ui.nav.LocalPlayerMotion
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.traceBellUi
import com.mocharealm.bell.ui.screen.player.PlayerAudioUiState
import com.mocharealm.bell.ui.screen.player.mesh.FengFrame
import com.mocharealm.bell.ui.screen.player.mesh.FengScene
import com.mocharealm.bell.ui.screen.player.mesh.MeshAlbum
import com.mocharealm.bell.ui.screen.player.mesh.MeshGradientRenderer
import com.mocharealm.bell.ui.screen.player.mesh.prepareCover
import com.mocharealm.bell.ui.screen.player.mesh.runMeshFrames
import com.mocharealm.bell.ui.utils.rememberMusicSpectrum
import java.io.File
import java.net.URI
import java.util.WeakHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class PlayerMesh {
    val scene = FengScene()
    val worker = Dispatchers.Default.limitedParallelism(1)
    var frame by mutableStateOf<FengFrame?>(null)
    var artworkKey: MeshArtworkKey? = null
    var source: String? = null
    var album: MeshAlbum? = null
}

// Retain one prepared album with the player across changes to its background composition.
private val playerMeshes = WeakHashMap<PlayerMotion, PlayerMesh>()

@Composable
internal actual fun MusicMeshBackground(
    itemId: String,
    artworkKey: MeshArtworkKey,
    source: String?,
    audio: PlayerAudioUiState,
    animate: Boolean,
    audioReactive: Boolean,
    showLyrics: Boolean,
    readVisualSpectrum: (FloatArray) -> Boolean,
    loadArtworkPixels: suspend (String) -> ByteArray,
    visualSettings: PlayerVisualSettings,
    modifier: Modifier,
) {
    val mix = com.mocharealm.bell.ui.screen.player.composables.LocalMixVisual.current
    val motion = LocalPlayerMotion.current
    val mesh =
        remember(motion) {
            motion?.let { playerMeshes.getOrPut(it) { PlayerMesh() } } ?: PlayerMesh()
        }
    val renderer = remember(mesh) { MeshGradientRenderer() }
    val layer = rememberGraphicsLayer()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var album by
        remember(mesh) { mutableStateOf(mesh.album.takeIf { mesh.artworkKey == artworkKey }) }
    DisposableEffect(renderer, layer) { onDispose { renderer.detachLayer(layer) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by
        remember(lifecycle) {
            mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            visible = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val spectrum =
        rememberMusicSpectrum(
            readVisualSpectrum,
            audioReactive && !audio.paused && visible && animate,
            itemId to audio.revision,
        )
    var effectsPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible, animate) {
        if (visible && animate) {
            var previousFrame = 0L
            while (true) {
                withFrameNanos { frame ->
                    if (previousFrame != 0L) {
                        val delta = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, .1f)
                        effectsPhase += delta
                    }
                    previousFrame = frame
                }
            }
        }
    }
    LaunchedEffect(source, artworkKey) {
        val url = source ?: return@LaunchedEffect
        val cached = mesh.album?.takeIf { mesh.artworkKey == artworkKey && mesh.source == url }
        if (cached != null) {
            traceBellUi({ "Bell.Artwork.MeshCacheHit" }) {}
            album = cached
            return@LaunchedEffect
        }
        val prepared =
            withContext(Dispatchers.IO) {
                try {
                    val bytes =
                        if (url.startsWith("file:")) File(URI(url.substringBefore('#'))).readBytes()
                        else loadArtworkPixels(url)
                    traceBellUi({ "Bell.Artwork.MeshPrepare bytes=${bytes.size}" }) {
                        prepareCover(bytes)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        if (prepared != null) {
            mesh.artworkKey = artworkKey
            mesh.source = url
            mesh.album = prepared
            album = prepared
        }
    }
    val playing = visible && animate && !audio.paused
    renderer.observeGpu(playing && album != null)
    LaunchedEffect(album, playing, visible, animate, audioReactive, showLyrics, size, mix) {
        val cover = album ?: return@LaunchedEffect
        if (!visible || size == IntSize.Zero || (!animate && mesh.frame != null))
            return@LaunchedEffect
        val viewport = size
        var first = true
        var moving = true
        runMeshFrames(33_333_333L, { moving }) { time ->
            val levels = if (playing && audioReactive) spectrum.value else MusicSpectrum.Zero
            val next =
                withContext(mesh.worker) {
                    traceBellUi({ "Bell.Mesh.Scene" }) {
                        mesh.scene.render(
                            cover,
                            viewport,
                            time,
                            playing,
                            showLyrics,
                            levels,
                            audioReactive,
                            first,
                            mix?.progress?.invoke(),
                        )
                    }
                }
            mesh.frame = next
            first = false
            moving = animate && next.moving
        }
    }
    Canvas(modifier.fillMaxSize().onSizeChanged { size = it }) {
        val frame = mesh.frame
        if (frame != null) renderer.draw(this, layer, frame)
        else drawRect(androidx.compose.ui.graphics.Color(0xFF252527))

        // Bell's FFT bands feed the Accord-style ambient layer directly. This is drawn
        // after the mesh so the blobs and particles remain visible above the artwork wash.
        drawAccordStyleMusicEffects(
            phase = effectsPhase,
            spectrum = if (playing && audioReactive) spectrum.value else MusicSpectrum.Zero,
            active = visible && animate,
            playing = playing,
            reactionEnabled = audioReactive && visualSettings.musicReaction,
            particlesEnabled = visualSettings.particles,
            intensity = visualSettings.backgroundIntensity,
            sensitivity = visualSettings.reactionSensitivity,
            particleSpeed = visualSettings.particleSpeed,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAccordStyleMusicEffects(
    phase: Float,
    spectrum: MusicSpectrum,
    active: Boolean,
    playing: Boolean,
    reactionEnabled: Boolean,
    particlesEnabled: Boolean,
    intensity: Float,
    sensitivity: Float,
    particleSpeed: Float,
) {
    if (!active) return
    val strength = intensity.coerceIn(0f, 2f)
    if (strength <= 0f) return

    val bass = if (reactionEnabled) (spectrum.low * sensitivity).coerceIn(0f, 1f) else 0f
    val mid = if (reactionEnabled) (spectrum.mid * sensitivity).coerceIn(0f, 1f) else 0f
    val treble = if (reactionEnabled) (spectrum.high * sensitivity).coerceIn(0f, 1f) else 0f
    val energy = (bass * .48f + mid * .34f + treble * .18f).coerceIn(0f, 1f)
    val beatPulse = if (playing && reactionEnabled) bass * .32f else 0f
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return

    val palette = listOf(
        androidx.compose.ui.graphics.Color(0xFF6D5DFB),
        androidx.compose.ui.graphics.Color(0xFF24B8D8),
        androidx.compose.ui.graphics.Color(0xFFFF6F91),
        androidx.compose.ui.graphics.Color(0xFFFFB45B),
    )
    val minimum = minOf(width, height)
    val orbit = phase * .18f
    val blobX = floatArrayOf(.19f, .82f, .16f, .84f)
    val blobY = floatArrayOf(.27f, .34f, .73f, .70f)
    val band = floatArrayOf(bass, mid, bass, treble)
    for (index in 0 until 4) {
        val angle = orbit * (if (index % 2 == 0) 1f else -1f) + index * 1.57f
        val x = (blobX[index] + kotlin.math.cos(angle) * .055f) * width
        val y = (blobY[index] + kotlin.math.sin(angle * .83f) * .045f) * height
        val response = if (reactionEnabled) band[index] else 0f
        val radius = minimum * (.33f + response * .18f + beatPulse) * (.65f + strength * .35f)
        val color = palette[index]
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = (.18f + response * .12f) * strength),
                    color.copy(alpha = .075f * strength),
                    androidx.compose.ui.graphics.Color.Transparent,
                ),
                center = androidx.compose.ui.geometry.Offset(x, y),
                radius = radius.coerceAtLeast(1f),
            ),
            radius = radius,
            center = androidx.compose.ui.geometry.Offset(x, y),
        )
    }

    if (reactionEnabled && playing && bass > .015f) {
        val pulseRadius = minimum * (.19f + bass * .16f)
        drawCircle(
            color = palette[0].copy(alpha = (.035f + energy * .09f) * strength),
            radius = pulseRadius,
            center = androidx.compose.ui.geometry.Offset(width * .5f, height * .43f),
            style = Stroke(width = minimum * (.012f + energy * .01f)),
        )
    }

    if (particlesEnabled && strength > 0f) {
        // Bell-native particle field, independently implemented to reproduce the
        // layered, drifting, beat-kicked particle feel of Accord's media panel.
        // Each particle has a stable deterministic seed, a life cycle, a curved
        // flow path and a short beat sparkle; no per-frame allocations are needed.
        val speed = particleSpeed.coerceIn(0f, 3f)
        val particleCount = 80
        val visualGain = strength.coerceAtMost(1.5f)
        val beat = if (reactionEnabled && playing) energy else 0f
        val bassKick = if (reactionEnabled && playing) bass else 0f
        val flowCenterX = width * .5f
        val flowCenterY = height * .52f
        for (index in 0 until particleCount) {
            val seed = index * 19.193f + 4.731f
            val randomA = fract(kotlin.math.sin(seed * 12.9898f) * 43_758.547f)
            val randomB = fract(kotlin.math.sin(seed * 78.233f) * 19_634.719f)
            val randomC = fract(kotlin.math.sin(seed * 39.425f) * 31_415.926f)
            val lifetime = 5.5f + randomC * 7.5f
            val age = fract(phase * (.12f + randomB * .07f) * speed + randomA) * lifetime
            val lifeIn = (age / (.45f + randomC * .35f)).coerceIn(0f, 1f)
            val lifeOut = ((lifetime - age) / (.8f + randomB * .5f)).coerceIn(0f, 1f)
            val lifeFade = minOf(lifeIn, lifeOut)
            val normalizedAge = age / lifetime

            // A slow upward drift bends around the artwork centre. Beat energy
            // briefly accelerates the path and adds a small radial displacement.
            val direction = if (index % 2 == 0) 1f else -1f
            val orbit = phase * (.13f + randomC * .12f) * speed + seed
            val flowX = kotlin.math.sin(orbit) * width * (.018f + randomB * .026f)
            val flowY = kotlin.math.cos(orbit * .73f) * height * .018f
            val launchX = (randomA * .92f + .04f) * width
            val launchY = (1.08f - normalizedAge * (1.18f + bassKick * .2f)) * height
            val radialKick = bassKick * height * (.025f + randomC * .045f)
            val x = (launchX + flowX + direction * radialKick * kotlin.math.cos(orbit)).coerceIn(-width * .04f, width * 1.04f)
            val y = launchY + flowY - radialKick * kotlin.math.sin(orbit)

            val sparkleWave = ((kotlin.math.sin(phase * (1.8f + randomB * 2.4f) + seed) + 1f) * .5f)
            val beatSpark = if (beat > .08f) (beat * sparkleWave).coerceIn(0f, 1f) else 0f
            val baseRadius = if (randomC > .8f) 1.7f else .85f + randomB * .8f
            val radius = (baseRadius + beatSpark * (1.4f + randomA)) * visualGain
            val color = palette[index % palette.size]
            val alpha = ((.08f + randomC * .13f + beatSpark * .38f) * lifeFade * visualGain)
                .coerceIn(0f, .68f)
            if (alpha > .008f) {
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius.coerceAtLeast(.45f),
                    center = androidx.compose.ui.geometry.Offset(x, y),
                )
                // Bright, brief pinprick highlights on stronger transients.
                if (beatSpark > .42f && randomC > .55f) {
                    drawCircle(
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = alpha * .42f),
                        radius = (radius * .48f).coerceAtLeast(.35f),
                        center = androidx.compose.ui.geometry.Offset(x, y),
                    )
                }
            }
        }
    }
}

private fun fract(value: Float): Float = value - kotlin.math.floor(value)
