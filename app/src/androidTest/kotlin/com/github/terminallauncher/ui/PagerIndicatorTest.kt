package com.github.terminallauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** T1603: `● ○` / `○ ●` shows while the pages move and for 1.5 s after, then leaves the terminal alone. */
class PagerIndicatorTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val rig by lazy { PagerRig(compose, { compose.activity }) }

    @Test
    fun indicator_notShownAtRest() {
        rig.show()
        compose.waitForIdle()
        assertFalse(rig.indicatorShown())
    }

    @Test
    fun indicator_afterTheSwipe_showsTheSecondPage_thenDisappearsAfterOneAndAHalfSeconds() {
        rig.show()
        compose.mainClock.autoAdvance = false
        rig.run("widget")
        compose.mainClock.advanceTimeBy(600)
        assertTrue(rig.indicatorShown())
        rig.indicator().assertContentDescriptionEquals("pagina 2 di 2")
        assertEquals(LiveRegionMode.Polite, rig.indicator().fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        compose.mainClock.advanceTimeBy(1_600)
        assertFalse(rig.indicatorShown())
    }
}
