package com.slimenull.customsidebuttonfunctions.data

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.ActionType
import org.json.JSONObject
import org.json.JSONTokener
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Bounded parser for remote snapshots, including older partial JSON snapshots. */
internal object RemoteSettingsCodec {
    const val MAX_BYTES = SettingsBackup.MAX_BYTES

    fun read(input: InputStream): AppSettings = decode(SettingsBackup.readBounded(input))

    fun decode(bytes: ByteArray): AppSettings {
        require(bytes.isNotEmpty() && bytes.size <= MAX_BYTES) { "Invalid remote snapshot size" }
        val text = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
        val tokener = JSONTokener(text)
        val json = tokener.nextValue() as? JSONObject ?: error("Expected settings object")
        require(tokener.nextClean() == '\u0000') { "Trailing data in settings" }
        require(json.opt("enabled") is Boolean) { "Invalid or absent master switch" }
        if (json.has("standard_volume_shortcuts_enabled"))
            require(json.opt("standard_volume_shortcuts_enabled") is Boolean) { "Invalid volume shortcut switch" }
        if (json.has("camera_slide_actions_enabled"))
            require(json.opt("camera_slide_actions_enabled") is Boolean) { "Invalid camera slide switch" }
        if (json.has("multi_key_actions_enabled"))
            require(json.opt("multi_key_actions_enabled") is Boolean) { "Invalid multi-key switch" }
        // Missing legacy fields keep their old defaults, but a present unsupported
        // action must never silently turn into the default ringer action.
        for (key in listOf("single_action", "double_action", "long_action")) {
            if (json.has(key)) {
                val raw = json.opt(key)
                require(raw is String && ActionType.entries.any { it.name == raw }) { "Unsupported action: $key" }
            }
        }
        if (json.has("physical_keys")) json.put("physical_keys", SettingsBackup.normalizePhysicalKeys(json.get("physical_keys")))
        // Missing legacy fields remain compatible, but a missing action is no
        // authority to execute a default action, especially the default ringer.
        val parsed = SettingsStore.fromJson(json)
        return parsed.copy(
            singleAction = if (json.has("single_action")) parsed.singleAction else ActionType.NONE,
            doubleAction = if (json.has("double_action")) parsed.doubleAction else ActionType.NONE,
            longAction = if (json.has("long_action")) parsed.longAction else ActionType.NONE
        )
    }
}
