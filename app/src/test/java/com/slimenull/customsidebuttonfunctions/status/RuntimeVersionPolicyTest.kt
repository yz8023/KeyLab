package com.slimenull.customsidebuttonfunctions.status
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
}
