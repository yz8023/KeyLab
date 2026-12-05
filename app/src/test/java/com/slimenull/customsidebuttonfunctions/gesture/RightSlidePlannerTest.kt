package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import com.slimenull.customsidebuttonfunctions.zoom.PinchZoomPlanner
import org.junit.Assert.*
import org.junit.Test

class RightSlidePlannerTest {
    private val binding = KeyBinding(ActionType.FLASHLIGHT, allowScreenOff = false, wakeScreen = true, vibrate = true)
    private val settings = AppSettings(enabled = true, wakeScreenWhenOff = false, physicalKeys = PhysicalKeyProfiles(
        slideUp = SlideBinding(SlideMode.ACTION, binding), slideDown = SlideBinding(SlideMode.CAMERA_ZOOM_OUT)))
    private fun p(s: AppSettings?, d: RightSlidePlanner.Direction, at: Boolean = true, now: Boolean = true) =
        RightSlidePlanner.plan(s, d, at, now)
    @Test fun actionCarriesAllIndependentOptions() {
        val a = p(settings, RightSlidePlanner.Direction.UP) as RightSlidePlanner.Intent.Action
        assertEquals(binding, a.binding); assertTrue(a.binding.wakeScreen); assertTrue(a.binding.vibrate)
    }
    @Test fun missingDisabledOrNoneDoNotExecute() {
        assertNull(p(null, RightSlidePlanner.Direction.UP))
        assertNull(p(settings.copy(enabled = false), RightSlidePlanner.Direction.UP))
        assertNull(p(settings.copy(physicalKeys = PhysicalKeyProfiles()), RightSlidePlanner.Direction.UP))
    }
    @Test fun actionRequiresOnAtEventAndNowUnlessOffAllowed() {
        assertNull(p(settings, RightSlidePlanner.Direction.UP, false, true))
        assertNull(p(settings, RightSlidePlanner.Direction.UP, true, false))
        val allow = settings.copy(physicalKeys = settings.physicalKeys.copy(slideUp = SlideBinding(binding = binding.copy(allowScreenOff = true))))
        assertNotNull(p(allow, RightSlidePlanner.Direction.UP, false, false))
    }
    @Test fun downZoomOutAndUpZoomInAreConfiguredIndependently() {
        val out = p(settings, RightSlidePlanner.Direction.DOWN) as RightSlidePlanner.Intent.Zoom
        assertEquals(PinchZoomPlanner.Direction.OUT, out.direction)
        val s = settings.copy(physicalKeys = settings.physicalKeys.copy(slideUp = SlideBinding(SlideMode.CAMERA_ZOOM_IN)))
        val inside = p(s, RightSlidePlanner.Direction.UP) as RightSlidePlanner.Intent.Zoom
        assertEquals(PinchZoomPlanner.Direction.IN, inside.direction)
        assertEquals(out, p(s, RightSlidePlanner.Direction.DOWN))
    }
    @Test fun zoomAlwaysRequiresInteractiveAtBothTimesEvenWhenActionAllowsOff() {
        val s = settings.copy(physicalKeys = settings.physicalKeys.copy(slideDown = SlideBinding(SlideMode.CAMERA_ZOOM_OUT, binding.copy(allowScreenOff = true))))
        assertNull(p(s, RightSlidePlanner.Direction.DOWN, false, true))
        assertNull(p(s, RightSlidePlanner.Direction.DOWN, true, false))
        assertNull(p(s, RightSlidePlanner.Direction.DOWN, false, false))
    }
    @Test fun changesUseLatestSuppliedConfigNotACachedSnapshot() {
        assertNotNull(p(settings, RightSlidePlanner.Direction.DOWN))
        val changed = settings.copy(physicalKeys = settings.physicalKeys.copy(slideDown = SlideBinding()))
        assertNull(p(changed, RightSlidePlanner.Direction.DOWN))
    }
}
