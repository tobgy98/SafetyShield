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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.safetyshield.blocker.data.FilterSettings
import com.safetyshield.blocker.filter.BuiltInRules
import com.safetyshield.blocker.ui.components.LtrDomainText
import com.safetyshield.blocker.ui.components.ShieldCard
import com.safetyshield.blocker.ui.theme.ShieldColors

@Composable
fun ListsScreen(
    settings: FilterSettings,
    onAddBlocked: (String) -> Boolean,
    onRemoveBlocked: (String) -> Unit,
    onAddAllowed: (String) -> Boolean,
    onRemoveAllowed: (String) -> Unit,
    onResetAllowlist: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Blocklist, 1 = Allowlist
    var inputText by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    val domains = if (selectedTab == 0) {
        settings.customBlocklist.sorted()
    } else {
        settings.customAllowlist.sorted()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "قوائم المواقع",
                    color = ShieldColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "يتضمن التطبيق ${BuiltInRules.ruleCountSummary} قاعدة مدمجة جاهزة لحجب الإباحية والمواقع غير الرسمية",
                    color = ShieldColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Segmented Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SegmentTab(
                    label = "المحظورة يدوياً (${settings.customBlocklist.size})",
                    selected = selectedTab == 0,
                    activeColor = ShieldColors.Rose,
                    onClick = {
                        selectedTab = 0
                        inputError = null
                    },
                    modifier = Modifier.weight(1f)
                )
                SegmentTab(
                    label = "الرسمية المسموحة (${settings.customAllowlist.size})",
                    selected = selectedTab == 1,
                    activeColor = ShieldColors.Emerald,
                    onClick = {
                        selectedTab = 1
                        inputError = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Add Domain Input Card
        item {
            ShieldCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (selectedTab == 0) {
                            "إضافة موقع للحظر (مثال: badsite.com)"
                        } else {
                            "إضافة موقع رسمي مسموح (مثال: gov.sa)"
                        },
                        color = ShieldColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = {
                                inputText = it
                                inputError = null
                            },
                            placeholder = { Text("https://example.com") },
                            singleLine = true,
                            isError = inputError != null,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (selectedTab == 0) ShieldColors.Rose else ShieldColors.Emerald,
                                unfocusedBorderColor = ShieldColors.Border,
                                focusedTextColor = ShieldColors.TextPrimary,
                                unfocusedTextColor = ShieldColors.TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val ok = if (selectedTab == 0) {
                                    onAddBlocked(inputText)
                                } else {
                                    onAddAllowed(inputText)
                                }
                                if (ok) {
                                    inputText = ""
                                    inputError = null
                                } else {
                                    inputError = "يرجى إدخال اسم نطاق صحيح"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedTab == 0) ShieldColors.Rose else ShieldColors.Emerald,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "إضافة")
                        }
                    }
                    if (inputError != null) {
                        Text(inputError!!, color = ShieldColors.Rose, fontSize = 12.sp)
                    }
                    if (selectedTab == 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تُستخدم هذه القائمة في وضع «المواقع الرسمية فقط»",
                                color = ShieldColors.TextMuted,
                                fontSize = 11.sp
                            )
                            TextButton(onClick = onResetAllowlist) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = ShieldColors.Sky
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("استعادة الافتراضية", color = ShieldColors.Sky, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        if (domains.isEmpty()) {
            item {
                ShieldCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (selectedTab == 0) Icons.Rounded.Block else Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = ShieldColors.TextMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (selectedTab == 0) {
                                "لا توجد مواقع مضافة للحظر اليدوي بعد"
                            } else {
                                "القائمة المسموحة فارغة حالياً"
                            },
                            color = ShieldColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            items(domains, key = { "${selectedTab}_$it" }) { domain ->
                ShieldCard(
                    containerColor = ShieldColors.Surface,
                    borderColor = ShieldColors.Border
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (selectedTab == 0) Icons.Rounded.Block else Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = if (selectedTab == 0) ShieldColors.Rose else ShieldColors.EmeraldLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        LtrDomainText(
                            text = domain,
                            color = ShieldColors.TextPrimary,
                            fontSize = 14,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (selectedTab == 0) onRemoveBlocked(domain)
                                else onRemoveAllowed(domain)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف",
                                tint = ShieldColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) activeColor.copy(alpha = 0.16f) else ShieldColors.Surface,
        border = BorderStroke(1.dp, if (selected) activeColor else ShieldColors.Border)
    ) {
        Text(
            text = label,
            color = if (selected) activeColor else ShieldColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
        )
    }
}
