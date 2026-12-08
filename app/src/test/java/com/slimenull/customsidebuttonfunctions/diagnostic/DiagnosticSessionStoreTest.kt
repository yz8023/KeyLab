package com.slimenull.customsidebuttonfunctions.diagnostic

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiagnosticSessionStoreTest {
    @get:Rule val temporary = TemporaryFolder()
    private fun session() = DiagnosticSession(mode = DiagnosticMode.INPUT, startWallMs = 1000,
        startUptimeMs = 100, device = "test", initialConfiguration = "{config: 配置}", restoreDiagnostic = true)
        .beginAttempt(DiagnosticItem(), "snapshot", 1010, 110)

    private fun archived() = session().closeAttempt(DiagnosticResult.COMPLETED, "done", 1020, 120)
        .copy(phase = DiagnosticPhase.FINISHED, restoreDiagnostic = false)

    @Test fun newStoreInstanceRecoversCheckpointAndRetainsResumeHistory() {
        val directory = temporary.newFolder()
        val original = session()
        DiagnosticSessionStore(directory).save(original)
        val recovered = DiagnosticSessionStore(directory).latest()!!.interrupted(original.endWallMs)
        val resumed = recovered.resume(DiagnosticItem("RIGHT"), "new-config", 2000, 10)
        DiagnosticSessionStore(directory).save(resumed)
        val loaded = DiagnosticSessionStore(directory).latest()!!
        assertEquals(original.id, loaded.id)
        assertEquals(2, loaded.attempts.size)
        assertEquals(DiagnosticResult.INTERRUPTED, loaded.attempts.first().result)
        assertEquals(10L, loaded.active!!.startUptimeMs)
        assertTrue(loaded.evidence.single().gapPossible)
    }

    @Test fun checkpointRoundTripPreservesInterruptedEvidenceAndUnicode() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val first = session()
        val original = first.copy(evidence = listOf(DiagnosticEvidence(first.active!!.id, 1011, 111,
            "logcat", "ended", true, "中文\nraw"))).closeAttempt(DiagnosticResult.FAILED, "失败", 1020, 120)
        store.save(original)
        assertEquals(original, store.latest())
        assertEquals(original, store.decode(store.encode(original)))
    }

    @Test fun completedAndFailedAttemptsRemainAvailableAfterReloadAndContinue() {
        val directory = temporary.newFolder()
        val first = session()
            .closeAttempt(DiagnosticResult.COMPLETED, "done", 1020, 120)
            .beginAttempt(DiagnosticItem("RIGHT"), "second", 1030, 130)
            .closeAttempt(DiagnosticResult.FAILED, "no effect", 1040, 140)
        DiagnosticSessionStore(directory).save(first)
        val recovered = DiagnosticSessionStore(directory).latest()!!.interrupted(first.endWallMs)
        assertEquals(1040L, recovered.endWallMs)
        assertEquals(140L, recovered.endUptimeMs)
        val continued = recovered.resume(DiagnosticItem("VOLUME_UP"), "third", 2000, 200)
        DiagnosticSessionStore(directory).save(continued)
        val loaded = DiagnosticSessionStore(directory).latest()!!
        assertEquals(listOf(DiagnosticResult.COMPLETED, DiagnosticResult.FAILED, DiagnosticResult.RUNNING),
            loaded.attempts.map { it.result })
        assertEquals("no effect", loaded.attempts[1].note)
        assertTrue(loaded.report().contains("RIGHT/SINGLE/NONE result=FAILED"))
    }

    @Test fun replacingCheckpointRetainsOnlyLatestStateAndArchivesOtherSessions() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val first = session()
        store.save(first)
        store.save(first.closeAttempt(DiagnosticResult.COMPLETED, "done", 1020, 120))
        store.save(session())
        assertEquals(2, store.sessions().size)
        assertEquals(DiagnosticResult.COMPLETED, store.sessions().first { it.id == first.id }.attempts.single().result)
    }

    @Test fun oversizedCheckpointFailsWithoutReplacingSavedRecord() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val first = session()
        store.save(first)
        try {
            store.save(first.copy(initialConfiguration = "x".repeat(DiagnosticSessionStore.FILE_BYTES + 1)))
            fail("expected size rejection")
        } catch (_: IllegalArgumentException) { }
        assertEquals(first, store.latest())
    }

    @Test fun corruptAndTruncatedRecordsAreRejected() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val encoded = store.encode(session())
        listOf(byteArrayOf(), encoded.copyOf(12), encoded + byteArrayOf(1), encoded.copyOf().apply { this[0] = 0 }).forEach {
            try { store.decode(it); fail("accepted corrupt checkpoint") } catch (_: Exception) { }
        }
    }

    @Test fun archiveQuotaPreventsStartingAndKeepsExistingData() {
        val directory = temporary.newFolder()
        val store = DiagnosticSessionStore(directory)
        assertTrue(store.canStart())
        repeat(3) { index ->
            java.io.RandomAccessFile(java.io.File(directory, "session-test-$index.bin"), "rw").use {
                it.setLength(DiagnosticSessionStore.FILE_BYTES.toLong())
            }
        }
        assertFalse(store.canStart())
        assertEquals(3, directory.listFiles()!!.size)
    }

    @Test fun clearingWithoutSuccessfulExportPreservesArchives() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val original = archived()
        store.save(original)
        assertTrue(store.clearExported().isEmpty())
        assertEquals(original, store.latest())
    }

    @Test fun clearingExportedArchivesReopensQuotaAndKeepsUnexportedSession() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val configuration = "x".repeat(3 * 1024 * 1024)
        val records = List(3) { archived().copy(initialConfiguration = configuration) }
        records.forEach(store::save)
        assertFalse(store.canStart())
        store.markExported(records.take(2))
        assertEquals(2, store.exportedCount)
        assertEquals(records.take(2).map { it.id }.toSet(), store.clearExported())
        assertEquals(listOf(records.last()), store.sessions())
        assertTrue(store.canStart())
        assertEquals(0, store.exportedCount)
    }

    @Test fun changingAnExportedSessionRequiresAnotherExport() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val original = archived()
        store.save(original)
        store.markExported(listOf(original))
        store.save(original) // An identical delayed checkpoint keeps the receipt valid.
        assertEquals(1, store.exportedCount)
        val resumed = original.resume(DiagnosticItem("RIGHT"), "new snapshot", 2000, 200)
        store.save(resumed)
        assertEquals(0, store.exportedCount)
        assertTrue(store.clearExported().isEmpty())
        assertEquals(resumed, store.latest())
    }

    @Test fun clearRechecksFileContentsAgainstExportReceipt() {
        val directory = temporary.newFolder()
        val store = DiagnosticSessionStore(directory)
        val original = archived()
        store.save(original)
        store.markExported(listOf(original))
        val changed = original.copy(warning = "updated after export")
        DiagnosticSessionStore(directory).save(changed)
        assertTrue(store.clearExported().isEmpty())
        assertEquals(changed, store.latest())
    }

    @Test fun activeAndRestorationPendingSessionsAreProtected() {
        val store = DiagnosticSessionStore(temporary.newFolder())
        val active = session().copy(restoreDiagnostic = false)
        val pending = archived().copy(restoreDiagnostic = true)
        val finished = archived()
        val records = listOf(active, pending, finished)
        records.forEach(store::save)
        store.markExported(records)
        assertEquals(1, store.exportedCount)
        assertEquals(setOf(finished.id), store.clearExported())
        assertEquals(setOf(active, pending), store.sessions().toSet())
    }

    @Test fun restartRequiresExportAgainBeforeClearing() {
        val directory = temporary.newFolder()
        val store = DiagnosticSessionStore(directory)
        val original = archived()
        store.save(original)
        store.markExported(listOf(original))
        val restarted = DiagnosticSessionStore(directory)
        assertEquals(0, restarted.exportedCount)
        assertTrue(restarted.clearExported().isEmpty())
        assertEquals(original, restarted.latest())
    }
}
