package com.rudra.protector

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class ScreenTimeMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var profileId: String? = null
    private val monitor = object : Runnable {
        override fun run() {
            val id = profileId ?: return
            val profile = ChildProfileStore.profiles(this@ScreenTimeMonitorService)
                .firstOrNull { it.id == id }
            if (profile != null && ManagedModeController.isDeviceOwner(this@ScreenTimeMonitorService) &&
                ScreenTimeController.hasUsageAccess(this@ScreenTimeMonitorService)) {
                ScreenTimeController.enforce(this@ScreenTimeMonitorService, profile)
            }
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        profileId = intent?.getStringExtra(EXTRA_PROFILE_ID)
        val id = profileId
        if (id == null || !ManagedModeController.isDeviceOwner(this) || !ScreenTimeController.hasUsageAccess(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, notification())
        handler.removeCallbacks(monitor)
        handler.post(monitor)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, "Child screen-time monitoring", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shows when parent-configured child screen-time controls are active." })
        }
    }

    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Rudra child controls active")
            .setContentText("Checking parent-set daily app limits on this managed device.")
            .setOngoing(true)
            .build()
    }

    companion object {
        const val EXTRA_PROFILE_ID = "screen_time_profile_id"
        private const val CHANNEL_ID = "rudra_child_screen_time"
        private const val NOTIFICATION_ID = 4107
    }
}
