package com.github.terminallauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.delay

/** Classic terminal blink: 530 ms on, 530 ms off. */
const val CURSOR_BLINK_MS = 530

/** Exposed to tests: whether the block cursor is drawn right now. */
val CursorVisible = SemanticsPropertyKey<Boolean>("CursorVisible")

/** Exposed to tests: the character index the block cursor is drawn at. */
val CursorCaret = SemanticsPropertyKey<Int>("CursorCaret")

/** Blinks while [blinking]; always visible when system animations are off. Restarts on every key press. */
@Composable
fun rememberCursorVisible(blinking: Boolean, restartKey: Any? = null): Boolean {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(blinking, restartKey) {
        visible = true
        while (blinking) {
            delay(CURSOR_BLINK_MS.toLong())
            visible = !visible
        }
    }
    return visible
}

fun Modifier.cursorVisibility(visible: Boolean): Modifier = semantics { this[CursorVisible] = visible }

/** Where and how to draw the block cursor of the input line. */
data class BlockCursor(
    val layout: TextLayoutResult?,
    val caret: Int,
    val charWidth: Float,
    val color: Color,
    val visible: Boolean,
)

/** Draws a block one character wide at the caret, behind the text, when visible. */
fun Modifier.blockCursor(cursor: BlockCursor) = cursorVisibility(cursor.visible)
    .semantics { this[CursorCaret] = cursor.caret }
    .drawBehind {
        val layout = cursor.layout
        if (cursor.visible && layout != null) {
            val rect = layout.getCursorRect(cursor.caret.coerceIn(0, layout.layoutInput.text.length))
            drawRect(cursor.color, topLeft = Offset(rect.left, rect.top), size = Size(cursor.charWidth, rect.height))
        }
    }
