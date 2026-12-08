package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.slimenull.customsidebuttonfunctions.model.MorseBinding
import com.slimenull.customsidebuttonfunctions.model.OperationMode
import com.slimenull.customsidebuttonfunctions.model.SideKeyCombinationAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacySideSettingsPolicyTest {
    private val simple = AppSettings(
        enabled = true,
        singleAction = ActionType.CAMERA,
        doubleAction = ActionType.FLASHLIGHT,
        longAction = ActionType.SCREENSHOT
    )
    private val morse = simple.copy(
        operationMode = OperationMode.MORSE,
        morseBindings = listOf(MorseBinding("0u", ActionType.CAMERA))
    )

    @Test fun independentlyLoadedEqualSettingsKeepTheGesture() {
        assertTrue(LegacySideSettingsPolicy.isCurrent(simple, simple.copy()))
        assertTrue(LegacySideSettingsPolicy.isCurrent(morse, morse.copy(
            morseBindings = listOf(morse.morseBindings.single().copy())
        )))
    }

    @Test fun missingDisabledAndReplacedLegacyPathsCancelInBothModes() {
        for (snapshot in listOf(simple, morse)) {
            assertFalse(LegacySideSettingsPolicy.isCurrent(snapshot, null))
            assertFalse(LegacySideSettingsPolicy.isCurrent(snapshot, snapshot.copy(enabled = false)))
            assertFalse(LegacySideSettingsPolicy.isCurrent(snapshot, snapshot.copy(operationMode = OperationMode.DISABLED)))
            assertFalse(LegacySideSettingsPolicy.isCurrent(snapshot, snapshot.copy(multiKeyActionsEnabled = true)))
        }
        // Equal snapshots still need eligibility checks when starting a new gesture.
        for (settings in listOf(
            simple.copy(enabled = false),
            simple.copy(operationMode = OperationMode.DISABLED),
            simple.copy(multiKeyActionsEnabled = true),
            morse.copy(multiKeyActionsEnabled = true)
        )) {
            assertFalse(LegacySideSettingsPolicy.isCurrent(settings, settings.copy()))
        }
    }

    @Test fun simpleBindingAndTimingChangesInvalidatePendingActions() {
        val changes = listOf(
            simple.copy(singleAction = ActionType.NONE),
            simple.copy(doubleAction = ActionType.NONE),
            simple.copy(longAction = ActionType.NONE),
            simple.copy(singleCustom = CustomActionSettings(shellCommand = "new single")),
            simple.copy(doubleCustom = CustomActionSettings(shellCommand = "new double")),
            simple.copy(longCustom = CustomActionSettings(shellCommand = "new long")),
            simple.copy(longPressMs = simple.longPressMs + 1),
            simple.copy(doubleClickWindowMs = simple.doubleClickWindowMs + 1),
            simple.copy(singleAllowScreenOff = false),
            simple.copy(longWakeScreen = true),
            simple.copy(vibrationEnabled = false),
            simple.copy(keyCode = simple.keyCode + 1)
        )
        for (fresh in changes) assertFalse(LegacySideSettingsPolicy.isCurrent(simple, fresh))
        assertFalse(LegacySideSettingsPolicy.isCurrent(simple, morse))
        assertFalse(LegacySideSettingsPolicy.isCurrent(morse, simple))
    }

    @Test fun morseEditsInvalidateThresholdFinishAndAuxiliaryWork() {
        val binding = morse.morseBindings.single()
        val changes = listOf(
            morse.copy(morseBindings = emptyList()),
            morse.copy(morseBindings = listOf(binding.copy(sequence = "0d"))),
            morse.copy(morseBindings = listOf(binding.copy(action = ActionType.FLASHLIGHT))),
            morse.copy(morseBindings = listOf(binding.copy(custom = CustomActionSettings(shellCommand = "new Morse")))),
            morse.copy(morseBindings = listOf(binding.copy(vibrationEnabled = true))),
            morse.copy(morseBindings = listOf(binding.copy(wakeScreen = true))),
            morse.copy(morseLongPressMs = morse.morseLongPressMs + 1),
            morse.copy(morseCommandWindowMs = morse.morseCommandWindowMs + 1),
            morse.copy(morseImmediateExecutionEnabled = false),
            morse.copy(morsePressVibrationEnabled = true),
            morse.copy(morseLongVibrationEnabled = false),
            morse.copy(unknownMorseFeedbackEnabled = true)
        )
        for (fresh in changes) assertFalse(LegacySideSettingsPolicy.isCurrent(morse, fresh))
    }

    @Test fun unchangedCombinationsRemainEligibleInSimpleAndMorseModes() {
        for (settings in listOf(simple, morse)) {
            val combination = settings.copy(
                combinationEnabled = true,
                sideVolumeUpAction = SideKeyCombinationAction.MEDIA_NEXT
            )
            assertTrue(LegacySideSettingsPolicy.isCurrent(combination, combination.copy()))
            assertFalse(LegacySideSettingsPolicy.isCurrent(combination, combination.copy(combinationEnabled = false)))
            assertFalse(LegacySideSettingsPolicy.isCurrent(combination, combination.copy(sideVolumeUpAction = SideKeyCombinationAction.NONE)))
            assertFalse(LegacySideSettingsPolicy.isCurrent(combination, combination.copy(combinationVibrationEnabled = false)))
        }
    }

    @Test fun cancellingTheGestureLeavesTheCapturedPairWithTheUpstreamGate() {
        val gate = LegacySideEventGate()
        val token = LegacySideEventGate.Token(1, simple.keyCode, 0, 100L)
        assertEquals(
            LegacySideEventGate.Decision.CAPTURE_START,
            gate.decide(token, 0, 0, true, true)
        )
        val fresh = simple.copy(multiKeyActionsEnabled = true)
        assertFalse(LegacySideSettingsPolicy.isCurrent(simple, fresh))
        assertEquals(
            LegacySideEventGate.Decision.CAPTURE_END,
            gate.decide(token, 1, 0, false, false)
        )
        assertEquals(
            LegacySideEventGate.Decision.PASS,
            gate.decide(token, 1, 0, false, false)
        )
    }
}
