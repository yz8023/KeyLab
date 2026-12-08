package com.slimenull.customsidebuttonfunctions.status

import android.content.Intent
import com.slimenull.customsidebuttonfunctions.BuildConfig

/** Read-only metadata. No action, command, path, or caller-selected reply target is accepted. */
internal object BridgeRuntimeProtocol {
    const val PACKAGE = BuildConfig.APPLICATION_ID
    const val PERMISSION = "$PACKAGE.permission.RUNTIME_STATUS"
    const val REQUEST = "$PACKAGE.RUNTIME_STATUS_REQUEST"
    const val REPLY = "$PACKAGE.RUNTIME_STATUS_REPLY"
    const val VERSION = 2
    const val TIMEOUT_MS = 5_000L

    enum class State { UNKNOWN, STARTING, RUNNING, STOPPED }
    enum class Reason {
        NONE, UNKNOWN, AMBIGUOUS_INPUT, POWER_FENCE, QUEUE_OVERFLOW,
        READER_UNAVAILABLE, STREAM_LOST, INVALID_EVENT, HOOK_UNAVAILABLE,
        INTERNAL_ERROR, INTERRUPTED
    }
    enum class Source(val wireName: String) {
        POLICY_RELAY("policy-relay"), LEFT("gpio-keys"), RIGHT("cs_press")
    }
    enum class SourceState { UNKNOWN, IDLE, STARTING, READY, DRAINING, MISSING, STOPPED }
    enum class Conflict { LEGACY_ACTIONS, MORSE, COMBINATION, CURSOR }

    data class Snapshot(
        val state: State,
        val reason: Reason,
        val sources: Map<Source, SourceState>,
        val settingsAvailable: Boolean,
        val enabled: Boolean,
        val multikey: Boolean,
        val conflicts: Set<Conflict>,
        val deviceSupported: Boolean,
        val requiredSources: Set<Source>
    ) {
        val missingSources: List<Source>
            get() = if (settingsAvailable && enabled && multikey)
                Source.entries.filter { it in requiredSources && sources[it] != SourceState.READY }
                else emptyList()
    }

    private val requestKeys = setOf("version", "nonce")
    private val replyKeys = requestKeys + setOf(
        "state", "reason", "settingsAvailable", "enabled", "multikey", "conflicts",
        "deviceSupported", "requiredSources"
    ) + Source.entries.map { "source.${it.wireName}" }

    internal fun parseRequiredSources(names: List<String>): Set<Source>? {
        if (names.size > Source.entries.size || names.distinct().size != names.size) return null
        return names.map { name -> Source.entries.firstOrNull { it.name == name } ?: return null }.toSet()
    }

    fun request(nonce: String): Intent = Intent(REQUEST).setPackage("android")
        .putExtra("version", VERSION).putExtra("nonce", nonce)

    fun requestNonce(intent: Intent): String? {
        if (intent.action != REQUEST || intent.`package` != "android" ||
            intent.extras?.keySet() != requestKeys || intent.getIntExtra("version", -1) != VERSION) return null
        return intent.getStringExtra("nonce")?.takeIf { it.matches(Regex("[0-9a-f]{32}")) }
    }

    fun reply(nonce: String, snapshot: Snapshot): Intent = Intent(REPLY).setPackage(PACKAGE)
        .putExtra("version", VERSION).putExtra("nonce", nonce)
        .putExtra("state", snapshot.state.name).putExtra("reason", snapshot.reason.name)
        .putExtra("settingsAvailable", snapshot.settingsAvailable)
        .putExtra("enabled", snapshot.enabled).putExtra("multikey", snapshot.multikey)
        .putExtra("conflicts", snapshot.conflicts.map { it.name }.toTypedArray())
        .putExtra("requiredSources", snapshot.requiredSources.map { it.name }.toTypedArray())
        .putExtra("deviceSupported", snapshot.deviceSupported).apply {
            Source.entries.forEach { putExtra("source.${it.wireName}", snapshot.sources.getValue(it).name) }
        }

    fun parseReply(intent: Intent, nonce: String): Snapshot? {
        if (intent.action != REPLY || intent.`package` != PACKAGE ||
            intent.extras?.keySet() != replyKeys || intent.getIntExtra("version", -1) != VERSION ||
            intent.getStringExtra("nonce") != nonce) return null
        val extras = intent.extras ?: return null
        // Require actual booleans, so missing or mistyped configuration never looks disabled/healthy.
        @Suppress("DEPRECATION")
        if (listOf("settingsAvailable", "enabled", "multikey", "deviceSupported").any {
                extras.get(it) !is Boolean
            }) return null
        val state = State.valueOf(intent.getStringExtra("state") ?: return null)
        val reason = Reason.valueOf(intent.getStringExtra("reason") ?: return null)
        if ((state == State.STOPPED) != (reason != Reason.NONE)) return null
        val conflicts = intent.getStringArrayExtra("conflicts") ?: return null
        if (conflicts.size > Conflict.entries.size || conflicts.distinct().size != conflicts.size) return null
        val required = parseRequiredSources(intent.getStringArrayExtra("requiredSources")?.toList() ?: return null) ?: return null
        return Snapshot(state, reason, Source.entries.associateWith {
            SourceState.valueOf(intent.getStringExtra("source.${it.wireName}") ?: return null)
        }, intent.getBooleanExtra("settingsAvailable", false), intent.getBooleanExtra("enabled", false),
            intent.getBooleanExtra("multikey", false), conflicts.map { Conflict.valueOf(it) }.toSet(),
            intent.getBooleanExtra("deviceSupported", false), required)
    }
}
