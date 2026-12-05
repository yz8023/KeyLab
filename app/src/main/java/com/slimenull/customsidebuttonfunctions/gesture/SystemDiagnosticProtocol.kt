package com.slimenull.customsidebuttonfunctions.gesture

/** Restricted system-to-app diagnostic protocol; metadata only, never routes actions. */
internal object SystemDiagnosticProtocol {
    const val ACTION = "com.arena.sidekeylab.SYSTEM_DIAGNOSTIC_EVENT"
    const val PACKAGE = "com.arena.sidekeylab"
    const val SENDER_PERMISSION = "android.permission.DUMP"
    val sources = setOf("policy-relay", "vendor-strategy")

    data class Event(val source: String, val key: Int, val scan: Int, val action: Int,
        val repeat: Int, val time: Long, val downTime: Long, val deviceId: Int, val inputSource: Int, val flags: Int) {
        fun valid(now: Long): Boolean = source in sources && permittedKey(key) && scan in 0..65535 &&
            action in 0..1 && repeat == 0 && time >= 0 && downTime in 0..time &&
            now >= 0 && time <= now + 5000
        fun line(): String = "KeyLabDiag: source=$source keyCode=$key scanCode=$scan action=$action repeat=$repeat " +
            "time=$time downTime=$downTime deviceId=$deviceId inputSource=$inputSource flags=$flags"
    }
    // No alphabetic, numeric, touch, or arbitrary OEM events are relayed.
    fun permittedKey(key: Int): Boolean = key in 24..26 || key in 765..783
}
