package com.safetyshield.blocker

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.safetyshield.blocker.data.AppConfig
import com.safetyshield.blocker.data.DnsPreset
import com.safetyshield.blocker.data.FilterMode
import com.safetyshield.blocker.security.ShieldDeviceAdminReceiver
import com.safetyshield.blocker.ui.components.PinPromptDialog
import com.safetyshield.blocker.ui.screens.HomeScreen
import com.safetyshield.blocker.ui.screens.ListsScreen
import com.safetyshield.blocker.ui.screens.LogsScreen
import com.safetyshield.blocker.ui.screens.SettingsScreen
import com.safetyshield.blocker.ui.theme.SafetyShieldTheme
import com.safetyshield.blocker.ui.theme.ShieldColors
import com.safetyshield.blocker.vpn.ShieldVpnService

private enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("الحماية", Icons.Rounded.Shield),
    LISTS("القوائم", Icons.Rounded.List),
    LOGS("السجل", Icons.Rounded.History),
    SETTINGS("الإعدادات", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private lateinit var app: SafetyShieldApp
    private var deviceAdminState = mutableStateOf(false)
    private var autoStartAttempted = false

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startShieldService()
        } else {
            showToast("يلزم السماح باتصال VPN المحلي لتفعيل الحماية و dns.adguard.com")
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Proceed with VPN activation regardless of notification grant
        requestAndStartVpn()
    }

    private val deviceAdminLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        deviceAdminState.value = ShieldDeviceAdminReceiver.isActive(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as SafetyShieldApp
        // Guarantee `dns.adguard.com` is seeded right when the app opens
        app.preferences.ensureStartupAdGuardDefaults()
        deviceAdminState.value = ShieldDeviceAdminReceiver.isActive(this)
        enableEdgeToEdge()

        setContent {
            SafetyShieldTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SafetyShieldRoot()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        deviceAdminState.value = ShieldDeviceAdminReceiver.isActive(this)
    }

    @Composable
    private fun SafetyShieldRoot() {
        val settings by app.preferences.settings.collectAsState()
        val stats by app.statsStore.stats.collectAsState()
        val logs by app.statsStore.logs.collectAsState()
        val isVpnRunning by app.statsStore.vpnRunning.collectAsState()
        val activeDnsStatus by app.statsStore.activeDnsStatus.collectAsState()
        val isPinEnabled by app.pinManager.isPinEnabled.collectAsState()
        val isDeviceAdminActive by deviceAdminState

        var selectedTab by remember { mutableIntStateOf(0) }

        // PIN dialog states
        var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
        var pinVerifyError by remember { mutableStateOf<String?>(null) }
        var showSetPinDialog by remember { mutableStateOf(false) }
        var setPinError by remember { mutableStateOf<String?>(null) }

        // Auto-activate `dns.adguard.com` VPN protection on app startup
        LaunchedEffect(Unit) {
            if (!autoStartAttempted && !isVpnRunning) {
                autoStartAttempted = true
                // Start automatically if VPN permission already granted, or prompt on first launch
                if (VpnService.prepare(this@MainActivity) == null || !settings.protectionWanted) {
                    ensureNotificationAndStartVpn()
                }
            }
        }

        fun runProtected(action: () -> Unit) {
            if (isPinEnabled) {
                pinVerifyError = null
                pendingPinAction = action
            } else {
                action()
            }
        }

        Scaffold(
            containerColor = ShieldColors.Background,
            bottomBar = {
                NavigationBar(
                    containerColor = ShieldColors.Surface,
                    contentColor = ShieldColors.TextPrimary
                ) {
                    NavTab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ShieldColors.EmeraldLight,
                                selectedTextColor = ShieldColors.EmeraldLight,
                                indicatorColor = ShieldColors.EmeraldContainer,
                                unselectedIconColor = ShieldColors.TextMuted,
                                unselectedTextColor = ShieldColors.TextMuted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (NavTab.entries[selectedTab]) {
                    NavTab.HOME -> HomeScreen(
                        isVpnRunning = isVpnRunning,
                        settings = settings,
                        stats = stats,
                        activeDnsStatus = activeDnsStatus,
                        onToggleVpn = {
                            if (isVpnRunning) {
                                runProtected {
                                    app.preferences.setProtectionWanted(false)
                                    ShieldVpnService.stop(this@MainActivity)
                                    showToast("تم إيقاف الحماية مؤقتاً")
                                }
                            } else {
                                ensureNotificationAndStartVpn()
                            }
                        },
                        onModeSelected = { mode ->
                            if (mode == FilterMode.BLOCKLIST && settings.filterMode == FilterMode.ALLOWLIST_ONLY) {
                                runProtected {
                                    app.preferences.setFilterMode(mode)
                                    showToast("تم التبديل إلى وضع الحظر الذكي")
                                }
                            } else {
                                app.preferences.setFilterMode(mode)
                                showToast("تم تفعيل ${mode.labelAr}")
                            }
                        },
                        onToggleAdult = { enabled ->
                            if (!enabled) {
                                runProtected { app.preferences.setBlockAdult(false) }
                            } else {
                                app.preferences.setBlockAdult(true)
                            }
                        },
                        onToggleUnofficial = { enabled ->
                            if (!enabled) {
                                runProtected { app.preferences.setBlockUnofficial(false) }
                            } else {
                                app.preferences.setBlockUnofficial(true)
                            }
                        },
                        onToggleFamilyDns = { enabled ->
                            if (enabled) {
                                app.preferences.setDnsPreset(DnsPreset.ADGUARD_FAMILY)
                                showToast("تم التبديل إلى family.adguard-dns.com")
                            } else {
                                runProtected {
                                    app.preferences.setDnsPreset(DnsPreset.ADGUARD_DEFAULT)
                                    showToast("تم التبديل إلى dns.adguard.com")
                                }
                            }
                        },
                        onCopyDnsHost = { copyToClipboard(it) }
                    )

                    NavTab.LISTS -> ListsScreen(
                        settings = settings,
                        onAddBlocked = { raw ->
                            val added = app.preferences.addBlockedDomain(raw)
                            if (added != null) {
                                showToast("تم حظر $added")
                                true
                            } else false
                        },
                        onRemoveBlocked = { domain ->
                            runProtected {
                                app.preferences.removeBlockedDomain(domain)
                                showToast("تمت إزالة $domain من المحظورة")
                            }
                        },
                        onAddAllowed = { raw ->
                            if (isPinEnabled) {
                                runProtected {
                                    val added = app.preferences.addAllowedDomain(raw)
                                    if (added != null) showToast("تم السماح لـ $added")
                                    else showToast("اسم نطاق غير صالح")
                                }
                                true
                            } else {
                                val added = app.preferences.addAllowedDomain(raw)
                                if (added != null) {
                                    showToast("تم السماح لـ $added")
                                    true
                                } else false
                            }
                        },
                        onRemoveAllowed = { domain ->
                            app.preferences.removeAllowedDomain(domain)
                            showToast("تمت إزالة $domain من القائمة المسموحة")
                        },
                        onResetAllowlist = {
                            runProtected {
                                app.preferences.resetDefaultOfficialAllowlist()
                                showToast("تمت استعادة المواقع الرسمية الافتراضية")
                            }
                        }
                    )

                    NavTab.LOGS -> LogsScreen(
                        logs = logs,
                        onAllowDomain = { domain ->
                            runProtected {
                                app.preferences.addAllowedDomain(domain)
                                showToast("تم السماح لـ $domain")
                            }
                        },
                        onClearLogs = {
                            runProtected {
                                app.statsStore.clearLogs()
                                showToast("تم مسح السجل")
                            }
                        }
                    )

                    NavTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        isPinEnabled = isPinEnabled,
                        isDeviceAdminActive = isDeviceAdminActive,
                        onSelectDnsPreset = { preset ->
                            runProtected {
                                app.preferences.setDnsPreset(preset)
                                showToast("تم ضبط DNS: ${preset.host}")
                            }
                        },
                        onSaveCustomDnsHost = { host ->
                            if (isPinEnabled) {
                                runProtected {
                                    if (app.preferences.setCustomDnsHost(host)) {
                                        showToast("تم حفظ خادم DNS المخصص")
                                    } else {
                                        showToast("يرجى إدخال نطاق DNS صالح")
                                    }
                                }
                                true
                            } else {
                                val saved = app.preferences.setCustomDnsHost(host)
                                if (saved) showToast("تم حفظ خادم DNS المخصص")
                                saved
                            }
                        },
                        onCopyDnsHost = { copyToClipboard(it) },
                        onOpenPrivateDnsSettings = { openPrivateDnsSettings() },
                        onSetupOrChangePin = {
                            if (isPinEnabled) {
                                runProtected {
                                    setPinError = null
                                    showSetPinDialog = true
                                }
                            } else {
                                setPinError = null
                                showSetPinDialog = true
                            }
                        },
                        onRemovePin = {
                            runProtected {
                                app.pinManager.clearPin()
                                showToast("تم إزالة الرقم السري")
                            }
                        },
                        onToggleDeviceAdmin = { enable ->
                            if (enable) {
                                deviceAdminLauncher.launch(
                                    ShieldDeviceAdminReceiver.createEnableIntent(this@MainActivity)
                                )
                            } else {
                                runProtected {
                                    ShieldDeviceAdminReceiver.disable(this@MainActivity)
                                    deviceAdminState.value = false
                                    showToast("تم تعطيل حماية منع الحذف")
                                }
                            }
                        },
                        onToggleAutoStartBoot = { enabled ->
                            if (!enabled) {
                                runProtected { app.preferences.setAutoStartOnBoot(false) }
                            } else {
                                app.preferences.setAutoStartOnBoot(true)
                            }
                        }
                    )
                }
            }
        }

        // Verify PIN Dialog
        if (pendingPinAction != null) {
            PinPromptDialog(
                title = "أدخل الرقم السري",
                description = "هذه العملية محمية لمنع تعطيل الحماية أو تعديل القوائم.",
                confirmLabel = "تحقق",
                errorText = pinVerifyError,
                onDismiss = {
                    pendingPinAction = null
                    pinVerifyError = null
                },
                onSubmit = { entered ->
                    if (app.pinManager.verifyPin(entered)) {
                        val action = pendingPinAction
                        pendingPinAction = null
                        pinVerifyError = null
                        action?.invoke()
                    } else {
                        pinVerifyError = "الرقم السري غير صحيح"
                    }
                }
            )
        }

        // Create / Update PIN Dialog
        if (showSetPinDialog) {
            PinPromptDialog(
                title = if (isPinEnabled) "تعيين رقم سري جديد" else "إنشاء رقم سري (PIN)",
                description = "اختر رقماً سرياً من 4 إلى 8 أرقام لحماية إعدادات درع الأمان.",
                confirmLabel = "حفظ",
                errorText = setPinError,
                onDismiss = {
                    showSetPinDialog = false
                    setPinError = null
                },
                onSubmit = { newPin ->
                    if (app.pinManager.setPin(newPin)) {
                        showSetPinDialog = false
                        setPinError = null
                        showToast("تم تفعيل الرقم السري بنجاح")
                    } else {
                        setPinError = "أدخل 4 إلى 8 أرقام فقط"
                    }
                }
            )
        }
    }

    private fun ensureNotificationAndStartVpn() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        requestAndStartVpn()
    }

    private fun requestAndStartVpn() {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            startShieldService()
        }
    }

    private fun startShieldService() {
        ShieldVpnService.start(this)
        showToast("تم تشغيل الحماية باستخدام ${app.preferences.settings.value.activeDnsHost}")
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("AdGuard DNS", text))
        showToast("تم نسخ: $text")
    }

    private fun openPrivateDnsSettings() {
        copyToClipboard(AppConfig.DEFAULT_ADGUARD_DNS_HOST)
        val candidates = listOf(
            Intent("android.settings.PRIVATE_DNS_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                showToast("تم نسخ dns.adguard.com — الصقه في «اسم مضيف موفر DNS الخاص»")
                return
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
