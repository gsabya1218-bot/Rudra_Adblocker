package com.rudra.protector

import android.app.Activity
import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

object ManagedModeController {
    fun isDeviceOwner(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return dpm.isDeviceOwnerApp(context.packageName)
    }

    private fun admin(context: Context) =
        ComponentName(context, RudraDeviceAdminReceiver::class.java)

    fun configure(context: Context, profile: ChildProfile): Boolean {
        if (!isDeviceOwner(context)) return false
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val allowed = (profile.approvedPackages + context.packageName).filter { pkg ->
            try {
                context.packageManager.getApplicationInfo(pkg, 0)
                true
            } catch (_: Exception) { false }
        }.distinct().toTypedArray()
        return try {
            dpm.setLockTaskPackages(admin(context), allowed)
            dpm.setLockTaskFeatures(admin(context), DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun startLockTask(activity: Activity, profile: ChildProfile): Boolean {
        if (!isDeviceOwner(activity) || !configure(activity, profile)) return false
        return try {
            activity.startLockTask()
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun launchApprovedApp(activity: Activity, intent: Intent): Boolean {
        return try {
            if (isDeviceOwner(activity)) {
                val options = ActivityOptions.makeBasic()
                options.setLockTaskEnabled(true)
                activity.startActivity(intent, options.toBundle())
            } else {
                activity.startActivity(intent)
            }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: android.content.ActivityNotFoundException) {
            false
        }
    }

    fun exitToParent(activity: Activity): Boolean {
        if (!isDeviceOwner(activity)) return false
        val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return try {
            // Restrict lock-task eligibility to Rudra before leaving the child session.
            dpm.setLockTaskPackages(admin(activity), arrayOf(activity.packageName))
            activity.stopLockTask()
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun clearSuspendedPackages(context: Context, packages: Set<String>) {
        if (!isDeviceOwner(context) || packages.isEmpty()) return
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        try { dpm.setPackagesSuspended(admin(context), packages.toTypedArray(), false) }
        catch (_: Exception) { }
    }
}
