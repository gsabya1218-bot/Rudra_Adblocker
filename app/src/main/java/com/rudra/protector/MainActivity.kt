package com.rudra.protector
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.VpnService
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var action: Button
    private lateinit var testResult: TextView
    private val vpnRequest = 4101
    private val prefs by lazy { getSharedPreferences("rudra_preferences", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28); setBackgroundColor(0xFF071B2B.toInt())
        }
        fun text(value: String, size: Float, color: Int) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        }
        root.addView(text("RUDRA", 34f, 0xFFFFFFFF.toInt()))
        root.addView(text("PRIVATE DNS FILTER", 14f, 0xFF61C89A.toInt()))
        root.addView(text("A lighter, user-controlled way to filter known ad and tracking domains.", 15f, 0xFFB8C7D2.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        status = text("Protection is off", 22f, 0xFFFFFFFF.toInt())
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 26 })
        root.addView(text("Rudra filters a small local list of DNS domains. It does not inspect page content, scan files, or guarantee that every ad is blocked.", 13f, 0xFFB8C7D2.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        action = Button(this).apply { text = "Start protection"; setOnClickListener { toggle() } }
        root.addView(action, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18 })
        root.addView(Button(this).apply { text = "Manage allowed domains"; setOnClickListener { manageAllowlist() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        root.addView(Button(this).apply { text = "How it works & privacy"; setOnClickListener { showPrivacyDetails() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        root.addView(Button(this).apply { text = "Scan visible apps"; setOnClickListener { showAppScan() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        root.addView(Button(this).apply { text = "Security event history"; setOnClickListener { showEvents() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        root.addView(Button(this).apply { text = "Run quick app test"; setOnClickListener { runQuickTest() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        testResult = text("Quick test not run yet", 13f, 0xFFB8C7D2.toInt())
        root.addView(testResult, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 })
        root.addView(text("Game tip: if a game reward, login, or feature stops working, pause Rudra before using that feature. Some games rely on ad networks for rewarded content.", 12f, 0xFF91A5B4.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
        root.addView(text("The app review is a basic permission check—not antivirus or a malware detector. It does not inspect banking or UPI activity.", 12f, 0xFF91A5B4.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 })
        root.addView(Button(this).apply { text = "Uninstall Rudra"; setOnClickListener { confirmUninstall() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 })
        setContentView(root); refresh()
    }

    private fun manageAllowlist() {
        val domains = prefs.getStringSet("dns_allowlist", emptySet())?.toMutableSet() ?: mutableSetOf()
        val choices = mutableListOf("Add a domain…")
        choices.addAll(domains.sorted().map { "Remove: $it" })
        AlertDialog.Builder(this).setTitle("Allowed domains")
            .setItems(choices.toTypedArray()) { _, which ->
                if (which == 0) promptAddDomain()
                else {
                    val domain = domains.sorted()[which - 1]
                    val updated = prefs.getStringSet("dns_allowlist", emptySet())?.toMutableSet() ?: mutableSetOf()
                    updated.remove(domain)
                    prefs.edit().putStringSet("dns_allowlist", updated).apply()
                    manageAllowlist()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun promptAddDomain() {
        val field = EditText(this).apply {
            hint = "example.com"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            singleLine = true
        }
        AlertDialog.Builder(this).setTitle("Allow a domain")
            .setMessage("The domain and its subdomains will bypass Rudra's blocklist. Use only a domain you trust.")
            .setView(field)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val domain = DomainBlocklist.normalize(field.text.toString())
                        if (!DomainBlocklist.isValidCustomDomain(domain)) {
                            field.error = "Enter a valid domain, such as game.example.com"
                            return@setOnClickListener
                        }
                        val updated = prefs.getStringSet("dns_allowlist", emptySet())?.toMutableSet() ?: mutableSetOf()
                        updated.add(domain)
                        prefs.edit().putStringSet("dns_allowlist", updated).apply()
                        dialog.dismiss()
                        manageAllowlist()
                    }
                }
                dialog.show()
            }
    }

    private fun showPrivacyDetails() {
        AlertDialog.Builder(this).setTitle("How Rudra handles DNS")
            .setMessage("Rudra creates a local Android VPN interface to receive DNS requests. Requests for domains not on its local blocklist are forwarded to Cloudflare DNS over HTTPS (1.1.1.1). Rudra does not operate a remote VPN server and does not route your general web traffic through Rudra.\n\nRudra's app-install and permission-review history and your custom allowed-domain list are stored locally on this phone. Rudra does not send that history or list to a Rudra server. Cloudflare processes DNS requests under its own privacy policy.\n\nFiltering is limited: some ads use encrypted or hard-coded connections, and some games use ad services for rewards. If a game feature breaks, stop protection and retry.")
            .setPositiveButton("Close", null).show()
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
            append("\nThis is permission screening only. It cannot prove an app is safe or detect all malware.")
        }
        AlertDialog.Builder(this).setTitle("Visible app permission review").setMessage(body).setPositiveButton("OK", null).show()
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
            !DomainBlocklist.isBlocked("ads.doubleclick.net", setOf("doubleclick.net")),
            DomainBlocklist.isValidCustomDomain("game.example.com"),
            AppSecurityAudit.selfTest()
        )
        val passed = checks.count { it }
        testResult.text = passed.toString() + "/" + checks.size + " local checks passed\n" +
            (if (RudraVpnService.isRunning) "VPN: active" else "VPN: off") +
            "\nThis does not replace real-device testing."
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
        if (prefs.getBoolean("dns_disclosure_accepted", false)) {
            requestVpnPermission()
        } else {
            AlertDialog.Builder(this).setTitle("Before you turn on Rudra")
                .setMessage("Rudra uses Android's local VPN permission only to filter DNS requests. Allowed DNS requests are sent to Cloudflare DNS over HTTPS (1.1.1.1), where Cloudflare processes them under its privacy policy. Rudra does not route general internet traffic through a Rudra server. Some game ads or reward features may stop working. You can stop protection at any time.")
                .setNegativeButton("Not now", null)
                .setPositiveButton("I understand — continue") { _, _ ->
                    prefs.edit().putBoolean("dns_disclosure_accepted", true).apply()
                    requestVpnPermission()
                }.show()
        }
    }

    private fun requestVpnPermission() {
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
