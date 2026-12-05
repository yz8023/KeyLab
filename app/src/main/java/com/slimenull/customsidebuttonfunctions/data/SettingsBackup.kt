package com.slimenull.customsidebuttonfunctions.data

import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.MorseBinding
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Versioned, bounded backups. Never enables a module during import. */
object SettingsBackup {
    const val MAX_BYTES = 256 * 1024
    private const val FORMAT = "com.arena.sidekeylab.settings"
    private const val VERSION = 7
    private val V2_SCREEN_OFF_FIELDS = listOf("single_allow_screen_off", "double_allow_screen_off", "long_allow_screen_off")
    private const val MAX_BINDINGS = 128
    private const val MAX_STRING_CHARS = 8192

    fun encode(settings: AppSettings): ByteArray {
        val root = JSONObject().put("format", FORMAT).put("version", VERSION)
            .put("settings", SettingsStore.toJson(settings))
        val bytes = root.toString(2).toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "Backup exceeds maximum size" }
        // Reject exports that our own decoder would later refuse or alter silently.
        require(decode(bytes) == settings.copy(enabled = false)) { "Settings cannot round-trip" }
        return bytes
    }

    /** Reads no more than MAX_BYTES + 1 even when a provider does not report its size. */
    fun readBounded(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var count: Int
        while (input.read(buffer).also { count = it } != -1) {
            require(count > 0) { "Input stream made no progress" }
            require(out.size() + count <= MAX_BYTES) { "Backup exceeds maximum size" }
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): AppSettings {
        require(bytes.isNotEmpty() && bytes.size <= MAX_BYTES) { "Invalid backup size" }
        val text = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
        val tokener = JSONTokener(text)
        val root = tokener.nextValue() as? JSONObject ?: error("Expected backup object")
        require(tokener.nextClean() == '\u0000') { "Trailing content" }
        require(root.keys().asSequence().toSet() == setOf("format", "version", "settings")) { "Unexpected backup fields" }
        require(root.opt("format") is String && root.getString("format") == FORMAT) { "Not a KeyLab backup" }
        require(root.opt("version") is Number) { "Missing backup version" }
        val version = root.getInt("version")
        require(version in 1..VERSION && root.get("version").toString() == version.toString()) { "Unsupported backup version" }
        val json = root.opt("settings") as? JSONObject ?: error("Missing settings")
        val sample = SettingsStore.toJson(AppSettings(morseBindings = listOf(MorseBinding("0", ActionType.NONE))))
        if (version < 7) sample.remove("multi_key_actions_enabled")
        if (version < 6) { transformActionBounds(sample, false); sample.remove("camera_slide_actions_enabled") }
        if (version < 5) sample.remove("standard_volume_shortcuts_enabled")
        if (version == 1) V2_SCREEN_OFF_FIELDS.forEach(sample::remove)
        if (version < 3) sample.remove("physical_keys")
        else if (version == 3) sample.getJSONObject("physical_keys").remove("chords")
        require(validShape(json, sample)) { "Invalid setting types or fields" }
        // Preserve the old side-key settings; new multi-key profiles begin empty.
        if (version < 7) json.put("multi_key_actions_enabled", false)
        if (version < 6) { transformActionBounds(json, true); json.put("camera_slide_actions_enabled", false) }
        if (version < 5) json.put("standard_volume_shortcuts_enabled", false)
        if (version == 1) V2_SCREEN_OFF_FIELDS.forEach { json.put(it, true) }
        if (version < 3) json.put("physical_keys", SettingsStore.toJson(AppSettings()).getJSONObject("physical_keys"))
        else if (version == 3) json.getJSONObject("physical_keys").put("chords", SettingsStore.toJson(AppSettings()).getJSONObject("physical_keys").getJSONObject("chords"))
        val result = SettingsStore.fromJson(json)
        // The legacy parser intentionally clamps/defaults invalid values. Backups must instead
        // round-trip exactly, so malformed or newer enum values never silently replace settings.
        require(equalJson(json, SettingsStore.toJson(result))) { "Invalid or unsupported settings" }
        return result.copy(enabled = false)
    }

    /** Normalize the exact v3 shape (which lacks chords), then validate v4 strictly. */
    internal fun normalizePhysicalKeys(value: Any): JSONObject {
        require(value is JSONObject) { "Invalid physical key configuration" }
        val normalized = JSONObject(value.toString())
        val defaults = SettingsStore.toJson(AppSettings()).getJSONObject("physical_keys")
        transformActionBounds(normalized, true, onlyIfAbsent = true)
        if (!normalized.has("chords")) normalized.put("chords", defaults.getJSONObject("chords"))
        require(validShape(normalized, defaults)) { "Invalid physical key configuration" }
        val parsed = SettingsStore.fromJson(JSONObject().put("physical_keys", normalized))
        require(equalJson(normalized, SettingsStore.toJson(parsed).getJSONObject("physical_keys"))) {
            "Invalid or unsupported physical key settings"
        }
        return normalized
    }

    private val boundsDefaults = mapOf("window_bounds_enabled" to false, "window_width_percent" to 50,
        "window_height_percent" to 50, "window_x_percent" to 50, "window_y_percent" to 50)
    private fun transformActionBounds(value: Any, add: Boolean, onlyIfAbsent: Boolean = false) {
        when (value) {
            is JSONObject -> {
                if (value.has("common_action") && value.has("activity_package") && value.has("shell_command")) {
                    val present = boundsDefaults.keys.count(value::has)
                    if (!add) boundsDefaults.keys.forEach(value::remove)
                    else if (!onlyIfAbsent || present == 0) boundsDefaults.forEach { (k,v) -> value.put(k,v) }
                    else require(present == boundsDefaults.size) { "Incomplete window bounds" }
                }
                value.keys().asSequence().toList().forEach { transformActionBounds(value.get(it), add, onlyIfAbsent) }
            }
            is JSONArray -> for (i in 0 until value.length()) transformActionBounds(value.get(i), add, onlyIfAbsent)
        }
    }

    private fun validShape(value: Any, schema: Any): Boolean = when {
        value is JSONObject && schema is JSONObject -> {
            val keys = value.keys().asSequence().toSet()
            keys == schema.keys().asSequence().toSet() && keys.all { validShape(value.get(it), schema.get(it)) }
        }
        value is JSONArray && schema is JSONArray -> {
            value.length() <= MAX_BINDINGS && schema.length() == 1 &&
                (0 until value.length()).all { validShape(value.get(it), schema.get(0)) }
        }
        value is String && schema is String -> value.length <= MAX_STRING_CHARS
        value is Boolean && schema is Boolean -> true
        value is Number && schema is Number -> value.toString().matches(Regex("-?(0|[1-9][0-9]*)"))
        else -> false
    }

    private fun equalJson(a: Any, b: Any): Boolean = when {
        a is JSONObject && b is JSONObject -> {
            val keys = a.keys().asSequence().toSet()
            keys == b.keys().asSequence().toSet() && keys.all { equalJson(a.get(it), b.get(it)) }
        }
        a is JSONArray && b is JSONArray -> a.length() == b.length() && (0 until a.length()).all { equalJson(a.get(it), b.get(it)) }
        a is Number && b is Number -> a.toString() == b.toString()
        else -> a == b
    }
}
