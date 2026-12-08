package com.slimenull.customsidebuttonfunctions.diagnostic

import org.junit.Assert.*
import org.junit.Test

class DiagnosticSessionTest {
    private fun session(mode: DiagnosticMode = DiagnosticMode.INPUT) = DiagnosticSession(mode = mode,
        startWallMs = 1000, startUptimeMs = 100, device = "test-device", initialConfiguration = "initial")

    @Test fun everySelectableTargetHasOnlyValidGestures() {
        DiagnosticItem.targets.forEach { target ->
            assertTrue(DiagnosticItem.gestures(target).isNotEmpty())
            DiagnosticItem.gestures(target).forEach { assertTrue(DiagnosticItem(target, it).valid()) }
        }
        assertEquals(listOf(DiagnosticGesture.SINGLE), DiagnosticItem.gestures("POWER"))
        assertEquals(listOf(DiagnosticGesture.CHORD), DiagnosticItem.gestures("LEFT+RIGHT"))
        assertFalse(DiagnosticItem("LEFT", DiagnosticGesture.SLIDE_UP).valid())
        assertFalse(DiagnosticItem("UNKNOWN").valid())
    }

    @Test fun switchingClosesAttemptAndKeepsIdentitySnapshotAndEvidence() {
        val first = session().beginAttempt(DiagnosticItem(), "configuration-1", 1010, 110)
        val e = DiagnosticEvidence(first.active!!.id, 1011, 111, "raw", "streaming", false, "event")
        val switched = first.copy(evidence = listOf(e)).beginAttempt(
            DiagnosticItem("RIGHT", DiagnosticGesture.DOUBLE, "CAMERA"), "configuration-2", 1020, 120)
        assertEquals(DiagnosticResult.SWITCHED, switched.attempts.first().result)
        assertEquals(1020L, switched.attempts.first().endWallMs)
        assertEquals("configuration-1", switched.attempts.first().configuration)
        assertEquals("RIGHT/DOUBLE/CAMERA", switched.active!!.item.identity)
        assertEquals(e.attemptId, switched.attempts.first().id)
        assertEquals(listOf(e), switched.evidence)
    }

    @Test fun retryRetainsFailureAndCreatesDistinctAttempt() {
        val first = session().beginAttempt(DiagnosticItem(), "a", 1010, 110)
        val failed = first.closeAttempt(DiagnosticResult.FAILED, "no response", 1020, 120)
        val retry = failed.beginAttempt(DiagnosticItem(), "b", 1030, 130)
        assertEquals(2, retry.attempts.size)
        assertEquals(DiagnosticResult.FAILED, retry.attempts.first().result)
        assertEquals("no response", retry.attempts.first().note)
        assertNotEquals(retry.attempts.first().id, retry.active!!.id)
    }

    @Test fun staleResultCannotCloseTheNextAttempt() {
        val first = session().beginAttempt(DiagnosticItem(), "a", 1010, 110)
        val next = first.beginAttempt(DiagnosticItem("RIGHT"), "b", 1020, 120)
        assertEquals(next, next.closeAttempt(DiagnosticResult.FAILED, "old click", 1030, 130,
            attemptId = first.active!!.id))
    }

    @Test fun closingAttemptAdvancesRecoveryCheckpoint() {
        val completed = session().beginAttempt(DiagnosticItem(), "config", 1010, 110)
            .closeAttempt(DiagnosticResult.COMPLETED, "done", 1020, 120)
        assertEquals(1020L, completed.endWallMs)
        assertEquals(120L, completed.endUptimeMs)
        val recovered = completed.interrupted(completed.endWallMs)
        assertEquals(1020L, recovered.endWallMs)
        assertEquals(DiagnosticResult.COMPLETED, recovered.attempts.single().result)
    }

    @Test fun switchingRetainsLatestNoteAndFailureThenContinuesInSameSession() {
        val first = session().beginAttempt(DiagnosticItem(), "a", 1010, 110)
        val edited = first.copy(attempts = listOf(first.active!!.copy(note = "latest note")))
        val switched = edited.beginAttempt(DiagnosticItem("RIGHT"), "b", 1020, 120)
        val failed = switched.closeAttempt(DiagnosticResult.FAILED, "failed effect", 1030, 130)
        val continued = failed.beginAttempt(DiagnosticItem("VOLUME_UP"), "c", 1040, 140)
        assertEquals(first.id, continued.id)
        assertEquals("latest note", continued.attempts.first().note)
        assertEquals(DiagnosticResult.FAILED, continued.attempts[1].result)
        assertEquals("failed effect", continued.attempts[1].note)
        assertEquals("VOLUME_UP", continued.active!!.item.target)
    }

