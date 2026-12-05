package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.KeyBinding
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile
import java.util.EnumMap

/**
 * In-memory bridge between isolated gesture engines and per-key bindings.
 * The input arbiter MUST supply verified physical
 * down/up pairs and preserve system chords; unknown vendor events cannot be fed.
 * Caller serializes access, schedules nextDeadline, and reports unknown screen
 * state as non-interactive. Configuration changes cancel all pending gestures.
 */
internal class PhysicalActionPlanner {
    data class PlannedAction(val key: PhysicalKey, val gesture: GestureEngine.Gesture, val binding: KeyBinding)
    private val engine = MultiKeyGestureEngine()
    private val active = EnumMap<PhysicalKey, Boolean>(PhysicalKey::class.java)
    private val allInteractive = EnumMap<PhysicalKey, Boolean>(PhysicalKey::class.java)
    private var settings: AppSettings? = null

    fun configure(next: AppSettings, now: Long) {
        if (next == settings) return
        val configs = EnumMap<MultiKeyGestureEngine.Button, MultiKeyGestureEngine.Config>(MultiKeyGestureEngine.Button::class.java)
        if (next.enabled) PhysicalKey.entries.forEach { key ->
            val profile = next.physicalKeys.profile(key)
            if (listOf(profile.single, profile.double, profile.long).any { it.action != ActionType.NONE }) {
                configs[button(key)] = MultiKeyGestureEngine.Config(profile.doubleWindowMs, profile.longPressMs,
                    profile.double.action != ActionType.NONE, profile.long.action != ActionType.NONE)
            }
        }
        engine.configure(configs, now)
        active.clear(); allInteractive.clear(); settings = next
    }

    fun down(key: PhysicalKey, now: Long, interactive: Boolean): List<PlannedAction> {
        val out = advance(now, interactive).toMutableList()
        if (active[key] != true) {
            active[key] = true
            allInteractive[key] = (allInteractive[key] ?: true) && interactive
        }
        out += plan(engine.down(button(key), now), interactive)
        return out
    }
    fun up(key: PhysicalKey, now: Long, interactive: Boolean): List<PlannedAction> {
        val out = advance(now, interactive).toMutableList()
        if (active.remove(key) == true && allInteractive.containsKey(key))
            allInteractive[key] = allInteractive.getValue(key) && interactive
        out += plan(engine.up(button(key), now), interactive)
        return out
    }
    fun advance(now: Long, interactiveNow: Boolean): List<PlannedAction> = plan(engine.advanceTo(now), interactiveNow)
    fun nextDeadline(): Long = engine.nextDeadline()
    fun cancel(now: Long) { engine.cancelAll(now); active.clear(); allInteractive.clear() }

    private fun plan(results: List<MultiKeyGestureEngine.Result>, interactiveNow: Boolean): List<PlannedAction> {
        val current = settings ?: return emptyList()
        return results.mapNotNull { result ->
            val key = PhysicalKey.valueOf(result.button.name)
            val binding = binding(current.physicalKeys.profile(key), result.gesture)
            val atEvent = allInteractive.remove(key) == true
            if (binding.action == ActionType.NONE || !ScreenOffPolicy.mayExecute(atEvent, interactiveNow, binding.allowScreenOff)) null
            else PlannedAction(key, result.gesture, binding)
        }
    }
    private fun button(key: PhysicalKey) = MultiKeyGestureEngine.Button.valueOf(key.name)
    private fun binding(p: PhysicalKeyProfile, g: GestureEngine.Gesture): KeyBinding = when (g) {
        GestureEngine.Gesture.SINGLE -> p.single
        GestureEngine.Gesture.DOUBLE -> p.double
        GestureEngine.Gesture.LONG -> p.long
    }
}
