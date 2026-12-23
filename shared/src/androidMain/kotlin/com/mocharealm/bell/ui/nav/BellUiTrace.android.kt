// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import android.os.Trace
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout

internal actual fun isBellUiTraceEnabled(): Boolean = Trace.isEnabled()

internal actual fun beginBellUiTrace(label: String) = Trace.beginSection(label)

internal actual fun endBellUiTrace() = Trace.endSection()

internal actual fun Modifier.bellUiTrace(label: String): Modifier {
    if (!isBellUiTraceEnabled()) return this
    return layout { measurable, constraints ->
        traceBellUi({ "Bell.$label.layout" }) {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
    }.drawWithContent {
        traceBellUi({ "Bell.$label.draw ${size.width.toInt()}x${size.height.toInt()}" }) {
            drawContent()
        }
    }
}
