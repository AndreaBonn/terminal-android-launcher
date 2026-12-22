package com.github.terminallauncher.platform

import android.app.Instrumentation
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.SizeF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Spike T130 (docs/adr/013-widget-pressione-lunga.md): can a long press on a hosted widget be told apart from a
 * short tap, with the tap still reaching the widget? Real touch events (Instrumentation.sendPointerSync) on the
 * real clock widget of the AVD, through three rigs: a Compose container with combinedClickable, one with
 * detectTapGestures, and an AppWidgetHostView subclass with a long-press timer in onInterceptTouchEvent.
 * Each test logs its numbers under the tag SPIKE and asserts what was measured.
 */
@OptIn(ExperimentalFoundationApi::class)
class WidgetLongPressSpikeTest {
    @get:Rule(order = 0)
    val timeout: Timeout = Timeout(TEST_TIMEOUT_S, TimeUnit.SECONDS)

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val host = object : AppWidgetHost(context, SPIKE_HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?) =
            ProbeHostView(context)
    }
    private val longClicks = AtomicInteger()
    private val taps = AtomicInteger()
    private var appWidgetId = -1
    private lateinit var probe: ProbeHostView

    @After
    fun cleanUp() {
        host.stopListening()
        if (appWidgetId >= 0) host.deleteAppWidgetId(appWidgetId)
        shell("am force-stop $CLOCK_PACKAGE")
    }

    private fun bindClock(): ProbeHostView {
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        host.startListening()
        appWidgetId = host.allocateAppWidgetId()
        val manager = android.appwidget.AppWidgetManager.getInstance(context)
        assertTrue(manager.bindAppWidgetIdIfAllowed(appWidgetId, CLOCK))
        var view: ProbeHostView? = null
        compose.runOnUiThread {
            view = host.createView(context, appWidgetId, manager.getAppWidgetInfo(appWidgetId)) as ProbeHostView
            view!!.reportSizeOnLayout()
        }
        probe = view!!
        return probe
    }

    private fun showClock(wrap: @Composable (@Composable () -> Unit) -> Unit) {
        compose.setContent {
            wrap { AndroidView(factory = { probe }, modifier = Modifier.fillMaxWidth().height(WIDGET_HEIGHT.dp)) }
        }
        assertTrue("widget never drew", waitFor(DRAW_MS) { probe.hasText() })
        compose.runOnUiThread { probe.listenToClickableChildren() }
    }

    private fun center(): Pair<Float, Float> {
        val at = IntArray(2)
        compose.runOnUiThread { probe.getLocationOnScreen(at) }
        return Pair(at[0] + probe.width / 2f, at[1] + probe.height / 2f)
    }

    /** Touch at the widget centre for [holdMs]: a real finger, through the system input dispatch. */
    private fun touch(holdMs: Long) {
        // The widget re-applies its views on every provider update, dropping the listeners: wait, then attach
        Thread.sleep(STABLE_MS)
        compose.runOnUiThread { probe.listenToClickableChildren() }
        val (x, y) = center()
        val down = SystemClock.uptimeMillis()
        fun send(action: Int, at: Long) = instrumentation.sendPointerSync(
            MotionEvent.obtain(down, at, action, x, y, 0).apply { source = android.view.InputDevice.SOURCE_TOUCHSCREEN },
        )
        send(MotionEvent.ACTION_DOWN, down)
        Thread.sleep(holdMs)
        send(MotionEvent.ACTION_UP, SystemClock.uptimeMillis())
        Thread.sleep(SETTLE_MS)
    }

    /** The widget's click opens the clock app: seeing it in front within [CLOCK_WAIT_MS] means the tap reached it. */
    private fun clockLaunched(): Boolean = waitFor(CLOCK_WAIT_MS) {
        shell("dumpsys activity activities").lineSequence()
            .firstOrNull { it.contains("topResumedActivity") }.orEmpty().contains(CLOCK_PACKAGE)
    }

    private fun report(rig: String, gesture: String, launched: Boolean) {
        Log.i(
            "SPIKE",
            "$rig/$gesture: host saw ${probe.seen()} widgetChildrenSaw=${probe.childSeen()} composeLongClick=${longClicks.get()} composeTap=${taps.get()} " +
                "subclassLongPress=${probe.longPresses.get()} clockLaunched=$launched",
        )
    }

    @Composable
    private fun combined(content: @Composable () -> Unit) {
        Box(Modifier.combinedClickable(onLongClick = { longClicks.incrementAndGet() }, onClick = { taps.incrementAndGet() })) { content() }
    }

    @Composable
    private fun tapGestures(content: @Composable () -> Unit) {
        Box(
            Modifier.pointerInput(Unit) {
                detectTapGestures(onLongPress = { longClicks.incrementAndGet() }, onTap = { taps.incrementAndGet() })
            },
        ) { content() }
    }

    /** Variant (a): the Compose container never hears the long press; the widget gets it as a click. */
    private fun composeRig(rig: String, wrap: @Composable (@Composable () -> Unit) -> Unit) {
        bindClock()
        showClock(wrap)
        touch(holdMs = LONG_HOLD_MS)
        val longLaunched = clockLaunched()
        report(rig, "long", longLaunched)
        assertTrue("$rig: the container heard a long press", longClicks.get() == 0)
        assertTrue("$rig: the widget did not get a complete click", probe.childSeen() == "DOWN,UP")
    }

    private fun composeTap(rig: String, wrap: @Composable (@Composable () -> Unit) -> Unit) {
        bindClock()
        showClock(wrap)
        touch(holdMs = TAP_HOLD_MS)
        val launched = clockLaunched()
        report(rig, "tap", launched)
        assertTrue("$rig: the short tap did not reach the widget", probe.childSeen() == "DOWN,UP")
    }

    @Test
    fun combinedClickable_longPress_isNotSeenByTheContainer() = composeRig("combinedClickable") { combined(it) }

    @Test
    fun combinedClickable_shortTap_reachesTheWidget() = composeTap("combinedClickable") { combined(it) }

    @Test
    fun detectTapGestures_longPress_isNotSeenByTheContainer() = composeRig("detectTapGestures") { tapGestures(it) }

    @Test
    fun detectTapGestures_shortTap_reachesTheWidget() = composeTap("detectTapGestures") { tapGestures(it) }

    /** Variant (b): the AppWidgetHostView subclass sees the long press and cancels the widget's click. */
    @Test
    fun hostViewSubclass_longPress_isDetected_andTheWidgetDoesNotOpen() {
        bindClock()
        probe.detectLongPress = true
        showClock { it() }
        touch(holdMs = LONG_HOLD_MS)
        val launched = clockLaunched()
        report("subclass", "long", launched)
        assertTrue("long press not detected: ${probe.longPresses.get()}", probe.longPresses.get() == 1)
        assertTrue("the widget got a click on a long press: ${probe.childSeen()}", probe.childSeen() == "DOWN,CANCEL")
    }

    @Test
    fun hostViewSubclass_shortTap_reachesTheWidget_withoutALongPress() {
        bindClock()
        probe.detectLongPress = true
        showClock { it() }
        touch(holdMs = TAP_HOLD_MS)
        val launched = clockLaunched()
        report("subclass", "tap", launched)
        assertTrue("a short tap counted as a long press", probe.longPresses.get() == 0)
        assertTrue("the short tap did not reach the widget", probe.childSeen() == "DOWN,UP")
    }

    private companion object {
        val CLOCK = ComponentName("com.google.android.deskclock", "com.android.alarmclock.DigitalAppWidgetProvider")
        const val CLOCK_PACKAGE = "com.google.android.deskclock"
        const val SPIKE_HOST_ID = 0x7E58
        const val WIDGET_HEIGHT = 160
        val LONG_HOLD_MS = ViewConfiguration.getLongPressTimeout() + 700L
        const val TAP_HOLD_MS = 60L
        const val STABLE_MS = 1_500L
        const val SETTLE_MS = 200L
        const val CLOCK_WAIT_MS = 1_500L
        const val DRAW_MS = 10_000L
        const val TEST_TIMEOUT_S = 120L
    }
}

