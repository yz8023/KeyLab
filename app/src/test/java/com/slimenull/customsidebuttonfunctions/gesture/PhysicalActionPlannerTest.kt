package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class PhysicalActionPlannerTest {
    private val one = KeyBinding(action = ActionType.FLASHLIGHT, wakeScreen = true, vibrate = true)
    private val two = KeyBinding(action = ActionType.CAMERA)
    private fun settings() = AppSettings(enabled = true, physicalKeys = PhysicalKeyProfiles(
        left = PhysicalKeyProfile(single = one, double = two, long = two, doubleWindowMs = 300, longPressMs = 600),
        right = PhysicalKeyProfile(single = two)))
    @Test fun perKeyAndIndependentDeadlines() {
        val p = PhysicalActionPlanner(); p.configure(settings(), 0)
        assertTrue(p.down(PhysicalKey.LEFT, 1, true).isEmpty())
        assertTrue(p.up(PhysicalKey.LEFT, 10, true).isEmpty())
        p.down(PhysicalKey.RIGHT, 20, true)
        assertEquals(two, p.up(PhysicalKey.RIGHT, 30, true).single().binding)
        assertEquals(310, p.nextDeadline())
        val result = p.advance(310, true).single()
        assertEquals(PhysicalKey.LEFT, result.key); assertEquals(GestureEngine.Gesture.SINGLE, result.gesture)
        assertEquals(one, result.binding)
    }
    @Test fun doubleAndLong() {
        val p = PhysicalActionPlanner(); p.configure(settings(), 0)
        p.down(PhysicalKey.LEFT, 1, true); p.up(PhysicalKey.LEFT, 2, true)
        p.down(PhysicalKey.LEFT, 100, true)
        assertEquals(GestureEngine.Gesture.DOUBLE, p.up(PhysicalKey.LEFT, 101, true).single().gesture)
        p.down(PhysicalKey.LEFT, 200, true)
        assertEquals(GestureEngine.Gesture.LONG, p.advance(800, true).single().gesture)
        assertTrue(p.up(PhysicalKey.LEFT, 801, true).isEmpty())
    }
    @Test fun noninteractiveAtDownOrAtExecutionIsDenied() {
        val p = PhysicalActionPlanner(); p.configure(settings(), 0)
        p.down(PhysicalKey.RIGHT, 1, false)
        assertTrue(p.up(PhysicalKey.RIGHT, 2, true).isEmpty())
        p.down(PhysicalKey.RIGHT, 3, true)
        assertTrue(p.up(PhysicalKey.RIGHT, 4, false).isEmpty())
        p.down(PhysicalKey.LEFT, 5, true); p.up(PhysicalKey.LEFT, 6, true)
        assertTrue(p.advance(306, false).isEmpty())
    }
    @Test fun screenOffAndWakeIndependent() {
        val p = PhysicalActionPlanner()
        val s = settings().let { it.copy(physicalKeys = it.physicalKeys.copy(right = PhysicalKeyProfile(single = two.copy(allowScreenOff = true, wakeScreen = false)))) }
        p.configure(s, 0); p.down(PhysicalKey.RIGHT, 1, false)
        val action = p.up(PhysicalKey.RIGHT, 2, false).single()
        assertFalse(action.binding.wakeScreen); assertTrue(action.binding.allowScreenOff)
    }
    @Test fun changesAndCancelDropPendingActions() {
        val p = PhysicalActionPlanner(); val s = settings(); p.configure(s, 0)
        p.down(PhysicalKey.LEFT, 1, true); p.up(PhysicalKey.LEFT, 2, true)
        p.configure(s.copy(enabled = false), 3); assertTrue(p.advance(500, true).isEmpty())
        p.configure(s, 501); p.down(PhysicalKey.LEFT, 502, true); p.cancel(503)
        assertTrue(p.up(PhysicalKey.LEFT, 504, true).isEmpty()); assertTrue(p.advance(1500, true).isEmpty())
    }
    @Test fun longReleaseDoesNotContaminateNextPress() {
        val p = PhysicalActionPlanner(); p.configure(settings(), 0)
        p.down(PhysicalKey.LEFT, 1, false); assertTrue(p.advance(601, false).isEmpty())
        p.up(PhysicalKey.LEFT, 602, false)
        p.down(PhysicalKey.LEFT, 700, true); p.up(PhysicalKey.LEFT, 701, true)
        assertEquals(one, p.advance(1001, true).single().binding)
    }
    @Test fun unmatchedUpDoesNotTrigger() {
        val p = PhysicalActionPlanner(); p.configure(settings(), 0)
        assertTrue(p.up(PhysicalKey.RIGHT, 1, true).isEmpty())
    }
}
