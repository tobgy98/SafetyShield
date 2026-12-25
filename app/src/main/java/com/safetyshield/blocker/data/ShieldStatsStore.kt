package com.safetyshield.blocker.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe in-memory + lightweight SharedPreferences store for DNS statistics
 * and the latest 120 blocked domain log entries.
 */
class ShieldStatsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val nextId = AtomicLong(System.currentTimeMillis())

    private val _stats = MutableStateFlow(loadStats())
    val stats: StateFlow<ShieldStats> = _stats.asStateFlow()

    private val _logs = MutableStateFlow(loadLogs())
    val logs: StateFlow<List<BlockedLogEntry>> = _logs.asStateFlow()

    private val _vpnRunning = MutableStateFlow(false)
    val vpnRunning: StateFlow<Boolean> = _vpnRunning.asStateFlow()

    private val _activeDnsStatus = MutableStateFlow(AppConfig.DEFAULT_ADGUARD_DNS_HOST)
    val activeDnsStatus: StateFlow<String> = _activeDnsStatus.asStateFlow()

    private var writesSincePersist = 0

    fun setVpnRunning(running: Boolean) {
        _vpnRunning.value = running
    }

    fun setActiveDnsStatus(status: String) {
        _activeDnsStatus.value = status
    }

    @Synchronized
    fun recordQuery(domain: String, reason: BlockReason) {
        val current = _stats.value
        val updated = when (reason) {
            BlockReason.ALLOWED -> current.copy(
                totalQueries = current.totalQueries + 1,
                allowedQueries = current.allowedQueries + 1
            )
            BlockReason.ADULT -> current.copy(
                totalQueries = current.totalQueries + 1,
                blockedAdult = current.blockedAdult + 1
            )
            BlockReason.UNOFFICIAL -> current.copy(
                totalQueries = current.totalQueries + 1,
                blockedUnofficial = current.blockedUnofficial + 1
            )
            BlockReason.CUSTOM_BLOCK -> current.copy(
                totalQueries = current.totalQueries + 1,
                blockedCustom = current.blockedCustom + 1
            )
            BlockReason.NOT_IN_ALLOWLIST -> current.copy(
                totalQueries = current.totalQueries + 1,
                blockedNotOfficial = current.blockedNotOfficial + 1
            )
        }
        _stats.value = updated

        if (reason != BlockReason.ALLOWED) {
            val entry = BlockedLogEntry(
                id = nextId.incrementAndGet(),
                domain = domain,
                reason = reason,
                timestampMs = System.currentTimeMillis()
            )
            // Deduplicate immediate consecutive hits for cleaner UI log
            val currentLogs = _logs.value
            val updatedLogs = if (
                currentLogs.isNotEmpty() &&
                currentLogs.first().domain == domain &&
                currentLogs.first().reason == reason &&
                (entry.timestampMs - currentLogs.first().timestampMs) < 4_000L
            ) {
                currentLogs
            } else {
                (listOf(entry) + currentLogs).take(MAX_LOG_ENTRIES)
            }
            _logs.value = updatedLogs
            persistStats(updated)
            persistLogs(updatedLogs)
            writesSincePersist = 0
        } else {
            writesSincePersist++
            if (writesSincePersist >= 15) {
                persistStats(updated)
                writesSincePersist = 0
            }
        }
    }

    @Synchronized
    fun clearLogs() {
        _logs.value = emptyList()
        prefs.edit().remove(KEY_LOGS).apply()
    }

    @Synchronized
    fun resetStats() {
        val zero = ShieldStats()
        _stats.value = zero
        _logs.value = emptyList()
        prefs.edit().clear().apply()
    }

    private fun loadStats(): ShieldStats = ShieldStats(
        totalQueries = prefs.getLong(KEY_TOTAL, 0L),
        allowedQueries = prefs.getLong(KEY_ALLOWED, 0L),
        blockedAdult = prefs.getLong(KEY_ADULT, 0L),
        blockedUnofficial = prefs.getLong(KEY_UNOFFICIAL, 0L),
        blockedCustom = prefs.getLong(KEY_CUSTOM, 0L),
        blockedNotOfficial = prefs.getLong(KEY_NOT_OFFICIAL, 0L)
    )

    private fun persistStats(s: ShieldStats) {
        prefs.edit()
            .putLong(KEY_TOTAL, s.totalQueries)
            .putLong(KEY_ALLOWED, s.allowedQueries)
            .putLong(KEY_ADULT, s.blockedAdult)
            .putLong(KEY_UNOFFICIAL, s.blockedUnofficial)
            .putLong(KEY_CUSTOM, s.blockedCustom)
            .putLong(KEY_NOT_OFFICIAL, s.blockedNotOfficial)
            .apply()
    }

    private fun loadLogs(): List<BlockedLogEntry> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        BlockedLogEntry(
                            id = obj.optLong("id", i.toLong()),
                            domain = obj.getString("domain"),
                            reason = BlockReason.fromId(obj.optString("reason")),
                            timestampMs = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistLogs(entries: List<BlockedLogEntry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
                .put("id", entry.id)
                .put("domain", entry.domain)
                .put("reason", entry.reason.id)
                .put("ts", entry.timestampMs)
            array.put(obj)
        }
        prefs.edit().putString(KEY_LOGS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "safety_shield_stats"
        private const val MAX_LOG_ENTRIES = 120
        private const val KEY_TOTAL = "total"
        private const val KEY_ALLOWED = "allowed"
        private const val KEY_ADULT = "adult"
        private const val KEY_UNOFFICIAL = "unofficial"
        private const val KEY_CUSTOM = "custom"
        private const val KEY_NOT_OFFICIAL = "not_official"
        private const val KEY_LOGS = "blocked_logs_json"
    }
}