/** A host view that records the touch events reaching it and, when asked, detects a long press itself. */
internal class ProbeHostView(context: Context) : AppWidgetHostView(context) {
    private val actions = CopyOnWriteArrayList<Int>()
    var detectLongPress = false
    val longPresses = AtomicInteger()
    private var fired = false
    private var downX = 0f
    private var downY = 0f
    private val fire = Runnable { fired = true; longPresses.incrementAndGet() }

    fun seen(): String = actions.joinToString(",") { MotionEvent.actionToString(it).removePrefix("ACTION_") }

    fun hasText(): Boolean = textIn(this)

    /** What the widget's own clickable views receive (the host view's [seen] only shows what enters the host). */
    private val childActions = CopyOnWriteArrayList<Int>()

    fun childSeen(): String = childActions.joinToString(",") { MotionEvent.actionToString(it).removePrefix("ACTION_") }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    fun listenToClickableChildren() {
        childActions.clear()
        fun walk(view: View) {
            if (view !== this && view.isClickable) view.setOnTouchListener { _, ev -> childActions += ev.actionMasked; false }
            (view as? android.view.ViewGroup)?.let { group -> (0 until group.childCount).forEach { walk(group.getChildAt(it)) } }
        }
        walk(this)
    }

    private fun textIn(view: View): Boolean = when (view) {
        is android.widget.TextView -> view.text.isNotBlank()
        is android.view.ViewGroup -> (0 until view.childCount).any { textIn(view.getChildAt(it)) }
        else -> false
    }

    fun reportSizeOnLayout() {
        addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            if (r > l && b > t) {
                val density = resources.displayMetrics.density
                val size = SizeF((r - l) / density, (b - t) / density)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) updateAppWidgetSize(Bundle(), listOf(size))
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        actions += ev.actionMasked
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return detectLongPress && fired
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return detectLongPress || super.onTouchEvent(event)
    }

    private fun track(ev: MotionEvent) {
        if (!detectLongPress) return
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fired = false; downX = ev.x; downY = ev.y
                removeCallbacks(fire)
                postDelayed(fire, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> if (Math.hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()) > ViewConfiguration.get(context).scaledTouchSlop) removeCallbacks(fire)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(fire)
        }
    }
}
