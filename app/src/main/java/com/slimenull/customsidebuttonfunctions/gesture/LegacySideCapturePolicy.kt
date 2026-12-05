package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.OperationMode

/** Eligibility for starting ownership of the legacy side-key pair, not a chord safety guarantee. */
internal object LegacySideCapturePolicy {
    fun mayStart(s: AppSettings, interactive: Boolean, powerHeld: Boolean): Boolean {
        if (!s.enabled || powerHeld || s.operationMode == OperationMode.DISABLED) return false
        if (s.operationMode == OperationMode.MORSE) return true // old Morse format lacks per-binding off policy
        if (interactive) return s.singleAction != ActionType.NONE || s.doubleAction != ActionType.NONE ||
            s.longAction != ActionType.NONE || s.hasConfiguredCombination
        // Combination has no independent off-screen permission; do not use it as a reason
        // to seize a screen-off key. Global wake never substitutes for permission to act.
        return (s.singleAllowScreenOff && s.singleAction != ActionType.NONE) ||
            (s.doubleAllowScreenOff && s.doubleAction != ActionType.NONE) ||
            (s.longAllowScreenOff && s.longAction != ActionType.NONE)
    }
}
