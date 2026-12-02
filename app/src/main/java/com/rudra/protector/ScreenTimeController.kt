package com.rudra.protector

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.util.Calendar

object ScreenTimeController {
    private const val PREFS = "rudra_screen_time"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(profileId: String, packageName: String) = "limit:$profileId:$packageName"
    private fun suspendedKey(profileId: String) = "suspended:$profileId"

    fun setDailyLimit(context: Context, profileId: String, packageName: String, minutes: Int?) {
        val editor = prefs(context).edit()
        if (minutes == null || minutes <= 0) editor.remove(key(profileId, packageName))
        else editor.putInt(key(profileId, packageName), minutes.coerceIn(1, 720))
        editor.apply()
    }

    fun dailyLimit(context: Context, profileId: String, packageName: String): Int? {
        val value = prefs(context).getInt(key(profileId, packageName), 0)
        return value.takeIf { it > 0 }
    }

    fun limits(context: Context, profile: ChildProfile): Map<String, Int> =
        profile.approvedPackages.mapNotNull { pkg ->
            dailyLimit(context, profile.id, pkg)?.let { pkg to it }
        }.toMap()

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(context: Context) {
        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun usageTodayMillis(context: Context, packageName: String): Long {
        if (!hasUsageAccess(context)) return 0L
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        return try {
            val stats = manager.queryAndAggregateUsageStats(calendar.timeInMillis, System.currentTimeMillis())
            stats[packageName]?.totalTimeInForeground ?: 0L
        } catch (_: Exception) { 0L }
    }

    fun hasReachedLimit(usedMillis: Long, limitMinutes: Int): Boolean =
        limitMinutes > 0 && usedMillis >= limitMinutes.toLong() * 60_000L

    fun enforce(context: Context, profile: ChildProfile): List<String> {
        if (!ManagedModeController.isDeviceOwner(context) || !hasUsageAccess(context)) return emptyList()
        val limits = limits(context, profile)
        val exceeded = limits.filter { (pkg, minutes) ->
            hasReachedLimit(usageTodayMillis(context, pkg), minutes)
        }.keys
        val p = prefs(context)
        val previous = p.getStringSet(suspendedKey(profile.id), emptySet())?.toMutableSet() ?: mutableSetOf()
        val toSuspend = exceeded - previous
        val toRestore = previous - exceeded
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = android.content.ComponentName(context, RudraDeviceAdminReceiver::class.java)
        try {
            if (toSuspend.isNotEmpty()) {
                val failed = dpm.setPackagesSuspended(admin, toSuspend.toTypedArray(), true).toSet()
                previous.addAll(toSuspend - failed)
            }
            if (toRestore.isNotEmpty()) {
                dpm.setPackagesSuspended(admin, toRestore.toTypedArray(), false)
                previous.removeAll(toRestore)
            }
            p.edit().putStringSet(suspendedKey(profile.id), previous).apply()
        } catch (_: Exception) { }
        return exceeded.toList()
    }

    fun clearProfile(context: Context, profile: ChildProfile) {
        val previous = prefs(context).getStringSet(suspendedKey(profile.id), emptySet())?.toSet() ?: emptySet()
        ManagedModeController.clearSuspendedPackages(context, previous)
        val editor = prefs(context).edit().remove(suspendedKey(profile.id))
        profile.approvedPackages.forEach { editor.remove(key(profile.id, it)) }
        editor.apply()
    }

    fun usageMinutesToday(context: Context, packageName: String): Int =
        (usageTodayMillis(context, packageName) / 60_000L).toInt()
}
