package com.slimenull.customsidebuttonfunctions

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Explicitly selected backend. A test is never replayed through a different identity. */
internal object ShellTestExecutor {
    enum class Backend { SU, SHIZUKU }
    data class TestResult(val backend: Backend, val uid: Int?, val process: ShellProcessCapture.Result)
    private const val USER_SERVICE_VERSION = 4
    private const val BIND_AND_EXECUTE_TIMEOUT_SECONDS = 16L

    fun shizukuAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    fun shizukuAuthorized(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun run(context: Context, backend: Backend, command: String): TestResult {
        require(command.isNotBlank())
        return when (backend) {
            Backend.SU -> TestResult(backend, null, ShellProcessCapture.run("su", command, ShellProcessCapture.TIMEOUT_MS))
            Backend.SHIZUKU -> runShizuku(context.applicationContext, command)
        }
    }

    private fun failure(message: String) = ShellProcessCapture.Result(null, false, "", "", false, false, message)

    private fun runShizuku(context: Context, command: String): TestResult {
        if (!shizukuAuthorized()) return TestResult(Backend.SHIZUKU, null, failure("Shizuku unavailable or not authorized"))
        val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShizukuShellUserService::class.java.name))
            .version(USER_SERVICE_VERSION).tag("shell-test").daemon(false)
            .debuggable(BuildConfig.DEBUG).processNameSuffix("shell_test")
        val latch = CountDownLatch(1)
        val result = AtomicReference<TestResult>()
        val lock = Any()
        var closed = false
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                synchronized(lock) {
                    if (closed) return
                    try {
                        check(service.pingBinder()) { "Binder unavailable" }
                        IShizukuShellService.Stub.asInterface(service).executeTest(command, object : IShellTestCallback.Stub() {
                            override fun onFinished(uid: Int, hasExitCode: Boolean, exitCode: Int, timedOut: Boolean,
                                                    stdoutText: String, stderrText: String, stdoutTruncated: Boolean,
                                                    stderrTruncated: Boolean, error: String) {
                                result.compareAndSet(null, TestResult(Backend.SHIZUKU, uid,
                                    ShellProcessCapture.Result(if (hasExitCode) exitCode else null, timedOut,
                                        stdoutText, stderrText, stdoutTruncated, stderrTruncated, error)))
                                latch.countDown()
                            }
                        })
                    } catch (e: Exception) {
                        result.compareAndSet(null, TestResult(Backend.SHIZUKU, null, failure("Shizuku dispatch failed: ${e.javaClass.simpleName}. Execution status may be unknown.")))
                        latch.countDown()
                    }
                }
            }
            override fun onServiceDisconnected(name: ComponentName) {
                result.compareAndSet(null, TestResult(Backend.SHIZUKU, null, failure("Shizuku disconnected; execution status may be unknown.")))
                latch.countDown()
            }
        }
        var bound = false
        try {
            bound = true // unbind even if the bind operation throws after starting
            Shizuku.bindUserService(args, connection)
            if (!latch.await(BIND_AND_EXECUTE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                return TestResult(Backend.SHIZUKU, null, failure("Shizuku service timed out; execution status may be unknown."))
            }
            return result.get() ?: TestResult(Backend.SHIZUKU, null, failure("No result; execution status may be unknown."))
        } catch (e: InterruptedException) {
            throw e
        } catch (e: Exception) {
            return TestResult(Backend.SHIZUKU, null, failure("Shizuku error: ${e.javaClass.simpleName}. Execution status may be unknown."))
        } finally {
            synchronized(lock) { closed = true }
            if (bound) runCatching { Shizuku.unbindUserService(args, connection, true) }
        }
    }
}
