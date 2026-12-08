package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import com.slimenull.customsidebuttonfunctions.data.SettingsStore
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PhysicalChordEditPolicyTest {
    private val action = KeyBinding(ActionType.CUSTOM_URL, CustomActionSettings(urlScheme = "keylab://chord"), vibrate = true)
    private fun save(settings: AppSettings, original: PhysicalChord?, target: PhysicalChord, binding: KeyBinding = action,
                     baseline: PhysicalChordBindings = settings.physicalKeys.chords, reverse: Boolean = false) =
        PhysicalChordEditPolicy.save(settings, baseline, original,
            if (reverse) target.second else target.first, if (reverse) target.first else target.second, binding)

    @Test fun allSixPairsAndBothOrdersUseExistingPersistenceSlots() {
        for (target in PhysicalChord.entries) for (reverse in listOf(false, true)) {
            val result = save(AppSettings(), null, target, reverse = reverse)
            assertNull(result.error)
            PhysicalChord.entries.forEach {
                assertEquals(if (it == target) action else KeyBinding(), result.settings!!.physicalKeys.chords.binding(it))
            }
            assertFalse(result.settings!!.multiKeyActionsEnabled)
        }
    }

    @Test fun sameKeyCannotBeSaved() {
        for (key in PhysicalKey.entries) assertEquals(PhysicalChordEditPolicy.Error.SAME_KEY,
            PhysicalChordEditPolicy.save(AppSettings(), PhysicalChordBindings(), null, key, key, action).error)
    }

    @Test fun occupiedAndReversedDuplicateCannotOverwriteBinding() {
        val settings = AppSettings(physicalKeys = PhysicalKeyProfiles(chords = PhysicalChordBindings(leftRight = action)))
        for (reverse in listOf(false, true)) assertEquals(PhysicalChordEditPolicy.Error.OCCUPIED,
            save(settings, null, PhysicalChord.LEFT_RIGHT, KeyBinding(ActionType.FLASHLIGHT), reverse = reverse).error)
        assertEquals(settings, save(settings, PhysicalChord.LEFT_RIGHT, PhysicalChord.LEFT_RIGHT, reverse = true).settings)
    }

    @Test fun movingPreservesSharedMemberBindingsAndClearsOnlyOriginal() {
        val initial = PhysicalChordBindings(leftRight = action, leftVolumeDown = KeyBinding(ActionType.FLASHLIGHT))
        val settings = AppSettings(physicalKeys = PhysicalKeyProfiles(chords = initial,
            right = PhysicalKeyProfile(long = action), slideUp = SlideBinding(binding = action)))
        val moved = save(settings, PhysicalChord.LEFT_RIGHT, PhysicalChord.LEFT_VOLUME_UP).settings!!
        assertEquals(settings.copy(physicalKeys = settings.physicalKeys.copy(chords = initial.copy(
            leftRight = KeyBinding(), leftVolumeUp = action))), moved)
        assertEquals(PhysicalChordEditPolicy.Error.OCCUPIED,
            save(settings, PhysicalChord.LEFT_RIGHT, PhysicalChord.LEFT_VOLUME_DOWN).error)
    }

    @Test fun concurrentChordChangeRejectsSaveAndPreservesUnrelatedChanges() {
        val initial = AppSettings()
        val changed = initial.copy(physicalKeys = initial.physicalKeys.copy(chords = PhysicalChordBindings(rightVolumeUp = action)))
        assertEquals(PhysicalChordEditPolicy.Error.STALE,
            save(changed, null, PhysicalChord.LEFT_RIGHT, baseline = initial.physicalKeys.chords).error)
        val unrelated = initial.copy(toastEnabled = true, physicalKeys = initial.physicalKeys.copy(left = PhysicalKeyProfile(long = action)))
        val saved = save(unrelated, null, PhysicalChord.LEFT_RIGHT, baseline = initial.physicalKeys.chords).settings!!
        assertTrue(saved.toastEnabled)
        assertEquals(unrelated.physicalKeys.left, saved.physicalKeys.left)
    }

    @Test fun oldModeCanSaveDraftButEnabledConflictingRouteIsRejected() {
        for (legacy in listOf(AppSettings(singleAction = ActionType.CAMERA), AppSettings(operationMode = OperationMode.MORSE),
            AppSettings(combinationEnabled = true), AppSettings(cursorControlMode = CursorControlMode.entries.first { it != CursorControlMode.DISABLED }))) {
            assertNull(save(legacy, null, PhysicalChord.LEFT_RIGHT).error)
            assertEquals(PhysicalChordEditPolicy.Error.LEGACY_CONFLICT,
                save(legacy.copy(multiKeyActionsEnabled = true), null, PhysicalChord.LEFT_RIGHT).error)
            assertEquals(PhysicalChordEditPolicy.Error.LEGACY_CONFLICT,
                save(legacy.copy(standardVolumeShortcutsEnabled = true), null, PhysicalChord.VOLUME_UP_DOWN).error)
        }
    }

    @Test fun clearingAnExistingSlotIsExplicitAndEmptyNewChordIsRejected() {
        val settings = AppSettings(physicalKeys = PhysicalKeyProfiles(chords = PhysicalChordBindings(leftRight = action)))
        assertEquals(KeyBinding(), save(settings, PhysicalChord.LEFT_RIGHT, PhysicalChord.LEFT_RIGHT, KeyBinding())
            .settings!!.physicalKeys.chords.leftRight)
        assertEquals(PhysicalChordEditPolicy.Error.EMPTY_NEW_BINDING,
            save(AppSettings(), null, PhysicalChord.LEFT_RIGHT, KeyBinding()).error)
    }

    @Test fun inactiveStoredParametersAreProtectedAndExplicitClearResetsThem() {
        val dormant = action.copy(action = ActionType.NONE)
        val settings = AppSettings(physicalKeys = PhysicalKeyProfiles(chords = PhysicalChordBindings(leftRight = dormant)))
        assertEquals(PhysicalChordEditPolicy.Error.OCCUPIED, save(settings, null, PhysicalChord.LEFT_RIGHT).error)
        assertEquals(KeyBinding(), save(settings, PhysicalChord.LEFT_RIGHT, PhysicalChord.LEFT_RIGHT, dormant)
            .settings!!.physicalKeys.chords.leftRight)
    }

    @Test fun sixSlotJsonRemainsCompatibleAfterSavingAndMoving() {
        var settings = AppSettings()
        PhysicalChord.entries.forEach { target -> settings = save(settings, null, target).settings!! }
        val json = SettingsStore.toJson(settings)
        val chords = json.getJSONObject("physical_keys").getJSONObject("chords")
        assertEquals(setOf("left_right", "left_volume_up", "left_volume_down", "right_volume_up",
            "right_volume_down", "volume_up_down"), chords.keys().asSequence().toSet())
        assertEquals(settings, SettingsStore.fromJson(JSONObject(json.toString())))
        val cleared = save(settings, PhysicalChord.LEFT_VOLUME_DOWN, PhysicalChord.LEFT_VOLUME_DOWN, KeyBinding()).settings!!
        val moved = save(cleared, PhysicalChord.RIGHT_VOLUME_UP, PhysicalChord.LEFT_VOLUME_DOWN).settings!!
        assertEquals(moved, SettingsStore.fromJson(JSONObject(SettingsStore.toJson(moved).toString())))
        assertEquals(KeyBinding(), moved.physicalKeys.chords.rightVolumeUp)
        assertEquals(action, moved.physicalKeys.chords.leftVolumeDown)
    }
}
