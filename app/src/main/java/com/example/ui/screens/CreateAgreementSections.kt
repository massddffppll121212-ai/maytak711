package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.crypto.AgreementHasher
import com.example.model.AgreementType
import com.example.model.CurrencyCode
import com.example.ui.theme.CrimsonRejected
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldMetallic
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary

@Composable
internal fun SectionPartiesCard(
    party1Name: String,
    onParty1NameChange: (String) -> Unit,
    party1Phone: String,
    onParty1PhoneChange: (String) -> Unit,
    party1Role: String,
    onParty1RoleChange: (String) -> Unit,
    party1IdBitmap: Bitmap?,
    party1IdUri: Uri?,
    onOpenP1Capture: () -> Unit,
    onClearP1Id: () -> Unit,
    party2Name: String,
    onParty2NameChange: (String) -> Unit,
    party2Phone: String,
    onParty2PhoneChange: (String) -> Unit,
    party2Role: String,
    onParty2RoleChange: (String) -> Unit,
    party2IdBitmap: Bitmap?,
    party2IdUri: Uri?,
    onOpenP2Capture: () -> Unit,
    onClearP2Id: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_parties_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, GoldMetallic.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitleHeader(
                number = "1",
                title = "خانة رقم 1: تسجيل بيانات الأطراف",
                subtitle = "بيانات الطرف الأول والطرف الثاني مع الصفة وتصوير الهوية"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "🔹 الطرف الأول (بياناتك أو المنشئ)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = GoldMetallic
            )

            OutlinedTextField(
                value = party1Name,
                onValueChange = onParty1NameChange,
                label = { Text("اسم الطرف الأول الكامل *") },
                placeholder = { Text("مثال: خالد محمد المطاع") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party1_name_input")
            )

            OutlinedTextField(
                value = party1Phone,
                onValueChange = onParty1PhoneChange,
                label = { Text("رقم هاتف الطرف الأول *") },
                placeholder = { Text("مثال: 0501234567 أو +966...") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party1_phone_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = party1Role,
                    onValueChange = onParty1RoleChange,
                    label = { Text("مربع صفة الطرف الأول *") },
                    placeholder = { Text("مثلاً: متسلف، مديون، دائن، مقرض، شريك، عامل...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("party1_role_input")
                )

                IdCaptureSmallBox(
                    label = "هوية الطرف 1",
                    bitmap = party1IdBitmap,
                    uri = party1IdUri,
                    onOpenDialog = onOpenP1Capture,
                    onClear = onClearP1Id,
                    modifier = Modifier.testTag("party1_camera_box")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = "🔹 الطرف الثاني",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = GoldMetallic
            )

            OutlinedTextField(
                value = party2Name,
                onValueChange = onParty2NameChange,
                label = { Text("اسم الطرف الثاني الكامل *") },
                placeholder = { Text("مثال: عبد الله أحمد السعيد") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party2_name_input")
            )

            OutlinedTextField(
                value = party2Phone,
                onValueChange = onParty2PhoneChange,
                label = { Text("رقم هاتف الطرف الثاني *") },
                placeholder = { Text("مثال: 0551234567 أو +967...") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party2_phone_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = party2Role,
                    onValueChange = onParty2RoleChange,
                    label = { Text("مربع صفة الطرف الثاني *") },
                    placeholder = { Text("مثلاً: مديون، متسلف، مستأجر، عامل، كفيل...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("party2_role_input")
                )

                IdCaptureSmallBox(
                    label = "هوية الطرف 2",
                    bitmap = party2IdBitmap,
                    uri = party2IdUri,
                    onOpenDialog = onOpenP2Capture,
                    onClear = onClearP2Id,
                    modifier = Modifier.testTag("party2_camera_box")
                )
            }
        }
    }
}

@Composable
internal fun SectionAgreementDetailsCard(
    selectedType: AgreementType,
    onTypeSelected: (AgreementType) -> Unit,
    agreementText: String,
    onAgreementTextChange: (String) -> Unit,
    amountInput: String,
    onAmountInputChange: (String) -> Unit,
    selectedCurrency: CurrencyCode,
    onCurrencySelected: (CurrencyCode) -> Unit,
    amountInArabicWords: String,
    agreementDate: String,
    onAgreementDateChange: (String) -> Unit,
    agreementTime: String,
    onAgreementTimeChange: (String) -> Unit,
    dueDate: String,
    onDueDateChange: (String) -> Unit,
    noteInput: String,
    onNoteInputChange: (String) -> Unit,
    onPickAgreementDate: () -> Unit,
    onPickAgreementTime: () -> Unit,
    onPickDueDate: () -> Unit
) {
    var showTypePickerMenu by remember { mutableStateOf(false) }
    var showCurrencyMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_agreement_details_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, GoldMetallic.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitleHeader(
                number = "2",
                title = "خانة رقم 2: كتابة الاتفاق وتفاصيل المبالغ والتواريخ",
                subtitle = "نص الاتفاق، نوع الميثاق بضغطة زر، والمبلغ مع كتابته بالحروف أوتوماتيكياً"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showTypePickerMenu = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("agreement_type_selector_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.5.dp, GoldMetallic)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = GoldMetallic)
                            Text(
                                text = "نوع الاتفاق: ${selectedType.arabicLabel}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = GoldMetallic
                            )
                        }
                        Text(
                            text = "تغيير ▼",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldMetallic
                        )
                    }
                }

                DropdownMenu(
                    expanded = showTypePickerMenu,
                    onDismissRequest = { showTypePickerMenu = false }
                ) {
                    AgreementType.entries.forEach { typeItem ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = typeItem.arabicLabel,
                                    fontWeight = if (selectedType == typeItem) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedType == typeItem) GoldMetallic else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onTypeSelected(typeItem)
                                showTypePickerMenu = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = agreementText,
                onValueChange = onAgreementTextChange,
                label = { Text("كتابة نص الاتفاق والبنود بالتفصيل *") },
                placeholder = {
                    Text("اكتب هنا بنود الاتفاق والالتزامات المتبادلة بدقة، مثال:\nاتفق الطرفان على أن يدفع الطرف الأول للطرف الثاني مبلغ وقدره...")
                },
                minLines = 4,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agreement_text_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        val normalized = raw.replace(',', '.')
                        if (normalized.all { ch -> ch.isDigit() || ch == '.' } && normalized.count { it == '.' } <= 1) {
                            onAmountInputChange(normalized.take(15))
                        }
                    },
                    label = { Text("خانة كتابة المبلغ *") },
                    placeholder = { Text("مثال: 5000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("amount_number_input")
                )

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { showCurrencyMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("currency_selector_button"),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.8f))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = selectedCurrency.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = GoldMetallic
                            )
                            Text(
                                text = selectedCurrency.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showCurrencyMenu,
                        onDismissRequest = { showCurrencyMenu = false }
                    ) {
                        CurrencyCode.entries.forEach { cur ->
                            DropdownMenuItem(
                                text = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(cur.symbol, fontWeight = FontWeight.Bold, color = GoldMetallic)
                                        Text(cur.arabicLabel)
                                    }
                                },
                                onClick = {
                                    onCurrencySelected(cur)
                                    showCurrencyMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tafqeet_auto_box"),
                shape = MaterialTheme.shapes.medium,
                color = NavyPrimary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = GoldMetallic, modifier = Modifier.size(16.dp))
                        Text(
                            text = "مربع كتابة المبلغ بالحروف أوتوماتيكياً:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = GoldMetallic
                        )
                    }

                    if (amountInArabicWords.isNotBlank()) {
                        Text(
                            text = amountInArabicWords,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "اكتب المبلغ في الخانة أعلاه ليتم تفقيطه وكتابته بالحروف فوراً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = agreementDate,
                    onValueChange = onAgreementDateChange,
                    label = { Text("تاريخ الاتفاق *") },
                    trailingIcon = {
                        TextButton(onClick = onPickAgreementDate) {
                            Text("تغيير", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                OutlinedTextField(
                    value = agreementTime,
                    onValueChange = onAgreementTimeChange,
                    label = { Text("الوقت *") },
                    trailingIcon = {
                        TextButton(onClick = onPickAgreementTime) {
                            Text("تغيير", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = dueDate,
                onValueChange = onDueDateChange,
                label = { Text("تاريخ السداد / إنهاء الاتفاق") },
                placeholder = { Text("مثال: 2026-12-31") },
                trailingIcon = {
                    TextButton(onClick = onPickDueDate) {
                        Text("اختيار", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = noteInput,
                onValueChange = onNoteInputChange,
                label = { Text("مربع ملاحظة (اختياري)") },
                placeholder = { Text("أي ملاحظات إضافية، سندات ضمان، طريقة التسليم، إلخ...") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_input")
            )
        }
    }
}

@Composable
internal fun SectionWitnessesCard(
    witness1Name: String,
    onWitness1NameChange: (String) -> Unit,
    witness1Phone: String,
    onWitness1PhoneChange: (String) -> Unit,
    witness1IdBitmap: Bitmap?,
    witness1IdUri: Uri?,
    onOpenW1Capture: () -> Unit,
    onClearW1Id: () -> Unit,
    witness2Name: String,
    onWitness2NameChange: (String) -> Unit,
    witness2Phone: String,
    onWitness2PhoneChange: (String) -> Unit,
    witness2IdBitmap: Bitmap?,
    witness2IdUri: Uri?,
    onOpenW2Capture: () -> Unit,
    onClearW2Id: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_witnesses_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, GoldMetallic.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitleHeader(
                number = "3",
                title = "خانة رقم 3: الشهود",
                subtitle = "الشاهد الأول والشاهد الثاني مع الاسم ورقم الهاتف وتصوير الهوية (اختياري)"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "🔹 الشاهد الأول",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = GoldMetallic
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = witness1Name,
                        onValueChange = onWitness1NameChange,
                        label = { Text("اسم الشاهد الأول") },
                        placeholder = { Text("مثال: سالم ناصر العتيبي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = witness1Phone,
                        onValueChange = onWitness1PhoneChange,
                        label = { Text("رقم هاتف الشاهد الأول") },
                        placeholder = { Text("05XXXXXXXX") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                IdCaptureSmallBox(
                    label = "هوية شاهد 1",
                    bitmap = witness1IdBitmap,
                    uri = witness1IdUri,
                    onOpenDialog = onOpenW1Capture,
                    onClear = onClearW1Id,
                    modifier = Modifier.testTag("witness1_camera_box")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = "🔹 الشاهد الثاني",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = GoldMetallic
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = witness2Name,
                        onValueChange = onWitness2NameChange,
                        label = { Text("اسم الشاهد الثاني") },
                        placeholder = { Text("مثال: فهد عبد الرحمن القحطاني") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = witness2Phone,
                        onValueChange = onWitness2PhoneChange,
                        label = { Text("رقم هاتف الشاهد الثاني") },
                        placeholder = { Text("05XXXXXXXX") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                IdCaptureSmallBox(
                    label = "هوية شاهد 2",
                    bitmap = witness2IdBitmap,
                    uri = witness2IdUri,
                    onOpenDialog = onOpenW2Capture,
                    onClear = onClearW2Id,
                    modifier = Modifier.testTag("witness2_camera_box")
                )
            }
        }
    }
}

internal data class FingerprintCardSlot(
    val roleTitle: String,
    val personName: String,
    val personRole: String,
    val personPhone: String,
    val bioCode: String?,
    val methodLabel: String?,
    val onPlaceFingerprint: () -> Unit,
    val onCopyLink: () -> Unit,
    val onShareWhatsApp: () -> Unit
)

@Composable
internal fun SectionFingerprintsCard(
    slots: List<FingerprintCardSlot>,
    onShareAllWhatsApp: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_fingerprint_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, GoldMetallic.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitleHeader(
                number = "4",
                title = "خانة رقم 4: التوثيق ببصمة الإصبع",
                subtitle = "وضع البصمة، حفظها في شريحة الأمان، نسخ رابط البصمة، والمشاركة عبر واتساب"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = NavyPrimary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = GoldMetallic, modifier = Modifier.size(18.dp))
                    Text(
                        text = "مكان الحفظ: تُحفظ كل بصمة ورابط التحقق الخاص بها داخل سجل الميثاق في الجهاز، وتظهر هنا وفي «تفاصيل الميثاق» وشاشة «التحقق» لإرسالها للأطراف والشهود عبر واتساب.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            slots.forEach { slot ->
                FingerprintItemCard(slot)
            }

            Button(
                onClick = onShareAllWhatsApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_all_fingerprints_whatsapp_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF25D366),
                    contentColor = Color.White
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("إرسال جميع البصمات والروابط للأطراف والشهود عبر واتساب", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionTitleHeader(
    number: String,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = GoldMetallic,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NavyDeep
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IdCaptureSmallBox(
    label: String,
    bitmap: Bitmap?,
    uri: Uri?,
    onOpenDialog: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(72.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { if (bitmap == null && uri == null) onOpenDialog() },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            1.dp,
            if (bitmap != null || uri != null) EmeraldVerified else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                            .background(CrimsonRejected, CircleShape)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "حذف", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                uri != null -> {
                    AsyncImage(
                        model = uri,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                            .background(CrimsonRejected, CircleShape)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "حذف", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddAPhoto,
                            contentDescription = "تصوير هوية",
                            tint = GoldMetallic,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "الهوية 📷",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FingerprintItemCard(slot: FingerprintCardSlot) {
    val isSaved = !slot.bioCode.isNullOrBlank()
    val verifyLink = slot.bioCode?.let { AgreementHasher.formatVerifyLink(it) }
    val waDigits = AgreementHasher.normalizeWhatsAppDigits(slot.personPhone)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (isSaved) EmeraldVerified.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(
            1.dp,
            if (isSaved) EmeraldVerified.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "بصمة إصبع: ${slot.roleTitle}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldMetallic
                    )
                    Text(
                        text = "${slot.personName} (${slot.personRole})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = slot.onPlaceFingerprint,
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) EmeraldVerified else GoldMetallic,
                        contentColor = if (isSaved) Color.White else NavyDeep
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSaved) "إعادة البصمة" else "ضع البصمة 👆",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = if (isSaved) EmeraldVerified.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isSaved) EmeraldVerified.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = if (isSaved) EmeraldVerified else GoldMetallic,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isSaved) {
                                "مربع حفظ البصمة ✓ محفوظة في سجل الميثاق"
                            } else {
                                "مربع حفظ البصمة (بانتظار الضغط على «ضع البصمة»)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSaved) EmeraldVerified else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isSaved) {
                                val methodText = if (slot.methodLabel == "DEVICE_PASSKEY_KEYSTORE") "Passkey محمي" else "توقيع بيومتري"
                                "الرمز: ${slot.bioCode} • الوسيلة: $methodText"
                            } else {
                                "تُحفظ البصمة رقمياً في قاعدة بيانات التطبيق وملف الميثاق."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = if (isSaved) GoldMetallic.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isSaved) GoldMetallic.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, tint = GoldMetallic, modifier = Modifier.size(16.dp))
                        Text(
                            text = "مربع حفظ رابط التحقق:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = GoldMetallic
                        )
                    }
                    Text(
                        text = verifyLink ?: "يظهر هنا تلقائياً بصيغة https://meethaq.app/verify/BIO-... فور وضع البصمة",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSaved) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = if (isSaved) 0.65f else 0.30f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (waDigits.isNotBlank()) {
                            "خانة واتساب (${slot.roleTitle}): ${slot.personPhone}"
                        } else {
                            "خانة واتساب (${slot.roleTitle}): اختر جهة الاتصال في واتساب أو أدخل الرقم في الخانة 1/3"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = slot.onCopyLink,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, GoldMetallic)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = GoldMetallic, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخ رابط البصمة", style = MaterialTheme.typography.labelMedium, color = GoldMetallic)
                        }

                        Button(
                            onClick = slot.onShareWhatsApp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSaved) Color(0xFF25D366) else Color(0xFF25D366).copy(alpha = 0.65f),
                                contentColor = Color.White
                            ),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إرسال واتساب", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
