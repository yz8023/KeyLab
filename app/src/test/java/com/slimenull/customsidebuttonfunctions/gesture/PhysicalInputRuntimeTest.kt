package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class PhysicalInputRuntimeTest {
    private data class Job(val at: Long, val callback: () -> Unit, var cancelled: Boolean = false)
    private class Queue : PhysicalInputRuntime.Scheduler {
        val jobs = mutableListOf<Job>()
        override fun postAt(uptime: Long, callback: () -> Unit): Any = Job(uptime, callback).also(jobs::add)
        override fun cancel(token: Any) { (token as Job).cancelled = true }
        fun run(at: Long) {
            while (true) {
                val next = jobs.filter { !it.cancelled && it.at <= at }.minByOrNull { it.at } ?: return
                next.cancelled = true; next.callback()
            }
        }
    }
    private class Harness {
        var time = 0L
        var on = true
        var state: AppSettings? = AppSettings(enabled = true, wakeScreenWhenOff = true, physicalKeys = PhysicalKeyProfiles(
            volumeUp = PhysicalKeyProfile(single = KeyBinding(ActionType.FLASHLIGHT)),
            volumeDown = PhysicalKeyProfile(single = KeyBinding(ActionType.CAMERA)),
            chords = PhysicalChordBindings(volumeUpDown = KeyBinding(ActionType.SCREENSHOT))))
        val queue = Queue()
        val output = mutableListOf<Triple<PhysicalChordCoordinator.Action, AppSettings, Boolean>>()
        var errors = 0
        var throwSink = false
        val runtime = PhysicalInputRuntime({ time }, { on }, { state }, queue, { action, settings, interactive ->
            output += Triple(action, settings, interactive)
            if (throwSink) error("sink failed after side effect")
        }, { errors++ })
        fun key(key: PhysicalKey, down: Boolean, at: Long) { time = at; runtime.physical(key, down) }
        fun power(down: Boolean, at: Long) { time = at; runtime.power(down) }
        fun run(at: Long) { time = at; queue.run(at) }
    }
    @Test fun volumeActionUsesDeadlineAndIndependentWake() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        assertTrue(h.output.isEmpty()); h.run(401); assertTrue(h.output.isEmpty()); h.run(402)
        assertEquals(ActionType.FLASHLIGHT, h.output.single().first.binding.action)
        assertFalse(h.output.single().second.wakeScreenWhenOff)
    }
    @Test fun powerBeforeDeadlineCancelsVolumeAction() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        h.power(true, 401); h.run(402); assertTrue(h.output.isEmpty())
    }
    @Test fun oldTimerCallbackCannotFireAfterCancel() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        val stale = h.queue.jobs.last(); h.time = 3; h.runtime.stop(); h.time = 402
        stale.callback(); assertTrue(h.output.isEmpty())
    }
    @Test fun disablingBeforeScheduledCallbackCancels() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        h.state = h.state!!.copy(enabled = false); h.run(402); assertTrue(h.output.isEmpty())
    }
    @Test fun stoppedObservationCancelsHeldKeyLongPressAndStaleTimer() {
        val h = Harness()
        h.state = h.state!!.copy(physicalKeys = PhysicalKeyProfiles(left = PhysicalKeyProfile(
            long = KeyBinding(ActionType.CAMERA), longPressMs = 300)))
        h.key(PhysicalKey.LEFT, true, 1)
        val callbacks = h.queue.jobs.map { it.callback }
        h.time = 100
        h.runtime.stop()
        h.run(1000)
        callbacks.forEach { it() }
        assertTrue(h.output.isEmpty())
        assertTrue(h.queue.jobs.all { it.cancelled })
    }
    @Test fun unavailableSettingsCancelRatherThanRunOldAction() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        h.state = null; h.run(402); assertTrue(h.output.isEmpty()); assertTrue(h.queue.jobs.all { it.cancelled })
    }
    @Test fun chordIsDispatchedAfterReleaseAndSafetyDelay() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_DOWN, true, 2)
        h.key(PhysicalKey.VOLUME_UP, false, 3); h.key(PhysicalKey.VOLUME_DOWN, false, 4)
        h.run(403); assertTrue(h.output.isEmpty()); h.run(404)
        assertEquals(ActionType.SCREENSHOT, h.output.single().first.binding.action)
    }
    @Test fun screenOffBeforeDispatchBlocksUnlessAllowed() {
        val h = Harness(); h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        h.on = false; h.run(402); assertTrue(h.output.isEmpty())
    }
    @Test fun thrownSinkIsNotRetried() {
        val h = Harness(); h.throwSink = true
        h.key(PhysicalKey.VOLUME_UP, true, 1); h.key(PhysicalKey.VOLUME_UP, false, 2)
        h.run(402); h.run(1000); assertEquals(1, h.output.size); assertEquals(1, h.errors)
    }
    @Test fun schedulerFailureCancelsPendingAction() {
        var time = 0L; var errors = 0
        val output = mutableListOf<PhysicalChordCoordinator.Action>()
        val scheduler = object : PhysicalInputRuntime.Scheduler {
            override fun postAt(uptime: Long, callback: () -> Unit): Any = throw IllegalStateException("no timer")
            override fun cancel(token: Any) = Unit
        }
        val settings = AppSettings(enabled = true, physicalKeys = PhysicalKeyProfiles(
            volumeUp = PhysicalKeyProfile(single = KeyBinding(ActionType.FLASHLIGHT))))
        val r = PhysicalInputRuntime({ time }, { true }, { settings }, scheduler, { a, _, _ -> output += a }, { errors++ })
        time = 1; r.physical(PhysicalKey.VOLUME_UP, true)
        time = 2; r.physical(PhysicalKey.VOLUME_UP, false)
        assertTrue(output.isEmpty()); assertEquals(1, errors)
    }
    @Test fun unknownOrFailingScreenStateIsNotInteractive() {
        var time = 0L; val q = Queue(); val emitted = mutableListOf<PhysicalChordCoordinator.Action>()
        val settings = AppSettings(enabled = true, physicalKeys = PhysicalKeyProfiles(
            left = PhysicalKeyProfile(single = KeyBinding(ActionType.FLASHLIGHT))))
        val runtime = PhysicalInputRuntime({ time }, { throw IllegalStateException() }, { settings }, q,
            { a, _, _ -> emitted += a })
        time = 1; runtime.physical(PhysicalKey.LEFT, true); time = 2; runtime.physical(PhysicalKey.LEFT, false)
        assertTrue(emitted.isEmpty())
    }
}
