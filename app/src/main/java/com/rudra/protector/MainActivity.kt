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
        root.addView(Button(this).apply { text = "Parent & Child Mode"; setOnClickListener { openFamilyControls() } },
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


    private fun openFamilyControls() {
        if (!ChildProfileStore.hasParentPin(this)) {
            showSetParentPin()
            return
        }
        val field = EditText(this).apply {
            hint = "Parent PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this).setTitle("Parent verification")
            .setMessage("Enter your PIN to manage child profiles and approved apps.")
            .setView(field).setNegativeButton("Cancel", null)
            .setNeutralButton("Forgot PIN?") { _, _ -> recoverParentPin() }
            .setPositiveButton("Continue") { _, _ ->
                if (ChildProfileStore.verifyParentPin(this, field.text.toString().toCharArray())) {
                    showFamilyManager()
                } else {
                    AlertDialog.Builder(this).setMessage("Incorrect PIN.")
                        .setPositiveButton("OK", null).show()
                }
            }.show()
    }

    private fun showSetParentPin() {
        val first = EditText(this).apply {
            hint = "Create a 6-digit PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val second = EditText(this).apply {
            hint = "Confirm PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 8, 32, 0)
            addView(first)
            addView(second)
        }
        AlertDialog.Builder(this).setTitle("Create parent PIN")
            .setMessage("Use at least 6 digits. You will receive a one-time recovery code; save it safely.")
            .setView(layout).setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val a = first.text.toString()
                val b = second.text.toString()
                if (a.length < 6 || a != b || a.any { !it.isDigit() }) {
                    AlertDialog.Builder(this).setMessage("PINs must match and contain at least 6 digits.")
                        .setPositiveButton("OK", null).show()
                } else {
                    val recovery = ChildProfileStore.setParentPinAndCreateRecovery(this, a.toCharArray())
                    if (recovery == null) {
                        AlertDialog.Builder(this).setMessage("Could not save the parent PIN. Please try again.")
                            .setPositiveButton("OK", null).show()
                    } else {
                        AlertDialog.Builder(this).setTitle("Save your recovery code")
                            .setMessage("Write this 12-digit code down. It is shown only once and can reset the parent PIN:\n\n$recovery")
                            .setPositiveButton("I saved it") { _, _ -> showFamilyManager() }.show()
                    }
                }
            }.show()
    }

    private fun recoverParentPin() {
        val code = EditText(this).apply {
            hint = "12-digit recovery code"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val first = EditText(this).apply {
            hint = "New parent PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val second = EditText(this).apply {
            hint = "Confirm new PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 8, 32, 0)
            addView(code)
            addView(first)
            addView(second)
        }
        AlertDialog.Builder(this).setTitle("Recover parent access")
            .setMessage("Enter your saved recovery code and choose a new PIN.")
            .setView(layout).setNegativeButton("Cancel", null)
            .setPositiveButton("Reset PIN") { _, _ ->
                val newPin = first.text.toString()
                if (newPin.length < 6 || newPin != second.text.toString() || newPin.any { !it.isDigit() }) {
                    AlertDialog.Builder(this).setMessage("The new PINs must match and contain at least 6 digits.")
                        .setPositiveButton("OK", null).show()
                } else {
                    val nextCode = ChildProfileStore.resetParentPinWithRecovery(
                        this, code.text.toString().toCharArray(), newPin.toCharArray()
                    )
                    if (nextCode == null) {
                        AlertDialog.Builder(this).setMessage("The recovery code was not accepted.")
                            .setPositiveButton("OK", null).show()
                    } else {
                        AlertDialog.Builder(this).setTitle("New recovery code")
                            .setMessage("Your PIN was reset. Save this new code; the old code no longer works:\n\n$nextCode")
                            .setPositiveButton("Continue") { _, _ -> showFamilyManager() }.show()
                    }
                }
            }.show()
    }

    private fun showFamilyManager() {
        val profiles = ChildProfileStore.profiles(this)
        val options = mutableListOf("Add a child profile")
        profiles.forEach {
            options.add("Choose approved apps — ${it.name}")
            options.add("Set daily screen-time limits — ${it.name}")
            options.add("Start Child Mode — ${it.name}")
            options.add("Delete profile — ${it.name}")
        }
        AlertDialog.Builder(this).setTitle("Family controls")
            .setMessage(if (ManagedModeController.isDeviceOwner(this))
                "Managed device: Android lock-task restrictions are available."
            else "Standard mode: the child launcher is not a device-wide lock. Full restrictions require Rudra to be enrolled as Device Owner during device provisioning. This usually requires a clean setup or factory reset, and removing Device Owner management may require another factory reset.")
            .setItems(options.toTypedArray()) { _, which ->
                if (which == 0) createChildProfile()
                else {
                    val index = (which - 1) / 4
                    val action = (which - 1) % 4
                    val selected = profiles.getOrNull(index) ?: return@setItems
                    when (action) {
                        0 -> chooseApprovedApps(selected)
                        1 -> manageScreenTime(selected)
                        2 -> {
                            if (ManagedModeController.isDeviceOwner(this) &&
                                ScreenTimeController.limits(this, selected).isNotEmpty() &&
                                !ScreenTimeController.hasUsageAccess(this)) {
                                AlertDialog.Builder(this).setTitle("Screen-time monitoring needs access")
                                    .setMessage("Enable Usage Access for Rudra before starting this managed child session.")
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Open settings") { _, _ -> ScreenTimeController.openUsageAccessSettings(this) }
                                    .show()
                            } else {
                                startActivity(Intent(this, ChildModeActivity::class.java)
                                    .putExtra(ChildModeActivity.EXTRA_PROFILE_ID, selected.id))
                            }
                        }
                        3 -> AlertDialog.Builder(this).setTitle("Delete ${selected.name}?")
                            .setMessage("This removes the child's local profile and restores apps suspended by its screen-time policy.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete") { _, _ ->
                                ScreenTimeController.clearProfile(this, selected)
                                ChildProfileStore.delete(this, selected.id)
                                showFamilyManager()
                            }.show()
                    }
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun manageScreenTime(profile: ChildProfile) {
        if (!ScreenTimeController.hasUsageAccess(this)) {
            AlertDialog.Builder(this).setTitle("Allow usage access")
                .setMessage("Android Usage Access lets Rudra read daily foreground-use totals on this device. The data stays on this phone. Enable Rudra in the Usage Access settings, then return here.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open settings") { _, _ -> ScreenTimeController.openUsageAccessSettings(this) }
                .show()
            return
        }
        val packages = profile.approvedPackages.sorted()
        if (packages.isEmpty()) {
            AlertDialog.Builder(this).setMessage("Add approved apps first, then set a daily limit for each app.")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = packages.map { pkg ->
            val label = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }
            catch (_: Exception) { pkg }
            val used = ScreenTimeController.usageMinutesToday(this, pkg)
            val limit = ScreenTimeController.dailyLimit(this, profile.id, pkg)
            "$label — used $used min" + (limit?.let { " / limit $it min" } ?: " / no limit")
        }
        AlertDialog.Builder(this).setTitle("Daily limits: ${profile.name}")
            .setItems(labels.toTypedArray()) { _, which ->
                val pkg = packages[which]
                val current = ScreenTimeController.dailyLimit(this, profile.id, pkg)
                val field = EditText(this).apply {
                    hint = "Minutes per day (0 = no limit)"
                    inputType = InputType.TYPE_CLASS_NUMBER
                    setText(current?.toString() ?: "0")
                }
                AlertDialog.Builder(this).setTitle("Set daily limit")
                    .setMessage("Limits are enforced by Android only when Rudra is enrolled as Device Owner. Otherwise, this screen provides usage reporting only.")
                    .setView(field).setNegativeButton("Cancel", null)
                    .setPositiveButton("Save") { _, _ ->
                        val minutes = field.text.toString().toIntOrNull()
                        if (minutes == null || minutes !in 0..720) {
                            AlertDialog.Builder(this).setMessage("Enter a number from 0 to 720.")
                                .setPositiveButton("OK", null).show()
                        } else {
                            ScreenTimeController.setDailyLimit(this, profile.id, pkg, minutes.takeIf { it > 0 })
                            manageScreenTime(profile)
                        }
                    }.show()
            }
            .setNegativeButton("Close", null).show()
    }

    private fun createChildProfile() {
        val field = EditText(this).apply {
            hint = "Child's first name or nickname"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle("Add child profile")
            .setMessage("This profile is designed for children aged 3–5. Avoid entering a full legal name.")
            .setView(field).setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                val name = field.text.toString().trim()
                if (name.isBlank() || name.length > 24) {
                    AlertDialog.Builder(this).setMessage("Enter a nickname up to 24 characters.")
                        .setPositiveButton("OK", null).show()
                } else {
                    ChildProfileStore.create(this, name)
                    showFamilyManager()
                }
            }.show()
    }

    private fun chooseApprovedApps(profile: ChildProfile) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { it.activityInfo.packageName }
            .filter { it != packageName && it != "${packageName}.debug" }
            .distinct().sortedBy { packageName ->
                try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString().lowercase() }
                catch (_: Exception) { packageName }
            }
        val labels = apps.map { packageName ->
            try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString() }
            catch (_: Exception) { packageName }
        }
        val checked = BooleanArray(apps.size) { apps[it] in profile.approvedPackages }
        AlertDialog.Builder(this).setTitle("Approved apps for ${profile.name}")
            .setMessage("Select only apps you are comfortable letting a 3–5-year-old open. App approval does not make an app's content child-safe.")
            .setMultiChoiceItems(labels.toTypedArray(), checked) { _, which, isChecked -> checked[which] = isChecked }
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                ChildProfileStore.updateApprovedApps(this, profile.id,
                    apps.indices.filter { checked[it] }.map { apps[it] }.toSet())
                showFamilyManager()
            }.show()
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
            setSingleLine(true)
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
