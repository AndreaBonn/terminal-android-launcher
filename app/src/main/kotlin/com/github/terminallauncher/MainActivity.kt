package com.github.terminallauncher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.github.terminallauncher.core.StatusFormat
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.platform.NotificationRowsListener
import com.github.terminallauncher.platform.SystemIntents
import com.github.terminallauncher.platform.areSystemAnimationsEnabled
import com.github.terminallauncher.platform.statusFlow
import com.github.terminallauncher.ui.AgendaView
import com.github.terminallauncher.ui.TerminalScreen
import com.github.terminallauncher.ui.AppIcons
import com.github.terminallauncher.ui.LocalAppIcons
import com.github.terminallauncher.ui.LocalWidgetViews
import com.github.terminallauncher.ui.NotificationController
import com.github.terminallauncher.ui.TerminalViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    private val launcherApp get() = application as TerminalLauncherApp
    private val catalog get() = launcherApp.catalog
    private val widgetHost get() = launcherApp.widgetHost
    private val systemIntents by lazy { SystemIntents(applicationContext, launcherApp.catalog::resolve) }

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onSystemResult(it.resultCode == RESULT_OK)
    }

    private val readContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // The command that asked runs again only once the names are loaded, off the main thread
        launcherApp.contacts.refresh { viewModel.onSystemResult(granted) }
    }

    private val readCalendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Same as the contacts: `agenda` runs again once the events are loaded, off the main thread
        launcherApp.calendar.refresh { viewModel.onSystemResult(granted) }
    }

    private val recordAudio = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.voice.onPermission(it)
    }

    // The factory runs once per ViewModel, which outlives this Activity: it captures only app-scoped objects
    private val viewModel: TerminalViewModel by viewModels { viewModelFactory(launcherApp, systemIntents) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The terminal is dark in every theme: light bar icons regardless of the system's light or dark mode
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val status = statusFlow(applicationContext)
        val notifications = NotificationController(NotificationRowsListener.facts, launcherApp.notificationOpener)
        setContent {
            val snapshot by status.collectAsStateWithLifecycle(initialValue = null)
            val line = snapshot?.let { StatusFormat.format(it.now, it.battery, it.nextAlarm) }
            val agenda = nextEventView(snapshot?.now)
            val icons = AppIcons(cached = launcherApp.icons::cached, load = launcherApp.icons::load)
            CompositionLocalProvider(LocalWidgetViews provides widgetHost::createView, LocalAppIcons provides icons) {
                TerminalScreen(viewModel, areSystemAnimationsEnabled(this), status = line, notifications = notifications, agenda = agenda)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // The ViewModel reads the catalog when the input changes; an install with the input still needs this
                launch { catalog.apps.collect { viewModel.onAppsChanged() } }
                // Names arrive after the first load: chips and ghost text of what is typed catch up
                launch { launcherApp.contacts.loads.collect { viewModel.onAppsChanged() } }
                // drop(1): the count already reached was asked by this or a previous Activity, never twice
                launch { viewModel.voice.permissionRequests.drop(1).collect { recordAudio.launch(Manifest.permission.RECORD_AUDIO) } }
                viewModel.ui.map { it.systemScreen }.distinctUntilChanged().collect { it?.let(::openSystemScreen) }
            }
        }
    }

    /**
     * The calendar for the next-event line, read again when a load ends and at each minute of [now] (the line moves on
     * as events end); the window is loaded again when the hour changes, so an event 48 hours away shows up in time.
     */
    @Composable
    private fun nextEventView(now: LocalDateTime?): AgendaView? {
        val loads by launcherApp.calendar.loads.collectAsStateWithLifecycle()
        LaunchedEffect(now?.hour) { launcherApp.calendar.refresh() }
        if (now == null || loads == 0) return null
        return AgendaView(launcherApp.calendar.events(), now)
    }

    private fun openSystemScreen(screen: SystemScreen) {
        viewModel.onSystemScreenOpened()
        val opened = when (screen) {
            is SystemScreen.WidgetBind -> launchBind(screen)
            is SystemScreen.WidgetConfigure -> widgetHost.startConfigure(this, screen.appWidgetId, REQUEST_CONFIGURE)
            SystemScreen.ContactsPermission -> { readContacts.launch(Manifest.permission.READ_CONTACTS); true }
            SystemScreen.CalendarPermission -> { readCalendar.launch(Manifest.permission.READ_CALENDAR); true }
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
        // A permission changed from the system settings while away shows up here
        launcherApp.contacts.refresh()
        launcherApp.calendar.refresh()
        catalog.start()
        widgetHost.startListening()
        // A model downloaded or removed while the launcher was in the background shows at the next `voce`
        launcherApp.voice.refresh()
    }

    override fun onStop() {
        viewModel.voice.close()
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
