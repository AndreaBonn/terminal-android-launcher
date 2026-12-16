package com.github.terminallauncher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.github.terminallauncher.core.Dispatcher
import com.github.terminallauncher.core.Services
import com.github.terminallauncher.core.StatusFormat
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.WidgetController
import com.github.terminallauncher.platform.AliasRepository
import com.github.terminallauncher.platform.AndroidWidgetHost
import com.github.terminallauncher.platform.AppCatalog
import com.github.terminallauncher.platform.AppLauncher
import com.github.terminallauncher.platform.FileStore
import com.github.terminallauncher.platform.LauncherShortcutSource
import com.github.terminallauncher.platform.ProfileManager
import com.github.terminallauncher.platform.SettingsRepository
import com.github.terminallauncher.platform.SystemIntents
import com.github.terminallauncher.platform.SystemLauncherGateway
import com.github.terminallauncher.platform.SystemWidgetHost
import com.github.terminallauncher.platform.WidgetRepository
import com.github.terminallauncher.platform.areSystemAnimationsEnabled
import com.github.terminallauncher.platform.statusFlow
import com.github.terminallauncher.ui.TerminalScreen
import com.github.terminallauncher.ui.LocalWidgetViews
import com.github.terminallauncher.ui.TerminalExtras
import com.github.terminallauncher.ui.TerminalViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val profiles by lazy { ProfileManager(applicationContext) }
    private val catalog by lazy { AppCatalog(applicationContext, profiles) }
    private val systemIntents by lazy { SystemIntents(applicationContext, catalog::resolve) }
    private val widgetHost by lazy { SystemWidgetHost(applicationContext) }

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onSystemResult(it.resultCode == RESULT_OK)
    }

    private val viewModel: TerminalViewModel by viewModels {
        val launcherApps = getSystemService(LauncherApps::class.java)
        val store = FileStore(applicationContext.filesDir)
        val settings = SettingsRepository(store)
        val aliases = AliasRepository(store)
        val widgets = WidgetController(AndroidWidgetHost(applicationContext, widgetHost), WidgetRepository(store))
        val services = Services(
            opener = AppLauncher(SystemLauncherGateway(launcherApps), catalog::resolve),
            profiles = profiles,
            system = systemIntents,
            settings = settings,
            aliases = aliases,
            shortcuts = LauncherShortcutSource(launcherApps, catalog::resolve),
            widgets = widgets,
            vpn = systemIntents,
        )
        val dispatcher = Dispatcher(apps = { catalog.apps.value }, services = services)
        val extras = TerminalExtras(
            aliasNames = { aliases.book.entries.keys.toList() },
            widgetSlots = { widgets.board.slots },
            pruneWidgets = widgets::prune,
        )
        TerminalViewModel.Factory(dispatcher, { catalog.apps.value }, settings.flow, extras)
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
            CompositionLocalProvider(LocalWidgetViews provides widgetHost::createView) {
                TerminalScreen(viewModel, areSystemAnimationsEnabled(this), status = line)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.ui.map { it.systemScreen }.distinctUntilChanged().collect { it?.let(::openSystemScreen) }
            }
        }
    }

    private fun openSystemScreen(screen: SystemScreen) {
        viewModel.onSystemScreenOpened()
        val opened = when (screen) {
            is SystemScreen.WidgetBind -> launchBind(screen)
            is SystemScreen.WidgetConfigure -> widgetHost.startConfigure(this, screen.appWidgetId, REQUEST_CONFIGURE)
        }
        // A screen that cannot open counts as a refusal: the flow frees its widget id instead of waiting forever
        if (!opened) viewModel.onSystemResult(false)
    }

    private fun launchBind(screen: SystemScreen.WidgetBind): Boolean = try {
        bindWidget.launch(systemIntents.widgetBindIntent(screen.appWidgetId, screen.provider))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    // AppWidgetHost only offers the request-code API for the configuration screen
    @Deprecated("AppWidgetHost.startAppWidgetConfigureActivityForResult reports here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE) viewModel.onSystemResult(resultCode == RESULT_OK)
    }

    override fun onStart() {
        super.onStart()
        catalog.start()
        widgetHost.startListening()
    }

    override fun onStop() {
        widgetHost.stopListening()
        catalog.stop()
        super.onStop()
    }

    // singleTask Home: pressing Home while the launcher is in front delivers a new intent here
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onHome()
    }

    private companion object {
        const val REQUEST_CONFIGURE = 0x7E58
    }
}
