package com.github.terminallauncher

import android.content.Intent
import android.graphics.Color
import android.content.pm.LauncherApps
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.terminallauncher.core.Dispatcher
import com.github.terminallauncher.core.StatusFormat
import com.github.terminallauncher.core.Services
import com.github.terminallauncher.platform.AppCatalog
import com.github.terminallauncher.platform.AliasRepository
import com.github.terminallauncher.platform.AppLauncher
import com.github.terminallauncher.platform.FileStore
import com.github.terminallauncher.platform.LauncherShortcutSource
import com.github.terminallauncher.platform.SettingsRepository
import com.github.terminallauncher.platform.ProfileManager
import com.github.terminallauncher.platform.SystemIntents
import com.github.terminallauncher.platform.SystemLauncherGateway
import com.github.terminallauncher.platform.areSystemAnimationsEnabled
import com.github.terminallauncher.platform.statusFlow
import com.github.terminallauncher.ui.TerminalScreen
import com.github.terminallauncher.ui.TerminalViewModel

class MainActivity : ComponentActivity() {
    private val profiles by lazy { ProfileManager(applicationContext) }
    private val catalog by lazy { AppCatalog(applicationContext, profiles) }

    private val viewModel: TerminalViewModel by viewModels {
        val launcher = AppLauncher(SystemLauncherGateway(getSystemService(LauncherApps::class.java)), catalog::resolve)
        val store = FileStore(applicationContext.filesDir)
        val settings = SettingsRepository(store)
        val aliases = AliasRepository(store)
        val services = Services(
            opener = launcher,
            profiles = profiles,
            system = SystemIntents(applicationContext, catalog::resolve),
            settings = settings,
            aliases = aliases,
            shortcuts = LauncherShortcutSource(getSystemService(LauncherApps::class.java), catalog::resolve),
        )
        val dispatcher = Dispatcher(apps = { catalog.apps.value }, services = services)
        TerminalViewModel.Factory(dispatcher, { catalog.apps.value }, settings.flow) { aliases.book.entries.keys.toList() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The terminal is dark in every theme: light bar icons regardless of the system's light or dark mode
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val status = statusFlow(applicationContext)
        setContent {
            val snapshot by status.collectAsStateWithLifecycle(initialValue = null)
            val line = snapshot?.let { StatusFormat.format(it.now, it.battery) }
            TerminalScreen(viewModel, areSystemAnimationsEnabled(this), status = line)
        }
    }

    override fun onStart() {
        super.onStart()
        catalog.start()
    }

    override fun onStop() {
        catalog.stop()
        super.onStop()
    }

    // singleTask Home: pressing Home while the launcher is in front delivers a new intent here
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onHome()
    }
}
