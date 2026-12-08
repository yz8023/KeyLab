package com.slimenull.customsidebuttonfunctions.gesture

/** Retain ownership through release, including when demand returns during a drain. */
internal class RawKeyDemandSession {
    enum class Edge { PRESS, RELEASE, IGNORE, INVALID }
    var held = false
        private set
    private var forwarded = false
    private var draining = false

    fun update(required: Boolean): Boolean {
        if (!required && held && !draining) {
            draining = true
            return forwarded
        }
        return false
    }

    fun observe(value: Int, required: Boolean): Edge = when (value) {
        1 -> if (held) Edge.INVALID else {
            held = true
            forwarded = required
            draining = !required
            if (forwarded) Edge.PRESS else Edge.IGNORE
        }
        0 -> if (!held) Edge.INVALID else {
            held = false
            val result = if (forwarded) Edge.RELEASE else Edge.IGNORE
            forwarded = false
            draining = false
            result
        }
        2 -> if (held) Edge.IGNORE else Edge.INVALID
        else -> Edge.INVALID
    }
}
