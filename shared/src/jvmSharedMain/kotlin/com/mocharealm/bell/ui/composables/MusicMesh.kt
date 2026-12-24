// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.composables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
        runMeshFrames({ moving }) { time ->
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
    }
}
