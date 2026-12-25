package com.safetyshield.blocker.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.safetyshield.blocker.MainActivity
import com.safetyshield.blocker.R
import com.safetyshield.blocker.SafetyShieldApp
import com.safetyshield.blocker.data.AppConfig
import com.safetyshield.blocker.data.BlockReason
import com.safetyshield.blocker.dns.AdGuardDnsForwarder
import com.safetyshield.blocker.dns.DnsPacketParser
import com.safetyshield.blocker.filter.DomainFilterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * On-device local VpnService that intercepts ONLY DNS traffic (no third-party VPN server).
 * - Evaluates every domain against local adult, unofficial/phishing, custom, and allowlist rules.
 * - Forwards allowed queries to `dns.adguard.com` (DoT port 853) to block ads & trackers system-wide.
 */
class ShieldVpnService : VpnService() {

    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var serviceScope: CoroutineScope? = null
    private var readerJob: Job? = null
    private var settingsJob: Job? = null
    private val workerPool = Executors.newFixedThreadPool(8)
    private val writeLock = Any()

    private lateinit var filterEngine: DomainFilterEngine
    private lateinit var dnsForwarder: AdGuardDnsForwarder

    override fun onCreate() {
        super.onCreate()
        val app = application as SafetyShieldApp
        app.preferences.ensureStartupAdGuardDefaults()
        filterEngine = DomainFilterEngine(app.preferences.settings.value)
        dnsForwarder = AdGuardDnsForwarder(this) { status ->
            app.statsStore.setActiveDnsStatus(status)
        }
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopShield()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                startShield()
                return START_STICKY
            }
        }
        return START_STICKY
    }

    private fun startShield() {
        if (running.get()) return
        val app = application as SafetyShieldApp
        val settings = app.preferences.settings.value
        filterEngine.updateSettings(settings)

        val notification = buildNotification(
            dnsHost = settings.activeDnsHost,
            blockedCount = app.statsStore.stats.value.totalBlocked
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val tun = establishTunnel()
        if (tun == null) {
            Log.e(TAG, "Failed to establish VPN TUN interface")
            app.statsStore.setVpnRunning(false)
            stopSelf()
            return
        }

        vpnInterface = tun
        running.set(true)
        app.preferences.setProtectionWanted(true)
        app.statsStore.setVpnRunning(true)
        app.statsStore.setActiveDnsStatus("${settings.activeDnsHost} (جاهز)")

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope

        settingsJob = scope.launch {
            app.preferences.settings.collectLatest { updated ->
                filterEngine.updateSettings(updated)
                updateNotification(updated.activeDnsHost, app.statsStore.stats.value.totalBlocked)
            }
        }

        readerJob = scope.launch {
            runPacketLoop(tun, app)
        }
    }

    private fun establishTunnel(): ParcelFileDescriptor? {
        return try {
            val builder = Builder()
                .setSession("درع الأمان • ${AppConfig.DEFAULT_ADGUARD_DNS_HOST}")
                .setMtu(AppConfig.VPN_MTU)
                .addAddress(AppConfig.VPN_IPV4_ADDRESS, 32)
                .addDnsServer(AppConfig.VPN_IPV4_DNS)
                .addRoute(AppConfig.VPN_IPV4_DNS, 32)
                .addAddress(AppConfig.VPN_IPV6_ADDRESS, 128)
                .addDnsServer(AppConfig.VPN_IPV6_DNS)
                .addRoute(AppConfig.VPN_IPV6_DNS, 128)

            // Prevent our own upstream DoT/UDP requests from looping back through the TUN
            runCatching { builder.addDisallowedApplication(packageName) }

            builder.establish()
        } catch (e: Exception) {
            Log.e(TAG, "Error configuring VPN interface", e)
            null
        }
    }

    private fun runPacketLoop(tun: ParcelFileDescriptor, app: SafetyShieldApp) {
        val input = FileInputStream(tun.fileDescriptor)
        val output = FileOutputStream(tun.fileDescriptor)
        val buffer = ByteArray(32767)
        var lastNotifUpdate = 0L

        try {
            while (running.get() && serviceScope?.isActive == true) {
                val readBytes = input.read(buffer)
                if (readBytes <= 0) {
                    continue
                }
                val packetCopy = buffer.copyOf(readBytes)
                val query = DnsPacketParser.parse(packetCopy, readBytes) ?: continue

                val reason = filterEngine.evaluate(query.domain)
                app.statsStore.recordQuery(query.domain, reason)

                if (reason != BlockReason.ALLOWED) {
                    val blockedDns = DnsPacketParser.buildBlockedDnsPayload(query)
                    val responsePacket = DnsPacketParser.buildUdpResponsePacket(query, blockedDns)
                    writePacket(output, responsePacket)

                    val now = System.currentTimeMillis()
                    if (now - lastNotifUpdate > 2_000L) {
                        lastNotifUpdate = now
                        updateNotification(
                            app.preferences.settings.value.activeDnsHost,
                            app.statsStore.stats.value.totalBlocked
                        )
                    }
                } else {
                    val currentSettings = app.preferences.settings.value
                    workerPool.execute {
                        val upstreamDns = dnsForwarder.forward(
                            dnsQueryPayload = query.dnsPayload,
                            dnsHost = currentSettings.activeDnsHost,
                            fallbackIps = currentSettings.fallbackIps
                        ) ?: DnsPacketParser.buildServFailDnsPayload(query)

                        val responsePacket = DnsPacketParser.buildUdpResponsePacket(query, upstreamDns)
                        writePacket(output, responsePacket)
                    }
                }
            }
        } catch (e: Exception) {
            if (running.get()) {
                Log.w(TAG, "VPN packet loop exited: ${e.message}")
            }
        } finally {
            runCatching { input.close() }
            runCatching { output.close() }
        }
    }

    private fun writePacket(output: FileOutputStream, packet: ByteArray) {
        if (!running.get()) return
        synchronized(writeLock) {
            runCatching {
                output.write(packet)
                output.flush()
            }
        }
    }

    private fun stopShield() {
        val app = application as SafetyShieldApp
        running.set(false)
        app.statsStore.setVpnRunning(false)
        readerJob?.cancel()
        settingsJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        val app = application as SafetyShieldApp
        app.preferences.setProtectionWanted(false)
        stopShield()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopShield()
        workerPool.shutdownNow()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(dnsHost: String, blockedCount: Long): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("درع الأمان مفعّل")
            .setContentText("DNS: $dnsHost • تم حجب $blockedCount طلب")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun updateNotification(dnsHost: String, blockedCount: Long) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(dnsHost, blockedCount))
    }

    companion object {
        private const val TAG = "ShieldVpnService"
        private const val CHANNEL_ID = "safety_shield_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.safetyshield.blocker.ACTION_START"
        const val ACTION_STOP = "com.safetyshield.blocker.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, ShieldVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ShieldVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
