package com.github.terminallauncher.platform

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration

/**
 * A hosted widget that reports a long press (docs/adr/013-widget-pressione-lunga.md). A widget consumes the touch for
 * its own click, so a Compose container above it never sees a long press: this view sees every event first, and when
 * the finger has stayed put for the long-press timeout it takes the gesture over. The widget gets a CANCEL and does
 * not open; a short tap passes through untouched.
 */
class LongPressWidgetHostView(context: Context) : AppWidgetHostView(context) {
    /** Called once per long press; null turns the detection off and the view behaves like a plain host view. */
    var onLongPress: (() -> Unit)? = null

    private var fired = false
    private var downX = 0f
    private var downY = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val fire = Runnable {
        fired = true
        onLongPress?.invoke()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return fired
    }

    // Reached when no child takes the DOWN, and after the interception: consume, so UP and CANCEL arrive too
    override fun onTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return onLongPress != null || super.onTouchEvent(event)
    }

    private fun track(ev: MotionEvent) {
        if (onLongPress == null) return
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fired = false
                downX = ev.x
                downY = ev.y
                removeCallbacks(fire)
                postDelayed(fire, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE ->
                if (Math.hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()) > slop) removeCallbacks(fire)
            // A second finger is a pinch or a two-finger gesture, never a long press
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> removeCallbacks(fire)
        }
    }

    // A scrolling child (a list widget) that keeps the gesture hides the next MOVE and UP from onInterceptTouchEvent:
    // without this the timer would fire in the middle of the widget's own scroll
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (disallowIntercept) removeCallbacks(fire)
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(fire)
        super.onDetachedFromWindow()
    }
}
