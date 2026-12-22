package com.github.terminallauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.center
import androidx.compose.ui.test.centerX
import androidx.compose.ui.test.centerY
import androidx.compose.ui.test.width
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** T1601 (Compose side): the pager follows a horizontal drag from the middle and ignores vertical ones. */
class PagerGestureTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val rig by lazy { PagerRig(compose, { compose.activity }, lines = 60) }

    private fun swipeFromMiddle(toward: Float) {
        compose.onRoot().performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX + toward * width * 0.4f, centerY)) }
        compose.waitForIdle()
    }

    @Test
    fun swipeLeftFromTheMiddle_showsTheWidgetPage_andSwipeRightComesBack() {
        rig.show()
        swipeFromMiddle(-1f)
        assertTrue(rig.onWidgetPage)
        rig.widgetPageDisplayed()
        swipeFromMiddle(1f)
        assertFalse(rig.onWidgetPage)
    }

    @Test
    fun swipeUpOnTheScrollback_scrollsTheLines_andStaysOnTheTerminal() {
        rig.show()
        rig.run("fill")
        compose.onNodeWithTag(SCROLLBACK_TAG).performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertFalse(rig.onWidgetPage)
    }
}
