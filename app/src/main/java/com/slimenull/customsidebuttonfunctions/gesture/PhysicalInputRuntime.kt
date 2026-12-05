package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey

/**
 * Scheduler/action bridge for the offline coordinator. No Android hook is installed
 * by this class. Caller must supply verified physical pairs, observe all power
 * events, pass system events through, and invoke every method on one serial thread.
 * A missing or unreadable snapshot cancels pending work. Never infer a device source
 * from a candidate diagnostic classification.
 */
internal class PhysicalInputRuntime(
    private val now: () -> Long,
    private val interactive: () -> Boolean,
    private val settings: () -> AppSettings?,
    private val scheduler: Scheduler,
    private val sink: (PhysicalChordCoordinator.Action, AppSettings, Boolean) -> Unit,
    private val error: (Throwable) -> Unit = {}
) {
    interface Scheduler {
        /** Queue asynchronously on the same serial thread; must not invoke callback inline. */
        fun postAt(uptime: Long, callback: () -> Unit): Any
        fun cancel(token: Any)
    }
    private val coordinator = PhysicalChordCoordinator()
    private var token: Any? = null
    private var generation = 0L
    private var owner: Thread? = null

    fun physical(key: PhysicalKey, down: Boolean) {
        checkThread()
        val t = now()
        val state = load(t) ?: return
        val screen = screen()
        val actions = if (down) coordinator.down(key, t, screen) else coordinator.up(key, t, screen)
        dispatch(actions, state)
        schedule()
    }
    fun power(down: Boolean) {
        checkThread()
        val t = now()
        // Give power precedence over due custom actions; never consume the event.
        coordinator.power(down, t)
        load(t) ?: return
        schedule()
    }
    fun stop() {
        checkThread(); coordinator.cancel(now()); unschedule()
    }
    private fun onTimer(expected: Long) {
        checkThread()
        if (generation != expected) return
        token = null
        val t = now()
        val state = load(t) ?: return
        dispatch(coordinator.advance(t, screen()), state)
        schedule()
    }
    private fun load(t: Long): AppSettings? {
        val current = try { settings() } catch (e: Exception) { reportError(e); null }
        if (current == null) {
            coordinator.cancel(t); unschedule()
            return null
        }
        coordinator.configure(current, t)
        return current
    }
    private fun screen(): Boolean = try { interactive() } catch (e: Exception) { reportError(e); false }
    private fun dispatch(actions: List<PhysicalChordCoordinator.Action>, state: AppSettings) {
        actions.forEach { action ->
            val screenNow = screen()
            if (ScreenOffPolicy.mayExecute(true, screenNow, action.binding.allowScreenOff)) {
                // A thrown sink may already have caused a side effect; never retry it.
                try { sink(action, state.copy(wakeScreenWhenOff = false), screenNow) } catch (e: Exception) { reportError(e) }
            }
        }
    }
    private fun schedule() {
        unschedule()
        val deadline = coordinator.nextDeadline()
        if (deadline != Long.MAX_VALUE) {
            val expected = generation
            try {
                token = scheduler.postAt(deadline) { onTimer(expected) }
            } catch (e: Exception) {
                // No timer means pending gestures cannot be safely completed.
                coordinator.cancel(now())
                reportError(e)
            }
        }
    }
    private fun unschedule() {
        generation++
        val old = token
        token = null
        if (old != null) try { scheduler.cancel(old) } catch (e: Exception) { reportError(e) }
    }
    private fun reportError(e: Throwable) { try { error(e) } catch (_: Exception) { } }
    private fun checkThread() {
        val current = Thread.currentThread()
        if (owner == null) owner = current
        check(owner === current) { "physical input runtime requires a single serial thread" }
    }
}
