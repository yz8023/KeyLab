package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*

/** Shared demand calculation; saved drafts alone never activate an input reader. */
internal object PhysicalKeyConfigurationPolicy {
    enum class Source { POLICY_RELAY, LEFT, RIGHT }

    fun configuredKeys(keys: PhysicalKeyProfiles): Set<PhysicalKey> = buildSet {
        PhysicalKey.entries.forEach { key ->
            val profile = keys.profile(key)
            if (listOf(profile.single, profile.double, profile.long).any { it.action != ActionType.NONE }) add(key)
        }
        PhysicalChord.entries.filter { keys.chords.binding(it).action != ActionType.NONE }.forEach {
            add(it.first)
            add(it.second)
        }
    }

    fun activeBlockers(settings: AppSettings): List<MultiKeySettingsPolicy.Conflict> =
        if (settings.multiKeyActionsEnabled) MultiKeySettingsPolicy.conflicts(settings) else emptyList()

    fun requiredSources(settings: AppSettings): Set<Source> {
        if (!settings.enabled || !settings.multiKeyActionsEnabled) return emptySet()
        val keys = configuredKeys(settings.physicalKeys)
        if (keys.isEmpty()) return emptySet()
        return buildSet {
            // Power observation is required even for raw-only assignments.
            add(Source.POLICY_RELAY)
            if (PhysicalKey.LEFT in keys) add(Source.LEFT)
            if (PhysicalKey.RIGHT in keys) add(Source.RIGHT)
        }
    }

    fun observes(settings: AppSettings?, key: PhysicalKey): Boolean = settings != null &&
        settings.enabled && settings.multiKeyActionsEnabled && activeBlockers(settings).isEmpty() &&
        key in configuredKeys(settings.physicalKeys)
}
