package com.slimenull.customsidebuttonfunctions.data

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class RemoteSettingsCodecTest {
    private fun reject(bytes: ByteArray) {
        try { RemoteSettingsCodec.decode(bytes); fail("Must reject invalid data") } catch (_: Exception) { }
    }
    @Test fun normalSnapshotRoundTrips() {
        val settings = AppSettings(enabled = true, singleAllowScreenOff = false)
        assertEquals(settings, RemoteSettingsCodec.decode(SettingsStore.toJson(settings).toString().toByteArray()))
    }
    @Test fun currentWindowActionRoundTripsWithoutBecomingRinger() {
        val a = com.slimenull.customsidebuttonfunctions.model.ActionType.TOGGLE_CURRENT_TASK_WINDOW
        for (settings in listOf(AppSettings(enabled = true, singleAction = a), AppSettings(enabled = true, doubleAction = a), AppSettings(enabled = true, longAction = a))) {
            assertEquals(settings, RemoteSettingsCodec.decode(SettingsStore.toJson(settings).toString().toByteArray()))
        }
    }
    @Test fun unknownPresentLegacyActionsAreRejectedRatherThanTurningIntoRinger() {
        for (field in listOf("single_action", "double_action", "long_action")) {
            val json = SettingsStore.toJson(AppSettings(enabled = true)); json.put(field, "FUTURE_UNKNOWN_ACTION")
            reject(json.toString().toByteArray())
            json.put(field, 42); reject(json.toString().toByteArray())
            json.put(field, org.json.JSONObject.NULL); reject(json.toString().toByteArray())
        }
    }
    @Test fun settingsParserNeverTurnsExplicitBadActionIntoRinger() {
        val json = SettingsStore.toJson(AppSettings(enabled = true)); json.put("single_action", "FUTURE_UNKNOWN_ACTION")
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.NONE, SettingsStore.fromJson(json).singleAction)
        json.remove("single_action")
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.NONE, SettingsStore.fromJson(json).singleAction)
    }
    @Test fun unsetActionsInDefaultsJsonAndPreferencesAreInert() {
        val none = com.slimenull.customsidebuttonfunctions.model.ActionType.NONE
        val defaults = AppSettings()
        assertEquals(none, defaults.singleAction)
        assertEquals(none, defaults.doubleAction)
        assertEquals(none, defaults.longAction)
        val parsed = SettingsStore.fromJson(org.json.JSONObject())
        assertEquals(none, parsed.singleAction)
        assertEquals(none, parsed.doubleAction)
        assertEquals(none, parsed.longAction)
        assertFalse(parsed.singleWakeScreen)
        val prefs = java.lang.reflect.Proxy.newProxyInstance(
            android.content.SharedPreferences::class.java.classLoader,
            arrayOf(android.content.SharedPreferences::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getString", "getBoolean", "getInt", "getLong", "getFloat", "getStringSet" -> args!![1]
                "contains" -> false
                "getAll" -> emptyMap<String, Any>()
                else -> throw UnsupportedOperationException(method.name)
            }
        } as android.content.SharedPreferences
        val local = SettingsStore.fromPreferences(prefs)
        assertEquals(none, local.singleAction)
        assertEquals(none, local.doubleAction)
        assertEquals(none, local.longAction)
        assertFalse(local.singleWakeScreen)
    }
    @Test fun explicitlySavedLegacyActionsArePreserved() {
        val json = SettingsStore.toJson(AppSettings(singleAction = com.slimenull.customsidebuttonfunctions.model.ActionType.CYCLE_RINGER,
            longAction = com.slimenull.customsidebuttonfunctions.model.ActionType.SCREENSHOT))
        val actual = SettingsStore.fromJson(json)
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.CYCLE_RINGER, actual.singleAction)
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.SCREENSHOT, actual.longAction)
    }
    @Test fun physicalSettingsRoundTrip() {
        val keys = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfiles(
            right = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile(
                single = com.slimenull.customsidebuttonfunctions.model.KeyBinding(action = com.slimenull.customsidebuttonfunctions.model.ActionType.FLASHLIGHT)))
        val settings = AppSettings(enabled = true, physicalKeys = keys)
        assertEquals(settings, RemoteSettingsCodec.decode(SettingsStore.toJson(settings).toString().toByteArray()))
    }
    @Test fun priorPhysicalSnapshotWithoutChordsIsMigrated() {
        val json = SettingsStore.toJson(AppSettings(enabled = true))
        json.getJSONObject("physical_keys").remove("chords")
        assertEquals(AppSettings(enabled = true), RemoteSettingsCodec.decode(json.toString().toByteArray()))
    }
    @Test fun partialChordSnapshotIsRejected() {
        val json = SettingsStore.toJson(AppSettings(enabled = true))
        json.getJSONObject("physical_keys").getJSONObject("chords").remove("left_right")
        reject(json.toString().toByteArray())
    }
    @Test fun rejectPartialNewPhysicalSettings() = reject("{\"enabled\":true,\"physical_keys\":{}}".toByteArray())
    @Test fun rejectNonObjectPhysicalSettings() = reject("{\"enabled\":true,\"physical_keys\":null}".toByteArray())
    @Test fun rejectCorruptPhysicalAction() {
        val json = SettingsStore.toJson(AppSettings(enabled = true))
        json.getJSONObject("physical_keys").getJSONObject("right").getJSONObject("single").put("action", "FUTURE_ACTION")
        reject(json.toString().toByteArray())
    }
    @Test fun rejectOutOfBoundsPhysicalTimeout() {
        val json = SettingsStore.toJson(AppSettings(enabled = true))
        json.getJSONObject("physical_keys").getJSONObject("left").put("double_window_ms", 99999)
        reject(json.toString().toByteArray())
    }
    @Test fun oldPartialSnapshotIsAccepted() {
        val s = RemoteSettingsCodec.decode("{\"enabled\":false}".toByteArray())
        assertFalse(s.enabled); assertTrue(s.singleAllowScreenOff)
    }
    @Test fun missingRemoteActionNeverTurnsIntoRingerOrScreenshot() {
        val decoded = RemoteSettingsCodec.decode("{\"enabled\":true}".toByteArray())
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.NONE, decoded.singleAction)
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.NONE, decoded.doubleAction)
        assertEquals(com.slimenull.customsidebuttonfunctions.model.ActionType.NONE, decoded.longAction)
    }
    @Test fun rejectMissingMasterSwitch() = reject("{}".toByteArray())
    @Test fun rejectCoercedMasterSwitch() = reject("{\"enabled\":\"true\"}".toByteArray())
    @Test fun rejectTrailingData() = reject("{\"enabled\":true}[]".toByteArray())
    @Test fun rejectInvalidUtf8() = reject(byteArrayOf(0xc3.toByte(), 0x28))
    @Test fun rejectOversizeBeforeJsonParsing() = reject(ByteArray(RemoteSettingsCodec.MAX_BYTES + 1))
    @Test fun streamIsBoundedEvenIfReportedSizeIsWrong() {
        try { RemoteSettingsCodec.read(ByteArrayInputStream(ByteArray(RemoteSettingsCodec.MAX_BYTES + 1))); fail("oversize") } catch (_: IllegalArgumentException) { }
    }
    @Test fun volumeOptInIsExplicitAndStrict() {
        val old = RemoteSettingsCodec.decode("{\"enabled\":true}".toByteArray())
        assertFalse(old.standardVolumeShortcutsEnabled)
        val configured = AppSettings(enabled = true, standardVolumeShortcutsEnabled = true)
        assertEquals(configured, RemoteSettingsCodec.decode(SettingsStore.toJson(configured).toString().toByteArray()))
        reject("{\"enabled\":true,\"standard_volume_shortcuts_enabled\":\"true\"}".toByteArray())
        reject("{\"enabled\":true,\"standard_volume_shortcuts_enabled\":null}".toByteArray())
    }

}
