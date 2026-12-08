package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*

/** A transaction on the existing six slots. Member sharing is intentional. */
internal object PhysicalChordEditPolicy {
    enum class Error { SAME_KEY, OCCUPIED, STALE, LEGACY_CONFLICT, EMPTY_NEW_BINDING }
    data class Result(val settings: AppSettings? = null, val error: Error? = null)

    fun save(current: AppSettings, baseline: PhysicalChordBindings, original: PhysicalChord?,
             first: PhysicalKey, second: PhysicalKey, binding: KeyBinding): Result {
        val target = PhysicalChord.of(first, second) ?: return Result(error = Error.SAME_KEY)
        if (current.physicalKeys.chords != baseline) return Result(error = Error.STALE)
        if (target != original && baseline.binding(target) != KeyBinding())
            return Result(error = Error.OCCUPIED)
        if (original == null && binding.action == ActionType.NONE) return Result(error = Error.EMPTY_NEW_BINDING)
        val activeRoute = current.multiKeyActionsEnabled ||
            (current.standardVolumeShortcutsEnabled && target == PhysicalChord.VOLUME_UP_DOWN)
        if (activeRoute && MultiKeySettingsPolicy.conflicts(current).isNotEmpty())
            return Result(error = Error.LEGACY_CONFLICT)
        var chords = baseline
        if (original != null && original != target) chords = chords.withBinding(original, KeyBinding())
        chords = chords.withBinding(target, if (binding.action == ActionType.NONE) KeyBinding() else binding)
        return Result(settings = current.copy(physicalKeys = current.physicalKeys.copy(chords = chords)))
    }
}
