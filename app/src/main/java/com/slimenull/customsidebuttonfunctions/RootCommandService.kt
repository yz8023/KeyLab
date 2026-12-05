package com.slimenull.customsidebuttonfunctions

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast

class RootCommandService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, notification())
        val command = intent?.getStringExtra(EXTRA_COMMAND)?.takeIf { it.isNotBlank() }
        val showToast = intent?.getBooleanExtra(EXTRA_SHOW_TOAST, true) ?: true
        val preferSu = intent?.getBooleanExtra(EXTRA_PREFER_SU, false) ?: false
        if (command == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        Thread {
            try {
                Log.i(TAG, "root command received")
                val success = ShizukuShellCommandExecutor.execute(this@RootCommandService, command, preferSu) ==
                    ShizukuShellCommandExecutor.Result.SUCCESS
                if (!success) {
                    if (showToast) showToast(getString(R.string.shell_command_failed))
                }
            } catch (error: Throwable) {
                Log.e(TAG, "root command failed", error)
                if (showToast) showToast(getString(R.string.shell_command_failed))
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelfResult(startId)
            }
        }.start()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showToast(message: String) {
        mainHandler.post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun notification(): Notification {
        val channelId = "root_command"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channelId, getString(R.string.shell_notification_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        return Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle(getString(R.string.shell_notification_title))
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION = "com.arena.sidekeylab.EXECUTE_ROOT"
        const val EXTRA_COMMAND = "command"
        const val EXTRA_SHOW_TOAST = "show_toast"
        const val EXTRA_PREFER_SU = "prefer_su"
        private const val TAG = "CustomSideButtonFunctions"
        private const val NOTIFICATION_ID = 735
    }
}
