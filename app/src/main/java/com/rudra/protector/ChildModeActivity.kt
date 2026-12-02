package com.rudra.protector

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle\nimport android.os.Build
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class ChildModeActivity : Activity() {
    private fun profile() = ChildProfileStore.profiles(this)
        .firstOrNull { it.id == intent.getStringExtra(EXTRA_PROFILE_ID) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        val selected = profile()
        if (selected == null) {
            finish()
            return
        }
        if (ManagedModeController.isDeviceOwner(this)) {\n            ManagedModeController.startLockTask(this, selected)\n            val monitor = Intent(this, ScreenTimeMonitorService::class.java)\n                .putExtra(ScreenTimeMonitorService.EXTRA_PROFILE_ID, selected.id)\n            if (Build.VERSION.SDK_INT >= 26) startForegroundService(monitor) else startService(monitor)\n        }\n        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(0xFFFFF5E8.toInt())
        }
        root.addView(TextView(this).apply {
            text = "Hello, ${selected.name}!"
            textSize = 30f
            setTextColor(0xFF25344A.toInt())
            gravity = android.view.Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = if (ManagedModeController.isDeviceOwner(this@ChildModeActivity)) "Managed child session is active. Parent PIN is required to exit." else "Choose one of your approved activities. This phone is not enrolled for device-wide restrictions."
            textSize = 17f
            setTextColor(0xFF43536A.toInt())
            gravity = android.view.Gravity.CENTER
            setPadding(0, 18, 0, 22)
        })
        val approved = selected.approvedPackages.sorted()
        if (approved.isEmpty()) {
            root.addView(TextView(this).apply {
                text = "Your parent is setting up your activities. Please ask them to add an app."
                textSize = 17f
                setTextColor(0xFF43536A.toInt())
                gravity = android.view.Gravity.CENTER
            })
        } else {
            approved.forEach { packageName ->
                val launch = packageManager.getLaunchIntentForPackage(packageName)
                if (launch != null) {
                    val label = try {
                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
                    } catch (_: Exception) { packageName }
                    root.addView(Button(this).apply {
                        text = label
                        textSize = 19f
                        isAllCaps = false
                        setOnClickListener {\n                            if (ScreenTimeController.hasUsageAccess(this@ChildModeActivity) && ManagedModeController.isDeviceOwner(this@ChildModeActivity)) {\n                                val limit = ScreenTimeController.dailyLimit(this@ChildModeActivity, selected.id, packageName)\n                                val used = ScreenTimeController.usageMinutesToday(this@ChildModeActivity, packageName)\n                                if (limit != null && used >= limit) {\n                                    AlertDialog.Builder(this@ChildModeActivity).setMessage("The daily time limit for $label has been reached. Ask a parent to review it.")\n                                        .setPositiveButton("OK", null).show()\n                                } else ManagedModeController.launchApprovedApp(this@ChildModeActivity, launch)\n                            } else ManagedModeController.launchApprovedApp(this@ChildModeActivity, launch)\n                        }
                    }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 })
                }
            }
        }
        root.addView(Button(this).apply {
            text = "Parent exit"
            setOnClickListener { requestParentExit() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 26 })
        setContentView(root)
    }

    private fun requestParentExit() {
        val pinField = android.widget.EditText(this).apply {
            hint = "Parent PIN"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Parent access")
            .setMessage("Enter the parent's PIN to leave Child Mode.")
            .setView(pinField)
            .setNegativeButton("Stay here", null)
            .setPositiveButton("Unlock") { _, _ ->
                val entered = pinField.text.toString().toCharArray()
                if (ChildProfileStore.verifyParentPin(this, entered)) {
                    stopService(Intent(this, ScreenTimeMonitorService::class.java))\n                    ScreenTimeController.clearProfile(this, profile()?.id ?: "")\n                    ManagedModeController.exitToParent(this)\n                    finish()
                } else {
                    AlertDialog.Builder(this).setMessage("That PIN was not correct.")
                        .setPositiveButton("Try again") { _, _ -> requestParentExit() }.show()
                }
            }.show()
    }

    @Deprecated("Back is intercepted to request parent authentication")
    override fun onBackPressed() {
        requestParentExit()
    }

    companion object {
        const val EXTRA_PROFILE_ID = "child_profile_id"
    }
}
