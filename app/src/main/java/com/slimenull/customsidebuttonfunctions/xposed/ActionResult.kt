package com.slimenull.customsidebuttonfunctions.xposed

/** CONFIRMED is reserved for an observed outcome; dispatch alone is REQUESTED. */
internal data class ActionResult(val status: Status, val reason: String = "") {
    enum class Status { REQUESTED, CONFIRMED, UNSUPPORTED, REJECTED, FAILED }

    val allowsSuccessFeedback: Boolean get() = status == Status.CONFIRMED

    companion object {
        fun requested() = ActionResult(Status.REQUESTED)
        fun confirmed() = ActionResult(Status.CONFIRMED)
        fun unsupported(reason: String) = ActionResult(Status.UNSUPPORTED, reason)
        fun rejected(reason: String) = ActionResult(Status.REJECTED, reason)
        fun failed(reason: String) = ActionResult(Status.FAILED, reason)

        fun configured(value: String, dispatch: () -> ActionResult): ActionResult =
            if (value.isBlank()) rejected("empty configuration") else dispatch()
    }
}
