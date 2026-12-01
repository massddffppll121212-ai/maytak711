package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Agreement
import com.example.model.UiState
import com.example.ui.components.AgreementCard
import com.example.ui.components.EmptyVaultCard
import com.example.ui.components.OfficialBrandBanner
import com.example.ui.theme.GoldMetallic
import com.example.ui.theme.NavyDeep

@Composable
fun DashboardScreen(
    agreementsState: UiState<List<Agreement>>,
    currentUserName: String,
    currentUserEmail: String,
    currentUserPhone: String,
    currentUserId: String,
    onCreateAgreementClick: () -> Unit,
    onViewAllAgreementsClick: () -> Unit,
    onOpenVerifyClick: () -> Unit,
    onOpenAccountClick: () -> Unit,
    onOpenInviteToken: (String) -> Unit,
    onAgreementClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showInviteDialog by remember { mutableStateOf(false) }
    var inviteInput by remember { mutableStateOf("") }
    var inviteInputError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Unified Brand Header
            item {
                OfficialBrandBanner(
                    title = "مرحباً، $currentUserName",
                    subtitle = "اتفاق موثّق.. حق محفوظ.. بلا شهود — توثيق الأطراف، المبالغ، الشهود، والبصمة المشفرة.",
                    badgeText = "منصة ميثاق الموحدة"
                )
            }

            // 2. Single Primary Action Button (Unified button replacing all scattered buttons)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCreateAgreementClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("dashboard_create_agreement_button"),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldMetallic,
                            contentColor = NavyDeep
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "بدء كتابة وتوثيق ميثاق جديد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Clean secondary navigation row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onViewAllAgreementsClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("quick_agreements_button"),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = GoldMetallic,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "سجل المواثيق السابقة",
                                color = GoldMetallic,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                inviteInput = ""
                                inviteInputError = null
                                showInviteDialog = true
                            },
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("quick_open_invite_button"),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "فتح دعوة",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 3. Agreements Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المواثيق المسجلة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onViewAllAgreementsClick) {
                        Text(
                            text = "عرض الكل",
                            color = GoldMetallic,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            when (agreementsState) {
                is UiState.Loading -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = GoldMetallic,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = "جارٍ مزامنة المواثيق…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "خطأ",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = agreementsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val all = agreementsState.data
                    if (all.isEmpty()) {
                        item {
                            EmptyVaultCard(
                                title = "لا توجد مواثيق مسجلة حتى الآن",
                                subtitle = "ابدأ الآن بالضغط على زر «بدء كتابة وتوثيق ميثاق جديد» بالأعلى لتوثيق اتفاقك بالبصمة.",
                                actionButton = {
                                    Button(
                                        onClick = onCreateAgreementClick,
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep)
                                    ) {
                                        Text("كتابة ميثاق جديد", fontWeight = FontWeight.Bold)
                                    }
                                }
                            )
                        }
                    } else {
                        items(all, key = { it.id }) { agreement ->
                            AgreementCard(
                                agreement = agreement,
                                currentUserEmail = currentUserEmail,
                                currentUserId = currentUserId,
                                currentUserPhone = currentUserPhone,
                                onClick = { onAgreementClick(agreement.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = {
                Text(
                    text = "فتح ميثاق عبر رمز الدعوة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أدخل رمز الدعوة أو الرابط المستلم من الطرف الآخر لمعاينة الميثاق وتوقيعه:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = inviteInput,
                        onValueChange = {
                            inviteInput = it
                            inviteInputError = null
                        },
                        label = { Text("رمز الدعوة أو الرابط") },
                        placeholder = { Text("مثال: INV-XXXXXXXXXX") },
                        isError = inviteInputError != null,
                        supportingText = inviteInputError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val token = extractTokenFromInput(inviteInput)
                        if (token.isBlank()) {
                            inviteInputError = "يرجى إدخال رمز دعوة صحيح"
                        } else {
                            showInviteDialog = false
                            onOpenInviteToken(token)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep)
                ) {
                    Text("معاينة الميثاق", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

private fun extractTokenFromInput(input: String): String {
    val trimmed = input.trim()
    return when {
        trimmed.contains("/invite/") -> trimmed.substringAfterLast("/invite/").substringBefore("?").trim()
        trimmed.contains("token=") -> trimmed.substringAfter("token=").substringBefore("&").trim()
        else -> trimmed
    }
}
