package com.github.terminallauncher.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

const val STATUS_TAG = "terminal-status"

/** Time, date and battery above the scrollback, in the accent color of the theme. */
@Composable
fun StatusLine(text: String?) {
    text ?: return
    Text(
        text,
        style = promptStyle(),
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).testTag(STATUS_TAG),
    )
}
