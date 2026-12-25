package com.safetyshield.blocker.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safetyshield.blocker.data.DnsPreset
import com.safetyshield.blocker.data.FilterMode
import com.safetyshield.blocker.data.FilterSettings
import com.safetyshield.blocker.data.ShieldStats
import com.safetyshield.blocker.ui.components.LtrDomainText
import com.safetyshield.blocker.ui.components.ShieldCard
import com.safetyshield.blocker.ui.components.StatusPill
import com.safetyshield.blocker.ui.components.ToggleSettingRow
import com.safetyshield.blocker.ui.theme.ShieldColors

@Composable
fun HomeScreen(
    isVpnRunning: Boolean,
    settings: FilterSettings,
    stats: ShieldStats,
    activeDnsStatus: String,
    onToggleVpn: () -> Unit,
    onModeSelected: (FilterMode) -> Unit,
    onToggleAdult: (Boolean) -> Unit,
    onToggleUnofficial: (Boolean) -> Unit,
    onToggleFamilyDns: (Boolean) -> Unit,
    onCopyDnsHost: (String) -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = if (isVpnRunning) ShieldColors.Emerald else ShieldColors.TextMuted,
        animationSpec = tween(350),
        label = "accentColor"
    )

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isVpnRunning) 1.12f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "درع الأمان",
                        color = ShieldColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "حجب الإباحية والمواقع غير الرسمية والإعلانات",
                        color = ShieldColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                StatusPill(
                    text = if (isVpnRunning) "محمي الآن" else "متوقف",
                    color = if (isVpnRunning) ShieldColors.EmeraldLight else ShieldColors.Amber,
                    containerColor = if (isVpnRunning) ShieldColors.EmeraldContainer else ShieldColors.AmberContainer
                )
            }
        }

        // Hero Shield Toggle Button
        item {
            ShieldCard(
                containerColor = if (isVpnRunning) Color(0xFF0D2223) else ShieldColors.Surface,
                borderColor = if (isVpnRunning) ShieldColors.Emerald.copy(alpha = 0.45f) else ShieldColors.Border
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(152.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = if (isVpnRunning) 0.16f else 0.08f))
                        )
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = if (isVpnRunning) {
                                            listOf(ShieldColors.EmeraldLight, ShieldColors.Emerald)
                                        } else {
                                            listOf(ShieldColors.SurfaceElevated, Color(0xFF141E30))
                                        }
                                    )
                                )
                                .clickable(onClick = onToggleVpn),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isVpnRunning) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                contentDescription = "تشغيل أو إيقاف الحماية",
                                tint = if (isVpnRunning) Color(0xFF032319) else ShieldColors.TextSecondary,
                                modifier = Modifier.size(50.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isVpnRunning) "الحماية فعّالة على جميع التطبيقات" else "اضغط لتفعيل درع الحماية",
                        color = ShieldColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isVpnRunning) {
                            "يتم فلترة النطاقات محلياً وتمرير الطلبات الآمنة عبر AdGuard"
                        } else {
                            "يستخدم VPN محلي بدون روت لحجب المواقع والإعلانات فوراً"
                        },
                        color = ShieldColors.TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Active AdGuard DNS Badge Card (`dns.adguard.com`)
        item {
            ShieldCard(
                containerColor = ShieldColors.SkyContainer.copy(alpha = 0.7f),
                borderColor = ShieldColors.Sky.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(ShieldColors.Sky.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = ShieldColors.Sky,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "خادم DNS لمنع الإعلانات (مفعّل تلقائياً)",
                            color = ShieldColors.TextSecondary,
                            fontSize = 11.sp
                        )
                        LtrDomainText(
                            text = settings.activeDnsHost,
                            color = ShieldColors.Sky,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15
                        )
                        Text(
                            text = if (isVpnRunning) activeDnsStatus else "جاهز للتشغيل فور تفعيل الحماية",
                            color = ShieldColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = { onCopyDnsHost(settings.activeDnsHost) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "نسخ DNS",
                            tint = ShieldColors.Sky
                        )
                    }
                }
            }
        }

        // Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = "إجمالي المحجوب",
                    value = stats.totalBlocked.toString(),
                    accent = ShieldColors.EmeraldLight,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "إباحي",
                    value = stats.blockedAdult.toString(),
                    accent = ShieldColors.Rose,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "غير رسمي",
                    value = (stats.blockedUnofficial + stats.blockedNotOfficial).toString(),
                    accent = ShieldColors.Amber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Protection Mode Selector
        item {
            ShieldCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "وضع الحماية",
                        color = ShieldColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterMode.entries.forEach { mode ->
                            val selected = settings.filterMode == mode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onModeSelected(mode) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) ShieldColors.EmeraldContainer else ShieldColors.SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ShieldColors.Emerald else ShieldColors.Border
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = mode.labelAr,
                                        color = if (selected) ShieldColors.EmeraldLight else ShieldColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (mode == FilterMode.BLOCKLIST) {
                                            "حظر الإباحية والمشبوهة والإعلانات"
                                        } else {
                                            "حجب كل شيء عدا المواقع الرسمية"
                                        },
                                        color = ShieldColors.TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Protection Switches
        item {
            ShieldCard {
                Column {
                    Text(
                        text = "قواعد الحظر الفورية",
                        color = ShieldColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    ToggleSettingRow(
                        icon = Icons.Rounded.GppBad,
                        iconTint = ShieldColors.Rose,
                        title = "حجب المواقع الإباحية",
                        subtitle = "حظر النطاقات الإباحية والكلمات الدلالية والامتدادات مثل .xxx و .adult",
                        checked = settings.blockAdult,
                        onCheckedChange = onToggleAdult
                    )
                    HorizontalDivider(color = ShieldColors.Border, modifier = Modifier.padding(vertical = 4.dp))
                    ToggleSettingRow(
                        icon = Icons.Rounded.PublicOff,
                        iconTint = ShieldColors.Amber,
                        title = "حجب المواقع غير الرسمية والمشبوهة",
                        subtitle = "حظر المواقع المقلدة والتصيد والنسخ المعدّلة والروابط المختصرة الخطرة",
                        checked = settings.blockUnofficial,
                        onCheckedChange = onToggleUnofficial
                    )
                    HorizontalDivider(color = ShieldColors.Border, modifier = Modifier.padding(vertical = 4.dp))
                    ToggleSettingRow(
                        icon = Icons.Rounded.Block,
                        iconTint = ShieldColors.Sky,
                        title = "الحماية العائلية القصوى (AdGuard Family)",
                        subtitle = "يضيف SafeSearch وحجب إضافي للمواقع الإباحية بجانب dns.adguard.com",
                        checked = settings.dnsPreset == DnsPreset.ADGUARD_FAMILY,
                        onCheckedChange = onToggleFamilyDns
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    ShieldCard(
        modifier = modifier,
        containerColor = ShieldColors.Surface,
        borderColor = accent.copy(alpha = 0.25f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = ShieldColors.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
