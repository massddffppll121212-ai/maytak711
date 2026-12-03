package com.example.data

import android.content.Context
import android.os.Build
import androidx.room.withTransaction
import com.example.crypto.AgreementHasher
import com.example.data.local.LocalAmendmentEntity
import com.example.data.local.LocalAuditLogEntity
import com.example.data.local.LocalDisputeEntity
import com.example.data.local.LocalInvitationEntity
import com.example.data.local.LocalOtpApprovalEntity
import com.example.data.local.LocalPaymentEntity
import com.example.data.local.LocalSignatureEntity
import com.example.data.local.LocalUserProfileEntity
import com.example.data.local.LocalVaultDocEntity
import com.example.data.local.MeethaqDao
import com.example.data.local.MeethaqDatabase
import com.example.data.local.MeethaqJsonMapper
import com.example.data.local.toEntity
import com.example.model.Agreement
import com.example.model.AgreementAmendment
import com.example.model.AgreementAttachment
import com.example.model.AgreementDispute
import com.example.model.AgreementPayment
import com.example.model.AgreementSignature
import com.example.model.AgreementStatus
import com.example.model.AgreementType
import com.example.model.AgreementVersion
import com.example.model.AmendmentStatus
import com.example.model.AuditLog
import com.example.model.CurrencyCode
import com.example.model.DisputeReply
import com.example.model.DisputeStatus
import com.example.model.Invitation
import com.example.model.InvitationPurpose
import com.example.model.OtpChallengeRecord
import com.example.model.Party
import com.example.model.PaymentConfirmationMode
import com.example.model.PaymentMethodType
import com.example.model.PaymentStatus
import com.example.model.ThemePreference
import com.example.model.Timestamp
import com.example.model.UserProfile
import com.example.model.VaultDocument
import com.example.model.Witness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

const val LOCAL_USER_ID = "local_user"
const val DEFAULT_LOCAL_NAME = "مستخدم ميثاق"

data class OtpChallengeIssued(
    val challengeId: String,
    val agreementId: String,
    val verificationCode: String,
    val expiresAtMillis: Long,
    val targetIdentifier: String
)

data class OtpVerificationOutcome(
    val verified: Boolean,
    val remainingAttempts: Int,
    val message: String
)

fun toArabicErrorMessage(error: Throwable?): String {
    if (error is CancellationException) throw error
    return error?.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "حدث خطأ غير متوقع أثناء تنفيذ العملية."
}

