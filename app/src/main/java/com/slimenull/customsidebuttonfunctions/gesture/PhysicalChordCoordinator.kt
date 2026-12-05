package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.KeyBinding
import com.slimenull.customsidebuttonfunctions.model.PhysicalChord
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey

/**
 * Arbitration for paired input events. Does NOT itself observe or consume OS
 * events, inject keys, execute actions, or install a Hook. Never pass unverified
 * semantic vendor pulses as physical down/up. Power is reserved, not bindable.
 *
 * The caller MUST always pass the original volume/power events to
 * Android. A volume-related plan waits until both volume keys are released and a
 * quiet period has elapsed. A finite safety delay only reduces races; it cannot guarantee detection
 * of a power press arriving after a dispatched action, nor repair old hooks that
 * consume input. Device-specific system chord behavior and recovery remain unverified.
 *
 * All calls must be serialized and use monotonic uptime. Process power/chord input
 * before dispatching a timer at the same time. Unknown screen state is false.
 */
internal class PhysicalChordCoordinator(private val safetyDelayMs: Long = 400) {
    init { require(safetyDelayMs in 1..5000) }
    sealed interface Action {
        val binding: KeyBinding
        data class Gesture(val value: PhysicalActionPlanner.PlannedAction) : Action {
            override val binding: KeyBinding get() = value.binding
        }
        data class Chord(val chord: PhysicalChord, override val binding: KeyBinding) : Action
    }
    private data class InProgress(val chord: PhysicalChord, val binding: KeyBinding, var interactive: Boolean)
    private data class Delayed(val action: Action, var due: Long, val atEvent: Boolean)
    private val planner = PhysicalActionPlanner()
    private val pressed = mutableSetOf<PhysicalKey>()
    private val committedWhileHeld = mutableSetOf<PhysicalKey>()
    private val delayed = mutableListOf<Delayed>()
    private var settings: AppSettings? = null
    private var powerDown = false
    private var blocked = false
    private var chord: InProgress? = null
    private var lastTime = -1L

    fun configure(next: AppSettings, now: Long) {
        checkTime(now)
        if (next == settings) return
        planner.configure(next, now)
        delayed.clear(); chord = null; committedWhileHeld.clear()
        blocked = powerDown || pressed.isNotEmpty()
        settings = next
    }

    fun power(down: Boolean, now: Long) {
        checkTime(now)
        if (down) {
            powerDown = true; blocked = true
            planner.cancel(now); chord = null; delayed.clear(); committedWhileHeld.clear()
        } else {
            powerDown = false
            unblockIfIdle()
        }
    }

    fun down(key: PhysicalKey, now: Long, interactive: Boolean): List<Action> {
        checkTime(now)
        if (!pressed.add(key)) return advanceInternal(now, interactive)
        if (settings?.enabled != true || blocked || powerDown) return emptyList()
        val activeChord = chord
        if (activeChord != null) {
            // A third key invalidates the unfinished chord. Stay blocked until release.
            cancelPending(now); blocked = true
            return emptyList()
        }
        if (pressed.size == 2) {
            val other = pressed.first { it != key }
            val pair = PhysicalChord.of(other, key)
            val binding = pair?.let { settings!!.physicalKeys.chords.binding(it) }
            if (pair != null && binding != null && binding.action != ActionType.NONE && other !in committedWhileHeld) {
                // Chord owns the sequence. Conservative cancellation drops other pending gestures too.
                planner.cancel(now); delayed.clear()
                chord = InProgress(pair, binding, interactive && (pressInteractive[other] == true))
                pressInteractive[key] = interactive
                return emptyList()
            }
        }
        if (pressed.size > 2) {
            cancelPending(now); blocked = true
            return emptyList()
        }
        pressInteractive[key] = interactive
        return schedule(planner.down(key, now, interactive), now, interactive) + dispatchDue(now, interactive)
    }

