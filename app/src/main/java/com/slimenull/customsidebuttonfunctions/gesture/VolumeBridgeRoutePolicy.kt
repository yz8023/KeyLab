package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.AppSettings

/** Serial caller keeps overlapping volume presses on one bridge until all releases. */
internal class VolumeBridgeRoutePolicy {
    enum class Route { NONE, LEGACY, MULTI_KEY }
    data class Decision(val route: Route, val invalid: Boolean = false)

    private var pairs = VolumeKeyPairFilter()
    private val held = mutableSetOf<Int>()
    private val delivered = mutableSetOf<Int>()
    private var settings: AppSettings? = null
    private var owner = Route.NONE
    private var draining = false

    fun configure(next: AppSettings): Boolean {
        val changed = settings != null && settings != next
        settings = next
        if (changed && held.isNotEmpty()) draining = true
        return changed
    }

    fun observe(e: VolumeInputRouter.Edge): Decision {
        val configuredRoute = when {
            settings?.enabled != true -> Route.NONE
            settings?.multiKeyActionsEnabled == true -> Route.MULTI_KEY
            settings?.standardVolumeShortcutsEnabled == true -> Route.LEGACY
            else -> Route.NONE
        }
        val result = pairs.observe(e.key, e.scan, e.device, e.source, e.action, e.repeat,
            e.eventFlags, e.policyFlags, e.eventTime, e.downTime)
        if (result == VolumeKeyPairFilter.Result.CANCEL_ALL || pairs.isPoisoned) {
            // Passive traffic must not permanently stop bridges before opt-in.
            // Once a bridge owns a press, keep strict failure through its release.
            if (configuredRoute == Route.NONE && delivered.isEmpty()) {
                pairs = VolumeKeyPairFilter()
                held.clear()
                owner = Route.NONE
                draining = false
                return Decision(Route.NONE)
            }
            return Decision(Route.NONE, invalid = true)
        }
        val press = result == VolumeKeyPairFilter.Result.VOLUME_UP_PRESS ||
            result == VolumeKeyPairFilter.Result.VOLUME_DOWN_PRESS
        val release = result == VolumeKeyPairFilter.Result.VOLUME_UP_RELEASE ||
            result == VolumeKeyPairFilter.Result.VOLUME_DOWN_RELEASE
        if (press && held.isEmpty()) {
            owner = configuredRoute
        }
        // New presses during draining are validated here but never start bridge work.
        val route = if (press) {
            if (draining) Route.NONE else owner.also { if (it != Route.NONE) delivered.add(e.key) }
        } else if (e.key in delivered) owner else Route.NONE
        if (press) held.add(e.key)
        if (release) {
            held.remove(e.key)
            delivered.remove(e.key)
            if (held.isEmpty()) { owner = Route.NONE; draining = false }
        }
        return Decision(route)
    }
}
