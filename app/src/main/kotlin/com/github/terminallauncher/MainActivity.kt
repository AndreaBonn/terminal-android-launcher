package com.github.terminallauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.github.terminallauncher.core.Command
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.CommandParser
import com.github.terminallauncher.core.HelpTexts
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.ui.TerminalScreen
import com.github.terminallauncher.ui.TerminalViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: TerminalViewModel by viewModels { TerminalViewModel.Factory(handler) { emptyList() } }

    private val handler = CommandHandler { line ->
        when (val command = CommandParser.parse(line)) {
            Command.Empty -> Reply()
            Command.Clear -> Reply(clearScreen = true)
            is Command.Help -> Reply.text(*HelpTexts.page(command.topic).orEmpty().toTypedArray())
            else -> Reply.error("comando non ancora disponibile")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { TerminalScreen(viewModel) }
    }

    // singleTask Home: pressing Home while the launcher is in front delivers a new intent here
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onHome()
    }
}
