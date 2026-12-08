package com.slimenull.customsidebuttonfunctions.xposed

/** Serialized by the adapter. Each request requires a fresh initial camera observation. */
internal class TorchRequestState(private val timeoutMs: Long = 3000L) {
    data class Step(val target: Boolean? = null, val result: ActionResult? = null)
    private data class Pending(
        val id: Long, val deadline: Long, var target: Boolean? = null, var dispatched: Boolean = false
    )
    private var nextId = 0L
    private var pending: Pending? = null
    val activeId: Long? get() = pending?.id

    fun begin(now: Long): ActionResult {
        if (pending != null) return ActionResult.rejected("torch request pending")
        pending = Pending(++nextId, now + timeoutMs)
        return ActionResult.requested()
    }

    fun observe(id: Long, enabled: Boolean, now: Long): Step {
        val current = pending?.takeIf { it.id == id } ?: return Step()
        expire(id, now)?.let { return Step(result = it) }
        val target = current.target
        if (target == null) {
            current.target = !enabled
            return Step(target = !enabled)
        }
        if (current.dispatched && enabled == target) {
            pending = null
            return Step(result = ActionResult.confirmed())
        }
        if (!current.dispatched && enabled == target) {
            return Step(result = fail(id, "torch changed before dispatch"))
        }
        return Step()
    }

    fun markDispatched(id: Long, now: Long): Boolean {
        val current = pending?.takeIf { it.id == id } ?: return false
        if (now >= current.deadline || current.target == null || current.dispatched) return false
        current.dispatched = true
        return true
    }

    fun unavailable(id: Long): ActionResult? = complete(id, ActionResult.unsupported("torch unavailable"))
    fun fail(id: Long, reason: String): ActionResult? = complete(id, ActionResult.failed(reason))

    fun expire(id: Long, now: Long): ActionResult? {
        val current = pending?.takeIf { it.id == id } ?: return null
        return if (now >= current.deadline) fail(id, "torch observation timed out") else null
    }

    private fun complete(id: Long, result: ActionResult): ActionResult? {
        if (pending?.id != id) return null
        pending = null
        return result
    }
}
