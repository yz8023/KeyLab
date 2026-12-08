package com.slimenull.customsidebuttonfunctions.gesture

import org.junit.Assert.*
import org.junit.Test

class RawKeyDemandSessionTest {
    @Test fun demandedPressReleaseAndRepeatKeepPairing() {
        val session = RawKeyDemandSession()
        assertFalse(session.update(true))
        assertEquals(RawKeyDemandSession.Edge.PRESS, session.observe(1, true))
        assertTrue(session.held)
        assertEquals(RawKeyDemandSession.Edge.IGNORE, session.observe(2, true))
        assertEquals(RawKeyDemandSession.Edge.RELEASE, session.observe(0, true))
        assertFalse(session.held)
    }

    @Test fun disableWhileHeldCancelsOnceAndDrainsReleaseAcrossReenable() {
        val session = RawKeyDemandSession()
        session.observe(1, true)
        assertTrue(session.update(false))
        assertFalse(session.update(false))
        assertFalse(session.update(true))
        assertEquals(RawKeyDemandSession.Edge.IGNORE, session.observe(2, true))
        assertEquals(RawKeyDemandSession.Edge.RELEASE, session.observe(0, true))
        assertEquals(RawKeyDemandSession.Edge.PRESS, session.observe(1, true))
    }

    @Test fun pressRacingWithDisableDrainsWithoutForwardingOrphanRelease() {
        val session = RawKeyDemandSession()
        assertEquals(RawKeyDemandSession.Edge.IGNORE, session.observe(1, false))
        assertTrue(session.held)
        assertFalse(session.update(false))
        assertEquals(RawKeyDemandSession.Edge.IGNORE, session.observe(0, true))
        assertFalse(session.held)
        assertEquals(RawKeyDemandSession.Edge.PRESS, session.observe(1, true))
    }

    @Test fun malformedPairsRemainInvalid() {
        assertEquals(RawKeyDemandSession.Edge.INVALID, RawKeyDemandSession().observe(0, true))
        assertEquals(RawKeyDemandSession.Edge.INVALID, RawKeyDemandSession().observe(2, true))
        assertEquals(RawKeyDemandSession.Edge.INVALID, RawKeyDemandSession().observe(9, true))
        val session = RawKeyDemandSession()
        session.observe(1, true)
        assertEquals(RawKeyDemandSession.Edge.INVALID, session.observe(1, false))
    }
}
