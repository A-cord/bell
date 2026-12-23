package com.mocharealm.accompanist.lyrics.ui.internal.effects

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp

// Alignment lines propagate through Columns/Boxes with their placement offsets. They describe
// retained drawing space, independently of the shrinking height consumed by list layout.
internal val LyricsVisualTop = HorizontalAlignmentLine(::minOf)
internal val LyricsVisualBottom = HorizontalAlignmentLine(::maxOf)

internal fun Modifier.lyricsVisualLayer(
    observePaint: () -> Unit,
    block: GraphicsLayerScope.() -> Unit,
): Modifier =
    lyricsLayerPaintObserver(observePaint).layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        layout(child.width, child.height) {
            // Keep the placement layer unclipped. LayerOutsets is not available in the
            // Compose UI artifact resolved by some Android builds, so avoid that newer API.
            child.placeWithLayer(0, 0) {
                block()
                clip = false
            }
        }
    }

// Skia records the paint for a layer with outsets in its parent's display list. Observing only
// the child layer's properties leaves that recorded alpha/filter unchanged. Observe those values
// in the parent draw scope too; text rasters and layout remain cached. Android's RenderNode
// applies these properties directly and needs no additional draw observation.
internal expect fun Modifier.lyricsLayerPaintObserver(observePaint: () -> Unit): Modifier
