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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
    onAgreementClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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
            item {
                OfficialBrandBanner(
                    title = if (currentUserName.isBlank() || currentUserName == "مستخدم ميثاق") {
                        "أهلاً بك في ميثاق"
                    } else {
                        "مرحباً، $currentUserName"
                    },
                    subtitle = "اتفاق موثّق.. حق محفوظ.. بلا شهود — توثيق الأطراف، المبالغ، الشهود، والبصمة المشفرة.",
                    badgeText = "دخول فوري • حفظ محلي آمن"
                )
            }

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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onViewAllAgreementsClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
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
                                text = "سجل المواثيق",
                                color = GoldMetallic,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenVerifyClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("quick_verify_button"),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "التحقق والخزنة",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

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
                                    text = "جارٍ تحميل المواثيق المحلية…",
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
}
