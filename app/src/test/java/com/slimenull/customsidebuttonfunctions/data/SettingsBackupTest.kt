package com.slimenull.customsidebuttonfunctions.data

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.slimenull.customsidebuttonfunctions.model.MorseBinding
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class SettingsBackupTest {
    private val sample = AppSettings(
        enabled = true,
        doubleAction = ActionType.SHELL_COMMAND,
        doubleCustom = CustomActionSettings(shellCommand = "printf 'test'"),
        morseBindings = listOf(MorseBinding("0u", ActionType.SCREENSHOT))
    )
    private fun changed(block: (JSONObject) -> Unit): ByteArray {
        val root = JSONObject(String(SettingsBackup.encode(sample), Charsets.UTF_8))
        block(root)
        return root.toString().toByteArray(Charsets.UTF_8)
    }
    private fun rejected(bytes: ByteArray) {
        try { SettingsBackup.decode(bytes); fail("Must reject invalid backup") } catch (_: Exception) { }
    }
    @Test fun fullRoundTripNeverEnablesModule() {
        val restored = SettingsBackup.decode(SettingsBackup.encode(sample))
        assertEquals(sample.copy(enabled = false), restored)
        assertEquals("printf 'test'", restored.doubleCustom.shellCommand)
    }
    @Test fun newSystemActionsRoundTripAndRemainDisabled() {
        val input = AppSettings(enabled = true, singleAction = ActionType.LOCK_SCREEN, doubleAction = ActionType.QUICK_SETTINGS)
        assertEquals(input.copy(enabled = false), SettingsBackup.decode(SettingsBackup.encode(input)))
    }
    @Test fun experimentalWindowActionRoundTrips() {
        val input = sample.copy(singleAction = ActionType.TOGGLE_CURRENT_TASK_WINDOW)
        assertEquals(input.copy(enabled = false), SettingsBackup.decode(SettingsBackup.encode(input)))
    }
    @Test fun screenOffPreferencesRoundTripIndependentlyOfWake() {
        val input = sample.copy(singleAllowScreenOff = false, singleWakeScreen = true,
            doubleAllowScreenOff = true, doubleWakeScreen = false, longAllowScreenOff = false, longWakeScreen = false)
        assertEquals(input.copy(enabled = false), SettingsBackup.decode(SettingsBackup.encode(input)))
    }
    @Test fun oldVersionMigratesScreenOffSettingsToLegacyBehavior() {
        val old = JSONObject(String(SettingsBackup.encode(sample), Charsets.UTF_8))
        old.put("version", 1)
        val json = old.getJSONObject("settings")
        listOf("single_allow_screen_off", "double_allow_screen_off", "long_allow_screen_off", "physical_keys", "standard_volume_shortcuts_enabled").forEach(json::remove)
        val result = SettingsBackup.decode(old.toString().toByteArray())
        assertEquals(sample.copy(enabled = false), result)
        assertTrue(result.singleAllowScreenOff && result.doubleAllowScreenOff && result.longAllowScreenOff)
    }
    @Test fun oldVersionCannotSmuggleNewFields() = rejected(changed { it.put("version", 1) })
    @Test fun newVersionRequiresScreenOffField() = rejected(changed { it.getJSONObject("settings").remove("single_allow_screen_off") })
    @Test fun screenOffFieldMustBeBoolean() = rejected(changed { it.getJSONObject("settings").put("single_allow_screen_off", "false") })
    @Test fun exportRejectsSettingsThatCannotBeImported() {
        try { SettingsBackup.encode(sample.copy(longPressMs = 9999)); fail("invalid export") } catch (_: IllegalArgumentException) { }
        try { SettingsBackup.encode(sample.copy(morseBindings = listOf(MorseBinding("bad", ActionType.NONE)))); fail("invalid export") } catch (_: IllegalArgumentException) { }
    }
    @Test fun fourKeyAndSlideDraftsRoundTrip() {
        val command = CustomActionSettings(shellCommand = "echo four-keys")
        val binding = com.slimenull.customsidebuttonfunctions.model.KeyBinding(ActionType.SHELL_COMMAND, command, true, false, true)
        val profiles = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfiles(
            left = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile(single = binding),
            right = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile(double = binding, longPressMs = 750),
            volumeUp = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile(long = binding),
            slideUp = com.slimenull.customsidebuttonfunctions.model.SlideBinding(com.slimenull.customsidebuttonfunctions.model.SlideMode.CAMERA_ZOOM_IN, binding)
        )
        val input = sample.copy(physicalKeys = profiles)
        assertEquals(input.copy(enabled = false), SettingsBackup.decode(SettingsBackup.encode(input)))
    }
    @Test fun version2MigratesWithEmptyDraftProfiles() {
        val root = JSONObject(String(SettingsBackup.encode(sample), Charsets.UTF_8))
        root.put("version", 2); root.getJSONObject("settings").remove("physical_keys"); root.getJSONObject("settings").remove("standard_volume_shortcuts_enabled")
        assertEquals(sample.copy(enabled = false), SettingsBackup.decode(root.toString().toByteArray()))
    }
    @Test fun version2RejectsNewDraftFields() = rejected(changed { it.put("version", 2) })
    @Test fun newProfilesRequireValidEnums() = rejected(changed {
        it.getJSONObject("settings").getJSONObject("physical_keys").getJSONObject("slide_up").put("mode", "FUTURE")
    })
    @Test fun invalidProfileDelayIsNotSilentlyClamped() = rejected(changed {
        it.getJSONObject("settings").getJSONObject("physical_keys").getJSONObject("left").put("long_press_ms", 99999)
    })
    @Test fun missingNestedFieldIsRejected() = rejected(changed {
        it.getJSONObject("settings").getJSONObject("physical_keys").getJSONObject("right").remove("single")
    })
    @Test fun version3MigratesEmptyChords() {
        val root = JSONObject(String(SettingsBackup.encode(sample), Charsets.UTF_8))
        root.put("version", 3)
        root.getJSONObject("settings").remove("standard_volume_shortcuts_enabled")
        root.getJSONObject("settings").getJSONObject("physical_keys").remove("chords")
        assertEquals(sample.copy(enabled = false), SettingsBackup.decode(root.toString().toByteArray()))
    }
    @Test fun version3CannotSmuggleChordFields() = rejected(changed { it.put("version", 3) })
    @Test fun chordBindingsRoundTrip() {
        val chord = com.slimenull.customsidebuttonfunctions.model.PhysicalChordBindings(
            volumeUpDown = com.slimenull.customsidebuttonfunctions.model.KeyBinding(ActionType.FLASHLIGHT, allowScreenOff = true))
        val settings = sample.copy(physicalKeys = sample.physicalKeys.copy(chords = chord))
        assertEquals(settings.copy(enabled = false), SettingsBackup.decode(SettingsBackup.encode(settings)))
    }
    @Test fun partialChordObjectRejected() = rejected(changed {
        it.getJSONObject("settings").getJSONObject("physical_keys").getJSONObject("chords").remove("volume_up_down")
    })
    @Test fun rejectUnknownVersion() = rejected(changed { it.put("version", 6) })
    @Test fun rejectWrongFormat() = rejected(changed { it.put("format", "other") })
    @Test fun rejectMissingSettingsFields() = rejected(changed { it.getJSONObject("settings").remove("double_action") })
    @Test fun rejectUnknownSettingsFields() = rejected(changed { it.getJSONObject("settings").put("future_setting", true) })
    @Test fun rejectCoercedBoolean() = rejected(changed { it.getJSONObject("settings").put("enabled", "true") })
    @Test fun rejectUnknownAction() = rejected(changed { it.getJSONObject("settings").put("double_action", "FUTURE_ACTION") })
    @Test fun rejectOutOfRangeDelay() = rejected(changed { it.getJSONObject("settings").put("long_press_ms", 9999) })
    @Test fun rejectInvalidMorseSequence() = rejected(changed { it.getJSONObject("settings").getJSONArray("morse_bindings").getJSONObject(0).put("sequence", "hello") })
    @Test fun rejectDuplicateMorseSequence() = rejected(changed { val a = it.getJSONObject("settings").getJSONArray("morse_bindings"); a.put(JSONObject(a.getJSONObject(0).toString())) })
    @Test fun rejectTrailingContent() = rejected(SettingsBackup.encode(sample) + "oops".toByteArray())
    @Test fun rejectMalformedUtf8() = rejected(byteArrayOf(0xc3.toByte(), 0x28))
    @Test fun boundedRead() {
        assertEquals(SettingsBackup.MAX_BYTES, SettingsBackup.readBounded(ByteArrayInputStream(ByteArray(SettingsBackup.MAX_BYTES))).size)
        try { SettingsBackup.readBounded(ByteArrayInputStream(ByteArray(SettingsBackup.MAX_BYTES + 1))); fail("too large") } catch (_: IllegalArgumentException) { }
    }
    @Test fun rejectLongString() = rejected(changed { it.getJSONObject("settings").getJSONObject("double_custom").put("shell_command", "x".repeat(8193)) })
    @Test fun version4NeverActivatesNewVolumeActions() {
        val root = org.json.JSONObject(String(SettingsBackup.encode(sample)))
        root.put("version", 4); root.getJSONObject("settings").remove("standard_volume_shortcuts_enabled")
        assertFalse(SettingsBackup.decode(root.toString().toByteArray()).standardVolumeShortcutsEnabled)
    }
    @Test fun newVolumeOptInRoundTripsButMasterRemainsOff() {
        val decoded = SettingsBackup.decode(SettingsBackup.encode(sample.copy(enabled = true, standardVolumeShortcutsEnabled = true)))
        assertTrue(decoded.standardVolumeShortcutsEnabled); assertFalse(decoded.enabled)
    }
    @Test fun oldVersionRejectsVolumeOptInSmuggledField() = rejected(changed { it.put("version", 4) })

}
