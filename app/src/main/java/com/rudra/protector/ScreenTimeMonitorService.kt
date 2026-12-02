package com.rudra.protector

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder

class ScreenTimeMonitorService : Service() {
    private lateinit var worker: HandlerThread
    private lateinit var workerHandler: Handler
    private var profileId: String? = null
    private val monitor = object : Runnable {
        override fun run() {
            val id = profileId ?: return
            val profile = ChildProfileStore.profiles(this@ScreenTimeMonitorService)
                .firstOrNull { it.id == id }
            if (profile == null) {
                stopSelf()
                return
            }
            if (ManagedModeController.isDeviceOwner(this@ScreenTimeMonitorService) &&
                ScreenTimeController.hasUsageAccess(this@ScreenTimeMonitorService)) {
                ScreenTimeController.enforce(this@ScreenTimeMonitorService, profile)
            }
            workerHandler.postDelayed(this, CHECK_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        worker = HandlerThread("RudraScreenTimeMonitor")
        worker.start()
        workerHandler = Handler(worker.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        profileId = intent?.getStringExtra(EXTRA_PROFILE_ID)
            ?: prefs.getString(ACTIVE_PROFILE_ID, null)
        val id = profileId
        if (id == null || !ManagedModeController.isDeviceOwner(this) ||
            !ScreenTimeController.hasUsageAccess(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        prefs.edit().putString(ACTIVE_PROFILE_ID, id).apply()
        startForeground(NOTIFICATION_ID, notification())
        workerHandler.removeCallbacks(monitor)
        workerHandler.post(monitor)
        return START_STICKY
    }

    override fun onDestroy() {
        if (::workerHandler.isInitialized) workerHandler.removeCallbacksAndMessages(null)
        if (::worker.isInitialized) worker.quitSafely()
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove(ACTIVE_PROFILE_ID).apply()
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
        private const val PREFS = "rudra_screen_time_service"
        private const val ACTIVE_PROFILE_ID = "active_profile_id"
        private const val CHANNEL_ID = "rudra_child_screen_time"
        private const val NOTIFICATION_ID = 4107
        private const val CHECK_INTERVAL_MS = 30_000L
    }
}
