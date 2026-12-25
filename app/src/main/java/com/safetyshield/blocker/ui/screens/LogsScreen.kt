package com.safetyshield.blocker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safetyshield.blocker.data.BlockReason
import com.safetyshield.blocker.data.BlockedLogEntry
import com.safetyshield.blocker.ui.components.LtrDomainText
import com.safetyshield.blocker.ui.components.ShieldCard
import com.safetyshield.blocker.ui.components.StatusPill
import com.safetyshield.blocker.ui.theme.ShieldColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    logs: List<BlockedLogEntry>,
    onAllowDomain: (String) -> Unit,
    onClearLogs: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf<BlockReason?>(null) }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val filteredLogs = remember(logs, selectedFilter) {
        if (selectedFilter == null) logs else logs.filter { it.reason == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "سجل المواقع المحجوبة",
                        color = ShieldColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "آخر ${logs.size} محاولة تم إيقافها محلياً",
                        color = ShieldColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                if (logs.isNotEmpty()) {
                    IconButton(onClick = onClearLogs) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "مسح السجل",
                            tint = ShieldColors.Rose
                        )
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill(
                    label = "الكل",
                    selected = selectedFilter == null,
                    color = ShieldColors.EmeraldLight,
                    onClick = { selectedFilter = null }
                )
                FilterChipPill(
                    label = "إباحي",
                    selected = selectedFilter == BlockReason.ADULT,
                    color = ShieldColors.Rose,
                    onClick = { selectedFilter = BlockReason.ADULT }
                )
                FilterChipPill(
                    label = "غير رسمي",
                    selected = selectedFilter == BlockReason.UNOFFICIAL,
                    color = ShieldColors.Amber,
                    onClick = { selectedFilter = BlockReason.UNOFFICIAL }
                )
                FilterChipPill(
                    label = "يدوي",
                    selected = selectedFilter == BlockReason.CUSTOM_BLOCK,
                    color = ShieldColors.Sky,
                    onClick = { selectedFilter = BlockReason.CUSTOM_BLOCK }
                )
                FilterChipPill(
                    label = "خارج الرسمية",
                    selected = selectedFilter == BlockReason.NOT_IN_ALLOWLIST,
                    color = ShieldColors.TextSecondary,
                    onClick = { selectedFilter = BlockReason.NOT_IN_ALLOWLIST }
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                ShieldCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = ShieldColors.TextMuted,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "لا توجد محاولات محجوبة مسجلة حالياً",
                            color = ShieldColors.TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { entry ->
                val (badgeColor, badgeBg) = when (entry.reason) {
                    BlockReason.ADULT -> ShieldColors.Rose to ShieldColors.RoseContainer
                    BlockReason.UNOFFICIAL -> ShieldColors.Amber to ShieldColors.AmberContainer
                    BlockReason.CUSTOM_BLOCK -> ShieldColors.Sky to ShieldColors.SkyContainer
                    else -> ShieldColors.TextSecondary to ShieldColors.SurfaceElevated
                }

                ShieldCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = entry.reason.labelAr,
                                color = badgeColor,
                                containerColor = badgeBg
                            )
                            Text(
                                text = timeFormat.format(Date(entry.timestampMs)),
                                color = ShieldColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LtrDomainText(
                                text = entry.domain,
                                color = ShieldColors.TextPrimary,
                                fontSize = 14,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onAllowDomain(entry.domain) }) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = ShieldColors.EmeraldLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = " سماح",
                                    color = ShieldColors.EmeraldLight,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) color.copy(alpha = 0.2f) else ShieldColors.Surface,
        border = BorderStroke(1.dp, if (selected) color else ShieldColors.Border)
    ) {
        Text(
            text = label,
            color = if (selected) color else ShieldColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}
