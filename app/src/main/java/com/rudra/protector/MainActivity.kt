package com.rudra.protector
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.VpnService
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var action: Button
    private lateinit var testResult: TextView
    private val vpnRequest = 4101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32); setBackgroundColor(0xFF071B2B.toInt())
        }
        fun text(value: String, size: Float, color: Int) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        }
        root.addView(text("RUDRA", 34f, 0xFFFFFFFF.toInt()))
        root.addView(text("AD PROTECTOR  •  SECURITY CHECK", 14f, 0xFF61C89A.toInt()))
        status = text("Protection is off", 22f, 0xFFFFFFFF.toInt())
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 34 })
        root.addView(text("DNS protection plus a local app-permission review. This is a risk check, not a malware scanner or guarantee against hacking.", 14f, 0xFFB8C7D2.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 })
        action = Button(this).apply { text = "Start protection"; setOnClickListener { toggle() } }
        root.addView(action, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 20 })
        root.addView(Button(this).apply { text = "Scan installed apps"; setOnClickListener { showAppScan() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 })
        root.addView(Button(this).apply { text = "Security event history"; setOnClickListener { showEvents() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        root.addView(Button(this).apply { text = "Run quick app test"; setOnClickListener { runQuickTest() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        testResult = text("Quick test not run yet", 13f, 0xFFB8C7D2.toInt())
        root.addView(testResult, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 })
        root.addView(text("Banking and UPI apps are not inspected internally. Rudra never reads payment data, PINs, SMS or transaction contents.", 12f, 0xFF91A5B4.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18 })
        root.addView(Button(this).apply { text = "Uninstall Rudra"; setOnClickListener { confirmUninstall() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18 })
        setContentView(root); refresh()
    }

    private fun showAppScan() {
        val reports = AppSecurityAudit.scanInstalledApps(this)
        val flagged = reports.filter { it.level != AppSecurityAudit.Level.LOW }
        val body = buildString {
            append("Checked ").append(reports.size).append(" visible launchable apps.\n")
            append("Apps needing review: ").append(flagged.size).append("\n\n")
            flagged.take(18).forEach { report ->
                append(report.appName).append(" — ").append(report.level.name).append("\n")
                report.reasons.forEach { reason -> append(" • ").append(reason).append("\n") }
                append("\n")
            }
            if (flagged.isEmpty()) append("No high-risk permission combinations were identified in the apps visible to this scan.")
            append("\nPermission screening cannot prove an app is safe or detect all malware.")
        }
        AlertDialog.Builder(this).setTitle("App security review").setMessage(body).setPositiveButton("OK", null).show()
    }

    private fun showEvents() {
        val events = AppSecurityAudit.readEvents(this)
        val body = if (events.isEmpty()) "No app-install or scan events recorded yet." else
            events.joinToString("\n\n") { e -> e.time + "\n" + e.appName + ": " + e.level + "\n" + e.reasons.joinToString("; ") }
        AlertDialog.Builder(this).setTitle("Local security history").setMessage(body).setPositiveButton("OK", null).show()
    }

    private fun runQuickTest() {
        val checks = listOf(
            DomainBlocklist.isBlocked("ads.doubleclick.net") && !DomainBlocklist.isBlocked("example.com"),
            AppSecurityAudit.selfTest()
        )
        val passed = checks.count { it }
        testResult.text = passed.toString() + "/" + checks.size + " local checks passed\n" +
            (if (RudraVpnService.isRunning) "VPN: active" else "VPN: off") +
            "\nDevice-level security testing is still required."
        testResult.setTextColor(if (passed == checks.size) 0xFF61C89A.toInt() else 0xFFFFB36B.toInt())
    }

    private fun confirmUninstall() {
        AlertDialog.Builder(this).setTitle("Uninstall Rudra?")
            .setMessage("Android will ask you to confirm removal. Protection and local event history will stop/be removed.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                stopService(Intent(this, RudraVpnService::class.java))
                startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageName)))
            }.show()
    }

    private fun toggle() {
        if (RudraVpnService.isRunning) { stopService(Intent(this, RudraVpnService::class.java)); refresh(false); return }
        val consent = VpnService.prepare(this)
        if (consent != null) startActivityForResult(consent, vpnRequest) else startProtection()
    }

    @Deprecated("Android callback retained for API 28 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == vpnRequest && resultCode == RESULT_OK) startProtection()
    }

    private fun startProtection() {
        val intent = Intent(this, RudraVpnService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        status.text = "Starting protection…"; action.text = "Stop protection"
    }
    private fun refresh(active: Boolean = RudraVpnService.isRunning) {
        status.text = if (active) "Protection is running" else "Protection is off"
        action.text = if (active) "Stop protection" else "Start protection"
    }
    override fun onResume() { super.onResume(); if (::status.isInitialized) refresh() }
}