class AgreementRepository(
    private val dao: MeethaqDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { it() }
) {
    constructor(database: MeethaqDatabase) : this(
        dao = database.meethaqDao(),
        runInTransaction = { block -> database.withTransaction { block() } }
    )

    constructor(context: Context) : this(MeethaqDatabase.getInstance(context))

    private suspend fun getActorProfile(): UserProfile {
        val existing = dao.getUserProfile(LOCAL_USER_ID)
        if (existing != null) return existing.toDomain()
        val now = System.currentTimeMillis()
        val created = LocalUserProfileEntity(
            userId = LOCAL_USER_ID,
            fullName = DEFAULT_LOCAL_NAME,
            phone = "",
            photoUri = null,
            phoneVerified = false,
            biometricCredentialId = null,
            preferredTheme = ThemePreference.SYSTEM.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.upsertUserProfile(created)
        return created.toDomain()
    }

    fun observeUserProfile(userId: String = LOCAL_USER_ID): Flow<UserProfile?> =
        dao.observeUserProfile(userId).map { it?.toDomain() }

    fun observeVaultDocuments(userId: String = LOCAL_USER_ID): Flow<List<VaultDocument>> =
        dao.observeVaultDocuments(userId).map { list -> list.map { it.toDomain() } }

    fun observeInvitations(
        userId: String = LOCAL_USER_ID,
        email: String = "",
        phone: String = ""
    ): Flow<List<Invitation>> =
        dao.observeInvitations().map { list -> list.map { it.toDomain() } }

    fun observeAllAgreements(
        userId: String = LOCAL_USER_ID,
        email: String = "",
        phone: String = ""
    ): Flow<List<Agreement>> =
        dao.observeAllAgreements().map { list -> list.map { it.toDomain() } }

    fun observeAgreementById(userId: String = LOCAL_USER_ID, agreementId: String): Flow<Agreement?> =
        dao.observeAgreementById(agreementId).map { it?.toDomain() }

    fun observeAgreementPayments(userId: String = LOCAL_USER_ID, agreement: Agreement): Flow<List<AgreementPayment>> =
        dao.observePayments(agreement.id).map { list -> list.map { it.toDomain() } }

    fun observeAgreementDisputes(userId: String = LOCAL_USER_ID, agreement: Agreement): Flow<List<AgreementDispute>> =
        dao.observeDisputes(agreement.id).map { list -> list.map { it.toDomain() } }

    fun observeAgreementAuditLogs(userId: String = LOCAL_USER_ID, agreement: Agreement): Flow<List<AuditLog>> =
        dao.observeAuditLogs(agreement.id).map { list -> list.map { it.toDomain() } }

    fun observeAgreementSignatures(userId: String = LOCAL_USER_ID, agreement: Agreement): Flow<List<AgreementSignature>> =
        dao.observeSignatures(agreement.id).map { list -> list.map { it.toDomain() } }

    fun observeAgreementAmendments(userId: String = LOCAL_USER_ID, agreement: Agreement): Flow<List<AgreementAmendment>> =
        dao.observeAmendments(agreement.id).map { list -> list.map { it.toDomain() } }

    fun observeAgreementApprovals(userId: String = LOCAL_USER_ID, agreement: Agreement): Flow<List<OtpChallengeRecord>> =
        dao.observeOtpApprovals(agreement.id).map { list -> list.map { it.toDomain() } }

    suspend fun ensureLocalUserProfile(): Result<UserProfile> = runCatching {
        getActorProfile()
    }

    suspend fun updateThemePreference(preference: ThemePreference): Result<Unit> = runCatching {
        val current = dao.getUserProfile(LOCAL_USER_ID)
        val now = System.currentTimeMillis()
        val updated = (current ?: LocalUserProfileEntity(
            userId = LOCAL_USER_ID,
            fullName = DEFAULT_LOCAL_NAME,
            phone = "",
            photoUri = null,
            phoneVerified = false,
            biometricCredentialId = null,
            preferredTheme = preference.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )).copy(
            preferredTheme = preference.name,
            updatedAtMillis = now
        )
        dao.upsertUserProfile(updated)
    }

    suspend fun updateUserProfile(fullName: String, phone: String): Result<Unit> = runCatching {
        val cleanName = fullName.trim()
        require(cleanName.length >= 2) { "الاسم الكامل يجب أن يكون حرفين على الأقل" }
        val cleanPhone = phone.trim()
        if (cleanPhone.isNotEmpty()) {
            require(cleanPhone.matches(Regex("^\\+?[0-9]{7,15}$"))) { "صيغة رقم الهاتف غير صحيحة" }
        }
        val current = dao.getUserProfile(LOCAL_USER_ID)
        val now = System.currentTimeMillis()
        val updated = (current ?: LocalUserProfileEntity(
            userId = LOCAL_USER_ID,
            fullName = cleanName,
            phone = cleanPhone,
            photoUri = null,
            phoneVerified = cleanPhone.isNotEmpty(),
            biometricCredentialId = null,
            preferredTheme = ThemePreference.SYSTEM.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )).copy(
            fullName = cleanName,
            phone = cleanPhone,
            phoneVerified = if (cleanPhone.isNotEmpty()) true else current?.phoneVerified == true,
            updatedAtMillis = now
        )
        dao.upsertUserProfile(updated)
    }

    suspend fun updateUserPhone(phone: String): Result<Unit> = runCatching {
        val cleanPhone = phone.trim()
        require(cleanPhone.matches(Regex("^\\+?[0-9]{7,15}$"))) { "صيغة رقم الهاتف غير صحيحة" }
        val current = dao.getUserProfile(LOCAL_USER_ID)
        val now = System.currentTimeMillis()
        val updated = (current ?: LocalUserProfileEntity(
            userId = LOCAL_USER_ID,
            fullName = DEFAULT_LOCAL_NAME,
            phone = cleanPhone,
            photoUri = null,
            phoneVerified = true,
            biometricCredentialId = null,
            preferredTheme = ThemePreference.SYSTEM.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )).copy(
            phone = cleanPhone,
            phoneVerified = true,
            updatedAtMillis = now
        )
        dao.upsertUserProfile(updated)
    }

    suspend fun updateUserPhotoUri(photoUri: String): Result<Unit> = runCatching {
        val current = dao.getUserProfile(LOCAL_USER_ID)
        val now = System.currentTimeMillis()
        val updated = (current ?: LocalUserProfileEntity(
            userId = LOCAL_USER_ID,
            fullName = DEFAULT_LOCAL_NAME,
            phone = "",
            photoUri = photoUri,
            phoneVerified = false,
            biometricCredentialId = null,
            preferredTheme = ThemePreference.SYSTEM.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )).copy(
            photoUri = photoUri,
            updatedAtMillis = now
        )
        dao.upsertUserProfile(updated)
    }

    suspend fun saveUserCredentialId(credentialId: String): Result<Unit> = runCatching {
        val current = dao.getUserProfile(LOCAL_USER_ID)
        val now = System.currentTimeMillis()
        val updated = (current ?: LocalUserProfileEntity(
            userId = LOCAL_USER_ID,
            fullName = DEFAULT_LOCAL_NAME,
            phone = "",
            photoUri = null,
            phoneVerified = false,
            biometricCredentialId = credentialId,
            preferredTheme = ThemePreference.SYSTEM.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )).copy(
            biometricCredentialId = credentialId,
            updatedAtMillis = now
        )
        dao.upsertUserProfile(updated)
    }

    suspend fun addVaultDocument(
        title: String,
        category: String,
        referenceCode: String,
        notes: String?
    ): Result<String> = runCatching {
        val cleanTitle = title.trim()
        val cleanCategory = category.trim()
        val cleanRef = referenceCode.trim()
        require(cleanTitle.length >= 2) { "عنوان الوثيقة مطلوب" }
        require(cleanCategory.length >= 2) { "تصنيف الوثيقة مطلوب" }
        require(cleanRef.length >= 2) { "الرمز المرجعي مطلوب" }

        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val now = System.currentTimeMillis()
        val docId = AgreementHasher.generateToken("vlt")
        val hash = AgreementHasher.computeSha256("$LOCAL_USER_ID|$cleanTitle|$cleanCategory|$cleanRef|$now")

        dao.insertVaultDocument(
            LocalVaultDocEntity(
                id = docId,
                userId = LOCAL_USER_ID,
                title = cleanTitle,
                category = cleanCategory,
                referenceCode = cleanRef,
                notes = cleanNotes,
                sha256Hash = hash,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        docId
    }

    suspend fun createOrUpdateAgreement(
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
    ): Result<String> = runCatching {
        val profile = getActorProfile()
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        require(cleanTitle.length >= 3) { "عنوان الميثاق يجب أن يكون 3 أحرف على الأقل" }
        require(cleanDesc.length >= 10) { "نص الاتفاق يجب أن يكون 10 أحرف على الأقل" }
        require(amount.isFinite() && amount >= 0.0 && amount <= 10_000_000_000.0) { "قيمة المبلغ خارج النطاق المسموح" }
        require(invitedParties.isNotEmpty()) { "يجب وجود طرف أول على الأقل في الميثاق" }

        if (existingAgreement != null) {
            require(
                existingAgreement.statusEnum == AgreementStatus.DRAFT ||
                    existingAgreement.statusEnum == AgreementStatus.NEEDS_EDIT
            ) {
                "لا يمكن تعديل ميثاق معتمد أو قيد المراجعة النهائية"
            }
        }

        val now = System.currentTimeMillis()
        val agreementId = existingAgreement?.id?.takeIf { it.isNotBlank() } ?: AgreementHasher.generateToken("ag")
        val agreementCode = existingAgreement?.agreementCode?.takeIf { it.isNotBlank() }
            ?: AgreementHasher.generateAgreementCode()

        val ownerName = invitedParties.firstOrNull()?.name?.trim()?.ifBlank { null }
            ?: profile.fullName.ifBlank { DEFAULT_LOCAL_NAME }
        val ownerPhone = invitedParties.firstOrNull()?.phone?.trim()?.ifBlank { null }
            ?: profile.phone

        val normalizedParties = invitedParties.mapIndexed { idx, p ->
            val fpToken = p.signatureHash?.takeIf { it.isNotBlank() } ?: p.credentialId?.takeIf { it.isNotBlank() }
            val hasSection4Fp = fpToken != null
            Party(
                uid = p.uid?.takeIf { it.isNotBlank() } ?: if (idx == 0) LOCAL_USER_ID else null,
                name = p.name.trim(),
                email = "",
                phone = p.phone.trim(),
                role = p.role.trim().ifBlank { if (idx == 0) "الطرف الأول" else "الطرف الثاني" },
                verifiedPhone = p.verifiedPhone,
                biometricVerified = p.biometricVerified,
                approved = p.approved || hasSection4Fp,
                credentialId = p.credentialId?.takeIf { it.isNotBlank() } ?: fpToken,
                signedAtMillis = p.signedAtMillis ?: if (hasSection4Fp) now else null,
                verificationMethod = p.verificationMethod?.takeIf { it.isNotBlank() }
                    ?: if (hasSection4Fp) "SECTION4_BIOMETRIC" else null,
                signatureHash = p.signatureHash?.takeIf { it.isNotBlank() } ?: fpToken
            )
        }

        val normalizedWitnesses = witnesses.map { w ->
            val fpToken = w.signatureHash?.takeIf { it.isNotBlank() } ?: w.credentialId?.takeIf { it.isNotBlank() }
            val hasSection4Fp = fpToken != null
            Witness(
                uid = w.uid,
                name = w.name.trim(),
                email = "",
                phone = w.phone.trim(),
                nationalId = w.nationalId?.trim()?.takeIf { it.isNotBlank() },
                approvedAtMillis = w.approvedAtMillis ?: if (hasSection4Fp) now else null,
                verifiedPhone = w.verifiedPhone,
                biometricVerified = w.biometricVerified,
                credentialId = w.credentialId?.takeIf { it.isNotBlank() } ?: fpToken,
                verificationMethod = w.verificationMethod?.takeIf { it.isNotBlank() }
                    ?: if (hasSection4Fp) "SECTION4_BIOMETRIC" else null,
                signatureHash = w.signatureHash?.takeIf { it.isNotBlank() } ?: fpToken
            )
        }

        val cleanRights = rights.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
        val cleanObligations = obligations.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
        val cleanSpecialTerms = specialTerms.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
        val cleanAttachments = attachments.take(10)

        val participantUids = (
            listOf(LOCAL_USER_ID) +
                normalizedParties.mapNotNull { it.uid } +
                normalizedWitnesses.mapNotNull { it.uid }
            ).distinct()
        val participantPhones = (
            listOf(ownerPhone).filter { it.isNotBlank() } +
                normalizedParties.map { it.phone }.filter { it.isNotBlank() } +
                normalizedWitnesses.map { it.phone }.filter { it.isNotBlank() }
            ).distinct()

        val nextVersionNumber = (existingAgreement?.versions?.size ?: 0) + 1
        val versionId = "v$nextVersionNumber"
        val contentHash = AgreementHasher.computeContentHash(
            agreementCode = agreementCode,
            title = cleanTitle,
            type = type.name,
            description = cleanDesc,
            amount = amount,
            currency = currency.name,
            paymentMethod = paymentMethod.name,
            startDate = startDate.trim(),
            dueDate = dueDate.trim(),
            rights = cleanRights,
            obligations = cleanObligations,
            specialTerms = cleanSpecialTerms,
            ownerId = LOCAL_USER_ID,
            participantEmails = emptyList()
        )

        val updatedVersions = (existingAgreement?.versions.orEmpty()) + AgreementVersion(
            versionId = versionId,
            hash = contentHash,
            createdAtMillis = now,
            approvedBy = emptyList()
        )

        val targetStatus = if (submitAsPending) AgreementStatus.PENDING else AgreementStatus.DRAFT
        val updatedAgreement = Agreement(
            id = agreementId,
            ownerId = LOCAL_USER_ID,
            ownerName = ownerName,
            ownerEmail = "",
            ownerPhone = ownerPhone,
            agreementCode = agreementCode,
            title = cleanTitle,
            type = type.name,
            description = cleanDesc,
            status = targetStatus.name,
            currency = currency.name,
            amount = amount,
            paidTotal = existingAgreement?.paidTotal ?: 0.0,
            agreementDate = agreementDate.trim(),
            startDate = startDate.trim(),
            dueDate = dueDate.trim(),
            paymentMethod = paymentMethod.name,
            rights = cleanRights,
            obligations = cleanObligations,
            specialTerms = cleanSpecialTerms,
            parties = normalizedParties,
            witnesses = normalizedWitnesses,
            attachments = cleanAttachments,
            participantUids = participantUids,
            participantEmails = emptyList(),
            participantPhones = participantPhones,
            currentVersionId = versionId,
            versions = updatedVersions,
            contentHash = contentHash,
            approvedHash = "",
            approvedSnapshot = null,
            lastAppliedAmendmentId = existingAgreement?.lastAppliedAmendmentId,
            editRequestNote = null,
            archived = false,
            lockedAt = null,
            createdAt = existingAgreement?.createdAt ?: Timestamp.fromMillis(now),
            updatedAt = Timestamp.fromMillis(now)
        )

        runInTransaction {
            dao.upsertAgreement(updatedAgreement.toEntity())

            val deviceHash = AgreementHasher.computeSha256("${Build.MODEL}|${Build.BRAND}")
            val uaHash = AgreementHasher.computeSha256("Android-${Build.VERSION.SDK_INT}")
            var capturedSignaturesCount = 0

            normalizedParties.forEachIndexed { idx, party ->
                val token = party.signatureHash?.takeIf { it.isNotBlank() } ?: party.credentialId?.takeIf { it.isNotBlank() }
                if (token != null) {
                    capturedSignaturesCount++
                    dao.upsertSignature(
                        LocalSignatureEntity(
                            id = "${agreementId}_party_${idx}_$versionId",
                            agreementId = agreementId,
                            userId = party.uid ?: LOCAL_USER_ID,
                            signerName = party.name.ifBlank { "الطرف ${idx + 1}" },
                            role = party.role.ifBlank { "PARTY" },
                            versionId = versionId,
                            versionHash = contentHash,
                            phoneVerified = party.verifiedPhone,
                            biometricVerified = party.biometricVerified,
                            credentialId = token,
                            verificationMethod = party.verificationMethod ?: "SECTION4_BIOMETRIC",
                            ipHash = deviceHash,
                            uaHash = uaHash,
                            signedAtMillis = party.signedAtMillis ?: now
                        )
                    )
                }
            }

            normalizedWitnesses.forEachIndexed { idx, witness ->
                val token = witness.signatureHash?.takeIf { it.isNotBlank() } ?: witness.credentialId?.takeIf { it.isNotBlank() }
                if (token != null) {
                    capturedSignaturesCount++
                    dao.upsertSignature(
                        LocalSignatureEntity(
                            id = "${agreementId}_witness_${idx}_$versionId",
                            agreementId = agreementId,
                            userId = witness.uid ?: LOCAL_USER_ID,
                            signerName = witness.name.ifBlank { "شاهد ${idx + 1}" },
                            role = "شاهد",
                            versionId = versionId,
                            versionHash = contentHash,
                            phoneVerified = witness.verifiedPhone,
                            biometricVerified = witness.biometricVerified,
                            credentialId = token,
                            verificationMethod = witness.verificationMethod ?: "SECTION4_BIOMETRIC",
                            ipHash = deviceHash,
                            uaHash = uaHash,
                            signedAtMillis = witness.approvedAtMillis ?: now
                        )
                    )
                }
            }

            insertAuditLogEntry(
                agreementId = agreementId,
                action = when {
                    existingAgreement == null && submitAsPending -> "إنشاء وإصدار ميثاق جديد"
                    existingAgreement == null -> "إنشاء مسودة ميثاق جديدة"
                    submitAsPending -> "إصدار الميثاق للاعتماد ($versionId)"
                    else -> "تحديث مسودة الميثاق ($versionId)"
                },
                actorName = ownerName,
                note = buildString {
                    append("بصمة المحتوى: ${contentHash.take(16)}…")
                    if (capturedSignaturesCount > 0) {
                        append(" • بصمات محفوظة: $capturedSignaturesCount")
                    }
                },
                snapshotHash = contentHash,
                metadata = mapOf(
                    "versionId" to versionId,
                    "status" to targetStatus.name,
                    "capturedSignatures" to capturedSignaturesCount
                )
            )

            if (submitAsPending) {
                createLocalInvitationsForAgreement(updatedAgreement, ownerName)
            }
        }

        agreementId
    }

    private suspend fun createLocalInvitationsForAgreement(agreement: Agreement, inviterName: String): Int {
        val now = System.currentTimeMillis()
        val expiresAt = now + 7L * 24L * 60L * 60L * 1000L
        var count = 0

        agreement.parties.drop(1).forEach { party ->
            if (party.phone.isNotBlank() || party.name.isNotBlank()) {
                val token = AgreementHasher.generateStrongInviteToken("inv")
                val cleanPhone = party.phone.trim()
                dao.upsertInvitation(
                    LocalInvitationEntity(
                        id = token,
                        agreementId = agreement.id,
                        agreementCode = agreement.agreementCode,
                        agreementTitle = agreement.title,
                        agreementSummary = agreement.description.take(140),
                        inviterUid = LOCAL_USER_ID,
                        inviterName = inviterName,
                        inviteePhone = cleanPhone,
                        inviteePhoneLast3 = if (cleanPhone.length >= 3) cleanPhone.takeLast(3) else "",
                        purpose = InvitationPurpose.PARTY.name,
                        expiresAtMillis = expiresAt,
                        usedAtMillis = null,
                        createdAtMillis = now
                    )
                )
                count++
            }
        }

        agreement.witnesses.forEach { witness ->
            if (witness.phone.isNotBlank() || witness.name.isNotBlank()) {
                val token = AgreementHasher.generateStrongInviteToken("inv")
                val cleanPhone = witness.phone.trim()
                dao.upsertInvitation(
                    LocalInvitationEntity(
                        id = token,
                        agreementId = agreement.id,
                        agreementCode = agreement.agreementCode,
                        agreementTitle = agreement.title,
                        agreementSummary = agreement.description.take(140),
                        inviterUid = LOCAL_USER_ID,
                        inviterName = inviterName,
                        inviteePhone = cleanPhone,
                        inviteePhoneLast3 = if (cleanPhone.length >= 3) cleanPhone.takeLast(3) else "",
                        purpose = InvitationPurpose.WITNESS.name,
                        expiresAtMillis = expiresAt,
                        usedAtMillis = null,
                        createdAtMillis = now
                    )
                )
                count++
            }
        }
        return count
    }

    suspend fun sendAgreementInvitations(agreement: Agreement): Result<Int> = runCatching {
        val profile = getActorProfile()
        val latest = dao.getAgreementById(agreement.id)?.toDomain() ?: agreement
        val count = createLocalInvitationsForAgreement(latest, profile.fullName)
        insertAuditLogEntry(
            agreementId = latest.id,
            action = "إصدار روابط مشاركة ودعوة للميثاق",
            actorName = profile.fullName,
            note = "عدد الروابط المُصدرة: $count",
            snapshotHash = latest.contentHash
        )
        count
    }

    suspend fun archiveAgreement(agreement: Agreement): Result<Unit> = runCatching {
        val profile = getActorProfile()
        val entity = dao.getAgreementById(agreement.id)
            ?: throw IllegalStateException("الميثاق غير موجود")
        val domain = entity.toDomain()
        require(
            domain.statusEnum == AgreementStatus.DRAFT ||
                domain.statusEnum == AgreementStatus.NEEDS_EDIT
        ) {
            "يمكن أرشفة المسودات فقط قبل الاعتماد النهائي"
        }
        val now = System.currentTimeMillis()
        dao.upsertAgreement(entity.copy(archived = true, updatedAtMillis = now))
        insertAuditLogEntry(
            agreementId = domain.id,
            action = "أرشفة المسودة",
            actorName = profile.fullName,
            snapshotHash = domain.contentHash
        )
    }

    suspend fun sendVerificationOtp(
        context: Context,
        agreement: Agreement,
        targetIdentifier: String
    ): Result<OtpChallengeIssued> = runCatching {
        val now = System.currentTimeMillis()
        val code = AgreementHasher.generateNumericOtp(6)
        val salt = AgreementHasher.generateSalt()
        val challengeId = AgreementHasher.generateToken("otp")
        val target = targetIdentifier.trim().ifBlank { agreement.ownerPhone.ifBlank { "التحقق المحلي" } }
        val otpHash = AgreementHasher.hashOtpChallenge(
            agreementId = agreement.id,
            targetUid = LOCAL_USER_ID,
            otp = code,
            salt = salt
        )
        val expiresAt = now + 5L * 60L * 1000L

        dao.upsertOtpApproval(
            LocalOtpApprovalEntity(
                id = challengeId,
                agreementId = agreement.id,
                targetUid = LOCAL_USER_ID,
                targetIdentifier = target,
                otpHash = otpHash,
                otpSalt = salt,
                attempts = 0,
                maxAttempts = 5,
                used = false,
                verified = false,
                expiresAtMillis = expiresAt,
                createdAtMillis = now,
                verifiedAtMillis = null
            )
        )

        OtpChallengeIssued(
            challengeId = challengeId,
            agreementId = agreement.id,
            verificationCode = code,
            expiresAtMillis = expiresAt,
            targetIdentifier = target
        )
    }

    suspend fun verifyVerificationOtp(
        context: Context,
        agreement: Agreement,
        challengeId: String,
        enteredOtp: String
    ): Result<OtpVerificationOutcome> = runCatching {
        val record = dao.getOtpApprovalById(challengeId)
            ?: return@runCatching OtpVerificationOutcome(
                verified = false,
                remainingAttempts = 0,
                message = "لم يتم العثور على رمز التحقق المطلوب."
            )

        val now = System.currentTimeMillis()
        if (record.used) {
            return@runCatching OtpVerificationOutcome(
                verified = false,
                remainingAttempts = 0,
                message = "تم استخدام رمز التحقق مسبقاً. يرجى إصدار رمز جديد."
            )
        }
        if (now > record.expiresAtMillis) {
            return@runCatching OtpVerificationOutcome(
                verified = false,
                remainingAttempts = 0,
                message = "انتهت صلاحية رمز التحقق (5 دقائق). يرجى إصدار رمز جديد."
            )
        }
        if (record.attempts >= record.maxAttempts) {
            return@runCatching OtpVerificationOutcome(
                verified = false,
                remainingAttempts = 0,
                message = "تم استنفاد جميع محاولات التحقق (5 محاولات). اطلب رمزاً جديداً."
            )
        }

        val candidateHash = AgreementHasher.hashOtpChallenge(
            agreementId = record.agreementId,
            targetUid = record.targetUid,
            otp = enteredOtp.trim(),
            salt = record.otpSalt
        )
        if (candidateHash == record.otpHash) {
            dao.upsertOtpApproval(
                record.copy(
                    used = true,
                    verified = true,
                    verifiedAtMillis = now
                )
            )
            OtpVerificationOutcome(
                verified = true,
                remainingAttempts = record.maxAttempts - record.attempts,
                message = "تم التحقق من رمز OTP بنجاح وحفظ حالة التحقق."
            )
        } else {
            val nextAttempts = record.attempts + 1
            val remaining = (record.maxAttempts - nextAttempts).coerceAtLeast(0)
            dao.upsertOtpApproval(
                record.copy(
                    attempts = nextAttempts,
                    used = remaining == 0
                )
            )
            OtpVerificationOutcome(
                verified = false,
                remainingAttempts = remaining,
                message = if (remaining == 0) {
                    "رمز غير صحيح. تم قفل هذا التحدي؛ اطلب رمز OTP جديداً."
                } else {
                    "رمز التحقق غير صحيح. المحاولات المتبقية: $remaining"
                }
            )
        }
    }

    suspend fun signAgreement(
        appContext: Context,
        agreement: Agreement,
        phoneVerified: Boolean,
        biometricVerified: Boolean,
        credentialId: String?,
        verificationMethod: String,
        signatureHex: String?,
        targetRole: String = "AUTO",
        targetIndex: Int = -1
    ): Result<AgreementSignature> = runCatching {
        val profile = getActorProfile()
        val entity = dao.getAgreementById(agreement.id)
            ?: throw IllegalStateException("الميثاق غير موجود")
        val latest = entity.toDomain()
        require(latest.statusEnum == AgreementStatus.PENDING) {
            "التوقيع متاح فقط للمواثيق التي في حالة (بانتظار الموافقة)"
        }
        require(phoneVerified || biometricVerified || !credentialId.isNullOrBlank()) {
            "يرجى إتمام التحقق برمز OTP أو التوقيع البيومتري/Passkey أولاً"
        }

        val now = System.currentTimeMillis()
        var chosenPartyIdx = -1
        var chosenWitnessIdx = -1

        when (targetRole) {
            "PARTY" -> {
                require(targetIndex in latest.parties.indices) { "الطرف المحدد غير موجود" }
                chosenPartyIdx = targetIndex
            }
            "WITNESS" -> {
                require(targetIndex in latest.witnesses.indices) { "الشاهد المحدد غير موجود" }
                chosenWitnessIdx = targetIndex
            }
            else -> {
                chosenPartyIdx = latest.parties.indexOfFirst { !it.approved }
                if (chosenPartyIdx < 0) {
                    chosenWitnessIdx = latest.witnesses.indexOfFirst { it.approvedAtMillis == null }
                }
            }
        }

        require(chosenPartyIdx >= 0 || chosenWitnessIdx >= 0) {
            "تم توقيع جميع الأطراف والشهود مسبقاً على هذه النسخة."
        }

        val signerName: String
        val roleLabel: String
        val updatedParties: List<Party>
        val updatedWitnesses: List<Witness>
        val sigDocId: String

        if (chosenPartyIdx >= 0) {
            val targetParty = latest.parties[chosenPartyIdx]
            require(!targetParty.approved) { "تم توثيق توقيع ${targetParty.name} مسبقاً." }
            signerName = targetParty.name.ifBlank { profile.fullName }
            roleLabel = targetParty.role.ifBlank { "PARTY" }
            sigDocId = "${latest.id}_party_${chosenPartyIdx}_${latest.currentVersionId}"
            val updatedParty = targetParty.copy(
                verifiedPhone = targetParty.verifiedPhone || phoneVerified,
                biometricVerified = targetParty.biometricVerified || biometricVerified,
                approved = true,
                credentialId = credentialId ?: targetParty.credentialId,
                signedAtMillis = now,
                verificationMethod = verificationMethod,
                signatureHash = signatureHex ?: AgreementHasher.computeSha256(
                    "${latest.id}|${latest.contentHash}|$signerName|$now"
                )
            )
            updatedParties = latest.parties.mapIndexed { i, p -> if (i == chosenPartyIdx) updatedParty else p }
            updatedWitnesses = latest.witnesses
        } else {
            val targetWitness = latest.witnesses[chosenWitnessIdx]
            require(targetWitness.approvedAtMillis == null) { "تم توثيق شهادة ${targetWitness.name} مسبقاً." }
            signerName = targetWitness.name.ifBlank { "شاهد ${chosenWitnessIdx + 1}" }
            roleLabel = "شاهد"
            sigDocId = "${latest.id}_witness_${chosenWitnessIdx}_${latest.currentVersionId}"
            val updatedWitness = targetWitness.copy(
                verifiedPhone = targetWitness.verifiedPhone || phoneVerified,
                biometricVerified = targetWitness.biometricVerified || biometricVerified,
                approvedAtMillis = now,
                credentialId = credentialId ?: targetWitness.credentialId,
                verificationMethod = verificationMethod,
                signatureHash = signatureHex ?: AgreementHasher.computeSha256(
                    "${latest.id}|${latest.contentHash}|$signerName|$now"
                )
            )
            updatedParties = latest.parties
            updatedWitnesses = latest.witnesses.mapIndexed { i, w -> if (i == chosenWitnessIdx) updatedWitness else w }
        }

        val deviceHash = AgreementHasher.computeSha256("${Build.MODEL}|${Build.BRAND}")
        val sigEntity = LocalSignatureEntity(
            id = sigDocId,
            agreementId = latest.id,
            userId = LOCAL_USER_ID,
            signerName = signerName,
            role = roleLabel,
            versionId = latest.currentVersionId,
            versionHash = latest.contentHash,
            phoneVerified = phoneVerified,
            biometricVerified = biometricVerified,
            credentialId = credentialId,
            verificationMethod = verificationMethod,
            ipHash = deviceHash,
            uaHash = AgreementHasher.computeSha256("Android-${Build.VERSION.SDK_INT}"),
            signedAtMillis = now
        )
        val updatedAgreement = latest.copy(
            parties = updatedParties,
            witnesses = updatedWitnesses,
            updatedAt = Timestamp.fromMillis(now)
        )

        runInTransaction {
            dao.upsertSignature(sigEntity)
            dao.upsertAgreement(updatedAgreement.toEntity())
            insertAuditLogEntry(
                agreementId = latest.id,
                action = "توقيع وموافقة ($signerName - $roleLabel)",
                actorName = signerName,
                note = "طريقة التوثيق: $verificationMethod",
                snapshotHash = latest.contentHash,
                metadata = buildMap {
                    put("versionId", latest.currentVersionId)
                    put("method", verificationMethod)
                    if (!credentialId.isNullOrBlank()) put("credentialId", credentialId)
                }
            )
        }

        sigEntity.toDomain()
    }

    suspend fun approveAgreement(agreement: Agreement, note: String?): Result<Unit> = runCatching {
        val profile = getActorProfile()
        val entity = dao.getAgreementById(agreement.id)
            ?: throw IllegalStateException("الميثاق غير موجود")
        val latest = entity.toDomain()
        require(latest.statusEnum == AgreementStatus.PENDING) {
            "الميثاق ليس في حالة انتظار الاعتماد"
        }
        require(latest.allPartiesSigned) {
            "يجب توقيع جميع الأطراف أولاً قبل القفل والاعتماد النهائي"
        }
        require(latest.allWitnessesSigned) {
            "يجب توقيع جميع الشهود المدرجين قبل القفل والاعتماد النهائي"
        }

        val now = System.currentTimeMillis()
        val approvedHash = AgreementHasher.computeCanonicalApprovedHash(latest)
        val approvedSnapshot = mapOf(
            "agreementCode" to latest.agreementCode,
            "versionId" to latest.currentVersionId,
            "contentHash" to latest.contentHash,
            "approvedHash" to approvedHash,
            "lockedAtMillis" to now,
            "partiesCount" to latest.parties.size,
            "witnessesCount" to latest.witnesses.size
        )

        val updatedVersions = latest.versions.map { ver ->
            if (ver.versionId == latest.currentVersionId) {
                ver.copy(approvedBy = latest.parties.map { it.name })
            } else ver
        }

        val lockedAgreement = latest.copy(
            status = AgreementStatus.APPROVED.name,
            approvedHash = approvedHash,
            approvedSnapshot = approvedSnapshot,
            versions = updatedVersions,
            lockedAt = Timestamp.fromMillis(now),
            updatedAt = Timestamp.fromMillis(now)
        )
        dao.upsertAgreement(lockedAgreement.toEntity())

        insertAuditLogEntry(
            agreementId = latest.id,
            action = "اعتماد وقفل الميثاق نهائياً",
            actorName = profile.fullName,
            note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "اكتمل توقيع جميع الأطراف والشهود وتم قفل النسخة.",
            snapshotHash = approvedHash,
            metadata = mapOf("versionId" to latest.currentVersionId, "approvedHash" to approvedHash)
        )
    }

    suspend fun requestAmendment(
        agreement: Agreement,
        reason: String,
        proposedTitle: String,
        proposedDescription: String,
        proposedAmount: Double,
        proposedDueDate: String,
        proposedRights: List<String>,
        proposedObligations: List<String>,
        proposedSpecialTerms: List<String>
    ): Result<String> = runCatching {
        val profile = getActorProfile()
        val latest = dao.getAgreementById(agreement.id)?.toDomain() ?: agreement
        require(latest.statusEnum == AgreementStatus.APPROVED) {
            "اقتراح التعديل متاح فقط للمواثيق المعتمدة والمقفلة"
        }
        require(proposedAmount.isFinite() && proposedAmount in 0.0..10_000_000_000.0) {
            "قيمة المبلغ المقترح خارج النطاق المسموح"
        }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "يرجى توضيح سبب التعديل" }

        val diffItems = AgreementHasher.computeAmendmentDiff(
            current = latest,
            proposedTitle = proposedTitle,
            proposedDescription = proposedDescription,
            proposedAmount = proposedAmount,
            proposedDueDate = proposedDueDate,
            proposedRights = proposedRights,
            proposedObligations = proposedObligations,
            proposedSpecialTerms = proposedSpecialTerms
        )
        require(diffItems.isNotEmpty()) { "لم يتم تغيير أي بند عن النسخة المعتمدة الحالية" }

        val now = System.currentTimeMillis()
        val amendId = AgreementHasher.generateToken("amd")
        val requiredKeys = latest.parties.mapIndexed { idx, party ->
            "p$idx:${party.canonicalKey()}"
        }

        val entity = LocalAmendmentEntity(
            id = amendId,
            agreementId = latest.id,
            baseVersionId = latest.currentVersionId,
            proposedByUid = LOCAL_USER_ID,
            proposedByName = profile.fullName,
            reason = cleanReason,
            proposedTitle = proposedTitle.trim(),
            proposedDescription = proposedDescription.trim(),
            proposedAmount = proposedAmount,
            proposedDueDate = proposedDueDate.trim(),
            proposedRightsJson = MeethaqJsonMapper.stringListToJson(proposedRights),
            proposedObligationsJson = MeethaqJsonMapper.stringListToJson(proposedObligations),
            proposedSpecialTermsJson = MeethaqJsonMapper.stringListToJson(proposedSpecialTerms),
            diffItemsJson = MeethaqJsonMapper.diffItemsToJson(diffItems),
            requiredPartyKeysJson = MeethaqJsonMapper.stringListToJson(requiredKeys),
            approvedByUidsJson = MeethaqJsonMapper.stringListToJson(emptyList()),
            approvedPartyKeysJson = MeethaqJsonMapper.stringListToJson(emptyList()),
            rejectedByUid = null,
            rejectionNote = null,
            status = AmendmentStatus.PENDING.name,
            appliedVersionId = null,
            createdAtMillis = now,
            resolvedAtMillis = null
        )
        dao.upsertAmendment(entity)

        insertAuditLogEntry(
            agreementId = latest.id,
            action = "اقتراح تعديل جديد على الميثاق (${latest.currentVersionId})",
            actorName = profile.fullName,
            note = cleanReason,
            snapshotHash = latest.contentHash,
            metadata = mapOf("changesCount" to diffItems.size)
        )
        amendId
    }

    suspend fun respondToAmendment(
        agreement: Agreement,
        amendment: AgreementAmendment,
        approve: Boolean,
        note: String?,
        targetPartyKey: String? = null
    ): Result<Boolean> = runCatching {
        val profile = getActorProfile()
        val amendEntity = dao.getAmendmentById(amendment.id)
            ?: throw IllegalStateException("طلب التعديل غير موجود")
        val currentAmend = amendEntity.toDomain()
        require(currentAmend.statusEnum == AmendmentStatus.PENDING) {
            "تم البت في طلب التعديل هذا مسبقاً"
        }

        val latest = dao.getAgreementById(agreement.id)?.toDomain() ?: agreement
        val now = System.currentTimeMillis()

        if (!approve) {
            dao.upsertAmendment(
                amendEntity.copy(
                    rejectedByUid = LOCAL_USER_ID,
                    rejectionNote = note?.trim(),
                    status = AmendmentStatus.REJECTED.name,
                    resolvedAtMillis = now
                )
            )
            insertAuditLogEntry(
                agreementId = latest.id,
                action = "رفض طلب التعديل على (${currentAmend.baseVersionId})",
                actorName = profile.fullName,
                note = note?.trim()?.takeIf { it.isNotEmpty() } ?: currentAmend.reason,
                snapshotHash = latest.approvedHash.ifBlank { latest.contentHash }
            )
            return@runCatching false
        }

        val nextKey = targetPartyKey?.takeIf { it.isNotBlank() }
            ?: currentAmend.requiredPartyKeys.firstOrNull { it !in currentAmend.approvedPartyKeys }
            ?: currentAmend.requiredPartyKeys.firstOrNull()
            ?: "p0:${LOCAL_USER_ID}"

        val updatedKeys = (currentAmend.approvedPartyKeys + nextKey).distinct()
        val allApproved = currentAmend.requiredPartyKeys.isEmpty() ||
            currentAmend.requiredPartyKeys.all { it in updatedKeys }

        if (!allApproved) {
            dao.upsertAmendment(
                amendEntity.copy(
                    approvedByUidsJson = MeethaqJsonMapper.stringListToJson(
                        (currentAmend.approvedByUids + LOCAL_USER_ID).distinct()
                    ),
                    approvedPartyKeysJson = MeethaqJsonMapper.stringListToJson(updatedKeys)
                )
            )
            insertAuditLogEntry(
                agreementId = latest.id,
                action = "تسجيل موافقة جزئية على التعديل (${updatedKeys.size}/${currentAmend.requiredPartyKeys.size})",
                actorName = profile.fullName,
                snapshotHash = latest.contentHash
            )
            return@runCatching false
        }

        val newVersionId = "v${latest.versions.size + 1}"
        val newContentHash = AgreementHasher.computeContentHash(
            agreementCode = latest.agreementCode,
            title = currentAmend.proposedTitle,
            type = latest.type,
            description = currentAmend.proposedDescription,
            amount = currentAmend.proposedAmount,
            currency = latest.currency,
            paymentMethod = latest.paymentMethod,
            startDate = latest.startDate,
            dueDate = currentAmend.proposedDueDate,
            rights = currentAmend.proposedRights,
            obligations = currentAmend.proposedObligations,
            specialTerms = currentAmend.proposedSpecialTerms,
            ownerId = latest.ownerId,
            participantEmails = latest.participantEmails
        )
        val updatedAgreementPreLock = latest.copy(
            title = currentAmend.proposedTitle,
            description = currentAmend.proposedDescription,
            amount = currentAmend.proposedAmount,
            dueDate = currentAmend.proposedDueDate,
            rights = currentAmend.proposedRights,
            obligations = currentAmend.proposedObligations,
            specialTerms = currentAmend.proposedSpecialTerms,
            currentVersionId = newVersionId,
            contentHash = newContentHash,
            versions = latest.versions + AgreementVersion(
                versionId = newVersionId,
                hash = newContentHash,
                createdAtMillis = now,
                approvedBy = latest.parties.map { it.name }
            ),
            lastAppliedAmendmentId = currentAmend.id,
            lockedAt = Timestamp.fromMillis(now),
            updatedAt = Timestamp.fromMillis(now)
        )
        val newApprovedHash = AgreementHasher.computeCanonicalApprovedHash(updatedAgreementPreLock)
        val finalAgreement = updatedAgreementPreLock.copy(
            approvedHash = newApprovedHash,
            approvedSnapshot = mapOf(
                "agreementCode" to latest.agreementCode,
                "versionId" to newVersionId,
                "contentHash" to newContentHash,
                "approvedHash" to newApprovedHash,
                "lockedAtMillis" to now,
                "appliedAmendmentId" to currentAmend.id
            )
        )
        runInTransaction {
            dao.upsertAgreement(finalAgreement.toEntity())

            dao.upsertAmendment(
                amendEntity.copy(
                    approvedByUidsJson = MeethaqJsonMapper.stringListToJson(
                        (currentAmend.approvedByUids + LOCAL_USER_ID).distinct()
                    ),
                    approvedPartyKeysJson = MeethaqJsonMapper.stringListToJson(updatedKeys),
                    status = AmendmentStatus.APPROVED_APPLIED.name,
                    appliedVersionId = newVersionId,
                    resolvedAtMillis = now
                )
            )

            insertAuditLogEntry(
                agreementId = latest.id,
                action = "اعتماد وتطبيق التعديل بالإجماع ($newVersionId)",
                actorName = profile.fullName,
                note = currentAmend.reason,
                snapshotHash = newApprovedHash,
                metadata = mapOf("appliedVersionId" to newVersionId)
            )
        }
        true
    }

    suspend fun requestEdits(agreement: Agreement, reason: String): Result<Unit> = runCatching {
        val profile = getActorProfile()
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "يرجى كتابة ملاحظة التعديل" }
        val entity = dao.getAgreementById(agreement.id)
            ?: throw IllegalStateException("الميثاق غير موجود")
        val domain = entity.toDomain()
        require(domain.statusEnum == AgreementStatus.PENDING) {
            "يمكن إعادة الميثاق للتعديل فقط أثناء المراجعة"
        }
        val now = System.currentTimeMillis()
        dao.upsertAgreement(
            entity.copy(
                status = AgreementStatus.NEEDS_EDIT.name,
                editRequestNote = cleanReason,
                updatedAtMillis = now
            )
        )
        insertAuditLogEntry(
            agreementId = domain.id,
            action = "طلب تعديل بنود الميثاق",
            actorName = profile.fullName,
            note = cleanReason,
            snapshotHash = domain.contentHash
        )
    }

    suspend fun markAgreementExpired(agreement: Agreement): Result<Unit> = runCatching {
        val profile = getActorProfile()
        val entity = dao.getAgreementById(agreement.id)
            ?: throw IllegalStateException("الميثاق غير موجود")
        val domain = entity.toDomain()
        require(
            domain.statusEnum == AgreementStatus.PENDING ||
                domain.statusEnum == AgreementStatus.APPROVED
        ) {
            "لا يمكن إنهاء ميثاق في حالته الحالية"
        }
        val now = System.currentTimeMillis()
        dao.upsertAgreement(
            entity.copy(
                status = AgreementStatus.EXPIRED.name,
                updatedAtMillis = now
            )
        )
        insertAuditLogEntry(
            agreementId = domain.id,
            action = "إغلاق الميثاق بحالة (منتهٍ)",
            actorName = profile.fullName,
            snapshotHash = domain.approvedHash.ifBlank { domain.contentHash }
        )
    }

    suspend fun recordPayment(
        agreement: Agreement,
        amount: Double,
        method: PaymentMethodType,
        receiptReference: String,
        paymentDateText: String,
        attachment: AgreementAttachment?
    ): Result<String> = runCatching {
        val profile = getActorProfile()
        require(amount.isFinite() && amount > 0.0 && amount <= 10_000_000_000.0) {
            "مبلغ الدفعة يجب أن يكون رقماً صحيحاً أكبر من صفر"
        }
        val cleanReceipt = receiptReference.trim()
        require(cleanReceipt.isNotEmpty()) { "يرجى إدخال رقم المرجع أو الإيصال" }

        val latest = dao.getAgreementById(agreement.id)?.toDomain() ?: agreement
        require(latest.statusEnum != AgreementStatus.DRAFT && latest.statusEnum != AgreementStatus.EXPIRED) {
            "لا يمكن تسجيل دفعات على مسودة غير مصدرة أو ميثاق منتهٍ"
        }

        val now = System.currentTimeMillis()
        val paymentId = AgreementHasher.generateToken("pay")
        dao.upsertPayment(
            LocalPaymentEntity(
                id = paymentId,
                agreementId = latest.id,
                recordedBy = LOCAL_USER_ID,
                amount = amount,
                confirmedAmount = 0.0,
                paymentDateText = paymentDateText.trim(),
                paidAtMillis = now,
                method = method.name,
                receiptReference = cleanReceipt,
                attachmentJson = MeethaqJsonMapper.attachmentToJson(attachment),
                confirmedByJson = MeethaqJsonMapper.stringListToJson(emptyList()),
                confirmationMode = null,
                confirmationNote = null,
                witnessUid = null,
                witnessOtpVerified = false,
                status = PaymentStatus.PENDING_CONFIRMATION.name,
                createdAtMillis = now
            )
        )

        insertAuditLogEntry(
            agreementId = latest.id,
            action = "تسجيل دفعة مالية ($cleanReceipt)",
            actorName = profile.fullName,
            note = String.format(Locale.US, "المبلغ: %.2f %s", amount, latest.currencyEnum.symbol),
            snapshotHash = latest.approvedHash.ifBlank { latest.contentHash }
        )
        paymentId
    }

    suspend fun confirmPayment(
        agreement: Agreement,
        payment: AgreementPayment,
        mode: PaymentConfirmationMode,
        confirmedAmountInput: Double,
        note: String?,
        witnessOtpChallengeId: String?
    ): Result<Unit> = runCatching {
        val profile = getActorProfile()
        val paymentEntity = dao.getPaymentById(payment.id)
            ?: throw IllegalStateException("سجل الدفعة غير موجود")
        val currentPayment = paymentEntity.toDomain()
        require(!currentPayment.statusEnum.isFinalized) {
            "تم تأكيد وقفل هذه الدفعة مسبقاً"
        }

        val (newStatus, finalConfirmedAmount) = when (mode) {
            PaymentConfirmationMode.FULL -> PaymentStatus.CONFIRMED to currentPayment.amount
            PaymentConfirmationMode.PARTIAL -> {
                require(confirmedAmountInput.isFinite() && confirmedAmountInput > 0.0 && confirmedAmountInput < currentPayment.amount) {
                    "المبلغ الجزئي المستلم يجب أن يكون أكبر من 0 وأقل من ${currentPayment.amount}"
                }
                PaymentStatus.PARTIAL_CONFIRMED to confirmedAmountInput
            }
            PaymentConfirmationMode.NOT_RECEIVED -> PaymentStatus.NOT_RECEIVED to 0.0
        }

        val witnessVerified = !witnessOtpChallengeId.isNullOrBlank()
        runInTransaction {
            dao.upsertPayment(
                paymentEntity.copy(
                    confirmedAmount = finalConfirmedAmount,
                    confirmedByJson = MeethaqJsonMapper.stringListToJson(listOf(LOCAL_USER_ID)),
                    confirmationMode = mode.name,
                    confirmationNote = note?.trim()?.takeIf { it.isNotEmpty() },
                    witnessUid = if (witnessVerified) LOCAL_USER_ID else null,
                    witnessOtpVerified = witnessVerified,
                    status = newStatus.name
                )
            )

            val allPayments = dao.getPayments(agreement.id).map { it.toDomain() }
            val newPaidTotal = allPayments.sumOf { p ->
                when (p.statusEnum) {
                    PaymentStatus.CONFIRMED -> if (p.confirmedAmount > 0.0) p.confirmedAmount else p.amount
                    PaymentStatus.PARTIAL_CONFIRMED -> p.confirmedAmount
                    else -> 0.0
                }
            }
            val agEntity = dao.getAgreementById(agreement.id)
            if (agEntity != null) {
                dao.upsertAgreement(
                    agEntity.copy(
                        paidTotal = newPaidTotal,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }

            insertAuditLogEntry(
                agreementId = agreement.id,
                action = "تأكيد وقفل دفعة (${mode.arabicLabel})",
                actorName = profile.fullName,
                note = note?.trim()?.takeIf { it.isNotEmpty() }
                    ?: String.format(Locale.US, "المؤكد: %.2f", finalConfirmedAmount),
                snapshotHash = agEntity?.approvedHash?.ifBlank { agEntity.contentHash }.orEmpty()
            )
        }
    }

    suspend fun openDispute(
        agreement: Agreement,
        disputeType: String,
        details: String,
        evidenceNotes: List<String>
    ): Result<String> = runCatching {
        val profile = getActorProfile()
        val cleanType = disputeType.trim()
        val cleanDetails = details.trim()
        require(cleanType.length >= 2) { "يرجى تحديد نوع النزاع" }
        require(cleanDetails.length >= 5) { "يرجى كتابة تفاصيل النزاع" }

        val entity = dao.getAgreementById(agreement.id)
            ?: throw IllegalStateException("الميثاق غير موجود")
        val latest = entity.toDomain()
        val now = System.currentTimeMillis()
        val disputeId = AgreementHasher.generateToken("dsp")

        runInTransaction {
            dao.upsertDispute(
                LocalDisputeEntity(
                    id = disputeId,
                    agreementId = latest.id,
                    type = cleanType,
                    details = cleanDetails,
                    evidenceNotesJson = MeethaqJsonMapper.stringListToJson(
                        evidenceNotes.map { it.trim() }.filter { it.isNotEmpty() }
                    ),
                    status = DisputeStatus.OPEN.name,
                    openedBy = LOCAL_USER_ID,
                    openedByName = profile.fullName,
                    repliesJson = MeethaqJsonMapper.repliesToJson(emptyList()),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )

            dao.upsertAgreement(
                entity.copy(
                    status = AgreementStatus.DISPUTED.name,
                    updatedAtMillis = now
                )
            )

            insertAuditLogEntry(
                agreementId = latest.id,
                action = "فتح ملف نزاع ($cleanType)",
                actorName = profile.fullName,
                note = cleanDetails.take(180),
                snapshotHash = latest.approvedHash.ifBlank { latest.contentHash }
            )
        }
        disputeId
    }

    suspend fun replyToDispute(
        agreement: Agreement,
        dispute: AgreementDispute,
        message: String,
        newStatus: DisputeStatus
    ): Result<Unit> = runCatching {
        val profile = getActorProfile()
        val cleanMsg = message.trim()
        require(cleanMsg.length >= 2) { "يرجى كتابة نص الرد" }
        val disputeEntity = dao.getDisputeById(dispute.id)
            ?: throw IllegalStateException("ملف النزاع غير موجود")
        val currentDispute = disputeEntity.toDomain()
        val now = System.currentTimeMillis()

        val updatedReplies = currentDispute.replies + DisputeReply(
            authorUid = LOCAL_USER_ID,
            authorName = profile.fullName,
            message = cleanMsg,
            createdAtMillis = now
        )
        dao.upsertDispute(
            disputeEntity.copy(
                status = newStatus.name,
                repliesJson = MeethaqJsonMapper.repliesToJson(updatedReplies),
                updatedAtMillis = now
            )
        )

        insertAuditLogEntry(
            agreementId = agreement.id,
            action = "رد وتحديث حالة النزاع إلى (${newStatus.arabicLabel})",
            actorName = profile.fullName,
            note = cleanMsg.take(180),
            snapshotHash = agreement.approvedHash.ifBlank { agreement.contentHash }
        )
    }

    private suspend fun insertAuditLogEntry(
        agreementId: String,
        action: String,
        actorName: String,
        note: String? = null,
        snapshotHash: String = "",
        metadata: Map<String, Any> = emptyMap()
    ) {
        val now = System.currentTimeMillis()
        dao.insertAuditLog(
            LocalAuditLogEntity(
                id = AgreementHasher.generateToken("aud"),
                agreementId = agreementId,
                action = action,
                actorUid = LOCAL_USER_ID,
                actorName = actorName,
                note = note,
                metadataJson = MeethaqJsonMapper.mapToJson(metadata).orEmpty(),
                snapshotHash = snapshotHash,
                createdAtMillis = now
            )
        )
    }
}
