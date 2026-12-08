package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import org.junit.Assert.*
import org.junit.Test

class VolumeBridgeRoutePolicyTest {
    private val legacy = AppSettings(enabled = true, standardVolumeShortcutsEnabled = true)
    private val multi = legacy.copy(multiKeyActionsEnabled = true)
    private fun edge(key: Int, action: Int, down: Long, repeat: Int = 0, flags: Int = 0) =
        VolumeInputRouter.Edge(key, if (key == 24) 115 else 114, 3, 257,
            action, repeat, flags, 0, down + 10, down)

    @Test fun switchInEitherDirectionKeepsReleaseOnOriginalBridge() {
        for ((before, after) in listOf(legacy to multi, multi to legacy)) {
            val policy = VolumeBridgeRoutePolicy()
            policy.configure(before)
            val owner = policy.observe(edge(24, 0, 1)).route
            assertTrue(policy.configure(after))
            assertEquals(owner, policy.observe(edge(24, 0, 1, repeat = 1)).route)
            assertEquals(owner, policy.observe(edge(24, 1, 1)).route)
            assertEquals(if (after.multiKeyActionsEnabled) VolumeBridgeRoutePolicy.Route.MULTI_KEY
                else VolumeBridgeRoutePolicy.Route.LEGACY, policy.observe(edge(24, 0, 20)).route)
        }
    }

    @Test fun allOverlappingKeysMustReleaseIncludingPressesDuringDrain() {
        val policy = VolumeBridgeRoutePolicy(); policy.configure(legacy)
        policy.observe(edge(24, 0, 1)); policy.configure(multi)
        assertEquals(VolumeBridgeRoutePolicy.Route.NONE, policy.observe(edge(25, 0, 2)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.LEGACY, policy.observe(edge(24, 1, 1)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.NONE, policy.observe(edge(24, 0, 3)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.NONE, policy.observe(edge(25, 1, 2)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.NONE, policy.observe(edge(24, 1, 3)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.MULTI_KEY, policy.observe(edge(24, 0, 30)).route)
    }

    @Test fun twoDeliveredKeysAndRepeatedTogglesDrainToLatestConfig() {
        val policy = VolumeBridgeRoutePolicy(); policy.configure(legacy)
        policy.observe(edge(24, 0, 1)); policy.observe(edge(25, 0, 2))
        policy.configure(multi); policy.configure(legacy); policy.configure(multi)
        assertEquals(VolumeBridgeRoutePolicy.Route.LEGACY, policy.observe(edge(25, 1, 2)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.LEGACY, policy.observe(edge(24, 1, 1)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.MULTI_KEY, policy.observe(edge(25, 0, 30)).route)
    }

    @Test fun enablingWhileHeldDrainsUnownedPressWithoutOrphanRelease() {
        val policy = VolumeBridgeRoutePolicy(); policy.configure(legacy.copy(enabled = false))
        assertEquals(VolumeBridgeRoutePolicy.Route.NONE, policy.observe(edge(24, 0, 1)).route)
        policy.configure(multi)
        assertEquals(VolumeBridgeRoutePolicy.Route.NONE, policy.observe(edge(24, 1, 1)).route)
        assertEquals(VolumeBridgeRoutePolicy.Route.MULTI_KEY, policy.observe(edge(24, 0, 30)).route)
    }

    @Test fun configurationChangesCancelEvenWhenRouteIsUnchangedAndIdle() {
        val policy = VolumeBridgeRoutePolicy()
        assertFalse(policy.configure(legacy)); assertFalse(policy.configure(legacy.copy()))
        assertTrue(policy.configure(legacy.copy(standardVolumeShortcutsEnabled = false)))
    }

    @Test fun unrelatedPassiveEventsDoNotDisableLaterOptIn() {
        val unrelated = listOf(
            edge(24, 0, 1).copy(policyFlags = VolumeKeyPairFilter.POLICY_INJECTED),
            edge(24, 0, 1).copy(scan = 999),
            edge(24, 1, 1)
        )
        for (disabled in listOf(legacy.copy(enabled = false), AppSettings(enabled = true))) {
            for (event in unrelated) {
                for (enabled in listOf(legacy, multi)) {
                    val policy = VolumeBridgeRoutePolicy(); policy.configure(disabled)
                    assertFalse(policy.observe(event).invalid)
                    policy.configure(enabled)
                    val expected = if (enabled.multiKeyActionsEnabled) VolumeBridgeRoutePolicy.Route.MULTI_KEY
                        else VolumeBridgeRoutePolicy.Route.LEGACY
                    assertEquals(expected, policy.observe(edge(24, 0, 30)).route)
                    assertEquals(expected, policy.observe(edge(24, 1, 30)).route)
                }
            }
        }
    }

    @Test fun disablingDuringOwnedPressRetainsStrictFailure() {
        val policy = VolumeBridgeRoutePolicy(); policy.configure(legacy)
        policy.observe(edge(24, 0, 1))
        policy.configure(legacy.copy(enabled = false))
        assertTrue(policy.observe(edge(24, 1, 2)).invalid)
    }

    @Test fun orphanAndMismatchedAndCancelledReleasesStayPermanentlyInvalid() {
        for (release in listOf(edge(24, 1, 2), edge(24, 1, 1, flags = VolumeKeyPairFilter.FLAG_CANCELED))) {
            val policy = VolumeBridgeRoutePolicy(); policy.configure(legacy)
            policy.observe(edge(24, 0, 1)); policy.configure(multi)
            assertTrue(policy.observe(release).invalid)
            assertTrue(policy.observe(edge(24, 0, 30)).invalid)
        }
        val policy = VolumeBridgeRoutePolicy(); policy.configure(multi)
        assertTrue(policy.observe(edge(24, 1, 1)).invalid)
    }
}
