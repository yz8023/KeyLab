package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.KeyBinding
import com.slimenull.customsidebuttonfunctions.model.SlideMode
import com.slimenull.customsidebuttonfunctions.zoom.PinchZoomPlanner

/**
 * Offline intent planner only. It does not observe or classify vendor key events,
 * does not execute actions or inject touches, and is not installed into any hook.
 * Direction must come from a separately device-verified source. For zoom, the
 * caller must independently prove the active camera, exact preview rectangle,
 * display and safe touch ownership, then safely dispatch or refuse the gesture.
 */
internal object RightSlidePlanner {
    enum class Direction { UP, DOWN }
    sealed interface Intent {
        data class Action(val binding: KeyBinding) : Intent
        data class Zoom(val direction: PinchZoomPlanner.Direction) : Intent
    }

    fun plan(settings: AppSettings?, direction: Direction, interactiveAtEvent: Boolean, interactiveNow: Boolean): Intent? {
        if (settings == null || !settings.enabled) return null
        val slide = if (direction == Direction.UP) settings.physicalKeys.slideUp else settings.physicalKeys.slideDown
        return when (slide.mode) {
            SlideMode.ACTION -> if (slide.binding.action != ActionType.NONE &&
                ScreenOffPolicy.mayExecute(interactiveAtEvent, interactiveNow, slide.binding.allowScreenOff))
                Intent.Action(slide.binding) else null
            // Camera view interactions have no meaning on an off/unknown screen.
            SlideMode.CAMERA_ZOOM_IN -> if (interactiveAtEvent && interactiveNow) Intent.Zoom(PinchZoomPlanner.Direction.IN) else null
            SlideMode.CAMERA_ZOOM_OUT -> if (interactiveAtEvent && interactiveNow) Intent.Zoom(PinchZoomPlanner.Direction.OUT) else null
        }
    }
}
