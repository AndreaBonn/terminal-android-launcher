package com.github.terminallauncher.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Scrollback
import com.github.terminallauncher.core.TerminalLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** `scrollRequest` grows each time the view must jump to the newest line. */
data class TerminalUiState(
    val lines: List<TerminalLine> = emptyList(),
    val input: String = "",
    val scrollRequest: Int = 0,
)

class TerminalViewModel(private val handler: CommandHandler) : ViewModel() {
    private val state = MutableStateFlow(TerminalUiState())
    val ui: StateFlow<TerminalUiState> = state.asStateFlow()

    fun onInputChange(text: String) = state.update { it.copy(input = text) }

    fun submit() {
        val line = state.value.input
        val reply = handler.handle(line)
        val echo = TerminalLine("$PROMPT $line", LineKind.ECHO)
        state.update {
            val base = if (reply.clearScreen) emptyList() else Scrollback.append(it.lines, listOf(echo))
            it.copy(lines = Scrollback.append(base, reply.lines), input = "", scrollRequest = it.scrollRequest + 1)
        }
    }

    /** Home pressed while already home: empty prompt, newest line in view. */
    fun onHome() = state.update { it.copy(input = "", scrollRequest = it.scrollRequest + 1) }

    class Factory(private val handler: CommandHandler) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TerminalViewModel(handler) as T
    }

    companion object {
        const val PROMPT = "$"
    }
}