    @Test(expected = IllegalStateException::class) fun attemptLimitIsEnforcedBySession() {
        val first = session().beginAttempt(DiagnosticItem(), "a", 1010, 110)
        first.copy(attempts = List(DiagnosticSessionStore.MAX_ATTEMPTS) {
            first.active!!.copy(result = DiagnosticResult.COMPLETED)
        }).beginAttempt(DiagnosticItem(), "b", 1020, 120)
    }

    @Test fun recoveryUsesLastCheckpointAndNeverInventsSuccess() {
        val first = session().beginAttempt(DiagnosticItem(), "config", 1010, 110)
            .copy(endWallMs = 1020, endUptimeMs = 120)
        val recovered = first.interrupted(1020)
        assertEquals(DiagnosticPhase.INTERRUPTED, recovered.phase)
        assertEquals(DiagnosticResult.INTERRUPTED, recovered.attempts.single().result)
        assertEquals(120L, recovered.attempts.single().endUptimeMs)
        assertNull(recovered.active)
        assertTrue(recovered.warning.contains("last checkpoint"))
    }

    @Test fun completedRecordSurvivesRecoveryUnchanged() {
        val completed = session().copy(phase = DiagnosticPhase.FINISHED)
        assertEquals(completed, completed.interrupted(9999))
    }

    @Test(expected = IllegalArgumentException::class) fun powerCannotBeActionTest() {
        session(DiagnosticMode.ACTION).beginAttempt(DiagnosticItem("POWER"), "config", 1010, 110)
    }

    @Test fun reportContainsAttemptIdentityFailureTimesAndAllEvidence() {
        val first = session().beginAttempt(DiagnosticItem("RIGHT", DiagnosticGesture.SLIDE_UP, "FLASHLIGHT"), "private-config", 1010, 110)
        val e = DiagnosticEvidence(first.active!!.id, 1015, 115, "raw-axis", "streaming", true, "axis=1")
        val report = first.copy(evidence = listOf(e)).closeAttempt(DiagnosticResult.FAILED, "no light", 1020, 120).report()
        listOf("RIGHT/SLIDE_UP/FLASHLIGHT", "FAILED", "1010..1020", "110..120", "no light", "axis=1", "private-config", "gapPossible=true", e.attemptId).forEach {
            assertTrue("missing $it", report.contains(it))
        }
    }

    @Test fun cursorExtractsOnlyNewSuffixAndFlagsRollover() {
        val cursor = DiagnosticStreamCursor()
        assertEquals("a\nb\n" to false, cursor.delta("a\nb\n"))
        assertEquals("" to false, cursor.delta("a\nb\n"))
        assertEquals("c\n" to false, cursor.delta("a\nb\nc\n"))
        assertEquals("d\n" to true, cursor.delta("b\nc\nd\n"))
        assertEquals("new" to true, cursor.delta("new"))
        assertEquals("" to true, cursor.delta(""))
    }

    @Test fun cursorHandlesRepeatedPrefixesAndCompleteSuffix() {
        val cursor = DiagnosticStreamCursor()
        cursor.delta("ababab")
        assertEquals("" to true, cursor.delta("abab"))
        assertEquals("c" to false, cursor.delta("ababc"))
    }

    @Test fun utf8CapacityCountsBytesAndBoundedNotes() {
        val s = session().beginAttempt(DiagnosticItem(), "配置", 1010, 110)
            .closeAttempt(DiagnosticResult.COMPLETED, "x".repeat(3000), 1020, 120)
        assertEquals(2000, s.attempts.single().note.length)
        assertTrue(s.retainedBytes > 2000)
    }

    @Test fun resumeAfterDeviceRebootPreservesOldAttemptAndStartsNewClockSegment() {
        val first = session().beginAttempt(DiagnosticItem(), "before-reboot", 1010, 9000)
        val interrupted = first.interrupted(1010)
        val resumed = interrupted.resume(DiagnosticItem("RIGHT"), "after-reboot", 5000, 100)
        assertEquals(first.id, resumed.id)
        assertEquals(DiagnosticResult.INTERRUPTED, resumed.attempts.first().result)
        assertEquals(9000L, resumed.attempts.first().endUptimeMs)
        assertEquals(100L, resumed.active!!.startUptimeMs)
        assertEquals("after-reboot", resumed.active!!.configuration)
        assertTrue(resumed.evidence.single().gapPossible)
        assertTrue(resumed.report().contains("session-boundary"))
    }

    @Test fun interruptionImmediatelyAfterStartHasValidCheckpointBoundary() {
        val first = session().beginAttempt(DiagnosticItem(), "snapshot", 1010, 110)
        val recovered = first.interrupted(first.endWallMs)
        assertEquals(1010L, recovered.attempts.single().endWallMs)
        assertEquals(110L, recovered.attempts.single().endUptimeMs)
    }

    @Test(expected = IllegalStateException::class) fun capacitySessionRequiresNewSession() {
        session().copy(phase = DiagnosticPhase.CAPACITY).resume(DiagnosticItem(), "config", 1020, 120)
    }
}
