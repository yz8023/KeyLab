package com.slimenull.customsidebuttonfunctions.xposed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionResultTest {
    @Test fun onlyObservedConfirmationAllowsSuccessFeedback() {
        for (status in ActionResult.Status.values()) {
            assertEquals(status == ActionResult.Status.CONFIRMED, ActionResult(status).allowsSuccessFeedback)
        }
    }

    @Test fun emptyConfigurationRejectsWithoutDispatch() {
        for (value in listOf("", " ", "\n\t")) {
            var dispatched = false
            val result = ActionResult.configured(value) {
                dispatched = true
                ActionResult.requested()
            }
            assertEquals(ActionResult.Status.REJECTED, result.status)
            assertFalse(dispatched)
            assertFalse(result.allowsSuccessFeedback)
        }
    }

    @Test fun configuredActionPreservesItsActualResult() {
        val failure = ActionResult.unsupported("target absent")
        assertEquals(failure, ActionResult.configured("target") { failure })
        assertTrue(ActionResult.confirmed().allowsSuccessFeedback)
    }
}
