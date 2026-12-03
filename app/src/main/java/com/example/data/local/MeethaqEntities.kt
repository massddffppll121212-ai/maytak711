package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.Agreement
import com.example.model.AgreementAmendment
import com.example.model.AgreementDispute
import com.example.model.AgreementPayment
import com.example.model.AgreementSignature
import com.example.model.AuditLog
import com.example.model.Invitation
import com.example.model.OtpChallengeRecord
import com.example.model.Timestamp
import com.example.model.UserProfile
import com.example.model.VaultDocument

@Entity(tableName = "user_profiles")
data class LocalUserProfileEntity(
    @PrimaryKey val userId: String,
    val fullName: String,
    val phone: String,
    val photoUri: String?,
    val phoneVerified: Boolean,
    val biometricCredentialId: String?,
    val preferredTheme: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        fullName = fullName,
        email = "",
        phone = phone,
        photoURL = photoUri,
        phoneVerified = phoneVerified,
        biometricCredentialId = biometricCredentialId,
        preferredTheme = preferredTheme,
        createdAt = Timestamp.fromMillis(createdAtMillis),
        updatedAt = Timestamp.fromMillis(updatedAtMillis)
    )
}

@Entity(
    tableName = "vault_documents",
    indices = [Index("userId")]
)
data class LocalVaultDocEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val referenceCode: String,
    val notes: String?,
    val sha256Hash: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): VaultDocument = VaultDocument(
        id = id,
        userId = userId,
        title = title,
        category = category,
        referenceCode = referenceCode,
        notes = notes,
        sha256Hash = sha256Hash,
        createdAt = Timestamp.fromMillis(createdAtMillis),
        updatedAt = Timestamp.fromMillis(updatedAtMillis)
    )
}

@Entity(
    tableName = "agreements",
    indices = [Index("updatedAtMillis"), Index("agreementCode")]
)
data class LocalAgreementEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val ownerName: String,
    val ownerPhone: String,
    val agreementCode: String,
    val title: String,
    val type: String,
    val description: String,
    val status: String,
    val currency: String,
    val amount: Double,
    val paidTotal: Double,
    val agreementDate: String,
    val startDate: String,
    val dueDate: String,
    val paymentMethod: String,
    val rightsJson: String,
    val obligationsJson: String,
    val specialTermsJson: String,
    val partiesJson: String,
    val witnessesJson: String,
    val attachmentsJson: String,
    val participantUidsJson: String,
    val participantEmailsJson: String,
    val participantPhonesJson: String,
    val currentVersionId: String,
    val versionsJson: String,
    val contentHash: String,
    val approvedHash: String,
    val approvedSnapshotJson: String?,
    val lastAppliedAmendmentId: String?,
    val editRequestNote: String?,
    val archived: Boolean,
    val lockedAtMillis: Long?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): Agreement = Agreement(
        id = id,
        ownerId = ownerId,
        ownerName = ownerName,
        ownerEmail = "",
        ownerPhone = ownerPhone,
        agreementCode = agreementCode,
        title = title,
        type = type,
        description = description,
        status = status,
        currency = currency,
        amount = amount,
        paidTotal = paidTotal,
        agreementDate = agreementDate,
        startDate = startDate,
        dueDate = dueDate,
        paymentMethod = paymentMethod,
        rights = MeethaqJsonMapper.jsonToStringList(rightsJson),
        obligations = MeethaqJsonMapper.jsonToStringList(obligationsJson),
        specialTerms = MeethaqJsonMapper.jsonToStringList(specialTermsJson),
        parties = MeethaqJsonMapper.jsonToParties(partiesJson),
        witnesses = MeethaqJsonMapper.jsonToWitnesses(witnessesJson),
        attachments = MeethaqJsonMapper.jsonToAttachments(attachmentsJson),
        participantUids = MeethaqJsonMapper.jsonToStringList(participantUidsJson),
        participantEmails = MeethaqJsonMapper.jsonToStringList(participantEmailsJson),
        participantPhones = MeethaqJsonMapper.jsonToStringList(participantPhonesJson),
        currentVersionId = currentVersionId,
        versions = MeethaqJsonMapper.jsonToVersions(versionsJson),
        contentHash = contentHash,
        approvedHash = approvedHash,
        approvedSnapshot = approvedSnapshotJson?.let { MeethaqJsonMapper.jsonToMap(it) },
        lastAppliedAmendmentId = lastAppliedAmendmentId,
        editRequestNote = editRequestNote,
        archived = archived,
        lockedAt = lockedAtMillis?.let { Timestamp.fromMillis(it) },
        createdAt = Timestamp.fromMillis(createdAtMillis),
        updatedAt = Timestamp.fromMillis(updatedAtMillis)
    )
}

