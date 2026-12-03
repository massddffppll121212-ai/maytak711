package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MeethaqDao {

    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: String): Flow<LocalUserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getUserProfile(userId: String): LocalUserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: LocalUserProfileEntity)

    @Query("SELECT * FROM vault_documents WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeVaultDocuments(userId: String): Flow<List<LocalVaultDocEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultDocument(doc: LocalVaultDocEntity)

    @Query("SELECT * FROM agreements WHERE archived = 0 ORDER BY updatedAtMillis DESC")
    fun observeAllAgreements(): Flow<List<LocalAgreementEntity>>

    @Query("SELECT * FROM agreements WHERE id = :agreementId LIMIT 1")
    fun observeAgreementById(agreementId: String): Flow<LocalAgreementEntity?>

    @Query("SELECT * FROM agreements WHERE id = :agreementId LIMIT 1")
    suspend fun getAgreementById(agreementId: String): LocalAgreementEntity?

    @Query("SELECT * FROM agreements WHERE agreementCode = :code LIMIT 1")
    suspend fun getAgreementByCode(code: String): LocalAgreementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgreement(agreement: LocalAgreementEntity)

    @Query("SELECT * FROM agreement_payments WHERE agreementId = :agreementId ORDER BY createdAtMillis DESC")
    fun observePayments(agreementId: String): Flow<List<LocalPaymentEntity>>

    @Query("SELECT * FROM agreement_payments WHERE agreementId = :agreementId ORDER BY createdAtMillis DESC")
    suspend fun getPayments(agreementId: String): List<LocalPaymentEntity>

    @Query("SELECT * FROM agreement_payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: String): LocalPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: LocalPaymentEntity)

    @Query("SELECT * FROM agreement_disputes WHERE agreementId = :agreementId ORDER BY createdAtMillis DESC")
    fun observeDisputes(agreementId: String): Flow<List<LocalDisputeEntity>>

    @Query("SELECT * FROM agreement_disputes WHERE id = :disputeId LIMIT 1")
    suspend fun getDisputeById(disputeId: String): LocalDisputeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDispute(dispute: LocalDisputeEntity)

    @Query("SELECT * FROM audit_logs WHERE agreementId = :agreementId ORDER BY createdAtMillis DESC")
    fun observeAuditLogs(agreementId: String): Flow<List<LocalAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: LocalAuditLogEntity)

    @Query("SELECT * FROM agreement_signatures WHERE agreementId = :agreementId ORDER BY signedAtMillis DESC")
    fun observeSignatures(agreementId: String): Flow<List<LocalSignatureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignature(signature: LocalSignatureEntity)

    @Query("SELECT * FROM agreement_amendments WHERE agreementId = :agreementId ORDER BY createdAtMillis DESC")
    fun observeAmendments(agreementId: String): Flow<List<LocalAmendmentEntity>>

    @Query("SELECT * FROM agreement_amendments WHERE id = :amendmentId LIMIT 1")
    suspend fun getAmendmentById(amendmentId: String): LocalAmendmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAmendment(amendment: LocalAmendmentEntity)

    @Query("SELECT * FROM otp_approvals WHERE agreementId = :agreementId ORDER BY createdAtMillis DESC")
    fun observeOtpApprovals(agreementId: String): Flow<List<LocalOtpApprovalEntity>>

    @Query("SELECT * FROM otp_approvals WHERE id = :challengeId LIMIT 1")
    suspend fun getOtpApprovalById(challengeId: String): LocalOtpApprovalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOtpApproval(record: LocalOtpApprovalEntity)

    @Query("SELECT * FROM invitations ORDER BY createdAtMillis DESC")
    fun observeInvitations(): Flow<List<LocalInvitationEntity>>

    @Query("SELECT * FROM invitations WHERE agreementId = :agreementId")
    suspend fun getInvitationsForAgreement(agreementId: String): List<LocalInvitationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvitation(invitation: LocalInvitationEntity)
}
