package com.safetyshield.blocker.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.safetyshield.blocker.data.ShieldPreferences
import com.safetyshield.blocker.vpn.ShieldVpnService

/**
 * Automatically resumes DNS filtering with `dns.adguard.com` after device reboot
 * when protection was active and VPN consent is already granted.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            return
        }
        val prefs = ShieldPreferences(context)
        val settings = prefs.settings.value
        if (settings.autoStartOnBoot && settings.protectionWanted) {
            // Only auto-start if Android VPN permission is already granted
            if (VpnService.prepare(context) == null) {
                ShieldVpnService.start(context)
            }
        }
    }
}
