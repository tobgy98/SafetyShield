package com.safetyshield.blocker

import android.app.Application
import com.safetyshield.blocker.data.AppConfig
import com.safetyshield.blocker.data.ShieldPreferences
import com.safetyshield.blocker.data.ShieldStatsStore
import com.safetyshield.blocker.security.PinManager

/**
 * Application entry point.
 * Ensures `dns.adguard.com` is initialized immediately on startup to block ads & trackers
 * right from the first launch.
 */
class SafetyShieldApp : Application() {

    lateinit var preferences: ShieldPreferences
        private set

    lateinit var statsStore: ShieldStatsStore
        private set

    lateinit var pinManager: PinManager
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = ShieldPreferences(this)
        preferences.ensureStartupAdGuardDefaults()
        statsStore = ShieldStatsStore(this)
        statsStore.setActiveDnsStatus(preferences.settings.value.activeDnsHost.ifBlank {
            AppConfig.DEFAULT_ADGUARD_DNS_HOST
        })
        pinManager = PinManager(this)
    }
}