    private val pressInteractive = mutableMapOf<PhysicalKey, Boolean>()
    fun up(key: PhysicalKey, now: Long, interactive: Boolean): List<Action> {
        checkTime(now)
        if (!pressed.remove(key)) return advanceInternal(now, interactive)
        // A custom action involving volume must never run while either volume key
        // remains held. Restart the quiet window at each volume release so a power
        // press in the same physical sequence can cancel the entire pending plan.
        if (isVolume(key)) deferUntilAfterVolumeRelease(now)
        committedWhileHeld.remove(key)
        pressInteractive.remove(key)
        if (blocked || powerDown || settings?.enabled != true) {
            unblockIfIdle()
            return emptyList()
        }
        val active = chord
        if (active != null) {
            active.interactive = active.interactive && interactive
            if (active.chord.first !in pressed && active.chord.second !in pressed) {
                chord = null
                enqueue(Action.Chord(active.chord, active.binding), now, active.interactive)
            }
            return dispatchDue(now, interactive)
        }
        return schedule(planner.up(key, now, interactive), now, interactive) + dispatchDue(now, interactive)
    }

    fun advance(now: Long, interactiveNow: Boolean): List<Action> {
        checkTime(now)
        return advanceInternal(now, interactiveNow)
    }
    fun nextDeadline(): Long = minOf(planner.nextDeadline(),
        if (volumeHeld()) Long.MAX_VALUE else delayed.minOfOrNull { it.due } ?: Long.MAX_VALUE)
    fun cancel(now: Long) {
        checkTime(now); cancelPending(now)
        blocked = powerDown || pressed.isNotEmpty()
    }

    private fun advanceInternal(now: Long, interactive: Boolean): List<Action> {
        if (blocked || powerDown || settings?.enabled != true || chord != null) return emptyList()
        return schedule(planner.advance(now, interactive), now, interactive) + dispatchDue(now, interactive)
    }
    private fun schedule(actions: List<PhysicalActionPlanner.PlannedAction>, now: Long, interactive: Boolean): List<Action> {
        val immediate = mutableListOf<Action>()
        actions.forEach { planned ->
            val action = Action.Gesture(planned)
            if (isVolume(planned.key) || volumeHeld()) enqueue(action, now, interactive)
            else {
                if (planned.gesture == GestureEngine.Gesture.LONG && planned.key in pressed) committedWhileHeld.add(planned.key)
                immediate.add(action)
            }
        }
        return immediate
    }
    private fun enqueue(action: Action, now: Long, interactive: Boolean) {
        // Bounded fail-closed queue: drop new actions if a malicious source floods it.
        if (delayed.size >= 32) return
        delayed.add(Delayed(action, if (now > Long.MAX_VALUE - safetyDelayMs) Long.MAX_VALUE else now + safetyDelayMs, interactive))
    }
    private fun dispatchDue(now: Long, interactive: Boolean): List<Action> {
        if (volumeHeld()) return emptyList()
        val due = delayed.filter { it.due <= now && it.due != Long.MAX_VALUE }
        delayed.removeAll(due.toSet())
        return due.mapNotNull { item ->
            val action = item.action
            if (!ScreenOffPolicy.mayExecute(item.atEvent, interactive, action.binding.allowScreenOff)) null else {
                if (action is Action.Gesture && action.value.gesture == GestureEngine.Gesture.LONG && action.value.key in pressed)
                    committedWhileHeld.add(action.value.key)
                action
            }
        }
    }
    private fun isVolume(key: PhysicalKey) = key == PhysicalKey.VOLUME_UP || key == PhysicalKey.VOLUME_DOWN
    private fun volumeHeld() = pressed.any(::isVolume)
    private fun deferUntilAfterVolumeRelease(now: Long) {
        val deadline = if (now > Long.MAX_VALUE - safetyDelayMs) Long.MAX_VALUE else now + safetyDelayMs
        delayed.forEach { if (it.due < deadline) it.due = deadline }
    }
    private fun cancelPending(now: Long) {
        planner.cancel(now); delayed.clear(); chord = null; committedWhileHeld.clear(); pressInteractive.clear()
    }
    private fun unblockIfIdle() { if (!powerDown && pressed.isEmpty()) { blocked = false; pressInteractive.clear() } }
    private fun checkTime(now: Long) {
        require(now >= 0 && now >= lastTime) { "time must be monotonic and nonnegative" }
        lastTime = now
    }
}
