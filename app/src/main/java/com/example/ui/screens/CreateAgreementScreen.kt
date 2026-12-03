package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.crypto.AgreementHasher
import com.example.crypto.BiometricSigner
import com.example.data.DraftAutoSaveStore
import com.example.data.LocalDraftSnapshot
import com.example.model.Agreement
import com.example.model.AgreementAttachment
import com.example.model.AgreementType
import com.example.model.CurrencyCode
import com.example.model.Party
import com.example.model.PaymentMethodType
import com.example.model.Witness
import com.example.ui.components.PhoneNumberHelper
import com.example.ui.theme.GoldMetallic
import com.example.ui.theme.NavyDeep
import com.example.ui.viewmodel.ActionFeedback
import com.example.util.ArabicTafqeet
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class PasskeyFallbackRequest(
    val personKey: String,
    val cleanName: String,
    val challengeHash: String,
    val onFinished: (String, String, Boolean) -> Unit
)

private data class FingerprintSeed(
    val id: String?,
    val method: String?,
    val bio: Boolean,
    val time: Long?
)

private data class InitialCreateAgreementState(
    val party1Name: String,
    val party1Phone: String,
    val party1Role: String,
    val party2Name: String,
    val party2Phone: String,
    val party2Role: String,
    val selectedType: AgreementType,
    val agreementText: String,
    val amountInput: String,
    val selectedCurrency: CurrencyCode,
    val todayStr: String,
    val agreementDate: String,
    val agreementTime: String,
    val dueDate: String,
    val noteInput: String,
    val witness1Name: String,
    val witness1Phone: String,
    val witness2Name: String,
    val witness2Phone: String,
    val party1Fp: FingerprintSeed,
    val party2Fp: FingerprintSeed,
    val witness1Fp: FingerprintSeed,
    val witness2Fp: FingerprintSeed
)

private fun seedFromParty(party: Party?): FingerprintSeed = FingerprintSeed(
    id = party?.signatureHash ?: party?.credentialId,
    method = party?.verificationMethod,
    bio = party?.biometricVerified ?: false,
    time = party?.signedAtMillis
)

private fun seedFromWitness(witness: Witness?): FingerprintSeed = FingerprintSeed(
    id = witness?.signatureHash ?: witness?.credentialId,
    method = witness?.verificationMethod,
    bio = witness?.biometricVerified ?: false,
    time = witness?.approvedAtMillis
)

private fun mergeSeeds(primary: FingerprintSeed, fallback: FingerprintSeed): FingerprintSeed = FingerprintSeed(
    id = primary.id ?: fallback.id,
    method = primary.method ?: fallback.method,
    bio = primary.bio || fallback.bio,
    time = primary.time ?: fallback.time
)

private fun resolveInitialCreateAgreementState(
    editingAgreement: Agreement?,
    restoredDraft: LocalDraftSnapshot?,
    currentUserName: String,
    currentUserPhone: String
): InitialCreateAgreementState {
    val editP1 = editingAgreement?.parties?.getOrNull(0)
    val draftP1 = restoredDraft?.parties?.getOrNull(0)
    val editP2 = editingAgreement?.parties?.getOrNull(1)
    val draftP2 = restoredDraft?.parties?.getOrNull(1)
    val editW1 = editingAgreement?.witnesses?.getOrNull(0)
    val draftW1 = restoredDraft?.witnesses?.getOrNull(0)
    val editW2 = editingAgreement?.witnesses?.getOrNull(1)
    val draftW2 = restoredDraft?.witnesses?.getOrNull(1)

    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val nowTimeStr = SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar")).format(Date())
    val rawSavedDate = editingAgreement?.agreementDate.orEmpty()
    val savedDatePart = rawSavedDate.substringBefore(" • ").trim()
    val savedTimePart = if (" • " in rawSavedDate) rawSavedDate.substringAfter(" • ").trim() else ""

    val amountText = if (editingAgreement != null && editingAgreement.amount > 0) {
        if (editingAgreement.amount % 1.0 == 0.0) editingAgreement.amount.toLong().toString()
        else editingAgreement.amount.toString()
    } else {
        restoredDraft?.amountText.orEmpty()
    }

    return InitialCreateAgreementState(
        party1Name = editP1?.name?.ifBlank { currentUserName }
            ?: draftP1?.name?.ifBlank { currentUserName }
            ?: currentUserName.ifBlank { "الطرف الأول" },
        party1Phone = editP1?.phone?.ifBlank { currentUserPhone }
            ?: draftP1?.phone?.ifBlank { currentUserPhone }
            ?: currentUserPhone,
        party1Role = editP1?.role?.ifBlank { "دائن / مقرض" }
            ?: draftP1?.role?.ifBlank { "دائن / مقرض" }
            ?: "دائن / مقرض",
        party2Name = editP2?.name ?: draftP2?.name.orEmpty(),
        party2Phone = editP2?.phone ?: draftP2?.phone.orEmpty(),
        party2Role = editP2?.role?.ifBlank { "مدين / متسلف" }
            ?: draftP2?.role?.ifBlank { "مدين / متسلف" }
            ?: "مدين / متسلف",
        selectedType = editingAgreement?.typeEnum ?: restoredDraft?.type ?: AgreementType.LOAN,
        agreementText = editingAgreement?.description ?: restoredDraft?.description.orEmpty(),
        amountInput = amountText,
        selectedCurrency = editingAgreement?.currencyEnum ?: restoredDraft?.currency ?: CurrencyCode.SAR,
        todayStr = todayStr,
        agreementDate = savedDatePart.ifBlank { restoredDraft?.agreementDate?.ifBlank { todayStr } ?: todayStr },
        agreementTime = savedTimePart.ifBlank { restoredDraft?.agreementTime?.ifBlank { nowTimeStr } ?: nowTimeStr },
        dueDate = editingAgreement?.dueDate ?: restoredDraft?.dueDate.orEmpty(),
        noteInput = editingAgreement?.specialTerms?.joinToString("\n")
            ?: restoredDraft?.specialTerms?.joinToString("\n").orEmpty(),
        witness1Name = editW1?.name ?: draftW1?.name.orEmpty(),
        witness1Phone = editW1?.phone ?: draftW1?.phone.orEmpty(),
        witness2Name = editW2?.name ?: draftW2?.name.orEmpty(),
        witness2Phone = editW2?.phone ?: draftW2?.phone.orEmpty(),
        party1Fp = mergeSeeds(seedFromParty(editP1), seedFromParty(draftP1)),
        party2Fp = mergeSeeds(seedFromParty(editP2), seedFromParty(draftP2)),
        witness1Fp = mergeSeeds(seedFromWitness(editW1), seedFromWitness(draftW1)),
        witness2Fp = mergeSeeds(seedFromWitness(editW2), seedFromWitness(draftW2))
    )
}

