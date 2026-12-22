package com.github.terminallauncher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.LineAction
import com.github.terminallauncher.core.TerminalLine

/** Touch target of a row with an action (decision D10); rows without one keep the height of a text line. */
private val TAPPABLE_MIN_HEIGHT = 44.dp

/** One line of the scrollback: plain text, an app line with its icon, and a button when it carries an [LineAction]. */
@Composable
fun ScrollbackLine(line: TerminalLine, iconPx: Int, onTap: (LineAction) -> Unit) {
    val action = line.action
    val modifier = if (action == null) {
        Modifier
    } else {
        Modifier.fillMaxWidth().heightIn(min = TAPPABLE_MIN_HEIGHT)
            .clickable(onClickLabel = action.label, role = Role.Button) { onTap(action) }
    }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        val app = line.app
        if (app == null) Text(line.text, style = lineStyle(line.kind)) else AppLine(line, app, iconPx)
    }
}
