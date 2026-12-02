package com.rudra.protector

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppSecurityAudit {
    enum class Level { LOW, REVIEW, HIGH }
    data class Report(
        val packageName: String,
        val appName: String,
        val level: Level,
        val reasons: List<String>,
        val time: String = now()
    )

    private const val PREFS = "rudra_local_security"
    private const val EVENTS = "events"
    private val flaggedPermissions = mapOf(
        "android.permission.READ_SMS" to "Can read SMS messages",
        "android.permission.RECEIVE_SMS" to "Can receive SMS messages",
        "android.permission.SEND_SMS" to "Can send SMS messages",
        "android.permission.READ_CALL_LOG" to "Can read call history",
        "android.permission.WRITE_CALL_LOG" to "Can change call history",
        "android.permission.READ_CONTACTS" to "Can read contacts",
        "android.permission.RECORD_AUDIO" to "Can record audio",
        "android.permission.CAMERA" to "Can use the camera",
        "android.permission.ACCESS_FINE_LOCATION" to "Can access precise location",
        "android.permission.ACCESS_COARSE_LOCATION" to "Can access approximate location",
        "android.permission.SYSTEM_ALERT_WINDOW" to "Can request display-over-other-apps access",
        "android.permission.REQUEST_INSTALL_PACKAGES" to "Can request installation of other apps",
        "android.permission.READ_PHONE_STATE" to "Can read phone-state information"
    )

    fun scanInstalledApps(context: Context): List<Report> {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val packages = pm.queryIntentActivities(launchIntent, 0)
            .map { it.activityInfo.packageName }.distinct()
        val reports = packages.mapNotNull { inspect(context, it) }.sortedByDescending { it.level.ordinal }
        reports.forEach { saveEvent(context, it) }
        return reports
    }

    fun inspect(context: Context, packageName: String): Report? {
        return try {
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES)
            val appInfo = info.applicationInfo ?: return null
            val appName = pm.getApplicationLabel(appInfo).toString()
            val reasons = mutableListOf<String>()
            val requested = info.requestedPermissions?.toSet().orEmpty()
            flaggedPermissions.forEach { (permission, explanation) ->
                if (permission in requested) reasons.add(explanation)
            }
            val hasAccessibilityService = info.services.orEmpty().any {
                it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE"
            }
            if (hasAccessibilityService) reasons.add("Declares an accessibility service; verify why it needs this access")

            val installer = try {
                if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(packageName).installingPackageName
                else @Suppress("DEPRECATION") pm.getInstallerPackageName(packageName)
            } catch (_: Exception) { null }

            val trustedInstallers = setOf("com.android.vending", "com.google.android.packageinstaller",
                "com.android.packageinstaller", "com.samsung.android.packageinstaller")
            if (installer == null || installer !in trustedInstallers) {
                reasons.add("Install source is not confirmed as a recognized store")
            }
            val severe = requested.any {
                it == "android.permission.SEND_SMS" ||
                it == "android.permission.READ_SMS" ||
                it == "android.permission.SYSTEM_ALERT_WINDOW" ||
                it == "android.permission.REQUEST_INSTALL_PACKAGES"
            } || hasAccessibilityService
            val level = when {
                severe && reasons.size >= 2 -> Level.HIGH
                reasons.isNotEmpty() -> Level.REVIEW
                else -> Level.LOW
            }
            Report(packageName, appName, level, reasons.ifEmpty { listOf("No flagged permissions found in this basic review") })
        } catch (_: Exception) { null }
    }

    fun recordInstall(context: Context, packageName: String) {
        inspect(context, packageName)?.let { saveEvent(context, it) }
    }

    @Synchronized
    private fun saveEvent(context: Context, report: Report) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = try { JSONArray(prefs.getString(EVENTS, "[]")) } catch (_: Exception) { JSONArray() }
        val item = JSONObject().apply {
            put("package", report.packageName); put("name", report.appName)
            put("level", report.level.name); put("time", report.time)
            put("reasons", JSONArray(report.reasons))
        }
        list.put(item)
        val trimmed = JSONArray()
        for (i in maxOf(0, list.length() - 100) until list.length()) trimmed.put(list.getJSONObject(i))
        prefs.edit().putString(EVENTS, trimmed.toString()).apply()
    }

    fun readEvents(context: Context): List<Report> {
        val list = try { JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(EVENTS, "[]")) }
        catch (_: Exception) { JSONArray() }
        return (0 until list.length()).mapNotNull { i ->
            try {
                val o = list.getJSONObject(i)
                val reasons = o.getJSONArray("reasons")
                Report(o.getString("package"), o.getString("name"),
                    Level.valueOf(o.getString("level")),
                    (0 until reasons.length()).map { reasons.getString(it) }, o.getString("time"))
            } catch (_: Exception) { null }
        }.reversed()
    }

    fun selfTest(): Boolean =
        flaggedPermissions.containsKey("android.permission.SEND_SMS") &&
        flaggedPermissions.containsKey("android.permission.SYSTEM_ALERT_WINDOW") &&
        Level.values().contains(Level.HIGH)

    private fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
