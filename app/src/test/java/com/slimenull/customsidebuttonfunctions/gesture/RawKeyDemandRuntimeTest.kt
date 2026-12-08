package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class RawKeyDemandRuntimeTest {
    private class Harness {
        data class Job(val callback: () -> Unit, var cancelled: Boolean = false)
        var time = 0L
        var settings = AppSettings(enabled = true, multiKeyActionsEnabled = true,
            physicalKeys = PhysicalKeyProfiles(left = PhysicalKeyProfile(
                single = KeyBinding(ActionType.CAMERA), long = KeyBinding(ActionType.FLASHLIGHT), longPressMs = 600)))
        val session = RawKeyDemandSession()
        val jobs = mutableListOf<Job>()
        val output = mutableListOf<PhysicalChordCoordinator.Action>()
        val runtime = PhysicalInputRuntime({ time }, { true }, { settings }, object : PhysicalInputRuntime.Scheduler {
            override fun postAt(uptime: Long, callback: () -> Unit): Any = Job(callback).also(jobs::add)
            override fun cancel(token: Any) { (token as Job).cancelled = true }
        }, { action, _, _ -> output.add(action) })

        fun poll(at: Long) {
            time = at
            if (session.update(PhysicalKeyConfigurationPolicy.observes(settings, PhysicalKey.LEFT))) runtime.stop()
        }
        fun edge(value: Int, at: Long) {
            poll(at)
            when (session.observe(value, PhysicalKeyConfigurationPolicy.observes(settings, PhysicalKey.LEFT))) {
                RawKeyDemandSession.Edge.PRESS -> runtime.physical(PhysicalKey.LEFT, true)
                RawKeyDemandSession.Edge.RELEASE -> runtime.physical(PhysicalKey.LEFT, false)
                else -> Unit
            }
        }
    }

    @Test fun disablingThenReenablingWhileHeldDrainsWithoutRevivingLongOrSingle() {
        val h = Harness()
        h.edge(1, 1)
        val oldCallbacks = h.jobs.map { it.callback }
        h.settings = h.settings.copy(multiKeyActionsEnabled = false)
        h.poll(100)
        assertTrue(h.jobs.all { it.cancelled })
        h.settings = h.settings.copy(multiKeyActionsEnabled = true)
        h.poll(200)
        h.time = 700
        oldCallbacks.forEach { it() }
        h.edge(0, 701)
        assertTrue(h.output.isEmpty())
        h.edge(1, 800)
        h.edge(0, 801)
        assertEquals(ActionType.CAMERA, h.output.single().binding.action)
    }

    @Test fun removingAssignmentWhileHeldRetainsReleaseOwnershipForNextConfiguration() {
        val h = Harness()
        val profile = h.settings.physicalKeys.left
        h.edge(1, 1)
        h.settings = h.settings.copy(physicalKeys = h.settings.physicalKeys.copy(left = PhysicalKeyProfile()))
        h.poll(100)
        assertTrue(h.session.held)
        h.edge(0, 200)
        assertFalse(h.session.held)
        assertTrue(h.output.isEmpty())
        h.settings = h.settings.copy(physicalKeys = h.settings.physicalKeys.copy(left = profile))
        h.edge(1, 300)
        h.edge(0, 301)
        assertEquals(ActionType.CAMERA, h.output.single().binding.action)
    }
}
