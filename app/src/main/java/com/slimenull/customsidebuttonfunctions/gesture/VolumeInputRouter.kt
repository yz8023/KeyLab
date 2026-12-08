package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CursorControlMode
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.OperationMode

/**
 * Serial, passive standard-volume routing bridge. No Hook is installed here and no
 * input is consumed or injected. A guarded, opt-in policy adapter feeds only
 * standard volume keys; device identity, ordering and emergency behavior remain
 * unverified on the target. Power events are a safety fence, never a binding.
 */
internal class VolumeInputRouter(
    now: () -> Long,
    interactive: () -> Boolean,
    settings: () -> AppSettings?,
    scheduler: PhysicalInputRuntime.Scheduler,
    sink: (PhysicalChordCoordinator.Action, AppSettings, Boolean) -> Unit,
    private val error: (Throwable) -> Unit = {}
) {
    data class Edge(val key: Int, val scan: Int, val device: Int, val source: Int,
        val action: Int, val repeat: Int, val eventFlags: Int, val policyFlags: Int,
        val eventTime: Long, val downTime: Long)
    private val filter = VolumeKeyPairFilter()
    private data class PowerPress(val device: Int, val downTime: Long)
    private val power = mutableSetOf<PowerPress>()
    private var failed = false
    private val runtime = PhysicalInputRuntime(now, interactive, {
        settings()?.let { current ->
            // Do not run new volume bindings beside the old side-volume chord or
            // volume cursor ownership. Disabling is local to this router only.
            if (!current.standardVolumeShortcutsEnabled || current.multiKeyActionsEnabled || current.combinationEnabled ||
                current.cursorControlMode != CursorControlMode.DISABLED || current.operationMode == OperationMode.MORSE ||
                current.singleAction != ActionType.NONE || current.doubleAction != ActionType.NONE || current.longAction != ActionType.NONE)
                current.copy(enabled = false) else current
        }
    }, scheduler, sink, error)

    fun observe(e: Edge) {
        if (failed) return
        if (e.key == 26) { power(e); return }
        when (filter.observe(e.key, e.scan, e.device, e.source, e.action, e.repeat,
            e.eventFlags, e.policyFlags, e.eventTime, e.downTime)) {
            VolumeKeyPairFilter.Result.VOLUME_UP_PRESS -> runtime.physical(PhysicalKey.VOLUME_UP, true)
            VolumeKeyPairFilter.Result.VOLUME_UP_RELEASE -> runtime.physical(PhysicalKey.VOLUME_UP, false)
            VolumeKeyPairFilter.Result.VOLUME_DOWN_PRESS -> runtime.physical(PhysicalKey.VOLUME_DOWN, true)
            VolumeKeyPairFilter.Result.VOLUME_DOWN_RELEASE -> runtime.physical(PhysicalKey.VOLUME_DOWN, false)
            VolumeKeyPairFilter.Result.CANCEL_ALL -> fail()
            VolumeKeyPairFilter.Result.IGNORE -> Unit
        }
    }
    private fun power(e: Edge) {
        // Unknown/cancelled edges while power is believed held cannot safely
        // establish release. Poison the router and discard pending work.
        if (e.action !in 0..1 || e.repeat < 0 || e.eventTime < 0 || e.downTime < 0 ||
            e.downTime > e.eventTime || e.eventFlags and VolumeKeyPairFilter.FLAG_CANCELED != 0) {
            fail()
            return
        }
        val token = PowerPress(e.device, e.downTime)
        if (e.action == 0) {
            if (e.repeat != 0) { if (!power.contains(token)) fail(); return }
            if (power.contains(token)) return
            if (power.size >= 16) { fail(); return }
            val wasEmpty = power.isEmpty()
            power.add(token)
            if (wasEmpty) runtime.power(true)
        } else {
            if (e.repeat != 0) { fail(); return }
            if (!power.remove(token)) { fail(); return }
            if (power.isEmpty()) runtime.power(false)
        }
    }
    fun cancel() { fail() }
    /** Cancel actions while retaining strict volume/power pair ownership. */
    fun cancelActions() { runtime.stop() }
    private fun fail() {
        if (failed) return
        failed = true; power.clear(); runtime.stop()
        // Failure is surfaced once so the Android bridge can stop reporting ready.
        try { error(IllegalStateException("volume router invalid or cancelled")) } catch (_: Exception) { }
    }
}
