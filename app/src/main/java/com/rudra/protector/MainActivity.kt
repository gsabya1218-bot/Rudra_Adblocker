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
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(0xFF071B2B.toInt())
        }
        fun text(value: String, size: Float, color: Int) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        }
        root.addView(text("RUDRA", 34f, 0xFFFFFFFF.toInt()))
        root.addView(text("AD PROTECTOR", 14f, 0xFF61C89A.toInt()))
        status = text("Protection is off", 22f, 0xFFFFFFFF.toInt())
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 42 })
        root.addView(text(
            "Filters configured DNS advertising domains. It does not scan files or guarantee protection from hacking.",
            14f, 0xFFB8C7D2.toInt()
        ), LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
        action = Button(this).apply {
            text = "Start protection"
            setOnClickListener { toggle() }
        }
        root.addView(action, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        val test = Button(this).apply {
            text = "Run quick app test"
            setOnClickListener { runQuickTest() }
        }
        root.addView(test, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        testResult = text("Quick test not run yet", 13f, 0xFFB8C7D2.toInt())
        root.addView(testResult, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        root.addView(text(
            "Stopping protection restores normal routing. Rudra does not change Wi-Fi, mobile-data, APN or system DNS settings.",
            12f, 0xFF91A5B4.toInt()
        ), LinearLayout.LayoutParams(-1, -2).apply { topMargin = 22 })
        val uninstall = Button(this).apply {
            text = "Uninstall Rudra"
            setOnClickListener { confirmUninstall() }
        }
        root.addView(uninstall, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        setContentView(root)
        refresh()
    }

    private fun runQuickTest() {
        val checks = listOf(
            "Blocklist test" to (DomainBlocklist.isBlocked("ads.doubleclick.net") &&
                !DomainBlocklist.isBlocked("example.com")),
            "DNS parser test" to (DnsCodec.readQuestion(dnsTestPacket())?.name == "example.com")
        )
        val passed = checks.count { it.second }
        val vpn = if (RudraVpnService.isRunning) "VPN: active" else "VPN: off (start protection to test the tunnel)"
        testResult.text = passed.toString() + "/" + checks.size +
            " local checks passed\n" + vpn +
            "\nDevice-level network testing is still required."
        testResult.setTextColor(if (passed == checks.size) 0xFF61C89A.toInt() else 0xFFFFB36B.toInt())
    }

    private fun dnsTestPacket(): ByteArray {
        val qname = byteArrayOf(7) + "example".toByteArray() + byteArrayOf(3) +
            "com".toByteArray() + byteArrayOf(0, 1, 0, 1)
        return ByteArray(12) + qname
    }

    private fun confirmUninstall() {
        AlertDialog.Builder(this)
            .setTitle("Uninstall Rudra?")
            .setMessage("Android will ask you to confirm removal of Rudra Ad Protector. Protection will stop when the app is removed.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                stopService(Intent(this, RudraVpnService::class.java))
                val deleteIntent = Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageName))
                startActivity(deleteIntent)
            }
            .show()
    }

    private fun toggle() {
        if (RudraVpnService.isRunning) {
            stopService(Intent(this, RudraVpnService::class.java))
            refresh(false)
            return
        }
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
        status.text = "Starting protection…"
        action.text = "Stop protection"
    }

    private fun refresh(active: Boolean = RudraVpnService.isRunning) {
        status.text = if (active) "Protection is running" else "Protection is off"
        action.text = if (active) "Stop protection" else "Start protection"
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refresh() }
}
