package com.safetyshield.blocker.data

import android.content.Context
import android.content.SharedPreferences
import com.safetyshield.blocker.filter.BuiltInRules
import com.safetyshield.blocker.filter.DomainFilterEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists app settings and exposes reactive StateFlow for both the VPN service and Compose UI.
 * Guarantees that `dns.adguard.com` is written and active from the very first app launch.
 */
class ShieldPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<FilterSettings> = _settings.asStateFlow()

    init {
        ensureStartupAdGuardDefaults()
    }

    /**
     * Explicitly seeds `dns.adguard.com` on first startup so ad-blocking DNS is always ready.
     */
    fun ensureStartupAdGuardDefaults() {
        val editor = prefs.edit()
        var changed = false

        if (!prefs.contains(KEY_DNS_PRESET)) {
            editor.putString(KEY_DNS_PRESET, DnsPreset.ADGUARD_DEFAULT.id)
            changed = true
        }
        if (prefs.getString(KEY_CUSTOM_DNS_HOST, null).isNullOrBlank()) {
            editor.putString(KEY_CUSTOM_DNS_HOST, AppConfig.DEFAULT_ADGUARD_DNS_HOST)
            changed = true
        }
        if (!prefs.contains(KEY_INITIALIZED)) {
            editor.putBoolean(KEY_INITIALIZED, true)
            editor.putBoolean(KEY_BLOCK_ADULT, true)
            editor.putBoolean(KEY_BLOCK_UNOFFICIAL, true)
            editor.putBoolean(KEY_AUTO_START_BOOT, true)
            editor.putString(KEY_FILTER_MODE, FilterMode.BLOCKLIST.id)
            editor.putStringSet(KEY_ALLOWLIST, BuiltInRules.defaultOfficialAllowlist)
            changed = true
        }

        if (changed) {
            editor.apply()
            _settings.value = loadSettings()
        }
    }

    private fun loadSettings(): FilterSettings {
        val mode = FilterMode.fromId(prefs.getString(KEY_FILTER_MODE, FilterMode.BLOCKLIST.id))
        val dnsPreset = DnsPreset.fromId(prefs.getString(KEY_DNS_PRESET, DnsPreset.ADGUARD_DEFAULT.id))
        val customDnsHost = prefs.getString(KEY_CUSTOM_DNS_HOST, AppConfig.DEFAULT_ADGUARD_DNS_HOST)
            ?.trim()
            .orEmpty()
            .ifBlank { AppConfig.DEFAULT_ADGUARD_DNS_HOST }

        return FilterSettings(
            protectionWanted = prefs.getBoolean(KEY_PROTECTION_WANTED, false),
            filterMode = mode,
            blockAdult = prefs.getBoolean(KEY_BLOCK_ADULT, true),
            blockUnofficial = prefs.getBoolean(KEY_BLOCK_UNOFFICIAL, true),
            dnsPreset = dnsPreset,
            customDnsHost = customDnsHost,
            autoStartOnBoot = prefs.getBoolean(KEY_AUTO_START_BOOT, true),
            customBlocklist = prefs.getStringSet(KEY_BLOCKLIST, emptySet())?.toSet().orEmpty(),
            customAllowlist = prefs.getStringSet(KEY_ALLOWLIST, BuiltInRules.defaultOfficialAllowlist)
                ?.toSet()
                .orEmpty()
        )
    }

    fun setProtectionWanted(wanted: Boolean) {
        prefs.edit().putBoolean(KEY_PROTECTION_WANTED, wanted).apply()
        _settings.value = _settings.value.copy(protectionWanted = wanted)
    }

    fun setFilterMode(mode: FilterMode) {
        prefs.edit().putString(KEY_FILTER_MODE, mode.id).apply()
        _settings.value = _settings.value.copy(filterMode = mode)
    }

    fun setBlockAdult(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_ADULT, enabled).apply()
        _settings.value = _settings.value.copy(blockAdult = enabled)
    }

    fun setBlockUnofficial(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_UNOFFICIAL, enabled).apply()
        _settings.value = _settings.value.copy(blockUnofficial = enabled)
    }

    fun setDnsPreset(preset: DnsPreset) {
        val editor = prefs.edit().putString(KEY_DNS_PRESET, preset.id)
        if (preset == DnsPreset.ADGUARD_DEFAULT) {
            editor.putString(KEY_CUSTOM_DNS_HOST, AppConfig.DEFAULT_ADGUARD_DNS_HOST)
        }
        editor.apply()
        _settings.value = loadSettings()
    }

    fun setCustomDnsHost(rawHost: String): Boolean {
        val normalized = DomainFilterEngine.normalizeDomain(rawHost) ?: return false
        prefs.edit()
            .putString(KEY_DNS_PRESET, DnsPreset.CUSTOM.id)
            .putString(KEY_CUSTOM_DNS_HOST, normalized)
            .apply()
        _settings.value = _settings.value.copy(
            dnsPreset = DnsPreset.CUSTOM,
            customDnsHost = normalized
        )
        return true
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START_BOOT, enabled).apply()
        _settings.value = _settings.value.copy(autoStartOnBoot = enabled)
    }

    fun addBlockedDomain(rawInput: String): String? {
        val domain = DomainFilterEngine.normalizeDomain(rawInput) ?: return null
        val updated = _settings.value.customBlocklist.toMutableSet().apply { add(domain) }
        val updatedAllow = _settings.value.customAllowlist.toMutableSet().apply { remove(domain) }
        prefs.edit()
            .putStringSet(KEY_BLOCKLIST, updated)
            .putStringSet(KEY_ALLOWLIST, updatedAllow)
            .apply()
        _settings.value = _settings.value.copy(
            customBlocklist = updated,
            customAllowlist = updatedAllow
        )
        return domain
    }

    fun removeBlockedDomain(domain: String) {
        val updated = _settings.value.customBlocklist.toMutableSet().apply { remove(domain) }
        prefs.edit().putStringSet(KEY_BLOCKLIST, updated).apply()
        _settings.value = _settings.value.copy(customBlocklist = updated)
    }

    fun addAllowedDomain(rawInput: String): String? {
        val domain = DomainFilterEngine.normalizeDomain(rawInput) ?: return null
        val updated = _settings.value.customAllowlist.toMutableSet().apply { add(domain) }
        val updatedBlock = _settings.value.customBlocklist.toMutableSet().apply { remove(domain) }
        prefs.edit()
            .putStringSet(KEY_ALLOWLIST, updated)
            .putStringSet(KEY_BLOCKLIST, updatedBlock)
            .apply()
        _settings.value = _settings.value.copy(
            customAllowlist = updated,
            customBlocklist = updatedBlock
        )
        return domain
    }

    fun removeAllowedDomain(domain: String) {
        val updated = _settings.value.customAllowlist.toMutableSet().apply { remove(domain) }
        prefs.edit().putStringSet(KEY_ALLOWLIST, updated).apply()
        _settings.value = _settings.value.copy(customAllowlist = updated)
    }

    fun resetDefaultOfficialAllowlist() {
        val updated = BuiltInRules.defaultOfficialAllowlist
        prefs.edit().putStringSet(KEY_ALLOWLIST, updated).apply()
        _settings.value = _settings.value.copy(customAllowlist = updated)
    }

    companion object {
        private const val PREFS_NAME = "safety_shield_prefs"
        private const val KEY_INITIALIZED = "initialized_v1"
        private const val KEY_PROTECTION_WANTED = "protection_wanted"
        private const val KEY_FILTER_MODE = "filter_mode"
        private const val KEY_BLOCK_ADULT = "block_adult"
        private const val KEY_BLOCK_UNOFFICIAL = "block_unofficial"
        private const val KEY_DNS_PRESET = "dns_preset"
        private const val KEY_CUSTOM_DNS_HOST = "custom_dns_host"
        private const val KEY_AUTO_START_BOOT = "auto_start_boot"
        private const val KEY_BLOCKLIST = "custom_blocklist"
        private const val KEY_ALLOWLIST = "custom_allowlist"
    }
}
