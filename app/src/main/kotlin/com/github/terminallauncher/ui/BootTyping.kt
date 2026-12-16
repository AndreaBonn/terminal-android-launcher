package com.github.terminallauncher.ui

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.LineKind

const val BOOT_TAG = "terminal-boot"

/** Types BootSequence.LINES frame by frame, then calls [onDone] once. */
@Composable
fun BootTyping(onDone: () -> Unit) {
    var lines by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        var elapsed = 0L
        while (elapsed < BootSequence.DURATION_MS) {
            elapsed = withFrameMillis { it } - start
            lines = BootSequence.typed(elapsed)
        }
        onDone()
    }
    Column(Modifier.testTag(BOOT_TAG)) {
        lines.forEach { Text(it, style = lineStyle(LineKind.OUTPUT)) }
    }
}

/** The boot effect plays once per process: the first time the terminal is shown after the app starts. */
object BootGate {
    private var played = false

    fun claim(): Boolean = !played.also { played = true }

    /** Tests run many screens in one process; each boot test starts from a fresh process state. */
    @VisibleForTesting
    fun reset() {
        played = false
    }
}
