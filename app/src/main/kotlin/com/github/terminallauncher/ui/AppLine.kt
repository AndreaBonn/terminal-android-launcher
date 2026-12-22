package com.github.terminallauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.AppRef
import com.github.terminallauncher.core.TerminalLine

/** App icons at a size in pixels: [cached] answers at once from memory, [load] decodes. Provided by MainActivity. */
class AppIcons(
    val cached: (AppRef, Int) -> ImageBitmap?,
    val load: suspend (AppRef, Int) -> ImageBitmap?,
)

val LocalAppIcons = staticCompositionLocalOf { AppIcons(cached = { _, _ -> null }, load = { _, _ -> null }) }

private val ICON_GAP = 8.dp

/**
 * A line of the app list: the icon, as tall as a line of text, then the name. The slot is there from the first
 * frame, so the list does not jump when the icon arrives, and stays empty when there is no icon.
 */
@Composable
fun AppLine(line: TerminalLine, app: AppRef, heightPx: Int) {
    val icons = LocalAppIcons.current
    // Lazy rows are positional: without the key a row reused for another app keeps showing the previous icon
    val icon by key(app, heightPx) {
        produceState(icons.cached(app, heightPx), app, heightPx) { if (value == null) value = icons.load(app, heightPx) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(with(LocalDensity.current) { heightPx.toDp() })) {
            icon?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.matchParentSize()) }
        }
        Spacer(Modifier.width(ICON_GAP))
        Text(line.text, style = lineStyle(line.kind))
    }
}
