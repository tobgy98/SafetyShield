package com.safetyshield.blocker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safetyshield.blocker.data.AppConfig
import com.safetyshield.blocker.data.DnsPreset
import com.safetyshield.blocker.data.FilterSettings
import com.safetyshield.blocker.ui.components.LtrDomainText
import com.safetyshield.blocker.ui.components.ShieldCard
import com.safetyshield.blocker.ui.components.ToggleSettingRow
import com.safetyshield.blocker.ui.theme.ShieldColors

@Composable
fun SettingsScreen(
    settings: FilterSettings,
    isPinEnabled: Boolean,
    isDeviceAdminActive: Boolean,
    onSelectDnsPreset: (DnsPreset) -> Unit,
    onSaveCustomDnsHost: (String) -> Boolean,
    onCopyDnsHost: (String) -> Unit,
    onOpenPrivateDnsSettings: () -> Unit,
    onSetupOrChangePin: () -> Unit,
    onRemovePin: () -> Unit,
    onToggleDeviceAdmin: (Boolean) -> Unit,
    onToggleAutoStartBoot: (Boolean) -> Unit
) {
    var customHostInput by remember(settings.customDnsHost) { mutableStateOf(settings.customDnsHost) }
    var customHostError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "الإعدادات والأمان",
                    color = ShieldColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "إعداد خادم AdGuard DNS وحماية التطبيق من التجاوز أو الحذف",
                    color = ShieldColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // AdGuard DNS Section (`dns.adguard.com` prominently featured)
        item {
            ShieldCard(borderColor = ShieldColors.Sky.copy(alpha = 0.35f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = ShieldColors.Sky,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "خادم DNS لمنع الإعلانات (DoT)",
                            color = ShieldColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Quick Copy Box for `dns.adguard.com`
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ShieldColors.SkyContainer,
                        border = BorderStroke(1.dp, ShieldColors.Sky.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "كود AdGuard DNS المدمج عند التشغيل:",
                                    color = ShieldColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                                LtrDomainText(
                                    text = AppConfig.DEFAULT_ADGUARD_DNS_HOST,
                                    color = ShieldColors.Sky,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15
                                )
                            }
                            IconButton(onClick = { onCopyDnsHost(AppConfig.DEFAULT_ADGUARD_DNS_HOST) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "نسخ",
                                    tint = ShieldColors.Sky
                                )
                            }
                        }
                    }

                    // Preset radio options
                    DnsPreset.entries.forEach { preset ->
                        val selected = settings.dnsPreset == preset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectDnsPreset(preset) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectDnsPreset(preset) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = ShieldColors.Emerald,
                                    unselectedColor = ShieldColors.TextMuted
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.labelAr,
                                    color = ShieldColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = preset.descriptionAr,
                                    color = ShieldColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    if (settings.dnsPreset == DnsPreset.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customHostInput,
                                onValueChange = {
                                    customHostInput = it
                                    customHostError = null
                                },
                                label = { Text("مضيف DoT") },
                                singleLine = true,
                                isError = customHostError != null,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ShieldColors.Emerald,
                                    unfocusedBorderColor = ShieldColors.Border,
                                    focusedTextColor = ShieldColors.TextPrimary,
                                    unfocusedTextColor = ShieldColors.TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (!onSaveCustomDnsHost(customHostInput)) {
                                        customHostError = "نطاق غير صالح"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ShieldColors.Emerald,
                                    contentColor = Color(0xFF032319)
                                )
                            ) {
                                Text("حفظ", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (customHostError != null) {
                            Text(customHostError!!, color = ShieldColors.Rose, fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenPrivateDnsSettings,
                        border = BorderStroke(1.dp, ShieldColors.Sky.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = ShieldColors.Sky,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فتح إعدادات Private DNS في أندرويد",
                            color = ShieldColors.Sky,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Security & Anti-Bypass Section
        item {
            ShieldCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = ShieldColors.EmeraldLight,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الحماية ومنع التجاوز",
                            color = ShieldColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSetupOrChangePin,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ShieldColors.Emerald,
                                contentColor = Color(0xFF032319)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isPinEnabled) "تغيير الرقم السري" else "تفعيل رقم سري (PIN)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        if (isPinEnabled) {
                            OutlinedButton(
                                onClick = onRemovePin,
                                border = BorderStroke(1.dp, ShieldColors.Rose.copy(alpha = 0.6f))
                            ) {
                                Text("إزالة", color = ShieldColors.Rose, fontSize = 13.sp)
                            }
                        }
                    }
                    Text(
                        text = if (isPinEnabled) {
                            "القفل السري مفعّل: مطلوب لإيقاف الحماية أو تعديل القوائم والـ DNS."
                        } else {
                            "أضف رقماً سرياً لمنع إيقاف التطبيق أو تغيير الإعدادات بدون إذنك."
                        },
                        color = ShieldColors.TextSecondary,
                        fontSize = 12.sp
                    )

                    HorizontalDivider(color = ShieldColors.Border, modifier = Modifier.padding(vertical = 4.dp))

                    ToggleSettingRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        iconTint = ShieldColors.Amber,
                        title = "منع حذف التطبيق (Device Admin)",
                        subtitle = "يمنع إزالة التطبيق مباشرة من الهاتف قبل تعطيل صلاحية المسؤول",
                        checked = isDeviceAdminActive,
                        onCheckedChange = onToggleDeviceAdmin
                    )

                    HorizontalDivider(color = ShieldColors.Border, modifier = Modifier.padding(vertical = 4.dp))

                    ToggleSettingRow(
                        icon = Icons.Rounded.PowerSettingsNew,
                        iconTint = ShieldColors.EmeraldLight,
                        title = "التشغيل التلقائي بعد إعادة التشغيل",
                        subtitle = "يعيد تشغيل درع الحماية و dns.adguard.com تلقائياً عند تشغيل الهاتف",
                        checked = settings.autoStartOnBoot,
                        onCheckedChange = onToggleAutoStartBoot
                    )
                }
            }
        }

        // Privacy Note
        item {
            ShieldCard(containerColor = ShieldColors.SurfaceElevated.copy(alpha = 0.6f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = ShieldColors.EmeraldLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "خصوصيتك أولاً",
                            color = ShieldColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "تتم فلترة المواقع الإباحية وغير الرسمية محلياً بالكامل داخل جهازك بدون أي خادم VPN وسيط. وتُرسل طلبات DNS المسموحة فقط بشكل مشفّر إلى dns.adguard.com لمنع الإعلانات والتتبع.",
                            color = ShieldColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "الإصدار 1.0.0 • درع الأمان",
                            color = ShieldColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
