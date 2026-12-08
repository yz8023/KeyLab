package com.slimenull.customsidebuttonfunctions.xposed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TorchRequestStateTest {
    private val state = TorchRequestState(timeoutMs = 100L)

    private fun begin(now: Long = 0L): Long {
        assertEquals(ActionResult.Status.REQUESTED, state.begin(now).status)
        return requireNotNull(state.activeId)
    }

    @Test fun unknownStateWaitsAndTimesOutWithoutDispatch() {
        val id = begin()
        assertFalse(state.markDispatched(id, 1))
        assertNull(state.expire(id, 99))
        assertEquals(ActionResult.Status.FAILED, state.expire(id, 100)?.status)
        assertNull(state.activeId)
        assertNull(state.expire(id, 101))
    }

    @Test fun observedOffRequestsOnAndOnlyLaterTargetCallbackConfirms() {
        val id = begin()
        val baseline = state.observe(id, false, 1)
        assertEquals(true, baseline.target)
        assertNull(baseline.result)
        assertTrue(state.markDispatched(id, 2))
        assertNull(state.observe(id, false, 3).result)
        assertEquals(ActionResult.Status.CONFIRMED, state.observe(id, true, 4).result?.status)
        assertNull(state.activeId)
        assertNull(state.observe(id, true, 5).result)
        assertNull(state.expire(id, 100))
    }

    @Test fun freshExternalOnStateRequestsOff() {
        val first = begin()
        state.observe(first, false, 1)
        state.markDispatched(first, 2)
        state.observe(first, true, 3)
        val second = begin(10)
        assertEquals(false, state.observe(second, true, 11).target)
        assertTrue(state.markDispatched(second, 12))
        assertEquals(ActionResult.Status.CONFIRMED, state.observe(second, false, 13).result?.status)
    }

    @Test fun rapidToggleIsExplicitlyRejectedAndKeepsFirstRequest() {
        val id = begin()
        assertEquals(ActionResult.Status.REJECTED, state.begin(1).status)
        assertEquals(id, state.activeId)
        assertEquals(true, state.observe(id, false, 2).target)
        assertNull(state.observe(id, false, 3).target)
        assertTrue(state.markDispatched(id, 4))
        assertFalse(state.markDispatched(id, 5))
    }

    @Test fun unavailableBeforeAndAfterDispatchReleasesRequestWithoutSuccess() {
        for (dispatch in listOf(false, true)) {
            val id = begin()
            if (dispatch) {
                state.observe(id, false, 1)
                state.markDispatched(id, 2)
            }
            val result = requireNotNull(state.unavailable(id))
            assertEquals(ActionResult.Status.UNSUPPORTED, result.status)
            assertFalse(result.allowsSuccessFeedback)
            assertNull(state.activeId)
        }
    }

    @Test fun failedSendCannotBecomeSuccessFromLateCallback() {
        val id = begin()
        state.observe(id, false, 1)
        state.markDispatched(id, 2)
        assertEquals(ActionResult.Status.FAILED, state.fail(id, "send failed")?.status)
        assertNull(state.observe(id, true, 3).result)
        assertNull(state.fail(id, "disconnect"))
        assertNull(state.activeId)
    }

    @Test fun serviceBindWaitCannotAcceptAChangedBaseline() {
        val id = begin()
        state.observe(id, false, 1)
        assertEquals(ActionResult.Status.FAILED, state.observe(id, true, 2).result?.status)
        assertFalse(state.markDispatched(id, 3))
    }

    @Test fun timeoutCoversBothBindingAndObservationAndAllowsRetry() {
        for (dispatched in listOf(false, true)) {
            val id = begin()
            state.observe(id, false, 1)
            if (dispatched) state.markDispatched(id, 2)
            assertEquals(ActionResult.Status.FAILED, state.expire(id, 100)?.status)
            assertFalse(state.markDispatched(id, 101))
            assertNull(state.observe(id, true, 101).result)
        }
    }

    @Test fun staleTimeoutDisconnectAndCameraCallbackCannotAffectNewRequest() {
        val old = begin()
        state.expire(old, 100)
        val current = begin(101)
        assertNotEquals(old, current)
        assertNull(state.expire(old, 1000))
        assertNull(state.unavailable(old))
        assertNull(state.fail(old, "late disconnect"))
        assertNull(state.observe(old, true, 102).result)
        assertEquals(current, state.activeId)
        assertEquals(true, state.observe(current, false, 103).target)
    }

    @Test fun callbackAtDeadlineIsFailureEvenWhenTargetMatches() {
        val id = begin()
        state.observe(id, false, 1)
        state.markDispatched(id, 2)
        assertEquals(ActionResult.Status.FAILED, state.observe(id, true, 100).result?.status)
        assertNull(state.activeId)
    }

    @Test fun initialObservationAtDeadlineCannotDispatch() {
        val id = begin()
        val step = state.observe(id, false, 100)
        assertNull(step.target)
        assertEquals(ActionResult.Status.FAILED, step.result?.status)
        assertFalse(state.markDispatched(id, 100))
    }
}
