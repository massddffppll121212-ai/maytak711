package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.crypto.AgreementHasher
import com.example.data.AgreementRepository
import com.example.data.DraftAutoSaveStore
import com.example.data.LocalDraftSnapshot
import com.example.data.local.MeethaqDatabase
import com.example.model.Agreement
import com.example.model.AgreementStatus
import com.example.model.AgreementType
import com.example.model.CurrencyCode
import com.example.model.Party
import com.example.model.PaymentMethodType
import com.example.model.Witness
import com.example.ui.screens.extractBioVerifyCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Section4AndSecurityTest {

    @Test
    fun `verifyAgreementIntegrity rejects tampered parties when approvedHash is locked`() {
        val code = "MTH-2026-LOCK99"
        val parties = listOf(
            Party(
                uid = "local_user",
                name = "خالد",
                phone = "+96777111222",
                role = "دائن",
                biometricVerified = true,
                approved = true,
                credentialId = "BIO-1111222233334444",
                signatureHash = "BIO-1111222233334444"
            ),
            Party(
                name = "سالم",
                phone = "+96777333444",
                role = "مدين",
                biometricVerified = false,
                approved = true,
                credentialId = "BIO-AAAABBBBCCCCDDDD",
                signatureHash = "BIO-AAAABBBBCCCCDDDD"
            )
        )
        val contentHash = AgreementHasher.computeContentHash(
            agreementCode = code,
            title = "سلف مالي",
            type = "LOAN",
            description = "اتفاق سلف مالي موثق بالبصمة",
            amount = 5000.0,
            currency = "SAR",
            paymentMethod = "BANK_TRANSFER",
            startDate = "2026-12-03",
            dueDate = "2027-01-03",
            rights = emptyList(),
            obligations = emptyList(),
            specialTerms = emptyList(),
            ownerId = "local_user",
            participantEmails = emptyList()
        )
        val preLock = Agreement(
            id = "ag_lock_test",
            ownerId = "local_user",
            agreementCode = code,
            title = "سلف مالي",
            type = "LOAN",
            description = "اتفاق سلف مالي موثق بالبصمة",
            status = AgreementStatus.APPROVED.name,
            currency = "SAR",
            amount = 5000.0,
            paymentMethod = "BANK_TRANSFER",
            startDate = "2026-12-03",
            dueDate = "2027-01-03",
            parties = parties,
            currentVersionId = "v1",
            contentHash = contentHash
        )
        val locked = preLock.copy(approvedHash = AgreementHasher.computeCanonicalApprovedHash(preLock))
        assertTrue(AgreementHasher.verifyAgreementIntegrity(locked))

        // Tamper party credentialId without touching contentHash
        val forged = locked.copy(
            parties = listOf(parties[0], parties[1].copy(credentialId = "BIO-FORGED99999999"))
        )
        assertFalse(
            "Tampered party credentialId must fail verifyAgreementIntegrity when approvedHash is locked",
            AgreementHasher.verifyAgreementIntegrity(forged)
        )
    }

    @Test
    fun `extractBioVerifyCode and normalizeWhatsAppDigits parse verify links and phones cleanly`() {
        assertEquals(
            "BIO-1234ABCD5678EF90",
            extractBioVerifyCode("https://meethaq.app/verify/BIO-1234ABCD5678EF90")
        )
        assertEquals(
            "BIO-1234ABCD5678EF90",
            extractBioVerifyCode("https://meethaq.app/verify/bio_BIO-1234ABCD5678EF90?src=wa")
        )
        assertEquals(
            "cred_abcdef123456",
            extractBioVerifyCode("meethaq://verify/bio_cred_abcdef123456")
        )
        assertEquals(
            "https://meethaq.app/verify/BIO-ABCD1234",
            AgreementHasher.formatVerifyLink("BIO-ABCD1234")
        )
        assertEquals("967773429852", AgreementHasher.normalizeWhatsAppDigits("+967 773-429 852"))
        assertEquals("501234567", AgreementHasher.normalizeWhatsAppDigits("0501234567"))
        assertNull(extractBioVerifyCode("   "))
    }

    @Test
    fun `draft autosave persists Section 4 party and witness fingerprints across reloads`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "test_section4_fp_uid"
        DraftAutoSaveStore.clear(context, uid)

        val snapshot = LocalDraftSnapshot(
            title = "ميثاق بالبصمات",
            type = AgreementType.LOAN,
            description = "سلف مالي مع توثيق البصمة",
            currency = CurrencyCode.YER,
            amountText = "10000",
            parties = listOf(
                Party(
                    name = "محمد",
                    phone = "+96777111222",
                    role = "دائن",
                    biometricVerified = false,
                    approved = true,
                    credentialId = "BIO-P1FP000011112222",
                    signedAtMillis = 1_760_000_000_000L,
                    verificationMethod = "DEVICE_PASSKEY_KEYSTORE",
                    signatureHash = "BIO-P1FP000011112222"
                )
            ),
            witnesses = listOf(
                Witness(
                    name = "علي",
                    phone = "+96777555666",
                    approvedAtMillis = 1_760_000_001_000L,
                    biometricVerified = true,
                    credentialId = "BIO-W1FP999988887777",
                    verificationMethod = "BIOMETRIC_KEYSTORE",
                    signatureHash = "BIO-W1FP999988887777"
                )
            ),
            savedAtMillis = 1_760_000_002_000L
        )
        DraftAutoSaveStore.save(context, uid, snapshot)

        val reloaded = DraftAutoSaveStore.load(context, uid)
        assertNotNull(reloaded)
        assertEquals("BIO-P1FP000011112222", reloaded!!.parties[0].signatureHash)
        assertEquals("DEVICE_PASSKEY_KEYSTORE", reloaded.parties[0].verificationMethod)
        assertTrue(reloaded.parties[0].approved)
        assertEquals("BIO-W1FP999988887777", reloaded.witnesses[0].signatureHash)
        assertEquals(1_760_000_001_000L, reloaded.witnesses[0].approvedAtMillis)

        DraftAutoSaveStore.clear(context, uid)
    }

    @Test
    fun `repository saves Section 4 signatures atomically and rejects infinite or expired payments`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = MeethaqDatabase.createInMemory(context)
        try {
            val repo = AgreementRepository(db)
            val createdResult = repo.createOrUpdateAgreement(
                existingAgreement = null,
                title = "ميثاق قرض موثق بالبصمة",
                type = AgreementType.LOAN,
                description = "يتعهد الطرف الثاني بسداد كامل المبلغ عند الاستحقاق",
                amount = 1500.0,
                currency = CurrencyCode.SAR,
                paymentMethod = PaymentMethodType.CASH,
                agreementDate = "2026-12-03 • 05:00 م",
                startDate = "2026-12-03",
                dueDate = "2027-01-03",
                rights = emptyList(),
                obligations = emptyList(),
                specialTerms = emptyList(),
                invitedParties = listOf(
                    Party(
                        name = "الطرف الأول",
                        phone = "+96777100100",
                        role = "مقرض",
                        biometricVerified = false,
                        approved = true,
                        credentialId = "BIO-1111AAAA2222BBBB",
                        signatureHash = "BIO-1111AAAA2222BBBB",
                        verificationMethod = "DEVICE_PASSKEY_KEYSTORE",
                        signedAtMillis = 1_760_000_000_000L
                    ),
                    Party(
                        name = "الطرف الثاني",
                        phone = "+96777200200",
                        role = "متسلف"
                    )
                ),
                witnesses = listOf(
                    Witness(
                        name = "الشاهد الأول",
                        phone = "+96777300300",
                        biometricVerified = true,
                        credentialId = "BIO-WWWW111122223333",
                        signatureHash = "BIO-WWWW111122223333",
                        verificationMethod = "BIOMETRIC_KEYSTORE",
                        approvedAtMillis = 1_760_000_000_500L
                    )
                ),
                attachments = emptyList(),
                submitAsPending = true
            )
            assertTrue(createdResult.isSuccess)
            val agId = createdResult.getOrThrow()

            val storedAg = repo.observeAgreementById(agreementId = agId).first()
            assertNotNull(storedAg)
            assertTrue(storedAg!!.parties[0].approved)
            assertEquals("BIO-1111AAAA2222BBBB", storedAg.parties[0].signatureHash)
            assertNotNull(storedAg.witnesses[0].approvedAtMillis)

            val sigs = repo.observeAgreementSignatures(agreement = storedAg).first()
            assertEquals(2, sigs.size)
            assertTrue(sigs.any { it.credentialId == "BIO-1111AAAA2222BBBB" })
            assertTrue(sigs.any { it.credentialId == "BIO-WWWW111122223333" })

            // Non-finite payment must fail
            val infRes = repo.recordPayment(
                agreement = storedAg,
                amount = Double.POSITIVE_INFINITY,
                method = PaymentMethodType.CASH,
                receiptReference = "REC-1",
                paymentDateText = "2026-12-03",
                attachment = null
            )
            assertTrue(infRes.isFailure)

            // Expired agreement payment must fail
            assertTrue(repo.markAgreementExpired(storedAg).isSuccess)
            val expiredAg = repo.observeAgreementById(agreementId = agId).first()!!
            val expPayRes = repo.recordPayment(
                agreement = expiredAg,
                amount = 100.0,
                method = PaymentMethodType.CASH,
                receiptReference = "REC-2",
                paymentDateText = "2026-12-03",
                attachment = null
            )
            assertTrue(expPayRes.isFailure)
        } finally {
            db.close()
        }
    }
}
