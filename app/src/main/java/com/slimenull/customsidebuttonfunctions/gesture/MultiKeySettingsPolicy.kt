package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CursorControlMode
import com.slimenull.customsidebuttonfunctions.model.OperationMode
import com.slimenull.customsidebuttonfunctions.model.KeyBinding
import com.slimenull.customsidebuttonfunctions.model.PhysicalChord
import com.slimenull.customsidebuttonfunctions.model.SideKeyCombinationAction

/** Shared by configuration feedback and the system-side observer. */
internal object MultiKeySettingsPolicy {
    enum class Conflict { LEGACY_ACTIONS, MORSE, COMBINATION, CURSOR }

    /** Apply at UI save, initial load, and import boundaries. */
    fun normalize(settings: AppSettings): AppSettings {
        val normalized = if (settings.multiKeyActionsEnabled && conflicts(settings).isNotEmpty())
            enable(settings) else settings
        return if (normalized.standardVolumeShortcutsEnabled &&
            (normalized.multiKeyActionsEnabled || conflicts(normalized).isNotEmpty()))
            normalized.copy(standardVolumeShortcutsEnabled = false) else normalized
    }

    /** Existing four-key assignments win; migrate only empty legacy-equivalent slots. */
    fun enable(settings: AppSettings): AppSettings {
        // Only the evidenced Linux left-button code has a known legacy mapping.
        // Keep custom-target bindings in the legacy scheme for explicit resolution.
        if (settings.keyCode != 735 && (settings.singleAction != ActionType.NONE ||
            settings.doubleAction != ActionType.NONE || settings.longAction != ActionType.NONE ||
            settings.combinationEnabled)) return settings.copy(multiKeyActionsEnabled = false)
        val left = settings.physicalKeys.left
        fun migrate(binding: KeyBinding, action: ActionType,
                    custom: com.slimenull.customsidebuttonfunctions.model.CustomActionSettings,
                    vibrate: Boolean): KeyBinding =
            if (binding.action == ActionType.NONE && action != ActionType.NONE) binding.copy(action = action, custom = custom, vibrate = vibrate)
            else binding
        var chords = settings.physicalKeys.chords
        if (settings.combinationEnabled) {
            for ((chord, old) in listOf(PhysicalChord.LEFT_VOLUME_UP to settings.sideVolumeUpAction,
                PhysicalChord.LEFT_VOLUME_DOWN to settings.sideVolumeDownAction)) {
                val action = when (old) {
                    SideKeyCombinationAction.NONE -> ActionType.NONE
                    SideKeyCombinationAction.MEDIA_PREVIOUS -> ActionType.MEDIA_PREVIOUS
                    SideKeyCombinationAction.MEDIA_NEXT -> ActionType.MEDIA_NEXT
                    SideKeyCombinationAction.MEDIA_PAUSE -> ActionType.MEDIA_PLAY_PAUSE
                }
                if (action != ActionType.NONE && chords.binding(chord).action == ActionType.NONE)
                    chords = chords.withBinding(chord, KeyBinding(action = action, vibrate = settings.combinationVibrationEnabled))
            }
        }
        return settings.copy(multiKeyActionsEnabled = true, standardVolumeShortcutsEnabled = false,
            singleAction = ActionType.NONE, doubleAction = ActionType.NONE, longAction = ActionType.NONE,
            operationMode = OperationMode.SIMPLE, combinationEnabled = false,
            cursorControlMode = CursorControlMode.DISABLED,
            physicalKeys = settings.physicalKeys.copy(left = left.copy(
                single = migrate(left.single, settings.singleAction, settings.singleCustom, settings.vibrationEnabled || settings.singleVibrationEnabled),
                double = migrate(left.double, settings.doubleAction, settings.doubleCustom, settings.vibrationEnabled || settings.doubleVibrationEnabled),
                long = migrate(left.long, settings.longAction, settings.longCustom, settings.vibrationEnabled || settings.longVibrationEnabled),
                doubleWindowMs = if (left == com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile()) settings.doubleClickWindowMs else left.doubleWindowMs,
                longPressMs = if (left == com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile()) settings.longPressMs else left.longPressMs
            ), chords = chords))
    }

    fun conflicts(settings: AppSettings): List<Conflict> = buildList {
        if (settings.singleAction != ActionType.NONE || settings.doubleAction != ActionType.NONE ||
            settings.longAction != ActionType.NONE) add(Conflict.LEGACY_ACTIONS)
        if (settings.operationMode == OperationMode.MORSE) add(Conflict.MORSE)
        if (settings.combinationEnabled) add(Conflict.COMBINATION)
        if (settings.cursorControlMode != CursorControlMode.DISABLED) add(Conflict.CURSOR)
    }
}