fun Agreement.toEntity(): LocalAgreementEntity {
    val now = System.currentTimeMillis()
    return LocalAgreementEntity(
        id = id,
        ownerId = ownerId,
        ownerName = ownerName,
        ownerPhone = ownerPhone,
        agreementCode = agreementCode,
        title = title,
        type = type,
        description = description,
        status = status,
        currency = currency,
        amount = amount,
        paidTotal = paidTotal,
        agreementDate = agreementDate,
        startDate = startDate,
        dueDate = dueDate,
        paymentMethod = paymentMethod,
        rightsJson = MeethaqJsonMapper.stringListToJson(rights),
        obligationsJson = MeethaqJsonMapper.stringListToJson(obligations),
        specialTermsJson = MeethaqJsonMapper.stringListToJson(specialTerms),
        partiesJson = MeethaqJsonMapper.partiesToJson(parties),
        witnessesJson = MeethaqJsonMapper.witnessesToJson(witnesses),
        attachmentsJson = MeethaqJsonMapper.attachmentsToJson(attachments),
        participantUidsJson = MeethaqJsonMapper.stringListToJson(participantUids),
        participantEmailsJson = MeethaqJsonMapper.stringListToJson(participantEmails),
        participantPhonesJson = MeethaqJsonMapper.stringListToJson(participantPhones),
        currentVersionId = currentVersionId,
        versionsJson = MeethaqJsonMapper.versionsToJson(versions),
        contentHash = contentHash,
        approvedHash = approvedHash,
        approvedSnapshotJson = MeethaqJsonMapper.mapToJson(approvedSnapshot),
        lastAppliedAmendmentId = lastAppliedAmendmentId,
        editRequestNote = editRequestNote,
        archived = archived,
        lockedAtMillis = lockedAt?.toMillis(),
        createdAtMillis = createdAt?.toMillis() ?: now,
        updatedAtMillis = updatedAt?.toMillis() ?: now
    )
}

@Entity(
    tableName = "agreement_payments",
    indices = [Index("agreementId")]
)
data class LocalPaymentEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val recordedBy: String,
    val amount: Double,
    val confirmedAmount: Double,
    val paymentDateText: String,
    val paidAtMillis: Long,
    val method: String,
    val receiptReference: String,
    val attachmentJson: String?,
    val confirmedByJson: String,
    val confirmationMode: String?,
    val confirmationNote: String?,
    val witnessUid: String?,
    val witnessOtpVerified: Boolean,
    val status: String,
    val createdAtMillis: Long
) {
    fun toDomain(): AgreementPayment = AgreementPayment(
        id = id,
        agreementId = agreementId,
        recordedBy = recordedBy,
        amount = amount,
        confirmedAmount = confirmedAmount,
        paymentDateText = paymentDateText,
        paidAt = Timestamp.fromMillis(paidAtMillis),
        method = method,
        receiptReference = receiptReference,
        attachment = MeethaqJsonMapper.jsonToAttachment(attachmentJson),
        confirmedBy = MeethaqJsonMapper.jsonToStringList(confirmedByJson),
        confirmationMode = confirmationMode,
        confirmationNote = confirmationNote,
        witnessUid = witnessUid,
        witnessOtpVerified = witnessOtpVerified,
        status = status,
        createdAt = Timestamp.fromMillis(createdAtMillis)
    )
}

@Entity(
    tableName = "agreement_disputes",
    indices = [Index("agreementId")]
)
data class LocalDisputeEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val type: String,
    val details: String,
    val evidenceNotesJson: String,
    val status: String,
    val openedBy: String,
    val openedByName: String,
    val repliesJson: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): AgreementDispute = AgreementDispute(
        id = id,
        agreementId = agreementId,
        type = type,
        details = details,
        evidenceNotes = MeethaqJsonMapper.jsonToStringList(evidenceNotesJson),
        status = status,
        openedBy = openedBy,
        openedByName = openedByName,
        replies = MeethaqJsonMapper.jsonToReplies(repliesJson),
        createdAt = Timestamp.fromMillis(createdAtMillis),
        updatedAt = Timestamp.fromMillis(updatedAtMillis)
    )
}

@Entity(
    tableName = "audit_logs",
    indices = [Index("agreementId")]
)
data class LocalAuditLogEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val action: String,
    val actorUid: String,
    val actorName: String,
    val note: String?,
    val metadataJson: String,
    val snapshotHash: String,
    val createdAtMillis: Long
) {
    fun toDomain(): AuditLog = AuditLog(
        id = id,
        agreementId = agreementId,
        action = action,
        actorUid = actorUid,
        actorName = actorName,
        note = note,
        metadata = MeethaqJsonMapper.jsonToMap(metadataJson),
        snapshotHash = snapshotHash,
        createdAt = Timestamp.fromMillis(createdAtMillis)
    )
}

@Entity(
    tableName = "agreement_signatures",
    indices = [Index("agreementId")]
)
data class LocalSignatureEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val userId: String,
    val signerName: String,
    val role: String,
    val versionId: String,
    val versionHash: String,
    val phoneVerified: Boolean,
    val biometricVerified: Boolean,
    val credentialId: String?,
    val verificationMethod: String,
    val ipHash: String,
    val uaHash: String,
    val signedAtMillis: Long
) {
    fun toDomain(): AgreementSignature = AgreementSignature(
        id = id,
        agreementId = agreementId,
        userId = userId,
        signerName = signerName,
        role = role,
        versionId = versionId,
        versionHash = versionHash,
        phoneVerified = phoneVerified,
        biometricVerified = biometricVerified,
        credentialId = credentialId,
        verificationMethod = verificationMethod,
        ipHash = ipHash,
        uaHash = uaHash,
        signedAt = Timestamp.fromMillis(signedAtMillis)
    )
}

