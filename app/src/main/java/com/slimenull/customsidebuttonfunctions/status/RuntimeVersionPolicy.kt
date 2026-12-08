package com.slimenull.customsidebuttonfunctions.status

import java.util.concurrent.CancellationException

/** Policy for display only. A reported version never proves a hook or action works. */
internal object RuntimeVersionPolicy {
    data class Target(val processName: String, val uid: Int, val versionCode: Long, val state: String)
    enum class Status { CURRENT_REPORTED, STALE, RELOADING, FAILED, NOT_FOUND, AMBIGUOUS, UNKNOWN }
    data class Result(val status: Status, val installedVersion: Long, val loadedVersion: Long? = null)
    enum class QueryStatus { AVAILABLE, API_UNSUPPORTED, API_INCOMPATIBLE, QUERY_FAILED }
    data class QueryResult(
        val status: QueryStatus,
        val apiVersion: Int? = null,
        val result: Result? = null,
        val failure: String? = null,
    )

    fun query(installed: Long, apiVersion: () -> Int, targets: () -> List<Target>): QueryResult {
        var api: Int? = null
        return try {
            val reportedApi = apiVersion()
            api = reportedApi
            if (reportedApi < 102) QueryResult(QueryStatus.API_UNSUPPORTED, api)
            else QueryResult(QueryStatus.AVAILABLE, api, evaluate(installed, targets()))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: UnsupportedOperationException) {
            QueryResult(QueryStatus.API_UNSUPPORTED, api, failure = describe(failure))
        } catch (failure: Exception) {
            QueryResult(QueryStatus.QUERY_FAILED, api, failure = describe(failure))
        } catch (failure: LinkageError) {
            QueryResult(QueryStatus.API_INCOMPATIBLE, api, failure = describe(failure))
        }
    }

    private fun describe(failure: Throwable): String = buildString {
        append(failure.javaClass.simpleName)
        failure.message?.let { append(": ").append(it) }
        failure.cause?.let {
            append("; ").append(it.javaClass.simpleName)
            it.message?.let { message -> append(": ").append(message) }
        }
    }.take(500)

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
