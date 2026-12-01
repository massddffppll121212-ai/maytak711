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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.crypto.AgreementHasher
import com.example.crypto.BiometricSigner
import com.example.model.Agreement
import com.example.model.AgreementAttachment
import com.example.model.AgreementType
import com.example.model.CurrencyCode
import com.example.model.Party
import com.example.model.PaymentMethodType
import com.example.model.Witness
import com.example.data.DraftAutoSaveStore
import com.example.data.LocalDraftSnapshot
import com.example.ui.components.PhoneNumberHelper
import com.example.ui.theme.CrimsonRejected
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldMetallic
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PendingBlue
import com.example.ui.viewmodel.ActionFeedback
import com.example.util.ArabicTafqeet
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    val scrollState = rememberScrollState()

    val restoredDraft = remember(editingAgreement?.id, currentUserId) {
        if (editingAgreement == null) DraftAutoSaveStore.load(context, currentUserId) else null
    }

    // ─────────────────────────────────────────────────────────────
    // الخانة رقم 1: بيانات الأطراف (الطرف الأول والطرف الثاني)
    // ─────────────────────────────────────────────────────────────
    var party1Name by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(0)?.name?.ifBlank { currentUserName }
                ?: restoredDraft?.parties?.getOrNull(0)?.name?.ifBlank { currentUserName }
                ?: currentUserName.ifBlank { "الطرف الأول" }
        )
    }
    var party1Phone by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(0)?.phone?.ifBlank { currentUserPhone }
                ?: restoredDraft?.parties?.getOrNull(0)?.phone?.ifBlank { currentUserPhone }
                ?: currentUserPhone
        )
    }
    var party1Role by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(0)?.role?.ifBlank { "دائن / مقرض" }
                ?: restoredDraft?.parties?.getOrNull(0)?.role?.ifBlank { "دائن / مقرض" }
                ?: "دائن / مقرض"
        )
    }
    var party1IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var party1IdUri by remember { mutableStateOf<Uri?>(null) }

    var party2Name by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(1)?.name
                ?: restoredDraft?.parties?.getOrNull(1)?.name.orEmpty()
        )
    }
    var party2Phone by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(1)?.phone
                ?: restoredDraft?.parties?.getOrNull(1)?.phone.orEmpty()
        )
    }
    var party2Role by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(1)?.role?.ifBlank { "مدين / متسلف" }
                ?: restoredDraft?.parties?.getOrNull(1)?.role?.ifBlank { "مدين / متسلف" }
                ?: "مدين / متسلف"
        )
    }
    var party2IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var party2IdUri by remember { mutableStateOf<Uri?>(null) }

    // ─────────────────────────────────────────────────────────────
    // الخانة رقم 2: كتابة الاتفاق والمبالغ والتواريخ
    // ─────────────────────────────────────────────────────────────
    var selectedType by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.typeEnum ?: restoredDraft?.type ?: AgreementType.LOAN
        )
    }
    var showTypePickerMenu by remember { mutableStateOf(false) }

    var agreementText by remember(editingAgreement?.id) {
        mutableStateOf(editingAgreement?.description ?: restoredDraft?.description.orEmpty())
    }
    var amountInput by remember(editingAgreement?.id) {
        mutableStateOf(
            if (editingAgreement != null && editingAgreement.amount > 0) {
                if (editingAgreement.amount % 1.0 == 0.0) editingAgreement.amount.toLong().toString()
                else editingAgreement.amount.toString()
            } else {
                restoredDraft?.amountText.orEmpty()
            }
        )
    }
    var selectedCurrency by remember(editingAgreement?.id) {
        mutableStateOf(editingAgreement?.currencyEnum ?: restoredDraft?.currency ?: CurrencyCode.SAR)
    }
    var showCurrencyMenu by remember { mutableStateOf(false) }

    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val nowTimeStr = remember { SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar")).format(Date()) }
    val parsedSavedDateParts = remember(editingAgreement?.id) {
        val raw = editingAgreement?.agreementDate.orEmpty()
        val datePart = raw.substringBefore(" • ").trim()
        val timePart = if (" • " in raw) raw.substringAfter(" • ").trim() else ""
        datePart to timePart
    }

    var agreementDate by remember(editingAgreement?.id) {
        mutableStateOf(
            parsedSavedDateParts.first.ifBlank {
                restoredDraft?.agreementDate?.ifBlank { todayStr } ?: todayStr
            }
        )
    }
    var agreementTime by remember(editingAgreement?.id) {
        mutableStateOf(
            parsedSavedDateParts.second.ifBlank {
                restoredDraft?.agreementTime?.ifBlank { nowTimeStr } ?: nowTimeStr
            }
        )
    }
    var dueDate by remember(editingAgreement?.id) {
        mutableStateOf(editingAgreement?.dueDate ?: restoredDraft?.dueDate.orEmpty())
    }
    var noteInput by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.specialTerms?.joinToString("\n")
                ?: restoredDraft?.specialTerms?.joinToString("\n").orEmpty()
        )
    }

    // ─────────────────────────────────────────────────────────────
    // الخانة رقم 3: الشهود
    // ─────────────────────────────────────────────────────────────
    var witness1Name by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.witnesses?.getOrNull(0)?.name
                ?: restoredDraft?.witnesses?.getOrNull(0)?.name.orEmpty()
        )
    }
    var witness1Phone by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.witnesses?.getOrNull(0)?.phone
                ?: restoredDraft?.witnesses?.getOrNull(0)?.phone.orEmpty()
        )
    }
    var witness1IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var witness1IdUri by remember { mutableStateOf<Uri?>(null) }

    var witness2Name by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.witnesses?.getOrNull(1)?.name
                ?: restoredDraft?.witnesses?.getOrNull(1)?.name.orEmpty()
        )
    }
    var witness2Phone by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.witnesses?.getOrNull(1)?.phone
                ?: restoredDraft?.witnesses?.getOrNull(1)?.phone.orEmpty()
        )
    }
    var witness2IdBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var witness2IdUri by remember { mutableStateOf<Uri?>(null) }

    // ─────────────────────────────────────────────────────────────
    // الخانة رقم 4: التوثيق ببصمة الإصبع
    // ─────────────────────────────────────────────────────────────
    var party1FingerprintId by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(0)?.signatureHash
                ?: editingAgreement?.parties?.getOrNull(0)?.credentialId
        )
    }
    var party2FingerprintId by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.parties?.getOrNull(1)?.signatureHash
                ?: editingAgreement?.parties?.getOrNull(1)?.credentialId
        )
    }
    var witness1FingerprintId by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.witnesses?.getOrNull(0)?.signatureHash
                ?: editingAgreement?.witnesses?.getOrNull(0)?.credentialId
        )
    }
    var witness2FingerprintId by remember(editingAgreement?.id) {
        mutableStateOf(
            editingAgreement?.witnesses?.getOrNull(1)?.signatureHash
                ?: editingAgreement?.witnesses?.getOrNull(1)?.credentialId
        )
    }

    // Camera & Gallery Image Pickers setup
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

    fun openCaptureDialog(target: String) {
        activeCaptureTarget = target
        showCaptureSourceDialog = true
    }

    // Auto Tafqeet calculation
    val parsedAmount = remember(amountInput) {
        amountInput.trim().replace(",", ".").toDoubleOrNull() ?: 0.0
    }
    val amountInArabicWords = remember(parsedAmount, selectedCurrency) {
        if (parsedAmount > 0.0) {
            ArabicTafqeet.tafqeet(parsedAmount, selectedCurrency.arabicLabel)
        } else {
            ""
        }
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(
        editingAgreement?.id,
        currentUserId,
        party1Name,
        party1Phone,
        party1Role,
        party2Name,
        party2Phone,
        party2Role,
        selectedType,
        agreementText,
        amountInput,
        selectedCurrency,
        agreementDate,
        agreementTime,
        dueDate,
        noteInput,
        witness1Name,
        witness1Phone,
        witness2Name,
        witness2Phone
    ) {
        if (editingAgreement == null && currentUserId.isNotBlank()) {
            delay(600)
            val hasAnyInput = party2Name.isNotBlank() ||
                party2Phone.isNotBlank() ||
                agreementText.isNotBlank() ||
                amountInput.isNotBlank() ||
                witness1Name.isNotBlank() ||
                witness2Name.isNotBlank()
            if (hasAnyInput) {
                DraftAutoSaveStore.save(
                    context = context,
                    userId = currentUserId,
                    snapshot = LocalDraftSnapshot(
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
                            Party(name = party1Name, phone = party1Phone, role = party1Role),
                            Party(name = party2Name, phone = party2Phone, role = party2Role)
                        ),
                        specialTerms = if (noteInput.isNotBlank()) listOf(noteInput) else emptyList(),
                        witnesses = listOfNotNull(
                            if (witness1Name.isNotBlank() || witness1Phone.isNotBlank()) {
                                Witness(name = witness1Name, phone = witness1Phone)
                            } else {
                                null
                            },
                            if (witness2Name.isNotBlank() || witness2Phone.isNotBlank()) {
                                Witness(name = witness2Name, phone = witness2Phone)
                            } else {
                                null
                            }
                        ),
                        savedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    // Handle feedback success navigation
    LaunchedEffect(actionFeedback) {
        if (actionFeedback is ActionFeedback.Success && actionFeedback.createdAgreementId != null) {
            onAgreementSaved(actionFeedback.createdAgreementId)
        }
    }

    BackHandler {
        onCancelEditing()
    }

    // Date picker helpers
    fun showDatePicker(initialDateStr: String, onDateSelected: (String) -> Unit) {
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
                val formatted = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                onDateSelected(formatted)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // Time picker helper
    fun showTimePicker(onTimeSelected: (String) -> Unit) {
        val cal = Calendar.getInstance()
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val isPm = hourOfDay >= 12
                val h12 = if (hourOfDay == 0) 12 else if (hourOfDay > 12) hourOfDay - 12 else hourOfDay
                val amPmStr = if (isPm) "م" else "ص"
                val timeFormatted = String.format(Locale.US, "%02d:%02d %s", h12, minute, amPmStr)
                onTimeSelected(timeFormatted)
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            false
        ).show()
    }

    // Fingerprint Authenticator & WhatsApp Sharer (fail-closed without deterministic fallback)
    fun triggerFingerprint(personKey: String, personName: String, onFinished: (String) -> Unit) {
        val cleanName = personName.ifBlank { "الطرف" }
        if (activity == null) {
            Toast.makeText(context, "تعذّر تهيئة مستشعر البصمة في هذه الشاشة.", Toast.LENGTH_LONG).show()
            return
        }
        val challengeHash = AgreementHasher.computeSha256(
            "$currentUserId|$personKey|$cleanName|${agreementText.take(64)}|${System.currentTimeMillis()}"
        )

        try {
            BiometricSigner.authenticateAndSign(
                activity = activity,
                uid = "${currentUserId}_$personKey",
                agreementCode = editingAgreement?.agreementCode?.ifBlank { "MTH" } ?: "MTH",
                versionHash = challengeHash,
                onSuccess = { res ->
                    val finalCode = "BIO-" + res.signatureHex.take(16).uppercase(Locale.US)
                    onFinished(finalCode)
                    Toast.makeText(context, "تم توثيق بصمة $cleanName وحفظها بنجاح ✓", Toast.LENGTH_SHORT).show()
                },
                onRequireDevicePasskeyFallback = {
                    Toast.makeText(
                        context,
                        "يرجى تفعيل البصمة أو قفل الجهاز لإتمام التوثيق البيومتري.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                onError = { errMsg ->
                    Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                }
            )
        } catch (_: Throwable) {
            Toast.makeText(context, "تعذّر الوصول لمستشعر البصمة على هذا الجهاز.", Toast.LENGTH_LONG).show()
        }
    }

    fun shareWhatsApp(personName: String, personRole: String, bioCode: String) {
        val link = "https://meethaq.app/verify/bio_$bioCode"
        val agreementTitle = if (agreementText.isNotBlank()) agreementText.take(40) else selectedType.arabicLabel
        val text = buildString {
            appendLine("📜 منصة ميثاق MEETHAQ لتوثيق العقود")
            appendLine("━━━━━━━━━━━━━━━━━━━")
            appendLine("تم اعتماد وتوثيق بصمة: $personName ($personRole)")
            appendLine("نوع الميثاق: ${selectedType.arabicLabel}")
            if (parsedAmount > 0.0) {
                appendLine("المبلغ: $parsedAmount ${selectedCurrency.arabicLabel}")
                if (amountInArabicWords.isNotBlank()) {
                    appendLine("($amountInArabicWords)")
                }
            }
            appendLine("تاريخ الاتفاق: $agreementDate - الوقت: $agreementTime")
            if (dueDate.isNotBlank()) {
                appendLine("تاريخ السداد: $dueDate")
            }
            appendLine("رمز البصمة المشفرة:")
            appendLine(bioCode)
            appendLine("رابط التحقق من البصمة المحفوظة:")
            appendLine(link)
            append("━━━━━━━━━━━━━━━━━━━\nاتفاق موثّق.. حق محفوظ.. بلا شهود")
        }

        try {
            val sendIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://api.whatsapp.com/send?text=" + java.net.URLEncoder.encode(text, "UTF-8"))
            }
            context.startActivity(sendIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallback, "مشاركة البصمة عبر"))
        }
    }

    fun copyLink(bioCode: String, personName: String) {
        val link = "https://meethaq.app/verify/bio_$bioCode"
        clipboardManager.setText(AnnotatedString(link))
        Toast.makeText(context, "تم نسخ رابط بصمة $personName للحافظة بنجاح ✓", Toast.LENGTH_SHORT).show()
    }

    fun buildIdAttachment(label: String, bitmap: Bitmap?, uri: Uri?): AgreementAttachment? {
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
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    AgreementAttachment(
                        fileName = "$label.jpg",
                        mimeType = mime,
                        sizeBytes = bytes.size.toLong(),
                        sha256Hash = AgreementHasher.computeBytesSha256(bytes)
                    )
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    fun performSubmit(asDraft: Boolean) {
        validationError = null
        onClearFeedback()

        val cleanP1Phone = PhoneNumberHelper.cleanInput(party1Phone)
        val cleanP2Phone = PhoneNumberHelper.cleanInput(party2Phone)
        val cleanW1Phone = PhoneNumberHelper.cleanInput(witness1Phone)
        val cleanW2Phone = PhoneNumberHelper.cleanInput(witness2Phone)
        val phoneRegex = Regex("^\\+?[0-9]{7,15}$")
        val cleanDescription = agreementText.trim()

        if (!asDraft) {
            if (party1Name.isBlank()) {
                validationError = "يرجى كتابة اسم الطرف الأول"
                return
            }
            if (cleanP1Phone.isBlank() && currentUserEmail.isBlank()) {
                validationError = "يرجى إدخال رقم هاتف الطرف الأول"
                return
            }
            if (cleanP1Phone.isNotBlank() && !cleanP1Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الطرف الأول غير صحيحة"
                return
            }
            if (party2Name.isBlank()) {
                validationError = "يرجى كتابة اسم الطرف الثاني"
                return
            }
            if (cleanP2Phone.isBlank()) {
                validationError = "يرجى إدخال رقم هاتف الطرف الثاني لإرسال الدعوة"
                return
            }
            if (!cleanP2Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الطرف الثاني غير صحيحة (7-15 رقماً)"
                return
            }
            if (cleanDescription.length < 10) {
                validationError = "يرجى كتابة نص الاتفاق في الخانة رقم 2 (10 أحرف على الأقل)"
                return
            }
            if (witness1Name.isNotBlank() && cleanW1Phone.isBlank()) {
                validationError = "يرجى إدخال رقم هاتف الشاهد الأول"
                return
            }
            if (cleanW1Phone.isNotBlank() && !cleanW1Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الشاهد الأول غير صحيحة"
                return
            }
            if (witness2Name.isNotBlank() && cleanW2Phone.isBlank()) {
                validationError = "يرجى إدخال رقم هاتف الشاهد الثاني"
                return
            }
            if (cleanW2Phone.isNotBlank() && !cleanW2Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الشاهد الثاني غير صحيحة"
                return
            }
        } else {
            if (party2Name.isBlank() || cleanP2Phone.isBlank() || !cleanP2Phone.matches(phoneRegex)) {
                validationError = "لحفظ المسودة، يرجى كتابة اسم الطرف الثاني ورقم هاتفه الصحيح"
                return
            }
            if (cleanDescription.length < 10) {
                validationError = "لحفظ المسودة، يرجى كتابة نص الاتفاق (10 أحرف على الأقل)"
                return
            }
            if (cleanP1Phone.isNotBlank() && !cleanP1Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الطرف الأول غير صحيحة"
                return
            }
            if (cleanW1Phone.isNotBlank() && !cleanW1Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الشاهد الأول غير صحيحة"
                return
            }
            if (cleanW2Phone.isNotBlank() && !cleanW2Phone.matches(phoneRegex)) {
                validationError = "صيغة رقم هاتف الشاهد الثاني غير صحيحة"
                return
            }
        }

        val rawTitle = if (cleanDescription.isNotBlank()) {
            cleanDescription.lines().firstOrNull()?.take(60).orEmpty()
        } else {
            selectedType.arabicLabel
        }
        val title = if (rawTitle.length >= 3) rawTitle else selectedType.arabicLabel

        val parties = listOf(
            Party(
                uid = editingAgreement?.parties?.getOrNull(0)?.uid ?: currentUserId,
                name = party1Name.trim().ifBlank { currentUserName.ifBlank { "الطرف الأول" } },
                email = currentUserEmail,
                phone = cleanP1Phone,
                role = party1Role.trim().ifBlank { "الطرف الأول" },
                biometricVerified = party1FingerprintId != null,
                credentialId = party1FingerprintId,
                signatureHash = party1FingerprintId,
                approved = false
            ),
            Party(
                uid = editingAgreement?.parties?.getOrNull(1)?.uid,
                name = party2Name.trim(),
                phone = cleanP2Phone,
                role = party2Role.trim().ifBlank { "الطرف الثاني" },
                biometricVerified = party2FingerprintId != null,
                credentialId = party2FingerprintId,
                signatureHash = party2FingerprintId,
                approved = false
            )
        )

        val witnessesList = mutableListOf<Witness>()
        if (witness1Name.isNotBlank() || cleanW1Phone.isNotBlank()) {
            witnessesList.add(
                Witness(
                    name = witness1Name.trim(),
                    phone = cleanW1Phone,
                    biometricVerified = witness1FingerprintId != null,
                    credentialId = witness1FingerprintId,
                    signatureHash = witness1FingerprintId,
                    approvedAtMillis = null
                )
            )
        }
        if (witness2Name.isNotBlank() || cleanW2Phone.isNotBlank()) {
            witnessesList.add(
                Witness(
                    name = witness2Name.trim(),
                    phone = cleanW2Phone,
                    biometricVerified = witness2FingerprintId != null,
                    credentialId = witness2FingerprintId,
                    signatureHash = witness2FingerprintId,
                    approvedAtMillis = null
                )
            )
        }

        val combinedAttachments = (
            editingAgreement?.attachments.orEmpty() +
                listOfNotNull(
                    buildIdAttachment("id_party1", party1IdBitmap, party1IdUri),
                    buildIdAttachment("id_party2", party2IdBitmap, party2IdUri),
                    buildIdAttachment("id_witness1", witness1IdBitmap, witness1IdUri),
                    buildIdAttachment("id_witness2", witness2IdBitmap, witness2IdUri)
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
            // Header Bar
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

            // Scrollable 4 Sections Form
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Validation or repository error banner if any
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

                // ══════════════════════════════════════════════════════════════════
                // 1️⃣ الخانة رقم 1: بيانات الأطراف (الطرف الأول والطرف الثاني)
                // ══════════════════════════════════════════════════════════════════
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
                        // Section Header
                        SectionTitleHeader(
                            number = "1",
                            title = "خانة رقم 1: تسجيل بيانات الأطراف",
                            subtitle = "بيانات الطرف الأول والطرف الثاني مع الصفة وتصوير الهوية"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // ──────── الطرف الأول ────────
                        Text(
                            text = "🔹 الطرف الأول (بياناتك أو المنشئ)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = GoldMetallic
                        )

                        OutlinedTextField(
                            value = party1Name,
                            onValueChange = { party1Name = it },
                            label = { Text("اسم الطرف الأول الكامل *") },
                            placeholder = { Text("مثال: خالد محمد المطاع") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("party1_name_input")
                        )

                        OutlinedTextField(
                            value = party1Phone,
                            onValueChange = { party1Phone = it },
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
                                onValueChange = { party1Role = it },
                                label = { Text("مربع صفة الطرف الأول *") },
                                placeholder = { Text("مثلاً: متسلف، مديون، دائن، مقرض، شريك، عامل...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("party1_role_input")
                            )

                            // مربع صغير كاميرا تصوير الهوية اختياري
                            IdCaptureSmallBox(
                                label = "هوية الطرف 1",
                                bitmap = party1IdBitmap,
                                uri = party1IdUri,
                                onOpenDialog = { openCaptureDialog("P1") },
                                onClear = { party1IdBitmap = null; party1IdUri = null },
                                modifier = Modifier.testTag("party1_camera_box")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // ──────── الطرف الثاني ────────
                        Text(
                            text = "🔹 الطرف الثاني",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = GoldMetallic
                        )

                        OutlinedTextField(
                            value = party2Name,
                            onValueChange = { party2Name = it },
                            label = { Text("اسم الطرف الثاني الكامل *") },
                            placeholder = { Text("مثال: عبد الله أحمد السعيد") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("party2_name_input")
                        )

                        OutlinedTextField(
                            value = party2Phone,
                            onValueChange = { party2Phone = it },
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
                                onValueChange = { party2Role = it },
                                label = { Text("مربع صفة الطرف الثاني *") },
                                placeholder = { Text("مثلاً: مديون، متسلف، مستأجر، عامل، كفيل...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("party2_role_input")
                            )

                            // مربع صغير كاميرا تصوير الهوية اختياري
                            IdCaptureSmallBox(
                                label = "هوية الطرف 2",
                                bitmap = party2IdBitmap,
                                uri = party2IdUri,
                                onOpenDialog = { openCaptureDialog("P2") },
                                onClear = { party2IdBitmap = null; party2IdUri = null },
                                modifier = Modifier.testTag("party2_camera_box")
                            )
                        }
                    }
                }

                // ══════════════════════════════════════════════════════════════════
                // 2️⃣ الخانة رقم 2: كتابة الاتفاق والمبالغ والتواريخ
                // ══════════════════════════════════════════════════════════════════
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

                        // زر واحد جامع لخيارات سلف، دين، شركة، اتفاق...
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
                                            selectedType = typeItem
                                            showTypePickerMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // كتابة نص الاتفاق
                        OutlinedTextField(
                            value = agreementText,
                            onValueChange = { agreementText = it },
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

                        // خانة كتابة المبلغ واختيار العملة
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                label = { Text("خانة كتابة المبلغ *") },
                                placeholder = { Text("مثال: 5000") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.5f)
                                    .testTag("amount_number_input")
                            )

                            // زر اختيار العملة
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
                                                selectedCurrency = cur
                                                showCurrencyMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // مربع يكتب المبلغ بالحروف أوتوماتيكياً (Tafqeet)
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

                        // تاريخ الاتفاق والوقت وتاريخ السداد
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = agreementDate,
                                onValueChange = { agreementDate = it },
                                label = { Text("تاريخ الاتفاق *") },
                                trailingIcon = {
                                    TextButton(onClick = { showDatePicker(agreementDate) { agreementDate = it } }) {
                                        Text("تغيير", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = agreementTime,
                                onValueChange = { agreementTime = it },
                                label = { Text("الوقت *") },
                                trailingIcon = {
                                    TextButton(onClick = { showTimePicker { agreementTime = it } }) {
                                        Text("تغيير", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = dueDate,
                            onValueChange = { dueDate = it },
                            label = { Text("تاريخ السداد / إنهاء الاتفاق") },
                            placeholder = { Text("مثال: 2026-12-31") },
                            trailingIcon = {
                                TextButton(onClick = { showDatePicker(if (dueDate.isNotBlank()) dueDate else todayStr) { dueDate = it } }) {
                                    Text("اختيار", style = MaterialTheme.typography.labelSmall, color = GoldMetallic)
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // مربع ملاحظة
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text("مربع ملاحظة (اختياري)") },
                            placeholder = { Text("أي ملاحظات إضافية، سندات ضمان، طريقة التسليم، إلخ...") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("note_input")
                        )
                    }
                }

                // ══════════════════════════════════════════════════════════════════
                // 3️⃣ الخانة رقم 3: الشهود
                // ══════════════════════════════════════════════════════════════════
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

                        // ──────── الشاهد الأول ────────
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
                                    onValueChange = { witness1Name = it },
                                    label = { Text("اسم الشاهد الأول") },
                                    placeholder = { Text("مثال: سالم ناصر العتيبي") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = witness1Phone,
                                    onValueChange = { witness1Phone = it },
                                    label = { Text("رقم هاتف الشاهد الأول") },
                                    placeholder = { Text("05XXXXXXXX") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // مربع كاميرا تصوير الهوية اختياري
                            IdCaptureSmallBox(
                                label = "هوية شاهد 1",
                                bitmap = witness1IdBitmap,
                                uri = witness1IdUri,
                                onOpenDialog = { openCaptureDialog("W1") },
                                onClear = { witness1IdBitmap = null; witness1IdUri = null },
                                modifier = Modifier.testTag("witness1_camera_box")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // ──────── الشاهد الثاني ────────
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
                                    onValueChange = { witness2Name = it },
                                    label = { Text("اسم الشاهد الثاني") },
                                    placeholder = { Text("مثال: فهد عبد الرحمن القحطاني") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = witness2Phone,
                                    onValueChange = { witness2Phone = it },
                                    label = { Text("رقم هاتف الشاهد الثاني") },
                                    placeholder = { Text("05XXXXXXXX") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // مربع كاميرا تصوير الهوية اختياري
                            IdCaptureSmallBox(
                                label = "هوية شاهد 2",
                                bitmap = witness2IdBitmap,
                                uri = witness2IdUri,
                                onOpenDialog = { openCaptureDialog("W2") },
                                onClear = { witness2IdBitmap = null; witness2IdUri = null },
                                modifier = Modifier.testTag("witness2_camera_box")
                            )
                        }
                    }
                }

                // ══════════════════════════════════════════════════════════════════
                // 4️⃣ الخانة رقم 4: التوثيق ببصمة الإصبع
                // ══════════════════════════════════════════════════════════════════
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

                        // 1. بصمة إصبع الطرف الأول
                        FingerprintItemCard(
                            roleTitle = "الطرف الأول",
                            personName = party1Name.ifBlank { "الطرف الأول" },
                            personRole = party1Role.ifBlank { "طرف أول" },
                            bioCode = party1FingerprintId,
                            onPlaceFingerprint = {
                                triggerFingerprint("P1", party1Name) { code ->
                                    party1FingerprintId = code
                                }
                            },
                            onCopyLink = { code -> copyLink(code, party1Name) },
                            onShareWhatsApp = { code -> shareWhatsApp(party1Name, party1Role, code) }
                        )

                        // 2. بصمة إصبع الطرف الثاني
                        FingerprintItemCard(
                            roleTitle = "الطرف الثاني",
                            personName = party2Name.ifBlank { "الطرف الثاني" },
                            personRole = party2Role.ifBlank { "طرف ثانٍ" },
                            bioCode = party2FingerprintId,
                            onPlaceFingerprint = {
                                triggerFingerprint("P2", party2Name) { code ->
                                    party2FingerprintId = code
                                }
                            },
                            onCopyLink = { code -> copyLink(code, party2Name) },
                            onShareWhatsApp = { code -> shareWhatsApp(party2Name, party2Role, code) }
                        )

                        // 3. بصمة الشاهد الأول
                        FingerprintItemCard(
                            roleTitle = "الشاهد الأول",
                            personName = witness1Name.ifBlank { "الشاهد الأول" },
                            personRole = "شاهد أول",
                            bioCode = witness1FingerprintId,
                            onPlaceFingerprint = {
                                triggerFingerprint("W1", witness1Name) { code ->
                                    witness1FingerprintId = code
                                }
                            },
                            onCopyLink = { code -> copyLink(code, witness1Name) },
                            onShareWhatsApp = { code -> shareWhatsApp(witness1Name, "شاهد أول", code) }
                        )

                        // 4. بصمة الشاهد الثاني
                        FingerprintItemCard(
                            roleTitle = "الشاهد الثاني",
                            personName = witness2Name.ifBlank { "الشاهد الثاني" },
                            personRole = "شاهد ثانٍ",
                            bioCode = witness2FingerprintId,
                            onPlaceFingerprint = {
                                triggerFingerprint("W2", witness2Name) { code ->
                                    witness2FingerprintId = code
                                }
                            },
                            onCopyLink = { code -> copyLink(code, witness2Name) },
                            onShareWhatsApp = { code -> shareWhatsApp(witness2Name, "شاهد ثانٍ", code) }
                        )
                    }
                }

                // ─────────────────────────────────────────────────────────────
                // الأزرار الختامية: الحفظ والاعتماد
                // ─────────────────────────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { performSubmit(asDraft = false) },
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
                        onClick = { performSubmit(asDraft = true) },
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

    // Modal to choose camera vs gallery for ID capture
    if (showCaptureSourceDialog) {
        AlertDialog(
            onDismissRequest = { showCaptureSourceDialog = false },
            title = {
                Text("تصوير بطاقة الهوية (اختياري)", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("اختر طريقة التقاط صورة الهوية للطرف المختار:")
            },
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

// ─────────────────────────────────────────────────────────────────────────────
// Reusable UI Components for the 4 Sections
// ─────────────────────────────────────────────────────────────────────────────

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
private fun FingerprintItemCard(
    roleTitle: String,
    personName: String,
    personRole: String,
    bioCode: String?,
    onPlaceFingerprint: () -> Unit,
    onCopyLink: (String) -> Unit,
    onShareWhatsApp: (String) -> Unit
) {
    val isSaved = bioCode != null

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
                Column {
                    Text(
                        text = "بصمة إصبع: $roleTitle",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldMetallic
                    )
                    Text(
                        text = "$personName ($personRole)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // زر وضع البصمة
                Button(
                    onClick = onPlaceFingerprint,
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

            // مربع حفظ البصمة
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = if (isSaved) EmeraldVerified.copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, if (isSaved) EmeraldVerified.copy(alpha = 0.5f) else Color.Gray.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Info,
                        contentDescription = null,
                        tint = if (isSaved) EmeraldVerified else Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isSaved) {
                            "تم حفظ البصمة بنجاح في شريحة الأمان ✓ ($bioCode)"
                        } else {
                            "مربع حفظ البصمة: (بانتظار الضغط على زر وضع البصمة بالأعلى)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isSaved) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSaved) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // أزرار نسخ الرابط ومشاركة واتساب
            if (isSaved && bioCode != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopyLink(bioCode) },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, GoldMetallic)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = GoldMetallic, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("نسخ رابط البصمة", style = MaterialTheme.typography.labelMedium, color = GoldMetallic)
                    }

                    Button(
                        onClick = { onShareWhatsApp(bioCode) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF25D366),
                            contentColor = Color.White
                        ),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مشاركة واتساب", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
