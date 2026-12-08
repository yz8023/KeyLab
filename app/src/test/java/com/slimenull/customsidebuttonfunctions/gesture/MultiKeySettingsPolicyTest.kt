package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class MultiKeySettingsPolicyTest {
    @Test fun migrationPreservesEffectiveLegacyVibration() {
        for (global in listOf(false, true)) {
            for (perGesture in listOf(false, true)) {
                val migrated = MultiKeySettingsPolicy.enable(AppSettings(
                    singleAction = ActionType.CAMERA, doubleAction = ActionType.FLASHLIGHT,
                    longAction = ActionType.SCREENSHOT, vibrationEnabled = global,
                    singleVibrationEnabled = perGesture, doubleVibrationEnabled = perGesture,
                    longVibrationEnabled = perGesture))
                for (binding in listOf(migrated.physicalKeys.left.single,
                    migrated.physicalKeys.left.double, migrated.physicalKeys.left.long)) {
                    assertEquals(global || perGesture, binding.vibrate)
                }
            }
        }
    }

    @Test fun customLegacyTargetRequiresExplicitResolution() {
        for (multiEnabled in listOf(false, true)) {
            for (legacy in listOf(
                AppSettings(singleAction = ActionType.CAMERA),
                AppSettings(doubleAction = ActionType.FLASHLIGHT),
                AppSettings(longAction = ActionType.SCREENSHOT),
                AppSettings(combinationEnabled = true,
                    sideVolumeUpAction = SideKeyCombinationAction.MEDIA_NEXT),
                AppSettings(combinationEnabled = true)
            )) {
                val before = legacy.copy(keyCode = 900, multiKeyActionsEnabled = multiEnabled,
                    standardVolumeShortcutsEnabled = true, operationMode = OperationMode.MORSE,
                    singleCustom = CustomActionSettings(urlScheme = "keylab://preserved"),
                    physicalKeys = PhysicalKeyProfiles(right = PhysicalKeyProfile(
                        single = KeyBinding(ActionType.CAMERA))))
                assertEquals(before.copy(multiKeyActionsEnabled = false),
                    MultiKeySettingsPolicy.enable(before))
            }
        }
    }
    @Test fun enablingMigratesLegacyActionsAndMediaChords() {
        val custom = CustomActionSettings(urlScheme = "keylab://test")
        val before = AppSettings(enabled = true, singleAction = ActionType.CUSTOM_URL,
            singleCustom = custom, singleVibrationEnabled = true, doubleAction = ActionType.FLASHLIGHT,
            longAction = ActionType.CAMERA, longPressMs = 850, doubleClickWindowMs = 450,
            combinationEnabled = true, sideVolumeUpAction = SideKeyCombinationAction.MEDIA_PREVIOUS,
            sideVolumeDownAction = SideKeyCombinationAction.MEDIA_PAUSE,
            cursorControlMode = CursorControlMode.entries.first { it != CursorControlMode.DISABLED })
        val migrated = MultiKeySettingsPolicy.enable(before)
        assertTrue(migrated.multiKeyActionsEnabled)
        assertTrue(MultiKeySettingsPolicy.conflicts(migrated).isEmpty())
        assertEquals(KeyBinding(ActionType.CUSTOM_URL, custom, vibrate = true), migrated.physicalKeys.left.single)
        assertEquals(ActionType.FLASHLIGHT, migrated.physicalKeys.left.double.action)
        assertEquals(ActionType.CAMERA, migrated.physicalKeys.left.long.action)
        assertEquals(850L, migrated.physicalKeys.left.longPressMs)
        assertEquals(450L, migrated.physicalKeys.left.doubleWindowMs)
        assertEquals(ActionType.MEDIA_PREVIOUS, migrated.physicalKeys.chords.leftVolumeUp.action)
        assertEquals(ActionType.MEDIA_PLAY_PAUSE, migrated.physicalKeys.chords.leftVolumeDown.action)
        assertEquals(migrated, MultiKeySettingsPolicy.enable(migrated))
    }

    @Test fun migrationPreservesAssignedNewSlotsAndOtherProfiles() {
        val keys = PhysicalKeyProfiles(left = PhysicalKeyProfile(single = KeyBinding(ActionType.SCREENSHOT)),
            right = PhysicalKeyProfile(long = KeyBinding(ActionType.FLASHLIGHT)),
            chords = PhysicalChordBindings(leftVolumeUp = KeyBinding(ActionType.CAMERA)))
        val migrated = MultiKeySettingsPolicy.enable(AppSettings(singleAction = ActionType.CAMERA,
            combinationEnabled = true, sideVolumeUpAction = SideKeyCombinationAction.MEDIA_NEXT,
            physicalKeys = keys, morseBindings = emptyList()))
        assertEquals(keys, migrated.physicalKeys)
        assertFalse(migrated.enabled)
    }

    @Test fun independentFourKeyAndSlideBindingsAreCompatible() {
        val settings = AppSettings(enabled = true, multiKeyActionsEnabled = true,
            standardVolumeShortcutsEnabled = true, cameraSlideActionsEnabled = true,
            physicalKeys = PhysicalKeyProfiles(left = PhysicalKeyProfile(
                single = KeyBinding(ActionType.FLASHLIGHT))))
        assertTrue(MultiKeySettingsPolicy.conflicts(settings).isEmpty())
    }

    @Test fun everyLegacyActionSlotBlocksTheObserver() {
        for (settings in listOf(
            AppSettings(singleAction = ActionType.CAMERA),
            AppSettings(doubleAction = ActionType.FLASHLIGHT),
            AppSettings(longAction = ActionType.SCREENSHOT)
        )) {
            assertEquals(listOf(MultiKeySettingsPolicy.Conflict.LEGACY_ACTIONS),
                MultiKeySettingsPolicy.conflicts(settings))
        }
    }

    @Test fun reportsAllConflictsAndClearingThemRestoresCompatibility() {
        val settings = AppSettings(singleAction = ActionType.CAMERA,
            operationMode = OperationMode.MORSE, combinationEnabled = true,
            cursorControlMode = CursorControlMode.entries.first { it != CursorControlMode.DISABLED })
        assertEquals(MultiKeySettingsPolicy.Conflict.entries.toList(),
            MultiKeySettingsPolicy.conflicts(settings))
        assertTrue(MultiKeySettingsPolicy.conflicts(settings.copy(singleAction = ActionType.NONE,
            operationMode = OperationMode.SIMPLE, combinationEnabled = false,
            cursorControlMode = CursorControlMode.DISABLED)).isEmpty())
    }

    @Test fun normalizeImportedConflictsMigratesAndClearsLegacyModes() {
        val custom = CustomActionSettings(urlScheme = "keylab://imported")
        val imported = AppSettings(multiKeyActionsEnabled = true,
            standardVolumeShortcutsEnabled = true, singleAction = ActionType.CUSTOM_URL,
            singleCustom = custom, doubleAction = ActionType.CAMERA,
            longAction = ActionType.FLASHLIGHT, operationMode = OperationMode.MORSE,
            doubleClickWindowMs = 475, longPressMs = 900,
            combinationEnabled = true, combinationVibrationEnabled = false,
            sideVolumeUpAction = SideKeyCombinationAction.MEDIA_NEXT,
            sideVolumeDownAction = SideKeyCombinationAction.MEDIA_PAUSE,
            cursorControlMode = CursorControlMode.entries.first { it != CursorControlMode.DISABLED })

        val normalized = MultiKeySettingsPolicy.normalize(imported)

        assertTrue(normalized.multiKeyActionsEnabled)
        assertFalse(normalized.standardVolumeShortcutsEnabled)
        assertTrue(MultiKeySettingsPolicy.conflicts(normalized).isEmpty())
        assertEquals(KeyBinding(ActionType.CUSTOM_URL, custom, vibrate = true),
            normalized.physicalKeys.left.single)
        assertEquals(ActionType.CAMERA, normalized.physicalKeys.left.double.action)
        assertEquals(ActionType.FLASHLIGHT, normalized.physicalKeys.left.long.action)
        assertEquals(475L, normalized.physicalKeys.left.doubleWindowMs)
        assertEquals(900L, normalized.physicalKeys.left.longPressMs)
        assertEquals(KeyBinding(ActionType.MEDIA_NEXT), normalized.physicalKeys.chords.leftVolumeUp)
        assertEquals(KeyBinding(ActionType.MEDIA_PLAY_PAUSE), normalized.physicalKeys.chords.leftVolumeDown)
    }

    @Test fun normalizeDisablesStandardVolumeShortcutsForConflictFreeMulti() {
        val settings = AppSettings(multiKeyActionsEnabled = true,
            standardVolumeShortcutsEnabled = true, cameraSlideActionsEnabled = true)
        assertTrue(MultiKeySettingsPolicy.conflicts(settings).isEmpty())
        assertEquals(settings.copy(standardVolumeShortcutsEnabled = false),
            MultiKeySettingsPolicy.normalize(settings))
    }

    @Test fun normalizePrioritizesLegacyCursorOverStandardVolumeShortcuts() {
        val settings = AppSettings(standardVolumeShortcutsEnabled = true,
            singleAction = ActionType.CAMERA, combinationEnabled = true,
            cursorControlMode = CursorControlMode.entries.first { it != CursorControlMode.DISABLED })
        assertEquals(settings.copy(standardVolumeShortcutsEnabled = false),
            MultiKeySettingsPolicy.normalize(settings))
    }

    @Test fun normalizeDisablesVolumeRouteBlockedByLegacySettings() {
        for (standardVolume in listOf(false, true)) {
            val settings = AppSettings(standardVolumeShortcutsEnabled = standardVolume,
                singleAction = ActionType.CAMERA, operationMode = OperationMode.MORSE,
                combinationEnabled = true)
            assertEquals(settings.copy(standardVolumeShortcutsEnabled = false), MultiKeySettingsPolicy.normalize(settings))
        }
    }

    @Test fun normalizePreservesAssignedSlotsOtherProfilesAndSlideBindings() {
        val keys = PhysicalKeyProfiles(
            left = PhysicalKeyProfile(single = KeyBinding(ActionType.SCREENSHOT),
                doubleWindowMs = 425, longPressMs = 875),
            right = PhysicalKeyProfile(double = KeyBinding(ActionType.CAMERA)),
            volumeUp = PhysicalKeyProfile(single = KeyBinding(ActionType.MEDIA_NEXT)),
            volumeDown = PhysicalKeyProfile(long = KeyBinding(ActionType.MEDIA_PREVIOUS)),
            chords = PhysicalChordBindings(leftVolumeUp = KeyBinding(ActionType.FLASHLIGHT),
                rightVolumeDown = KeyBinding(ActionType.CAMERA)),
            slideUp = SlideBinding(mode = SlideMode.CAMERA_ZOOM_IN),
            slideDown = SlideBinding(binding = KeyBinding(ActionType.SCREENSHOT)))
        val settings = AppSettings(multiKeyActionsEnabled = true, physicalKeys = keys,
            cameraSlideActionsEnabled = true, singleAction = ActionType.CAMERA,
            combinationEnabled = true, sideVolumeUpAction = SideKeyCombinationAction.MEDIA_NEXT)
        val normalized = MultiKeySettingsPolicy.normalize(settings)
        assertEquals(keys, normalized.physicalKeys)
        assertTrue(normalized.cameraSlideActionsEnabled)
        assertTrue(MultiKeySettingsPolicy.conflicts(normalized).isEmpty())
    }

    @Test fun normalizeCustomLegacyTargetDisablesMultiAndPreservesLegacyConfiguration() {
        for (cursor in CursorControlMode.entries) {
            val settings = AppSettings(keyCode = 900, multiKeyActionsEnabled = true,
                standardVolumeShortcutsEnabled = true, singleAction = ActionType.CAMERA,
                combinationEnabled = true, sideVolumeDownAction = SideKeyCombinationAction.MEDIA_PAUSE,
                cursorControlMode = cursor, operationMode = OperationMode.MORSE)
            assertEquals(settings.copy(multiKeyActionsEnabled = false,
                 standardVolumeShortcutsEnabled = false),
                MultiKeySettingsPolicy.normalize(settings))
        }
    }

    @Test fun customTargetWithoutLegacyActionsCanEnableMulti() {
        val settings = AppSettings(keyCode = 900, standardVolumeShortcutsEnabled = true)
        assertEquals(settings.copy(multiKeyActionsEnabled = true,
            standardVolumeShortcutsEnabled = false, physicalKeys = settings.physicalKeys.copy(
                left = settings.physicalKeys.left.copy(longPressMs = settings.longPressMs,
                    doubleWindowMs = settings.doubleClickWindowMs))), MultiKeySettingsPolicy.enable(settings))
    }

    @Test fun normalizeAllowsStandaloneVolumeBindings() {
        val settings = AppSettings(enabled = true, standardVolumeShortcutsEnabled = true,
            physicalKeys = PhysicalKeyProfiles(volumeUp = PhysicalKeyProfile(single = KeyBinding(ActionType.CAMERA))))
        assertEquals(settings, MultiKeySettingsPolicy.normalize(settings))
    }

    @Test fun eachLegacyConflictDisablesVolumeRouteWithoutRemovingBindings() {
        for (settings in listOf(AppSettings(singleAction = ActionType.CAMERA),
            AppSettings(doubleAction = ActionType.FLASHLIGHT), AppSettings(longAction = ActionType.SCREENSHOT),
            AppSettings(operationMode = OperationMode.MORSE), AppSettings(combinationEnabled = true))) {
            val enabled = settings.copy(enabled = true, standardVolumeShortcutsEnabled = true)
            assertEquals(enabled.copy(standardVolumeShortcutsEnabled = false), MultiKeySettingsPolicy.normalize(enabled))
        }
    }

    @Test fun repeatedNormalizationIsIdempotentAcrossModesAndTargets() {
        for (keyCode in listOf(735, 900)) {
            for (multiEnabled in listOf(false, true)) {
                for (cursor in CursorControlMode.entries) {
                    for (legacy in listOf(
                        AppSettings(),
                        AppSettings(singleAction = ActionType.CAMERA),
                        AppSettings(operationMode = OperationMode.MORSE),
                        AppSettings(combinationEnabled = true,
                            sideVolumeUpAction = SideKeyCombinationAction.MEDIA_NEXT)
                    )) {
                        val normalized = MultiKeySettingsPolicy.normalize(legacy.copy(keyCode = keyCode,
                            multiKeyActionsEnabled = multiEnabled, standardVolumeShortcutsEnabled = true,
                            cursorControlMode = cursor))
                        var repeated = normalized
                        repeat(5) { repeated = MultiKeySettingsPolicy.normalize(repeated) }
                        assertEquals(normalized, repeated)
                        if (normalized.multiKeyActionsEnabled) {
                            assertTrue(MultiKeySettingsPolicy.conflicts(normalized).isEmpty())
                            assertFalse(normalized.standardVolumeShortcutsEnabled)
                        }
                    }
                }
            }
        }
    }
}
