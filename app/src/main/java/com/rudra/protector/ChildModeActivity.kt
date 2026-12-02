package com.rudra.protector

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class ChildModeActivity : Activity() {
    private var managedSession = false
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
        if (ManagedModeController.isDeviceOwner(this)) {
            managedSession = ManagedModeController.startLockTask(this, selected)
            if (managedSession && ScreenTimeController.hasUsageAccess(this) && ScreenTimeController.limits(this, selected).isNotEmpty()) {
                val monitor = Intent(this, ScreenTimeMonitorService::class.java)
                    .putExtra(ScreenTimeMonitorService.EXTRA_PROFILE_ID, selected.id)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(monitor) else startService(monitor)
            }
        }
        val root = LinearLayout(this).apply {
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
            text = when {
                !ManagedModeController.isDeviceOwner(this@ChildModeActivity) -> "Choose one of your approved activities. This phone is not enrolled for device-wide restrictions."
                !managedSession -> "Managed mode could not start. Ask a parent to check device enrollment."
                ScreenTimeController.limits(this@ChildModeActivity, selected).isNotEmpty() && !ScreenTimeController.hasUsageAccess(this@ChildModeActivity) -> "Managed session active, but screen-time monitoring needs Usage Access. Ask a parent to enable it."
                else -> "Managed child session is active. Parent PIN is required to exit."
            }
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
                        setOnClickListener {
                            if (ScreenTimeController.hasUsageAccess(this@ChildModeActivity) && ManagedModeController.isDeviceOwner(this@ChildModeActivity)) {
                                val limit = ScreenTimeController.dailyLimit(this@ChildModeActivity, selected.id, packageName)
                                val used = ScreenTimeController.usageMinutesToday(this@ChildModeActivity, packageName)
                                if (limit != null && used >= limit) {
                                    AlertDialog.Builder(this@ChildModeActivity).setMessage("The daily time limit for $label has been reached. Ask a parent to review it.")
                                        .setPositiveButton("OK", null).show()
                                } else launchApproved(launch, label)
                            } else launchApproved(launch, label)
                        }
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


    private fun launchApproved(intent: Intent, label: String) {
        if (!ManagedModeController.launchApprovedApp(this, intent)) {
            AlertDialog.Builder(this).setTitle("App could not be opened")
                .setMessage("$label is no longer available or is not permitted by the managed-device policy. Ask a parent to review the approved-app list.")
                .setPositiveButton("OK", null).show()
        }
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
            .setNeutralButton("Recovery code") { _, _ -> recoverParentAccess() }
            .setPositiveButton("Unlock") { _, _ ->
                val entered = pinField.text.toString().toCharArray()
                if (ChildProfileStore.verifyParentPin(this, entered)) {
                    leaveChildMode()
                } else {
                    AlertDialog.Builder(this).setMessage("That PIN was not correct.")
                        .setPositiveButton("Try again") { _, _ -> requestParentExit() }.show()
                }
            }.show()
    }


    private fun recoverParentAccess() {
        val code = android.widget.EditText(this).apply {
            hint = "12-digit recovery code"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        val first = android.widget.EditText(this).apply {
            hint = "New parent PIN"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val second = android.widget.EditText(this).apply {
            hint = "Confirm new PIN"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 8, 32, 0)
            addView(code)
            addView(first)
            addView(second)
        }
        AlertDialog.Builder(this).setTitle("Recover parent access")
            .setMessage("Use the saved recovery code to reset the parent PIN.")
            .setView(layout).setNegativeButton("Cancel", null)
            .setPositiveButton("Reset and exit") { _, _ ->
                val pin = first.text.toString()
                if (pin.length < 6 || pin != second.text.toString() || pin.any { !it.isDigit() }) {
                    AlertDialog.Builder(this).setMessage("The new PINs must match and contain at least 6 digits.")
                        .setPositiveButton("OK", null).show()
                } else {
                    val nextCode = ChildProfileStore.resetParentPinWithRecovery(
                        this, code.text.toString().toCharArray(), pin.toCharArray()
                    )
                    if (nextCode == null) {
                        AlertDialog.Builder(this).setMessage("The recovery code was not accepted.")
                            .setPositiveButton("OK", null).show()
                    } else {
                        AlertDialog.Builder(this).setTitle("New recovery code")
                            .setMessage("Save this new code; the previous code no longer works:\n\n$nextCode")
                            .setPositiveButton("Saved — exit") { _, _ -> leaveChildMode() }.show()
                    }
                }
            }.show()
    }

    private fun leaveChildMode() {
        stopService(Intent(this, ScreenTimeMonitorService::class.java))
        profile()?.let { ScreenTimeController.clearProfile(this, it) }
        ManagedModeController.exitToParent(this)
        finish()
    }

    @Deprecated("Back is intercepted to request parent authentication")
    override fun onBackPressed() {
        requestParentExit()
    }

    companion object {
        const val EXTRA_PROFILE_ID = "child_profile_id"
    }
}
