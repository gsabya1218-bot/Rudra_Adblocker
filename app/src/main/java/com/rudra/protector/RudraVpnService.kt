package com.rudra.protector

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.IOException
import java.io.FileOutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class RudraVpnService : VpnService() {
    private var tunnel: ParcelFileDescriptor? = null
    private val active = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, 0)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        if (active.compareAndSet(false, true)) startTunnel()
        return START_NOT_STICKY
    }

    private fun startTunnel() {
        thread(name = "Rudra-DNS-filter") {
            try {
                val fd = Builder()
                    .setSession("Rudra Ad Protector")
                    .setMtu(1500)
                    .addAddress("10.111.0.1", 32)
                    .addDnsServer("10.111.0.2")
                    .addRoute("10.111.0.2", 32)
                    .establish() ?: throw IllegalStateException("VPN permission unavailable")
                tunnel = fd
                isRunning = true
                val input = FileInputStream(fd.fileDescriptor)
                val output = FileOutputStream(fd.fileDescriptor)
                val buffer = ByteArray(32767)
                while (active.get()) {
                    val count = input.read(buffer)
                    if (count <= 0) continue
                    val packet = Ipv4Udp.parse(buffer, count) ?: continue
                    if (packet.destinationPort != 53 ||
                        !packet.destinationIp.contentEquals(byteArrayOf(10, 111, 0, 2))) continue
                    if (packet.payload.size > 1400) {
                        throw IOException("Oversized DNS query; disabling Rudra to restore normal connectivity")
                    }
                    val question = DnsCodec.readQuestion(packet.payload) ?: continue
                    val allowlist = getSharedPreferences("rudra_preferences", MODE_PRIVATE)
                        .getStringSet("dns_allowlist", emptySet())?.toSet() ?: emptySet()
                    val answer = if (DomainBlocklist.isBlocked(question.name, allowlist)) {
                        DnsCodec.nxdomain(packet.payload, question)
                    } else {
                        resolveDns(packet.payload) ?: throw IOException("DNS upstream unavailable; disabling Rudra to restore normal connectivity")
                    }
                    if (answer.size > 1400) {
                        throw IOException("Oversized DNS response; disabling Rudra to restore normal connectivity")
                    }
                    output.write(Ipv4Udp.response(packet, answer))
                }
            } catch (_: Exception) {
                // Fail open: closing the VPN interface restores the phone's normal routing.
            } finally {
                isRunning = false
                active.set(false)
                try { tunnel?.close() } catch (_: Exception) {}
                tunnel = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun resolveDns(query: ByteArray): ByteArray? {
        val request = Request.Builder()
            .url("https://cloudflare-dns.com/dns-query")
            .header("Accept", "application/dns-message")
            .post(query.toRequestBody("application/dns-message".toMediaType()))
            .build()
        return try {
            dohClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null
                else response.body?.bytes()?.takeIf { it.size <= 8192 }
            }
        } catch (_: Exception) { null }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Rudra protection", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
            else @Suppress("DEPRECATION") Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Rudra protection is active")
            .setContentText("Filtering configured DNS ad domains")
            .setOngoing(true).build()
    }

    override fun onRevoke() {
        active.set(false)
        try { tunnel?.close() } catch (_: Exception) {}
        isRunning = false
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        active.set(false)
        try { tunnel?.close() } catch (_: Exception) {}
        isRunning = false
        super.onDestroy()
    }

    companion object {
        @Volatile var isRunning = false
            private set
        private const val CHANNEL_ID = "rudra_protection"
        private const val NOTIFICATION_ID = 9001
        private val dohClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    return if (hostname == "cloudflare-dns.com") {
                        listOf(InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1)))
                    } else {
                        okhttp3.Dns.SYSTEM.lookup(hostname)
                    }
                }
            })
            .build()
    }
}
