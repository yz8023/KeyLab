package com.slimenull.customsidebuttonfunctions.status
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test
class RuntimeVersionPolicyTest {
    private fun t(version:Long=7,state:String="UP_TO_DATE",process:String="system_server",uid:Int=1000) = RuntimeVersionPolicy.Target(process,uid,version,state)
    private fun test(vararg targets: RuntimeVersionPolicy.Target)=RuntimeVersionPolicy.evaluate(7,targets.toList()).status
    @Test fun onlyExactSystemServerCounts() {
        assertEquals(RuntimeVersionPolicy.Status.NOT_FOUND,test())
        assertEquals(RuntimeVersionPolicy.Status.NOT_FOUND,test(t(process="com.oplus.gesture")))
        assertEquals(RuntimeVersionPolicy.Status.NOT_FOUND,test(t(uid=10001)))
        assertEquals(RuntimeVersionPolicy.Status.AMBIGUOUS,test(t(),t()))
    }
    @Test fun statusAndVersionMustAgree() {
        assertEquals(RuntimeVersionPolicy.Status.CURRENT_REPORTED,test(t()))
        assertEquals(RuntimeVersionPolicy.Status.STALE,test(t(version=6)))
        assertEquals(RuntimeVersionPolicy.Status.STALE,test(t(state="STALE")))
        assertEquals(RuntimeVersionPolicy.Status.RELOADING,test(t(state="RELOADING")))
        assertEquals(RuntimeVersionPolicy.Status.FAILED,test(t(state="FAILED")))
        assertEquals(RuntimeVersionPolicy.Status.UNKNOWN,test(t(state="NEW_STATE")))
        assertEquals(RuntimeVersionPolicy.Status.UNKNOWN,test(t(version=0)))
    }

    @Test fun supportedQueryUsesOnlyFrameworkTargets() {
        val report = RuntimeVersionPolicy.query(7, { 102 }, { listOf(t()) })
        assertEquals(RuntimeVersionPolicy.QueryStatus.AVAILABLE, report.status)
        assertEquals(102, report.apiVersion)
        assertEquals(7L, report.result?.loadedVersion)
        assertNull(report.failure)

        val missing = RuntimeVersionPolicy.query(7, { 102 }, { emptyList() })
        assertEquals(RuntimeVersionPolicy.QueryStatus.AVAILABLE, missing.status)
        assertEquals(RuntimeVersionPolicy.Status.NOT_FOUND, missing.result?.status)
        assertNull(missing.result?.loadedVersion)
    }

    @Test fun olderApiSkipsTargetQuery() {
        val report = RuntimeVersionPolicy.query(7, { 101 }, { error("Must not query API 102") })
        assertEquals(RuntimeVersionPolicy.QueryStatus.API_UNSUPPORTED, report.status)
        assertEquals(101, report.apiVersion)
        assertNull(report.result)
    }

    @Test fun unsupportedCallRetainsApiAndReason() {
        val report = RuntimeVersionPolicy.query(7, { 102 }, {
            throw UnsupportedOperationException("Requires Xposed service API 102")
        })
        assertEquals(RuntimeVersionPolicy.QueryStatus.API_UNSUPPORTED, report.status)
        assertEquals(102, report.apiVersion)
        assertTrue(report.failure!!.contains("UnsupportedOperationException"))
        assertTrue(report.failure.contains("Requires Xposed service API 102"))
        assertNull(report.result)
    }

    @Test fun queryFailureRetainsCauseWithoutInventingVersion() {
        val report = RuntimeVersionPolicy.query(7, { 102 }, {
            throw IllegalStateException("Xposed service error", IllegalStateException("binder died"))
        })
        assertEquals(RuntimeVersionPolicy.QueryStatus.QUERY_FAILED, report.status)
        assertEquals(102, report.apiVersion)
        assertTrue(report.failure!!.contains("Xposed service error"))
        assertTrue(report.failure.contains("binder died"))
        assertNull(report.result)
    }

    @Test fun apiReadFailureKeepsApiUnknown() {
        val report = RuntimeVersionPolicy.query(7, { throw SecurityException("Access denied") }, {
            error("Must not query targets after API read failure")
        })
        assertEquals(RuntimeVersionPolicy.QueryStatus.QUERY_FAILED, report.status)
        assertNull(report.apiVersion)
        assertNull(report.result)
        assertTrue(report.failure!!.contains("SecurityException: Access denied"))
    }

    @Test fun missingApiMethodIsReportedAsIncompatible() {
        val report = RuntimeVersionPolicy.query(7, { 102 }, { throw NoSuchMethodError("getRunningTargets") })
        assertEquals(RuntimeVersionPolicy.QueryStatus.API_INCOMPATIBLE, report.status)
        assertEquals(102, report.apiVersion)
        assertTrue(report.failure!!.contains("NoSuchMethodError: getRunningTargets"))
        assertNull(report.result)
    }

    @Test(expected = CancellationException::class)
    fun cancellationPropagates() {
        RuntimeVersionPolicy.query(7, { 102 }, { throw CancellationException("Connection changed") })
    }

    @Test fun ambiguousAndInvalidReportsHaveNoLoadedVersion() {
        assertNull(RuntimeVersionPolicy.evaluate(7, listOf(t(), t())).loadedVersion)
        assertNull(RuntimeVersionPolicy.evaluate(7, listOf(t(version = 0))).loadedVersion)
    }

    @Test fun refreshReplacesFailureWithFreshFrameworkReport() {
        var fail = true
        val targets = {
            if (fail) throw IllegalStateException("Service unavailable")
            listOf(t(version = 6))
        }
        val failed = RuntimeVersionPolicy.query(7, { 102 }, targets)
        fail = false
        val refreshed = RuntimeVersionPolicy.query(7, { 102 }, targets)
        assertNull(failed.result)
        assertEquals(RuntimeVersionPolicy.QueryStatus.AVAILABLE, refreshed.status)
        assertEquals(RuntimeVersionPolicy.Status.STALE, refreshed.result?.status)
        assertEquals(6L, refreshed.result?.loadedVersion)
        assertNull(refreshed.failure)
    }
}
