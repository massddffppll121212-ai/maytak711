package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.crypto.AgreementHasher
import com.example.model.Agreement
import com.example.model.Invitation
import com.example.model.ThemePreference
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VaultDocument
import com.example.ui.components.AgreementStatusBadge
import com.example.ui.components.PhoneCountryPickerField
import com.example.ui.components.PhoneNumberHelper
import com.example.ui.theme.CrimsonRejected
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldMetallic
import com.example.ui.theme.NavyDeep
import com.example.ui.viewmodel.ActionFeedback

fun extractInviteToken(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val marker = "/invite/"
    val extracted = when {
        trimmed.contains(marker, ignoreCase = true) ->
            trimmed.substringAfter(marker).substringBefore("?").substringBefore("#").trimEnd('/')
        trimmed.startsWith("meethaq://invite/", ignoreCase = true) ->
            trimmed.substringAfter("meethaq://invite/").substringBefore("?").trimEnd('/')
        else -> trimmed
    }
    return extracted.takeIf { it.length >= 16 && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
}

fun extractBioVerifyCode(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val extracted = when {
        trimmed.contains("/verify/", ignoreCase = true) ->
            trimmed.substringAfter("/verify/", "")
                .substringBefore("?")
                .substringBefore("#")
                .trimEnd('/')
        trimmed.startsWith("meethaq://verify/", ignoreCase = true) ->
            trimmed.substringAfter("meethaq://verify/", "")
                .substringBefore("?")
                .substringBefore("#")
                .trimEnd('/')
        else -> trimmed
    }.trim()
    if (extracted.isEmpty()) return null
    return if (extracted.startsWith("bio_", ignoreCase = true) &&
        (extracted.drop(4).startsWith("BIO-", ignoreCase = true) ||
            extracted.drop(4).startsWith("cred_", ignoreCase = true) ||
            extracted.drop(4).startsWith("MTH-", ignoreCase = true))
    ) {
        extracted.drop(4)
    } else {
        extracted
    }
}

private fun findMatchedAgreementAndSigner(
    agreements: List<Agreement>,
    rawQuery: String
): Pair<Agreement, String?>? {
    val query = extractBioVerifyCode(rawQuery) ?: rawQuery.trim()
    if (query.isBlank()) return null

    agreements.forEach { ag ->
        if (ag.agreementCode.equals(query, ignoreCase = true) ||
            ag.contentHash.equals(query, ignoreCase = true) ||
            ag.approvedHash.equals(query, ignoreCase = true) ||
            ag.id.equals(query, ignoreCase = true)
        ) {
            return ag to null
        }
        val matchedParty = ag.parties.firstOrNull { p ->
            p.signatureHash.equals(query, ignoreCase = true) ||
                p.credentialId.equals(query, ignoreCase = true)
        }
        if (matchedParty != null) {
            return ag to "${matchedParty.name} (${matchedParty.role})"
        }
        val matchedWitness = ag.witnesses.firstOrNull { w ->
            w.signatureHash.equals(query, ignoreCase = true) ||
                w.credentialId.equals(query, ignoreCase = true)
        }
        if (matchedWitness != null) {
            return ag to "${matchedWitness.name} (شاهد)"
        }
    }
    return null
}

@Composable
fun VerifyScreen(
    agreementsState: UiState<List<Agreement>>,
    vaultState: UiState<List<VaultDocument>>,
    invitationsState: UiState<List<Invitation>>,
    actionFeedback: ActionFeedback,
    onOpenAgreement: (String) -> Unit,
    onAddVaultDocument: (title: String, category: String, referenceCode: String, notes: String?) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    onConsumeInitialQuery: () -> Unit = {}
) {
    var codeOrHashInput by remember { mutableStateOf("") }
    var verificationResult by remember { mutableStateOf<Pair<Agreement, Boolean>?>(null) }
    var matchedSignerLabel by remember { mutableStateOf<String?>(null) }
    var searchedNotFound by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(initialQuery, agreementsState) {
        if (initialQuery.isNotBlank() && agreementsState is UiState.Success) {
            val cleaned = extractBioVerifyCode(initialQuery) ?: initialQuery.trim()
            codeOrHashInput = cleaned
            val found = findMatchedAgreementAndSigner(agreementsState.data, cleaned)
            if (found != null) {
                verificationResult = found.first to AgreementHasher.verifyAgreementIntegrity(found.first)
                matchedSignerLabel = found.second
                searchedNotFound = false
            } else {
                verificationResult = null
                matchedSignerLabel = null
                searchedNotFound = true
            }
            onConsumeInitialQuery()
        }
    }

    var showAddVaultDialog by remember { mutableStateOf(false) }
    var vTitle by remember { mutableStateOf("") }
    var vCategory by remember { mutableStateOf("إيصال مالي") }
    var vRef by remember { mutableStateOf("") }
    var vNotes by remember { mutableStateOf("") }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (actionFeedback is ActionFeedback.Success) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = EmeraldVerified.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = actionFeedback.message,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearFeedback) { Text("إغلاق") }
                    }
                }
            } else if (actionFeedback is ActionFeedback.Error) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            actionFeedback.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearFeedback) { Text("إغلاق") }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = GoldMetallic,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "التحقق التشفيري من سلامة الميثاق",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "أدخل رقم الميثاق (MTH-2026-...) أو رمز/رابط البصمة (BIO-... / https://meethaq.app/verify/...) أو بصمة SHA-256 للتحقق من سلامة الوثيقة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = codeOrHashInput,
                onValueChange = {
                    codeOrHashInput = it
                    searchedNotFound = false
                    verificationResult = null
                    matchedSignerLabel = null
                },
                label = { Text("رقم الميثاق، رمز البصمة BIO-...، أو رابط التحقق") },
                placeholder = { Text("BIO-..., MTH-2026-..., أو رابط التحقق الكامل") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_code_input"),
                shape = MaterialTheme.shapes.medium
            )

            Button(
                onClick = {
                    val list = (agreementsState as? UiState.Success)?.data.orEmpty()
                    val found = findMatchedAgreementAndSigner(list, codeOrHashInput)
                    if (found != null) {
                        verificationResult = found.first to AgreementHasher.verifyAgreementIntegrity(found.first)
                        matchedSignerLabel = found.second
                        searchedNotFound = false
                    } else {
                        verificationResult = null
                        matchedSignerLabel = null
                        searchedNotFound = true
                    }
                },
                enabled = codeOrHashInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("verify_submit_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldMetallic,
                    contentColor = NavyDeep
                )
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("فحص ومطابقة البصمة الآن", fontWeight = FontWeight.Bold)
            }

            verificationResult?.let { (agreement, isValid) ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (isValid) EmeraldVerified.copy(alpha = 0.1f) else CrimsonRejected.copy(alpha = 0.1f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.5.dp, if (isValid) EmeraldVerified else CrimsonRejected)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isValid) Icons.Filled.Shield else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (isValid) EmeraldVerified else CrimsonRejected
                            )
                            Text(
                                text = if (isValid) {
                                    "تطابق تام — الوثيقة أصلية ولم تتعرض لأي تعديل"
                                } else {
                                    "عدم تطابق في البصمة الرقمية!"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isValid) EmeraldVerified else CrimsonRejected,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${agreement.agreementCode} • ${agreement.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (!matchedSignerLabel.isNullOrBlank()) {
                            Text(
                                text = "البصمة المطابقة تخص: $matchedSignerLabel ✓",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldVerified,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        AgreementStatusBadge(status = agreement.statusEnum)
                        Text(
                            text = "البصمة المحسوبة:\n${agreement.contentHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { onOpenAgreement(agreement.id) }) {
                            Text("فتح ملف الميثاق الكامل")
                        }
                    }
                }
            }

            if (searchedNotFound) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "لم يُعثر على ميثاق مطابق في السجل المحلي على هذا الجهاز.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // Personal Vault Section (Local Room Storage)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            Icon(Icons.Filled.FolderSpecial, contentDescription = null, tint = GoldMetallic)
                            Text("خزنتي الخاصة (Vault)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = {
                                vTitle = ""
                                vCategory = "إيصال مالي"
                                vRef = ""
                                vNotes = ""
                                showAddVaultDialog = true
                            },
                            modifier = Modifier.testTag("add_vault_doc_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("حفظ وثيقة")
                        }
                    }

                    when (vaultState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), color = GoldMetallic)
                        is UiState.Error -> Text(vaultState.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            if (vaultState.data.isEmpty()) {
                                Text(
                                    text = "احفظ إثباتاتك الخاصة وأرقام مراجع العقود وإيصالاتك هنا ببصمة SHA-256.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                vaultState.data.forEach { doc ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${doc.title} (${doc.category})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("مرجع: ${doc.referenceCode} • بصمة: ${doc.sha256Hash.take(18)}…", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                                        if (!doc.notes.isNullOrBlank()) {
                                            Text(doc.notes, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }

            // Local Share Links Log (if any)
            val invites = (invitationsState as? UiState.Success)?.data.orEmpty()
            if (invites.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.MailOutline, contentDescription = null, tint = GoldMetallic)
                            Text("روابط المشاركة الصادرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        invites.take(6).forEach { inv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.agreementTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${inv.purposeEnum.arabicLabel} • ${inv.inviteePhone.ifBlank { inv.agreementCode }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onOpenAgreement(inv.agreementId) }) {
                                    Text("فتح")
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (showAddVaultDialog) {
        AlertDialog(
            onDismissRequest = { showAddVaultDialog = false },
            title = { Text("حفظ وثيقة في الخزنة الخاصة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = vTitle, onValueChange = { vTitle = it.take(160) }, label = { Text("عنوان الوثيقة *") })
                    OutlinedTextField(value = vCategory, onValueChange = { vCategory = it.take(60) }, label = { Text("التصنيف *") })
                    OutlinedTextField(value = vRef, onValueChange = { vRef = it.take(64) }, label = { Text("الرمز المرجعي *") })
                    OutlinedTextField(value = vNotes, onValueChange = { vNotes = it.take(1000) }, label = { Text("ملاحظات (اختياري)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddVaultDialog = false
                        onAddVaultDocument(vTitle, vCategory, vRef, vNotes)
                    },
                    enabled = vTitle.trim().length >= 2 && vCategory.trim().length >= 2 && vRef.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep)
                ) { Text("حفظ وتشفير") }
            },
            dismissButton = {
                TextButton(onClick = { showAddVaultDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun ProfileSettingsScreen(
    displayName: String,
    photoUrl: String?,
    userProfile: UserProfile?,
    themePreference: ThemePreference,
    actionFeedback: ActionFeedback,
    onThemeSelected: (ThemePreference) -> Unit,
    onUpdateProfile: (fullName: String, phone: String) -> Unit,
    onPhoneVerified: (String) -> Unit,
    onPhotoSelected: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var localAvatarUri by remember(photoUrl) {
        mutableStateOf<Uri?>(photoUrl?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            localAvatarUri = uri
            onPhotoSelected(uri.toString())
        }
    }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var nameInput by remember(userProfile?.fullName, displayName) {
        mutableStateOf(userProfile?.fullName?.ifBlank { displayName } ?: displayName)
    }
    val initialDetected = remember(userProfile?.phone) {
        PhoneNumberHelper.detectCountryAndLocal(userProfile?.phone.orEmpty())
    }
    var editCountry by remember(userProfile?.phone) { mutableStateOf(initialDetected.first) }
    var phoneInput by remember(userProfile?.phone) { mutableStateOf(initialDetected.second) }

    var showVerifyPhoneDialog by remember { mutableStateOf(false) }
    var otpCountry by remember(userProfile?.phone) { mutableStateOf(initialDetected.first) }
    var otpPhoneInput by remember(userProfile?.phone) { mutableStateOf(initialDetected.second) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (actionFeedback is ActionFeedback.Success) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = EmeraldVerified.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = actionFeedback.message,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearFeedback) { Text("إغلاق") }
                    }
                }
            } else if (actionFeedback is ActionFeedback.Error) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            actionFeedback.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearFeedback) { Text("إغلاق") }
                    }
                }
            }

            // Local Profile Card (No Account Needed)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.size(62.dp).testTag("profile_avatar_button"),
                        shape = CircleShape,
                        color = GoldMetallic.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, GoldMetallic)
                    ) {
                        if (localAvatarUri != null) {
                            AsyncImage(
                                model = localAvatarUri,
                                contentDescription = "صورة الملف الشخصي",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.AddAPhoto, contentDescription = "اختيار صورة", tint = GoldMetallic)
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile?.fullName?.ifBlank { displayName } ?: displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(14.dp))
                            Text(
                                text = "حفظ محلي على الجهاز • يعمل بدون حساب",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldVerified,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    TextButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Text("تعديل")
                    }
                }
            }

            // Default Party 1 Phone Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = GoldMetallic)
                            Column {
                                Text("رقم الهاتف الافتراضي (اختياري)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = userProfile?.phone?.takeIf { it.isNotBlank() } ?: "غير مضاف بعد",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (userProfile?.phone?.isNotBlank() == true) EmeraldVerified.copy(alpha = 0.14f) else GoldMetallic.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (userProfile?.phone?.isNotBlank() == true) "محفوظ" else "اختياري",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (userProfile?.phone?.isNotBlank() == true) EmeraldVerified else GoldMetallic,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showVerifyPhoneDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("account_verify_phone_button"),
                        border = BorderStroke(1.dp, GoldMetallic)
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = GoldMetallic, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (userProfile?.phone?.isNotBlank() == true) "تحديث رقم الهاتف" else "إضافة رقم هاتف افتراضي",
                            color = GoldMetallic,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Theme Preference Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "مظهر التطبيق (الوضع الليلي والنهاري)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldMetallic
                    )
                    ThemePreference.entries.forEach { option ->
                        val icon = when (option) {
                            ThemePreference.SYSTEM -> Icons.Filled.SettingsBrightness
                            ThemePreference.LIGHT -> Icons.Filled.LightMode
                            ThemePreference.DARK -> Icons.Filled.DarkMode
                        }
                        Surface(
                            onClick = { onThemeSelected(option) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (themePreference == option) GoldMetallic.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.testTag("theme_option_${option.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(imageVector = icon, contentDescription = option.arabicLabel, tint = GoldMetallic)
                                    Text(text = option.arabicLabel, style = MaterialTheme.typography.bodyLarge)
                                }
                                RadioButton(
                                    selected = themePreference == option,
                                    onClick = { onThemeSelected(option) },
                                    colors = RadioButtonDefaults.colors(selectedColor = GoldMetallic)
                                )
                            }
                        }
                    }
                }
            }

            // Local Privacy & Security Info Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, GoldMetallic.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = GoldMetallic)
                        Text("الخصوصية والأمان المحلي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "• يعمل التطبيق مباشرة بدون تسجيل دخول أو حساب خارجي.\n" +
                            "• تُحفظ جميع المواثيق وسجلات الدفعات والنزاعات والخزنة محلياً داخل قاعدة بيانات الجهاز.\n" +
                            "• تُوثَّق البنود ببصمة تشفير SHA-256 ومفاتيح Android Keystore / البصمة البيومترية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showEditProfileDialog) {
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("تحديث الاسم والبيانات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(120) },
                        label = { Text("الاسم الكامل *") },
                        singleLine = true
                    )
                    PhoneCountryPickerField(
                        selectedCountry = editCountry,
                        onCountrySelected = { editCountry = it },
                        localPhone = phoneInput,
                        onLocalPhoneChange = { phoneInput = it },
                        label = "رقم الجوال (اختياري)",
                        testTagPrefix = "account_edit_phone"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditProfileDialog = false
                        val normalized = if (phoneInput.isNotBlank()) {
                            PhoneNumberHelper.buildE164(editCountry, phoneInput)
                        } else {
                            ""
                        }
                        onUpdateProfile(nameInput, normalized)
                    },
                    enabled = nameInput.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep)
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showVerifyPhoneDialog) {
        val activeOtpE164 = PhoneNumberHelper.buildE164(otpCountry, otpPhoneInput)
        AlertDialog(
            onDismissRequest = { showVerifyPhoneDialog = false },
            title = { Text("تحديث رقم الهاتف") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "أدخل رقم هاتفك بالصيغة الدولية لاستخدامه تلقائياً كرقم افتراضي للطرف الأول عند إنشاء ميثاق جديد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PhoneCountryPickerField(
                        selectedCountry = otpCountry,
                        onCountrySelected = { otpCountry = it },
                        localPhone = otpPhoneInput,
                        onLocalPhoneChange = { otpPhoneInput = it },
                        label = "رقم الهاتف",
                        testTagPrefix = "account_otp_phone"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVerifyPhoneDialog = false
                        onPhoneVerified(activeOtpE164)
                    },
                    enabled = PhoneNumberHelper.isValidE164(activeOtpE164),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep),
                    modifier = Modifier.testTag("account_save_phone_button")
                ) { Text("حفظ الرقم") }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyPhoneDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
