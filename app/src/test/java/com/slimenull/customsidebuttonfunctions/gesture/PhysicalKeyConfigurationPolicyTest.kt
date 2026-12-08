package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class PhysicalKeyConfigurationPolicyTest {
    private val action = KeyBinding(ActionType.CAMERA)
    private val active = AppSettings(enabled = true, multiKeyActionsEnabled = true)
    private val policy = PhysicalKeyConfigurationPolicy

    @Test fun emptyAndDisabledDraftsRequireNoSources() {
        assertTrue(policy.requiredSources(active).isEmpty())
        val assigned = active.copy(physicalKeys = PhysicalKeyProfiles(left = PhysicalKeyProfile(single = action)))
        assertTrue(policy.requiredSources(assigned.copy(enabled = false)).isEmpty())
        assertTrue(policy.requiredSources(assigned.copy(multiKeyActionsEnabled = false)).isEmpty())
        assertFalse(policy.observes(null, PhysicalKey.LEFT))
    }

    @Test fun eachSingleDoubleAndLongRequiresOnlyItsOwnSourceAndPowerPolicy() {
        for (key in PhysicalKey.entries) for (profile in listOf(
            PhysicalKeyProfile(single = action), PhysicalKeyProfile(double = action), PhysicalKeyProfile(long = action))) {
            val settings = active.copy(physicalKeys = active.physicalKeys.withProfile(key, profile))
            val expected = buildSet {
                add(PhysicalKeyConfigurationPolicy.Source.POLICY_RELAY)
                if (key == PhysicalKey.LEFT) add(PhysicalKeyConfigurationPolicy.Source.LEFT)
                if (key == PhysicalKey.RIGHT) add(PhysicalKeyConfigurationPolicy.Source.RIGHT)
            }
            assertEquals(expected, policy.requiredSources(settings))
            assertEquals(setOf(key), policy.configuredKeys(settings.physicalKeys))
            PhysicalKey.entries.forEach { assertEquals(it == key, policy.observes(settings, it)) }
        }
    }

    @Test fun allSixChordsRequireExactlyTheirMemberSources() {
        for (chord in PhysicalChord.entries) {
            val keys = active.physicalKeys.copy(chords = PhysicalChordBindings().withBinding(chord, action))
            val settings = active.copy(physicalKeys = keys)
            assertEquals(setOf(chord.first, chord.second), policy.configuredKeys(keys))
            assertEquals(chord.first == PhysicalKey.LEFT || chord.second == PhysicalKey.LEFT,
                PhysicalKeyConfigurationPolicy.Source.LEFT in policy.requiredSources(settings))
            assertEquals(chord.first == PhysicalKey.RIGHT || chord.second == PhysicalKey.RIGHT,
                PhysicalKeyConfigurationPolicy.Source.RIGHT in policy.requiredSources(settings))
        }
    }

    @Test fun volumeOnlyAndSlidesNeverRequireRawReaders() {
        val settings = active.copy(cameraSlideActionsEnabled = true, physicalKeys = PhysicalKeyProfiles(
            chords = PhysicalChordBindings(volumeUpDown = action), slideUp = SlideBinding(binding = action)))
        assertEquals(setOf(PhysicalKeyConfigurationPolicy.Source.POLICY_RELAY), policy.requiredSources(settings))
        assertFalse(policy.observes(settings, PhysicalKey.LEFT))
        assertTrue(policy.requiredSources(active.copy(cameraSlideActionsEnabled = true,
            physicalKeys = PhysicalKeyProfiles(slideUp = SlideBinding(binding = action)))).isEmpty())
    }

    @Test fun legacyIsOnlyABlockerForSelectedMultiKeyMode() {
        val legacy = active.copy(singleAction = ActionType.CAMERA,
            physicalKeys = PhysicalKeyProfiles(left = PhysicalKeyProfile(single = action)))
        assertEquals(listOf(MultiKeySettingsPolicy.Conflict.LEGACY_ACTIONS), policy.activeBlockers(legacy))
        assertFalse(policy.observes(legacy, PhysicalKey.LEFT))
        assertTrue(policy.activeBlockers(legacy.copy(multiKeyActionsEnabled = false)).isEmpty())
        // Keep demand visible so UI can explain the configuration before resolving its blocker.
        assertTrue(PhysicalKeyConfigurationPolicy.Source.LEFT in policy.requiredSources(legacy))
    }

    @Test fun removingSharedChordsRemovesOnlyTheirUnusedSourceDemand() {
        val settings = active.copy(physicalKeys = PhysicalKeyProfiles(chords = PhysicalChordBindings(
            leftVolumeUp = action, rightVolumeUp = action)))
        assertEquals(PhysicalKeyConfigurationPolicy.Source.entries.toSet(), policy.requiredSources(settings))
        val leftOnly = settings.copy(physicalKeys = settings.physicalKeys.copy(chords =
            settings.physicalKeys.chords.copy(rightVolumeUp = KeyBinding())))
        assertEquals(setOf(PhysicalKeyConfigurationPolicy.Source.POLICY_RELAY, PhysicalKeyConfigurationPolicy.Source.LEFT),
            policy.requiredSources(leftOnly))
        assertFalse(policy.observes(leftOnly, PhysicalKey.RIGHT))
        val dormant = active.copy(physicalKeys = PhysicalKeyProfiles(left = PhysicalKeyProfile(
            single = action.copy(action = ActionType.NONE))))
        assertTrue(policy.requiredSources(dormant).isEmpty())
    }
}