@Composable
fun CreateAgreementScreen(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    currentUserPhone: String,
    editingAgreement: Agreement?,
    actionFeedback: ActionFeedback,
    onSaveSubmit: (
        existingAgreement: Agreement?,
        title: String,
        type: AgreementType,
        description: String,
        amount: Double,
        currency: CurrencyCode,
        paymentMethod: PaymentMethodType,
        agreementDate: String,
        startDate: String,
        dueDate: String,
        rights: List<String>,
        obligations: List<String>,
        specialTerms: List<String>,
        invitedParties: List<Party>,
        witnesses: List<Witness>,
        attachments: List<AgreementAttachment>,
        submitAsPending: Boolean
    ) -> Unit,
    onAutoSaveCloudDraft: (suspend (
        existingAgreement: Agreement?,
        title: String,
        type: AgreementType,
        description: String,
        amount: Double,
        currency: CurrencyCode,
        paymentMethod: PaymentMethodType,
        agreementDate: String,
        startDate: String,
        dueDate: String,
        rights: List<String>,
        obligations: List<String>,
        specialTerms: List<String>,
        invitedParties: List<Party>,
        witnesses: List<Witness>,
        attachments: List<AgreementAttachment>
    ) -> Result<String>)? = null,
    onCancelEditing: () -> Unit,
    onAgreementSaved: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    val initial = remember(editingAgreement?.id, currentUserId) {
        val restoredDraft = if (editingAgreement == null) DraftAutoSaveStore.load(context, currentUserId) else null
        resolveInitialCreateAgreementState(
            editingAgreement = editingAgreement,
            restoredDraft = restoredDraft,
            currentUserName = currentUserName,
            currentUserPhone = currentUserPhone
        )
    }
    val editKey = editingAgreement?.id

    // Section 1: Parties
    var party1Name by remember(editKey) { mutableStateOf(initial.party1Name) }
    var party1Phone by remember(editKey) { mutableStateOf(initial.party1Phone) }
    var party1Role by remember(editKey) { mutableStateOf(initial.party1Role) }
    var party1IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var party1IdUri by remember { mutableStateOf<Uri?>(null) }

    var party2Name by remember(editKey) { mutableStateOf(initial.party2Name) }
    var party2Phone by remember(editKey) { mutableStateOf(initial.party2Phone) }
    var party2Role by remember(editKey) { mutableStateOf(initial.party2Role) }
    var party2IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var party2IdUri by remember { mutableStateOf<Uri?>(null) }

    // Section 2: Details & Amount
    var selectedType by remember(editKey) { mutableStateOf(initial.selectedType) }
    var agreementText by remember(editKey) { mutableStateOf(initial.agreementText) }
    var amountInput by remember(editKey) { mutableStateOf(initial.amountInput) }
    var selectedCurrency by remember(editKey) { mutableStateOf(initial.selectedCurrency) }
    val todayStr = initial.todayStr
    var agreementDate by remember(editKey) { mutableStateOf(initial.agreementDate) }
    var agreementTime by remember(editKey) { mutableStateOf(initial.agreementTime) }
    var dueDate by remember(editKey) { mutableStateOf(initial.dueDate) }
    var noteInput by remember(editKey) { mutableStateOf(initial.noteInput) }

    // Section 3: Witnesses
    var witness1Name by remember(editKey) { mutableStateOf(initial.witness1Name) }
    var witness1Phone by remember(editKey) { mutableStateOf(initial.witness1Phone) }
    var witness1IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var witness1IdUri by remember { mutableStateOf<Uri?>(null) }

    var witness2Name by remember(editKey) { mutableStateOf(initial.witness2Name) }
    var witness2Phone by remember(editKey) { mutableStateOf(initial.witness2Phone) }
    var witness2IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var witness2IdUri by remember { mutableStateOf<Uri?>(null) }

    // Section 4: Fingerprints
    var party1FingerprintId by remember(editKey) { mutableStateOf(initial.party1Fp.id) }
    var party1FingerprintMethod by remember(editKey) { mutableStateOf(initial.party1Fp.method) }
    var party1FingerprintBio by remember(editKey) { mutableStateOf(initial.party1Fp.bio) }
    var party1FingerprintTime by remember(editKey) { mutableStateOf(initial.party1Fp.time) }

    var party2FingerprintId by remember(editKey) { mutableStateOf(initial.party2Fp.id) }
    var party2FingerprintMethod by remember(editKey) { mutableStateOf(initial.party2Fp.method) }
    var party2FingerprintBio by remember(editKey) { mutableStateOf(initial.party2Fp.bio) }
    var party2FingerprintTime by remember(editKey) { mutableStateOf(initial.party2Fp.time) }

    var witness1FingerprintId by remember(editKey) { mutableStateOf(initial.witness1Fp.id) }
    var witness1FingerprintMethod by remember(editKey) { mutableStateOf(initial.witness1Fp.method) }
    var witness1FingerprintBio by remember(editKey) { mutableStateOf(initial.witness1Fp.bio) }
    var witness1FingerprintTime by remember(editKey) { mutableStateOf(initial.witness1Fp.time) }

    var witness2FingerprintId by remember(editKey) { mutableStateOf(initial.witness2Fp.id) }
    var witness2FingerprintMethod by remember(editKey) { mutableStateOf(initial.witness2Fp.method) }
    var witness2FingerprintBio by remember(editKey) { mutableStateOf(initial.witness2Fp.bio) }
    var witness2FingerprintTime by remember(editKey) { mutableStateOf(initial.witness2Fp.time) }

    var pendingPasskeyFallbackRequest by remember { mutableStateOf<PasskeyFallbackRequest?>(null) }
    var activeCaptureTarget by remember { mutableStateOf<String?>(null) }
    var showCaptureSourceDialog by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            when (activeCaptureTarget) {
                "P1" -> { party1IdBitmap = bitmap; party1IdUri = null }
                "P2" -> { party2IdBitmap = bitmap; party2IdUri = null }
                "W1" -> { witness1IdBitmap = bitmap; witness1IdUri = null }
                "W2" -> { witness2IdBitmap = bitmap; witness2IdUri = null }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            when (activeCaptureTarget) {
                "P1" -> { party1IdUri = uri; party1IdBitmap = null }
                "P2" -> { party2IdUri = uri; party2IdBitmap = null }
                "W1" -> { witness1IdUri = uri; witness1IdBitmap = null }
                "W2" -> { witness2IdUri = uri; witness2IdBitmap = null }
            }
        }
    }

    val parsedAmount = remember(amountInput) {
        amountInput.trim().replace(",", ".").toDoubleOrNull() ?: 0.0
    }
    val amountInArabicWords = remember(parsedAmount, selectedCurrency) {
        if (parsedAmount > 0.0) ArabicTafqeet.tafqeet(parsedAmount, selectedCurrency.arabicLabel) else ""
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editingAgreement?.id, currentUserId) {
        if (editingAgreement == null && currentUserId.isNotBlank()) {
            snapshotFlow {
                val hasAnyInput = party2Name.isNotBlank() ||
                    party2Phone.isNotBlank() ||
                    agreementText.isNotBlank() ||
                    amountInput.isNotBlank() ||
                    witness1Name.isNotBlank() ||
                    witness2Name.isNotBlank() ||
                    party1FingerprintId != null ||
                    party2FingerprintId != null ||
                    witness1FingerprintId != null ||
                    witness2FingerprintId != null
                if (!hasAnyInput) {
                    null
                } else {
                    LocalDraftSnapshot(
                        title = agreementText.trim().lines().firstOrNull()?.take(60).orEmpty(),
                        type = selectedType,
                        description = agreementText,
                        currency = selectedCurrency,
                        amountText = amountInput,
                        agreementDate = agreementDate,
                        agreementTime = agreementTime,
                        startDate = agreementDate,
                        dueDate = dueDate,
                        parties = listOf(
                            Party(
                                name = party1Name,
                                phone = party1Phone,
                                role = party1Role,
                                biometricVerified = party1FingerprintBio,
                                approved = party1FingerprintId != null,
                                credentialId = party1FingerprintId,
                                signedAtMillis = party1FingerprintTime,
                                verificationMethod = party1FingerprintMethod,
                                signatureHash = party1FingerprintId
                            ),
                            Party(
                                name = party2Name,
                                phone = party2Phone,
                                role = party2Role,
                                biometricVerified = party2FingerprintBio,
                                approved = party2FingerprintId != null,
                                credentialId = party2FingerprintId,
                                signedAtMillis = party2FingerprintTime,
                                verificationMethod = party2FingerprintMethod,
                                signatureHash = party2FingerprintId
                            )
                        ),
                        specialTerms = if (noteInput.isNotBlank()) listOf(noteInput) else emptyList(),
                        witnesses = listOfNotNull(
                            if (witness1Name.isNotBlank() || witness1Phone.isNotBlank() || witness1FingerprintId != null) {
                                Witness(
                                    name = witness1Name,
                                    phone = witness1Phone,
                                    approvedAtMillis = witness1FingerprintTime,
                                    biometricVerified = witness1FingerprintBio,
                                    credentialId = witness1FingerprintId,
                                    verificationMethod = witness1FingerprintMethod,
                                    signatureHash = witness1FingerprintId
                                )
                            } else null,
                            if (witness2Name.isNotBlank() || witness2Phone.isNotBlank() || witness2FingerprintId != null) {
                                Witness(
                                    name = witness2Name,
                                    phone = witness2Phone,
                                    approvedAtMillis = witness2FingerprintTime,
                                    biometricVerified = witness2FingerprintBio,
                                    credentialId = witness2FingerprintId,
                                    verificationMethod = witness2FingerprintMethod,
                                    signatureHash = witness2FingerprintId
                                )
                            } else null
                        ),
                        savedAtMillis = System.currentTimeMillis()
                    )
                }
            }.collectLatest { snapshot ->
                if (snapshot != null) {
                    delay(600)
                    DraftAutoSaveStore.save(context = context, userId = currentUserId, snapshot = snapshot)
                }
            }
        }
    }

    LaunchedEffect(actionFeedback) {
        if (actionFeedback is ActionFeedback.Success && actionFeedback.createdAgreementId != null) {
            onAgreementSaved(actionFeedback.createdAgreementId)
        }
    }

    BackHandler { onCancelEditing() }

    val fingerprintSlots = listOf(
        FingerprintCardSlot(
            roleTitle = "الطرف الأول",
            personName = party1Name.ifBlank { "الطرف الأول" },
            personRole = party1Role.ifBlank { "طرف أول" },
            personPhone = party1Phone,
            bioCode = party1FingerprintId,
            methodLabel = party1FingerprintMethod,
            onPlaceFingerprint = {
                focusManager.clearFocus(force = true)
                startFingerprintCapture(
                    context = context,
                    activity = activity,
                    currentUserId = currentUserId,
                    agreementCode = editingAgreement?.agreementCode?.ifBlank { "MTH" } ?: "MTH",
                    agreementPreview = agreementText,
                    personKey = "P1",
                    personName = party1Name,
                    onFinished = { code, method, bioVerified ->
                        party1FingerprintId = code
                        party1FingerprintMethod = method
                        party1FingerprintBio = bioVerified
                        party1FingerprintTime = System.currentTimeMillis()
                    },
                    onNeedPasskeyFallback = { pendingPasskeyFallbackRequest = it }
                )
            },
            onCopyLink = {
                focusManager.clearFocus(force = true)
                copyFingerprintLink(context, clipboardManager, party1FingerprintId, party1Name.ifBlank { "الطرف الأول" })
            },
            onShareWhatsApp = {
                focusManager.clearFocus(force = true)
                shareSingleFingerprintWhatsApp(
                    context = context,
                    personName = party1Name.ifBlank { "الطرف الأول" },
                    personRole = party1Role.ifBlank { "طرف أول" },
                    targetPhone = party1Phone,
                    bioCode = party1FingerprintId,
                    selectedType = selectedType,
                    parsedAmount = parsedAmount,
                    selectedCurrency = selectedCurrency,
                    amountInArabicWords = amountInArabicWords,
                    agreementDate = agreementDate,
                    agreementTime = agreementTime,
                    dueDate = dueDate
                )
            }
        ),
        FingerprintCardSlot(
            roleTitle = "الطرف الثاني",
            personName = party2Name.ifBlank { "الطرف الثاني" },
            personRole = party2Role.ifBlank { "طرف ثانٍ" },
            personPhone = party2Phone,
            bioCode = party2FingerprintId,
            methodLabel = party2FingerprintMethod,
            onPlaceFingerprint = {
                focusManager.clearFocus(force = true)
                startFingerprintCapture(
                    context = context,
                    activity = activity,
                    currentUserId = currentUserId,
                    agreementCode = editingAgreement?.agreementCode?.ifBlank { "MTH" } ?: "MTH",
                    agreementPreview = agreementText,
                    personKey = "P2",
                    personName = party2Name,
                    onFinished = { code, method, bioVerified ->
                        party2FingerprintId = code
                        party2FingerprintMethod = method
                        party2FingerprintBio = bioVerified
                        party2FingerprintTime = System.currentTimeMillis()
                    },
                    onNeedPasskeyFallback = { pendingPasskeyFallbackRequest = it }
                )
            },
            onCopyLink = {
                focusManager.clearFocus(force = true)
                copyFingerprintLink(context, clipboardManager, party2FingerprintId, party2Name.ifBlank { "الطرف الثاني" })
            },
            onShareWhatsApp = {
                focusManager.clearFocus(force = true)
                shareSingleFingerprintWhatsApp(
                    context = context,
                    personName = party2Name.ifBlank { "الطرف الثاني" },
                    personRole = party2Role.ifBlank { "طرف ثانٍ" },
                    targetPhone = party2Phone,
                    bioCode = party2FingerprintId,
                    selectedType = selectedType,
                    parsedAmount = parsedAmount,
                    selectedCurrency = selectedCurrency,
                    amountInArabicWords = amountInArabicWords,
                    agreementDate = agreementDate,
                    agreementTime = agreementTime,
                    dueDate = dueDate
                )
            }
        ),
        FingerprintCardSlot(
            roleTitle = "الشاهد الأول",
            personName = witness1Name.ifBlank { "الشاهد الأول" },
            personRole = "شاهد أول",
            personPhone = witness1Phone,
            bioCode = witness1FingerprintId,
            methodLabel = witness1FingerprintMethod,
            onPlaceFingerprint = {
                focusManager.clearFocus(force = true)
                startFingerprintCapture(
                    context = context,
                    activity = activity,
                    currentUserId = currentUserId,
                    agreementCode = editingAgreement?.agreementCode?.ifBlank { "MTH" } ?: "MTH",
                    agreementPreview = agreementText,
                    personKey = "W1",
                    personName = witness1Name,
                    onFinished = { code, method, bioVerified ->
                        witness1FingerprintId = code
                        witness1FingerprintMethod = method
                        witness1FingerprintBio = bioVerified
                        witness1FingerprintTime = System.currentTimeMillis()
                    },
                    onNeedPasskeyFallback = { pendingPasskeyFallbackRequest = it }
                )
            },
            onCopyLink = {
                focusManager.clearFocus(force = true)
                copyFingerprintLink(context, clipboardManager, witness1FingerprintId, witness1Name.ifBlank { "الشاهد الأول" })
            },
            onShareWhatsApp = {
                focusManager.clearFocus(force = true)
                shareSingleFingerprintWhatsApp(
                    context = context,
                    personName = witness1Name.ifBlank { "الشاهد الأول" },
                    personRole = "شاهد أول",
                    targetPhone = witness1Phone,
                    bioCode = witness1FingerprintId,
                    selectedType = selectedType,
                    parsedAmount = parsedAmount,
                    selectedCurrency = selectedCurrency,
                    amountInArabicWords = amountInArabicWords,
                    agreementDate = agreementDate,
                    agreementTime = agreementTime,
                    dueDate = dueDate
                )
            }
        ),
        FingerprintCardSlot(
            roleTitle = "الشاهد الثاني",
            personName = witness2Name.ifBlank { "الشاهد الثاني" },
            personRole = "شاهد ثانٍ",
            personPhone = witness2Phone,
            bioCode = witness2FingerprintId,
            methodLabel = witness2FingerprintMethod,
            onPlaceFingerprint = {
                focusManager.clearFocus(force = true)
                startFingerprintCapture(
                    context = context,
                    activity = activity,
                    currentUserId = currentUserId,
                    agreementCode = editingAgreement?.agreementCode?.ifBlank { "MTH" } ?: "MTH",
                    agreementPreview = agreementText,
                    personKey = "W2",
                    personName = witness2Name,
                    onFinished = { code, method, bioVerified ->
                        witness2FingerprintId = code
                        witness2FingerprintMethod = method
                        witness2FingerprintBio = bioVerified
                        witness2FingerprintTime = System.currentTimeMillis()
                    },
                    onNeedPasskeyFallback = { pendingPasskeyFallbackRequest = it }
                )
            },
            onCopyLink = {
                focusManager.clearFocus(force = true)
                copyFingerprintLink(context, clipboardManager, witness2FingerprintId, witness2Name.ifBlank { "الشاهد الثاني" })
            },
            onShareWhatsApp = {
                focusManager.clearFocus(force = true)
                shareSingleFingerprintWhatsApp(
                    context = context,
                    personName = witness2Name.ifBlank { "الشاهد الثاني" },
                    personRole = "شاهد ثانٍ",
                    targetPhone = witness2Phone,
                    bioCode = witness2FingerprintId,
                    selectedType = selectedType,
                    parsedAmount = parsedAmount,
                    selectedCurrency = selectedCurrency,
                    amountInArabicWords = amountInArabicWords,
                    agreementDate = agreementDate,
                    agreementTime = agreementTime,
                    dueDate = dueDate
                )
            }
        )
    )

    fun submitForm(asDraft: Boolean) {
        validationError = null
        onClearFeedback()

        val cleanP1Phone = PhoneNumberHelper.cleanInput(party1Phone)
        val cleanP2Phone = PhoneNumberHelper.cleanInput(party2Phone)
        val cleanW1Phone = PhoneNumberHelper.cleanInput(witness1Phone)
        val cleanW2Phone = PhoneNumberHelper.cleanInput(witness2Phone)
        val phoneRegex = Regex("^\\+?[0-9]{7,15}$")
        val cleanDescription = agreementText.trim()

        val errorMsg = validateAgreementForm(
            asDraft = asDraft,
            party1Name = party1Name,
            cleanP1Phone = cleanP1Phone,
            party2Name = party2Name,
            cleanP2Phone = cleanP2Phone,
            cleanDescription = cleanDescription,
            witness1Name = witness1Name,
            cleanW1Phone = cleanW1Phone,
            witness2Name = witness2Name,
            cleanW2Phone = cleanW2Phone,
            phoneRegex = phoneRegex
        )
        if (errorMsg != null) {
            validationError = errorMsg
            return
        }

        val rawTitle = if (cleanDescription.isNotBlank()) {
            cleanDescription.lines().firstOrNull()?.take(60).orEmpty()
        } else {
            selectedType.arabicLabel
        }
        val title = if (rawTitle.length >= 3) rawTitle else selectedType.arabicLabel

        val parties = listOf(
            buildSubmittedParty(
                existingUid = editingAgreement?.parties?.getOrNull(0)?.uid ?: currentUserId,
                name = party1Name.trim().ifBlank { currentUserName.ifBlank { "الطرف الأول" } },
                email = currentUserEmail,
                phone = cleanP1Phone,
                role = party1Role.trim().ifBlank { "الطرف الأول" },
                bioVerified = party1FingerprintBio,
                fpId = party1FingerprintId,
                fpMethod = party1FingerprintMethod,
                fpTime = party1FingerprintTime
            ),
            buildSubmittedParty(
                existingUid = editingAgreement?.parties?.getOrNull(1)?.uid,
                name = party2Name.trim(),
                email = "",
                phone = cleanP2Phone,
                role = party2Role.trim().ifBlank { "الطرف الثاني" },
                bioVerified = party2FingerprintBio,
                fpId = party2FingerprintId,
                fpMethod = party2FingerprintMethod,
                fpTime = party2FingerprintTime
            )
        )

        val witnessesList = buildList {
            if (witness1Name.isNotBlank() || cleanW1Phone.isNotBlank() || witness1FingerprintId != null) {
                add(
                    buildSubmittedWitness(
                        name = witness1Name.trim().ifBlank { "الشاهد الأول" },
                        phone = cleanW1Phone,
                        bioVerified = witness1FingerprintBio,
                        fpId = witness1FingerprintId,
                        fpMethod = witness1FingerprintMethod,
                        fpTime = witness1FingerprintTime
                    )
                )
            }
            if (witness2Name.isNotBlank() || cleanW2Phone.isNotBlank() || witness2FingerprintId != null) {
                add(
                    buildSubmittedWitness(
                        name = witness2Name.trim().ifBlank { "الشاهد الثاني" },
                        phone = cleanW2Phone,
                        bioVerified = witness2FingerprintBio,
                        fpId = witness2FingerprintId,
                        fpMethod = witness2FingerprintMethod,
                        fpTime = witness2FingerprintTime
                    )
                )
            }
        }

        val combinedAttachments = (
            editingAgreement?.attachments.orEmpty() +
                listOfNotNull(
                    buildIdAttachment(context, "id_party1", party1IdBitmap, party1IdUri),
                    buildIdAttachment(context, "id_party2", party2IdBitmap, party2IdUri),
                    buildIdAttachment(context, "id_witness1", witness1IdBitmap, witness1IdUri),
                    buildIdAttachment(context, "id_witness2", witness2IdBitmap, witness2IdUri)
                )
            ).distinctBy { it.sha256Hash }.take(10)

        val combinedAgreementDate = if (agreementTime.isNotBlank()) {
            "$agreementDate • $agreementTime".trim().take(40)
        } else {
            agreementDate.trim().take(40)
        }
        val specialTermsList = if (noteInput.isNotBlank()) listOf(noteInput.trim()) else emptyList()

        onSaveSubmit(
            editingAgreement,
            title,
            selectedType,
            cleanDescription,
            parsedAmount,
            selectedCurrency,
            PaymentMethodType.BANK_TRANSFER,
            combinedAgreementDate,
            agreementDate.trim().take(40),
            dueDate.trim().take(40),
            emptyList(),
            emptyList(),
            specialTermsList,
            parties,
            witnessesList,
            combinedAttachments,
            !asDraft
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onCancelEditing) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                        Column {
                            Text(
                                text = if (editingAgreement != null) "تعديل الميثاق" else "صياغة ميثاق موثّق بالبصمة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "الخانات الأربع: الأطراف • الاتفاق والمبالغ • الشهود • البصمات",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldMetallic
                            )
                        }
                    }

                    if (actionFeedback is ActionFeedback.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = GoldMetallic, strokeWidth = 2.5.dp)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val displayError = validationError ?: (actionFeedback as? ActionFeedback.Error)?.message
                if (displayError != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = displayError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                SectionPartiesCard(
                    party1Name = party1Name,
                    onParty1NameChange = { party1Name = it },
                    party1Phone = party1Phone,
                    onParty1PhoneChange = { party1Phone = it },
                    party1Role = party1Role,
                    onParty1RoleChange = { party1Role = it },
                    party1IdBitmap = party1IdBitmap,
                    party1IdUri = party1IdUri,
                    onOpenP1Capture = { activeCaptureTarget = "P1"; showCaptureSourceDialog = true },
                    onClearP1Id = { party1IdBitmap = null; party1IdUri = null },
                    party2Name = party2Name,
                    onParty2NameChange = { party2Name = it },
                    party2Phone = party2Phone,
                    onParty2PhoneChange = { party2Phone = it },
                    party2Role = party2Role,
                    onParty2RoleChange = { party2Role = it },
                    party2IdBitmap = party2IdBitmap,
                    party2IdUri = party2IdUri,
                    onOpenP2Capture = { activeCaptureTarget = "P2"; showCaptureSourceDialog = true },
                    onClearP2Id = { party2IdBitmap = null; party2IdUri = null }
                )

                SectionAgreementDetailsCard(
                    selectedType = selectedType,
                    onTypeSelected = { selectedType = it },
                    agreementText = agreementText,
                    onAgreementTextChange = { agreementText = it },
                    amountInput = amountInput,
                    onAmountInputChange = { amountInput = it },
                    selectedCurrency = selectedCurrency,
                    onCurrencySelected = { selectedCurrency = it },
                    amountInArabicWords = amountInArabicWords,
                    agreementDate = agreementDate,
                    onAgreementDateChange = { agreementDate = it },
                    agreementTime = agreementTime,
                    onAgreementTimeChange = { agreementTime = it },
                    dueDate = dueDate,
                    onDueDateChange = { dueDate = it },
                    noteInput = noteInput,
                    onNoteInputChange = { noteInput = it },
                    onPickAgreementDate = { openDatePicker(context, agreementDate) { agreementDate = it } },
                    onPickAgreementTime = { openTimePicker(context) { agreementTime = it } },
                    onPickDueDate = {
                        openDatePicker(context, if (dueDate.isNotBlank()) dueDate else todayStr) { dueDate = it }
                    }
                )

                SectionWitnessesCard(
                    witness1Name = witness1Name,
                    onWitness1NameChange = { witness1Name = it },
                    witness1Phone = witness1Phone,
                    onWitness1PhoneChange = { witness1Phone = it },
                    witness1IdBitmap = witness1IdBitmap,
                    witness1IdUri = witness1IdUri,
                    onOpenW1Capture = { activeCaptureTarget = "W1"; showCaptureSourceDialog = true },
                    onClearW1Id = { witness1IdBitmap = null; witness1IdUri = null },
                    witness2Name = witness2Name,
                    onWitness2NameChange = { witness2Name = it },
                    witness2Phone = witness2Phone,
                    onWitness2PhoneChange = { witness2Phone = it },
                    witness2IdBitmap = witness2IdBitmap,
                    witness2IdUri = witness2IdUri,
                    onOpenW2Capture = { activeCaptureTarget = "W2"; showCaptureSourceDialog = true },
                    onClearW2Id = { witness2IdBitmap = null; witness2IdUri = null }
                )

                SectionFingerprintsCard(
                    slots = fingerprintSlots,
                    onShareAllWhatsApp = {
                        focusManager.clearFocus(force = true)
                        shareBatchFingerprintsWhatsApp(
                            context = context,
                            slots = fingerprintSlots,
                            selectedType = selectedType,
                            parsedAmount = parsedAmount,
                            selectedCurrency = selectedCurrency,
                            agreementDate = agreementDate,
                            agreementTime = agreementTime
                        )
                    }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { submitForm(asDraft = false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("submit_agreement_button"),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldMetallic,
                            contentColor = NavyDeep
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "حفظ واعتماد الميثاق بالبصمات المشفرة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { submitForm(asDraft = true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_draft_button"),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "حفظ كمسودة للمتابعة لاحقاً",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    pendingPasskeyFallbackRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { pendingPasskeyFallbackRequest = null },
            title = { Text("التوقيع بمفتاح Passkey المحمي", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "لا يتوفر قفل شاشة أو مستشعر بصمة مفعّل على هذا الجهاز حالياً.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "يمكنك اعتماد بصمة «${req.cleanName}» الآن باستخدام مفتاح التشفير المحمي داخل شريحة الأمان (AndroidKeyStore EC P-256) ليتم حفظ البصمة وتوليد رابط التحقق والإرسال عبر واتساب.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPasskeyFallbackRequest = null
                        try {
                            val (_, sigHex) = BiometricSigner.signChallengeWithKeystore(
                                uid = "${currentUserId}_${req.personKey}",
                                challengePayload = req.challengeHash
                            )
                            val finalCode = "BIO-" + sigHex.take(16).uppercase(Locale.US)
                            req.onFinished(finalCode, "DEVICE_PASSKEY_KEYSTORE", false)
                            Toast.makeText(context, "تم حفظ بصمة ${req.cleanName} وتفعيل رابط التحقق ✓", Toast.LENGTH_SHORT).show()
                        } catch (_: Exception) {
                            Toast.makeText(context, "تعذّر إنشاء التوقيع المحلي على هذا الجهاز.", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep),
                    modifier = Modifier.testTag("confirm_passkey_fingerprint_button")
                ) {
                    Text("اعتماد البصمة الآن ✓", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPasskeyFallbackRequest = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showCaptureSourceDialog) {
        AlertDialog(
            onDismissRequest = { showCaptureSourceDialog = false },
            title = { Text("تصوير بطاقة الهوية (اختياري)", fontWeight = FontWeight.Bold) },
            text = { Text("اختر طريقة التقاط صورة الهوية للطرف المختار:") },
            confirmButton = {
                Button(
                    onClick = {
                        showCaptureSourceDialog = false
                        cameraLauncher.launch(null)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldMetallic, contentColor = NavyDeep)
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("الكاميرا 📸", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showCaptureSourceDialog = false
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("المعرض 🖼️")
                }
            }
        )
    }
}

private fun startFingerprintCapture(
    context: Context,
    activity: FragmentActivity?,
    currentUserId: String,
    agreementCode: String,
    agreementPreview: String,
    personKey: String,
    personName: String,
    onFinished: (code: String, method: String, bioVerified: Boolean) -> Unit,
    onNeedPasskeyFallback: (PasskeyFallbackRequest) -> Unit
) {
    val cleanName = personName.ifBlank { "الطرف" }
    val challengeHash = AgreementHasher.computeSha256(
        "$currentUserId|$personKey|$cleanName|${agreementPreview.take(64)}|${System.currentTimeMillis()}"
    )
    if (activity == null) {
        onNeedPasskeyFallback(PasskeyFallbackRequest(personKey, cleanName, challengeHash, onFinished))
        return
    }
    try {
        BiometricSigner.authenticateAndSign(
            activity = activity,
            uid = "${currentUserId}_$personKey",
            agreementCode = agreementCode,
            versionHash = challengeHash,
            onSuccess = { res ->
                val finalCode = "BIO-" + res.signatureHex.take(16).uppercase(Locale.US)
                onFinished(finalCode, res.verificationMethod, res.biometricVerified)
                Toast.makeText(context, "تم توثيق بصمة $cleanName وحفظها بنجاح ✓", Toast.LENGTH_SHORT).show()
            },
            onRequireDevicePasskeyFallback = {
                onNeedPasskeyFallback(PasskeyFallbackRequest(personKey, cleanName, challengeHash, onFinished))
            },
            onError = { errMsg ->
                Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
            }
        )
    } catch (_: Throwable) {
        onNeedPasskeyFallback(PasskeyFallbackRequest(personKey, cleanName, challengeHash, onFinished))
    }
}

private fun openDatePicker(context: Context, initialDateStr: String, onDateSelected: (String) -> Unit) {
    val calendar = Calendar.getInstance()
    try {
        val parts = initialDateStr.split("-")
        if (parts.size == 3) {
            calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        }
    } catch (_: Exception) {}

    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            onDateSelected(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth))
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun openTimePicker(context: Context, onTimeSelected: (String) -> Unit) {
    val cal = Calendar.getInstance()
    TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val isPm = hourOfDay >= 12
            val h12 = if (hourOfDay == 0) 12 else if (hourOfDay > 12) hourOfDay - 12 else hourOfDay
            val amPmStr = if (isPm) "م" else "ص"
            onTimeSelected(String.format(Locale.US, "%02d:%02d %s", h12, minute, amPmStr))
        },
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE),
        false
    ).show()
}

private fun openWhatsAppShareText(context: Context, text: String, targetPhone: String = "") {
    val waDigits = AgreementHasher.normalizeWhatsAppDigits(targetPhone)
    val encoded = URLEncoder.encode(text, "UTF-8")
    val waUrl = if (waDigits.isNotBlank()) {
        "https://api.whatsapp.com/send?phone=$waDigits&text=$encoded"
    } else {
        "https://api.whatsapp.com/send?text=$encoded"
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
    } catch (_: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallback, "مشاركة البصمة عبر"))
        } catch (_: Exception) {
            Toast.makeText(context, "لا يوجد تطبيق واتساب أو مشاركة متاح على هذا الجهاز.", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun shareSingleFingerprintWhatsApp(
    context: Context,
    personName: String,
    personRole: String,
    targetPhone: String,
    bioCode: String?,
    selectedType: AgreementType,
    parsedAmount: Double,
    selectedCurrency: CurrencyCode,
    amountInArabicWords: String,
    agreementDate: String,
    agreementTime: String,
    dueDate: String
) {
    if (bioCode.isNullOrBlank()) {
        Toast.makeText(context, "يرجى الضغط على «ضع البصمة» أولاً لتوليد رمز ورابط البصمة قبل الإرسال.", Toast.LENGTH_LONG).show()
        return
    }
    val link = AgreementHasher.formatVerifyLink(bioCode)
    val text = buildString {
        appendLine("📜 منصة ميثاق MEETHAQ لتوثيق العقود")
        appendLine("━━━━━━━━━━━━━━━━━━━")
        appendLine("تم اعتماد وتوثيق بصمة: $personName ($personRole)")
        appendLine("نوع الميثاق: ${selectedType.arabicLabel}")
        if (parsedAmount > 0.0) {
            appendLine("المبلغ: $parsedAmount ${selectedCurrency.arabicLabel}")
            if (amountInArabicWords.isNotBlank()) appendLine("($amountInArabicWords)")
        }
        appendLine("تاريخ الاتفاق: $agreementDate - الوقت: $agreementTime")
        if (dueDate.isNotBlank()) appendLine("تاريخ السداد: $dueDate")
        appendLine("رمز البصمة المشفرة:")
        appendLine(bioCode)
        appendLine("رابط التحقق من البصمة المحفوظة:")
        appendLine(link)
        append("━━━━━━━━━━━━━━━━━━━\nاتفاق موثّق.. حق محفوظ.. بلا شهود")
    }
    openWhatsAppShareText(context, text, targetPhone)
}

private fun shareBatchFingerprintsWhatsApp(
    context: Context,
    slots: List<FingerprintCardSlot>,
    selectedType: AgreementType,
    parsedAmount: Double,
    selectedCurrency: CurrencyCode,
    agreementDate: String,
    agreementTime: String
) {
    val entries = slots.mapNotNull { slot ->
        slot.bioCode?.let { Triple(slot.personName, slot.personRole, it) }
    }
    if (entries.isEmpty()) {
        Toast.makeText(context, "يرجى وضع بصمة واحدة على الأقل قبل الإرسال الجماعي.", Toast.LENGTH_LONG).show()
        return
    }
    val batchText = buildString {
        appendLine("📜 منصة ميثاق MEETHAQ — سجل بصمات الأطراف والشهود")
        appendLine("━━━━━━━━━━━━━━━━━━━")
        appendLine("نوع الميثاق: ${selectedType.arabicLabel}")
        if (parsedAmount > 0.0) appendLine("المبلغ: $parsedAmount ${selectedCurrency.arabicLabel}")
        appendLine("التاريخ: $agreementDate • $agreementTime")
        appendLine()
        entries.forEachIndexed { idx, (name, role, code) ->
            appendLine("${idx + 1}. $name ($role)")
            appendLine("   رمز البصمة: $code")
            appendLine("   رابط التحقق: ${AgreementHasher.formatVerifyLink(code)}")
        }
        append("━━━━━━━━━━━━━━━━━━━\nاتفاق موثّق.. حق محفوظ.. بلا شهود")
    }
    openWhatsAppShareText(context, batchText)
}

@Suppress("DEPRECATION")
private fun copyFingerprintLink(
    context: Context,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    bioCode: String?,
    personName: String
) {
    if (bioCode.isNullOrBlank()) {
        Toast.makeText(context, "يرجى وضع البصمة أولاً لإنشاء رابط التحقق.", Toast.LENGTH_SHORT).show()
        return
    }
    val link = AgreementHasher.formatVerifyLink(bioCode)
    clipboardManager.setText(AnnotatedString(link))
    Toast.makeText(context, "تم نسخ رابط بصمة $personName للحافظة بنجاح ✓", Toast.LENGTH_SHORT).show()
}

private fun buildIdAttachment(context: Context, label: String, bitmap: Bitmap?, uri: Uri?): AgreementAttachment? {
    if (bitmap != null) {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        val bytes = stream.toByteArray()
        return AgreementAttachment(
            fileName = "$label.jpg",
            mimeType = "image/jpeg",
            sizeBytes = bytes.size.toLong(),
            sha256Hash = AgreementHasher.computeBytesSha256(bytes)
        )
    }
    if (uri != null) {
        return try {
            val maxBytes = 10 * 1024 * 1024
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            context.contentResolver.openInputStream(uri)?.use { input ->
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buffer, 0, read)
                }
            }
            val bytes = out.toByteArray()
            if (bytes.isNotEmpty()) {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                AgreementAttachment(
                    fileName = "$label.jpg",
                    mimeType = mime,
                    sizeBytes = bytes.size.toLong(),
                    sha256Hash = AgreementHasher.computeBytesSha256(bytes)
                )
            } else null
        } catch (_: Exception) {
            null
        }
    }
    return null
}

private fun validateAgreementForm(
    asDraft: Boolean,
    party1Name: String,
    cleanP1Phone: String,
    party2Name: String,
    cleanP2Phone: String,
    cleanDescription: String,
    witness1Name: String,
    cleanW1Phone: String,
    witness2Name: String,
    cleanW2Phone: String,
    phoneRegex: Regex
): String? = if (!asDraft) {
    when {
        party1Name.isBlank() -> "يرجى كتابة اسم الطرف الأول"
        cleanP1Phone.isNotBlank() && !cleanP1Phone.matches(phoneRegex) -> "صيغة رقم هاتف الطرف الأول غير صحيحة"
        party2Name.isBlank() -> "يرجى كتابة اسم الطرف الثاني"
        cleanP2Phone.isBlank() -> "يرجى إدخال رقم هاتف الطرف الثاني لإرسال الدعوة"
        !cleanP2Phone.matches(phoneRegex) -> "صيغة رقم هاتف الطرف الثاني غير صحيحة (7-15 رقماً)"
        cleanDescription.length < 10 -> "يرجى كتابة نص الاتفاق في الخانة رقم 2 (10 أحرف على الأقل)"
        witness1Name.isNotBlank() && cleanW1Phone.isBlank() -> "يرجى إدخال رقم هاتف الشاهد الأول"
        cleanW1Phone.isNotBlank() && !cleanW1Phone.matches(phoneRegex) -> "صيغة رقم هاتف الشاهد الأول غير صحيحة"
        witness2Name.isNotBlank() && cleanW2Phone.isBlank() -> "يرجى إدخال رقم هاتف الشاهد الثاني"
        cleanW2Phone.isNotBlank() && !cleanW2Phone.matches(phoneRegex) -> "صيغة رقم هاتف الشاهد الثاني غير صحيحة"
        else -> null
    }
} else {
    when {
        party2Name.isBlank() || cleanP2Phone.isBlank() || !cleanP2Phone.matches(phoneRegex) ->
            "لحفظ المسودة، يرجى كتابة اسم الطرف الثاني ورقم هاتفه الصحيح"
        cleanDescription.length < 10 -> "لحفظ المسودة، يرجى كتابة نص الاتفاق (10 أحرف على الأقل)"
        cleanP1Phone.isNotBlank() && !cleanP1Phone.matches(phoneRegex) -> "صيغة رقم هاتف الطرف الأول غير صحيحة"
        cleanW1Phone.isNotBlank() && !cleanW1Phone.matches(phoneRegex) -> "صيغة رقم هاتف الشاهد الأول غير صحيحة"
        cleanW2Phone.isNotBlank() && !cleanW2Phone.matches(phoneRegex) -> "صيغة رقم هاتف الشاهد الثاني غير صحيحة"
        else -> null
    }
}

private fun buildSubmittedParty(
    existingUid: String?,
    name: String,
    email: String,
    phone: String,
    role: String,
    bioVerified: Boolean,
    fpId: String?,
    fpMethod: String?,
    fpTime: Long?
): Party = Party(
    uid = existingUid,
    name = name,
    email = email,
    phone = phone,
    role = role,
    biometricVerified = bioVerified,
    credentialId = fpId,
    signatureHash = fpId,
    verificationMethod = if (fpId != null) fpMethod ?: "SECTION4_BIOMETRIC" else null,
    signedAtMillis = if (fpId != null) fpTime ?: System.currentTimeMillis() else null,
    approved = fpId != null
)

private fun buildSubmittedWitness(
    name: String,
    phone: String,
    bioVerified: Boolean,
    fpId: String?,
    fpMethod: String?,
    fpTime: Long?
): Witness = Witness(
    name = name,
    phone = phone,
    biometricVerified = bioVerified,
    credentialId = fpId,
    signatureHash = fpId,
    verificationMethod = if (fpId != null) fpMethod ?: "SECTION4_BIOMETRIC" else null,
    approvedAtMillis = if (fpId != null) fpTime ?: System.currentTimeMillis() else null
)
