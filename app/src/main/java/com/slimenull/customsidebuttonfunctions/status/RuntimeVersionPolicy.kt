package com.slimenull.customsidebuttonfunctions.status

/** Policy for display only. A reported version never proves a hook or action works. */
internal object RuntimeVersionPolicy {
    data class Target(val processName: String, val uid: Int, val versionCode: Long, val state: String)
    enum class Status { CURRENT_REPORTED, STALE, RELOADING, FAILED, NOT_FOUND, AMBIGUOUS, UNKNOWN }
    data class Result(val status: Status, val installedVersion: Long, val loadedVersion: Long? = null)
    fun evaluate(installed: Long, targets: List<Target>): Result {
        val system = targets.filter { it.processName == "system_server" && it.uid == 1000 }
        if (system.isEmpty()) return Result(Status.NOT_FOUND, installed)
        if (system.size != 1) return Result(Status.AMBIGUOUS, installed)
        val s=system.single()
        if (installed <= 0 || s.versionCode <= 0) return Result(Status.UNKNOWN, installed)
        val code = when {
            s.state == "RELOADING" -> Status.RELOADING
            s.state == "FAILED" -> Status.FAILED
            s.state == "STALE" || s.versionCode != installed -> Status.STALE
            s.state == "UP_TO_DATE" -> Status.CURRENT_REPORTED
            else -> Status.UNKNOWN
        }
        return Result(code, installed, s.versionCode)
    }
}
