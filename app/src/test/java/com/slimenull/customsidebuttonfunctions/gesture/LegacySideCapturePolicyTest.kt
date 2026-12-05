package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class LegacySideCapturePolicyTest {
    private val empty = AppSettings(enabled=true, singleAction=ActionType.NONE, doubleAction=ActionType.NONE, longAction=ActionType.NONE)
    @Test fun disabledAndPowerAlwaysPass() {
        assertFalse(LegacySideCapturePolicy.mayStart(empty.copy(enabled=false, singleAction=ActionType.CAMERA),true,false))
        assertFalse(LegacySideCapturePolicy.mayStart(empty.copy(singleAction=ActionType.CAMERA),true,true))
        assertFalse(LegacySideCapturePolicy.mayStart(empty.copy(operationMode=OperationMode.DISABLED),true,false))
    }
    @Test fun noActionDoesNotCapture() { assertFalse(LegacySideCapturePolicy.mayStart(empty,true,false));assertFalse(LegacySideCapturePolicy.mayStart(empty,false,false)) }
    @Test fun allowedActionIsRequiredForScreenOff() {
        val s=empty.copy(singleAction=ActionType.FLASHLIGHT,singleAllowScreenOff=false,wakeScreenWhenOff=true)
        assertTrue(LegacySideCapturePolicy.mayStart(s,true,false));assertFalse(LegacySideCapturePolicy.mayStart(s,false,false))
        assertTrue(LegacySideCapturePolicy.mayStart(s.copy(singleAllowScreenOff=true),false,false))
        assertTrue(LegacySideCapturePolicy.mayStart(s.copy(doubleAction=ActionType.CAMERA,doubleAllowScreenOff=true),false,false))
        assertTrue(LegacySideCapturePolicy.mayStart(s.copy(longAction=ActionType.CAMERA,longAllowScreenOff=true),false,false))
    }
    @Test fun combinationAloneDoesNotCaptureWhenScreenOff() {
        val s=empty.copy(combinationEnabled=true,sideVolumeUpAction=SideKeyCombinationAction.MEDIA_NEXT)
        assertTrue(LegacySideCapturePolicy.mayStart(s,true,false));assertFalse(LegacySideCapturePolicy.mayStart(s,false,false))
    }
    @Test fun oldMorseCompatibilityHasNoIndependentOffOption() {
        assertTrue(LegacySideCapturePolicy.mayStart(empty.copy(operationMode=OperationMode.MORSE),false,false))
    }
}
