package com.slimenull.customsidebuttonfunctions.status

import org.junit.Assert.*
import org.junit.Test
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalKeyConfigurationPolicy
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeProtocol as Protocol

class BridgeRuntimeDemandTest {
    @Test fun demandAndTransportSourceNamesStayAligned() {
        assertEquals(PhysicalKeyConfigurationPolicy.Source.entries.map { it.name }.toSet(),
            Protocol.Source.entries.map { it.name }.toSet())
    }

    @Test fun requiredSourceWireValuesRoundTripAndRejectUnknownOrDuplicateEntries() {
        for (mask in 0..7) {
            val sources = Protocol.Source.entries.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.toSet()
            assertEquals(sources, Protocol.parseRequiredSources(sources.map { it.name }))
        }
        assertNull(Protocol.parseRequiredSources(listOf("LEFT", "LEFT")))
        assertNull(Protocol.parseRequiredSources(listOf("unknown")))
        assertNull(Protocol.parseRequiredSources(listOf("LEFT", "RIGHT", "POLICY_RELAY", "LEFT")))
    }

    private fun snapshot(required: Set<Protocol.Source>) = Protocol.Snapshot(
        Protocol.State.RUNNING, Protocol.Reason.NONE,
        Protocol.Source.entries.associateWith { if (it == Protocol.Source.POLICY_RELAY)
            Protocol.SourceState.READY else Protocol.SourceState.MISSING },
        true, true, true, emptySet(), true, required)

    @Test fun volumeOnlyIgnoresMissingRawSources() {
        assertTrue(snapshot(setOf(Protocol.Source.POLICY_RELAY)).missingSources.isEmpty())
    }

    @Test fun onlyRequiredUnreadySourcesBlock() {
        val left = snapshot(setOf(Protocol.Source.POLICY_RELAY, Protocol.Source.LEFT))
        assertEquals(listOf(Protocol.Source.LEFT), left.missingSources)
        for (state in Protocol.SourceState.entries) {
            val changed = left.copy(sources = left.sources + (Protocol.Source.LEFT to state))
            assertEquals(state == Protocol.SourceState.READY, changed.missingSources.isEmpty())
        }
    }

    @Test fun disabledAndUnavailableSnapshotsHaveNoMissingSourceFault() {
        val active = snapshot(Protocol.Source.entries.toSet())
        assertTrue(active.copy(multikey = false).missingSources.isEmpty())
        assertTrue(active.copy(enabled = false).missingSources.isEmpty())
        assertTrue(active.copy(settingsAvailable = false).missingSources.isEmpty())
        assertTrue(snapshot(emptySet()).missingSources.isEmpty())
    }
}