@Entity(
    tableName = "agreement_amendments",
    indices = [Index("agreementId")]
)
data class LocalAmendmentEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val baseVersionId: String,
    val proposedByUid: String,
    val proposedByName: String,
    val reason: String,
    val proposedTitle: String,
    val proposedDescription: String,
    val proposedAmount: Double,
    val proposedDueDate: String,
    val proposedRightsJson: String,
    val proposedObligationsJson: String,
    val proposedSpecialTermsJson: String,
    val diffItemsJson: String,
    val requiredPartyKeysJson: String,
    val approvedByUidsJson: String,
    val approvedPartyKeysJson: String,
    val rejectedByUid: String?,
    val rejectionNote: String?,
    val status: String,
    val appliedVersionId: String?,
    val createdAtMillis: Long,
    val resolvedAtMillis: Long?
) {
    fun toDomain(): AgreementAmendment = AgreementAmendment(
        id = id,
        agreementId = agreementId,
        baseVersionId = baseVersionId,
        proposedByUid = proposedByUid,
        proposedByName = proposedByName,
        reason = reason,
        proposedTitle = proposedTitle,
        proposedDescription = proposedDescription,
        proposedAmount = proposedAmount,
        proposedDueDate = proposedDueDate,
        proposedRights = MeethaqJsonMapper.jsonToStringList(proposedRightsJson),
        proposedObligations = MeethaqJsonMapper.jsonToStringList(proposedObligationsJson),
        proposedSpecialTerms = MeethaqJsonMapper.jsonToStringList(proposedSpecialTermsJson),
        diffItems = MeethaqJsonMapper.jsonToDiffItems(diffItemsJson),
        requiredPartyKeys = MeethaqJsonMapper.jsonToStringList(requiredPartyKeysJson),
        approvedByUids = MeethaqJsonMapper.jsonToStringList(approvedByUidsJson),
        approvedPartyKeys = MeethaqJsonMapper.jsonToStringList(approvedPartyKeysJson),
        rejectedByUid = rejectedByUid,
        rejectionNote = rejectionNote,
        status = status,
        appliedVersionId = appliedVersionId,
        createdAt = Timestamp.fromMillis(createdAtMillis),
        resolvedAt = resolvedAtMillis?.let { Timestamp.fromMillis(it) }
    )
}

@Entity(
    tableName = "otp_approvals",
    indices = [Index("agreementId")]
)
data class LocalOtpApprovalEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val targetUid: String,
    val targetIdentifier: String,
    val otpHash: String,
    val otpSalt: String,
    val attempts: Int,
    val maxAttempts: Int,
    val used: Boolean,
    val verified: Boolean,
    val expiresAtMillis: Long,
    val createdAtMillis: Long,
    val verifiedAtMillis: Long?
) {
    fun toDomain(): OtpChallengeRecord = OtpChallengeRecord(
        id = id,
        agreementId = agreementId,
        targetUid = targetUid,
        targetIdentifier = targetIdentifier,
        otpHash = otpHash,
        otpSalt = otpSalt,
        attempts = attempts,
        maxAttempts = maxAttempts,
        used = used,
        verified = verified,
        expiresAtMillis = expiresAtMillis,
        createdAt = Timestamp.fromMillis(createdAtMillis),
        verifiedAt = verifiedAtMillis?.let { Timestamp.fromMillis(it) }
    )
}

@Entity(
    tableName = "invitations",
    indices = [Index("agreementId")]
)
data class LocalInvitationEntity(
    @PrimaryKey val id: String,
    val agreementId: String,
    val agreementCode: String,
    val agreementTitle: String,
    val agreementSummary: String,
    val inviterUid: String,
    val inviterName: String,
    val inviteePhone: String,
    val inviteePhoneLast3: String,
    val purpose: String,
    val expiresAtMillis: Long,
    val usedAtMillis: Long?,
    val createdAtMillis: Long
) {
    fun toDomain(): Invitation = Invitation(
        id = id,
        agreementId = agreementId,
        agreementCode = agreementCode,
        agreementTitle = agreementTitle,
        agreementSummary = agreementSummary,
        inviterUid = inviterUid,
        inviterName = inviterName,
        inviteePhone = inviteePhone,
        inviteePhoneLast3 = inviteePhoneLast3,
        inviteeEmail = "",
        purpose = purpose,
        expiresAt = Timestamp.fromMillis(expiresAtMillis),
        usedAt = usedAtMillis?.let { Timestamp.fromMillis(it) },
        createdAt = Timestamp.fromMillis(createdAtMillis)
    )
}
