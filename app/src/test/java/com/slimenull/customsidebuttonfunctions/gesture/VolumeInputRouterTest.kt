package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class VolumeInputRouterTest {
    private data class Job(val at: Long, val callback: () -> Unit, var cancelled: Boolean = false)
    private class Queue : PhysicalInputRuntime.Scheduler {
        val jobs = mutableListOf<Job>()
        override fun postAt(uptime: Long, callback: () -> Unit): Any = Job(uptime, callback).also(jobs::add)
        override fun cancel(token: Any) { (token as Job).cancelled = true }
        fun run(at: Long) {
            while (true) {
                val job = jobs.filter { !it.cancelled && it.at <= at }.minByOrNull { it.at } ?: return
                job.cancelled = true; job.callback()
            }
        }
    }
    private class Harness {
        var time = 0L
        var state: AppSettings? = AppSettings(enabled = true, standardVolumeShortcutsEnabled = true, physicalKeys = PhysicalKeyProfiles(
            volumeUp = PhysicalKeyProfile(single = KeyBinding(ActionType.FLASHLIGHT),
                long = KeyBinding(ActionType.CAMERA), longPressMs = 600),
            volumeDown = PhysicalKeyProfile(single = KeyBinding(ActionType.CAMERA)),
            chords = PhysicalChordBindings(volumeUpDown = KeyBinding(ActionType.SCREENSHOT))))
        val queue = Queue()
        val actions = mutableListOf<PhysicalChordCoordinator.Action>()
        var failures = 0
        val router = VolumeInputRouter({ time }, { true }, { state }, queue, { action, _, _ -> actions += action }, { failures++ })
        fun send(key: Int, action: Int, at: Long, down: Long, device: Int = 3, flags: Int = 0, policy: Int = 0) {
            time = at
            val scan = when (key) { 24 -> 115; 25 -> 114; 26 -> 116; else -> 0 }
            router.observe(VolumeInputRouter.Edge(key, scan, device, 257, action, 0, flags, policy, at, down))
        }
        fun run(at: Long) { time = at; queue.run(at) }
    }
    @Test fun standardVolumePairSchedulesOneActionAfterQuietWindow() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 1)
        h.run(401); assertTrue(h.actions.isEmpty()); h.run(402)
        assertEquals(ActionType.FLASHLIGHT, h.actions.single().binding.action)
    }
    @Test fun bothVolumesFormOnlyTheirConfiguredChord() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(25, 0, 2, 2)
        h.send(24, 1, 3, 1); h.send(25, 1, 4, 2); h.run(404)
        val action = h.actions.single() as PhysicalChordCoordinator.Action.Chord
        assertEquals(PhysicalChord.VOLUME_UP_DOWN, action.chord)
    }
    @Test fun powerBeforeDeadlineCancelsAndIsNotABinding() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 1)
        h.send(26, 0, 400, 400); h.run(402); h.send(26, 1, 403, 400)
        h.run(1000); assertTrue(h.actions.isEmpty())
    }
    @Test fun powerWhileVolumeHeldBlocksAllActionsUntilRelease() {
        val h = Harness(); h.send(24, 0, 1, 1); h.run(601)
        assertTrue(h.actions.isEmpty()); h.send(26, 0, 602, 602)
        h.send(24, 1, 603, 1); h.send(26, 1, 604, 602); h.run(2000)
        assertTrue(h.actions.isEmpty())
    }
    @Test fun malformedPowerOrMismatchedVolumePermanentlyDisablesRouter() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 99); h.run(1000)
        h.send(24, 0, 1001, 1001); h.send(24, 1, 1002, 1001); h.run(2000)
        assertTrue(h.actions.isEmpty())
        val other = Harness(); other.send(24, 0, 1, 1); other.send(24, 1, 2, 1)
        other.send(26, 1, 3, 3); other.run(1000)
        assertTrue(other.actions.isEmpty())
    }
    @Test fun injectedVolumeCancelsPendingAndCannotStartAnything() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 1)
        h.send(25, 0, 3, 3, policy = VolumeKeyPairFilter.POLICY_INJECTED); h.run(1000)
        assertTrue(h.actions.isEmpty())
    }
    @Test fun enablingOldVolumeFeaturesCancelsNewVolumeWork() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 1)
        h.state = h.state!!.copy(combinationEnabled = true); h.run(402)
        assertTrue(h.actions.isEmpty())
        val c = Harness(); c.state = c.state!!.copy(cursorControlMode = CursorControlMode.VOLUME_UP_LEFT)
        c.send(24, 0, 1, 1); c.send(24, 1, 2, 1); c.run(1000)
        assertTrue(c.actions.isEmpty())
    }
    @Test fun missingSettingsCannotExecuteOldConfig() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 1)
        h.state = null; h.run(402); assertTrue(h.actions.isEmpty())
    }
    @Test fun allOverlappingPowerPressesMustBeReleased() {
        val h = Harness(); h.send(26, 0, 1, 1, device = 3); h.send(26, 0, 2, 2, device = 4)
        h.send(26, 1, 3, 1, device = 3)
        h.send(24, 0, 4, 4); h.send(24, 1, 5, 4); h.send(26, 1, 6, 2, device = 4)
        h.run(1000); assertTrue(h.actions.isEmpty())
    }
    @Test fun optInAndOldSideActionsFailClosed() {
        val h = Harness(); h.state = h.state!!.copy(standardVolumeShortcutsEnabled = false)
        h.send(24, 0, 1, 1); h.send(24, 1, 2, 1); h.run(1000)
        assertTrue(h.actions.isEmpty())
        val old = Harness(); old.state = old.state!!.copy(singleAction = ActionType.CAMERA)
        old.send(24, 0, 1, 1); old.send(24, 1, 2, 1); old.run(1000)
        assertTrue(old.actions.isEmpty())
    }

    @Test fun brokenPairReportsOnceAndCancelsAllQueuedWork() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 2)
        assertEquals(1, h.failures)
        h.send(24, 0, 3, 3); h.router.cancel(); h.run(1000)
        assertEquals(1, h.failures); assertTrue(h.actions.isEmpty())
    }

    @Test fun cancelActionsRetainsPairsAndAllowsNextGestureAfterRelease() {
        val h = Harness(); h.send(24, 0, 1, 1)
        h.router.cancelActions(); h.send(24, 1, 2, 1); h.run(1000)
        assertTrue(h.actions.isEmpty()); assertEquals(0, h.failures)
        h.send(24, 0, 1001, 1001); h.send(24, 1, 1002, 1001); h.run(1402)
        assertEquals(1, h.actions.size)
    }

    @Test fun cancelActionsDropsPendingClickAndPreservesPowerFence() {
        val h = Harness(); h.send(24, 0, 1, 1); h.send(24, 1, 2, 1)
        h.router.cancelActions(); h.run(1000); assertTrue(h.actions.isEmpty())
        h.send(26, 0, 1001, 1001); h.router.cancelActions()
        h.send(24, 0, 1002, 1002); h.send(24, 1, 1003, 1002); h.run(2000)
        assertTrue(h.actions.isEmpty()); h.send(26, 1, 2001, 1001)
        assertEquals(0, h.failures)
    }

}
