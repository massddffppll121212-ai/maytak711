package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgreementRepository
import com.example.data.AuthRateLimiter
import com.example.data.DEFAULT_LOCAL_NAME
import com.example.data.LOCAL_USER_ID
import com.example.data.local.MeethaqDatabase
import com.example.data.toArabicErrorMessage
import com.example.model.AgreementStatus
import com.example.model.AgreementType
import com.example.model.CurrencyCode
import com.example.model.Party
import com.example.model.PaymentConfirmationMode
import com.example.model.PaymentMethodType
import com.example.model.ThemePreference
import com.example.model.Witness
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthSecurityTest {

    private lateinit var context: Context
    private lateinit var rateLimiter: AuthRateLimiter
    private lateinit var db: MeethaqDatabase
    private lateinit var repository: AgreementRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        rateLimiter = AuthRateLimiter(context)
        rateLimiter.resetOnSuccess()
        db = MeethaqDatabase.createInMemory(context)
        repository = AgreementRepository(db.meethaqDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `rate limiter blocks after 5 failed attempts within 10 minutes and unlocks after window`() {
        val t0 = 1_700_000_000_000L

        assertTrue(rateLimiter.checkAllowed(t0).allowed)
        assertEquals(5, rateLimiter.checkAllowed(t0).remainingAttempts)

        repeat(4) { i ->
            val result = rateLimiter.recordFailure(t0 + i * 1_000L)
            assertTrue("Attempt ${i + 1} should still leave retries", result.allowed)
            assertEquals(4 - i, result.remainingAttempts)
        }

        // 5th failure locks out the user for the 10-minute window
        val locked = rateLimiter.recordFailure(t0 + 4_000L)
        assertFalse(locked.allowed)
        assertEquals(0, locked.remainingAttempts)
        assertTrue(locked.waitSeconds > 0L)

        // Still locked 9 minutes later
        assertFalse(rateLimiter.checkAllowed(t0 + 9 * 60_000L).allowed)

        // Sliding window unlocks 1 attempt once the oldest failure (t0) expires
        val partialUnlock = rateLimiter.checkAllowed(t0 + AuthRateLimiter.WINDOW_MILLIS + 1L)
        assertTrue(partialUnlock.allowed)
        assertEquals(1, partialUnlock.remainingAttempts)

        // All 5 attempts are restored once the full 10-minute window passes after the last failure
        val fullUnlock = rateLimiter.checkAllowed(t0 + 4_000L + AuthRateLimiter.WINDOW_MILLIS + 1L)
        assertTrue(fullUnlock.allowed)
        assertEquals(5, fullUnlock.remainingAttempts)
    }

    @Test
    fun `rate limiter resets immediately on successful authentication`() {
        val t0 = 1_700_000_000_000L
        repeat(5) { rateLimiter.recordFailure(t0) }
        assertFalse(rateLimiter.checkAllowed(t0 + 1_000L).allowed)

        rateLimiter.resetOnSuccess()
        val afterReset = rateLimiter.checkAllowed(t0 + 1_000L)
        assertTrue(afterReset.allowed)
        assertEquals(5, afterReset.remainingAttempts)
    }

    @Test
    fun `pending signup info is saved and consumed once`() {
        AuthRateLimiter.savePendingSignupInfo(context, " سارة القحطاني ", " +966501234567 ")
        val firstConsume = AuthRateLimiter.consumePendingSignupInfo(context)
        assertEquals("سارة القحطاني", firstConsume.first)
        assertEquals("+966501234567", firstConsume.second)

        val secondConsume = AuthRateLimiter.consumePendingSignupInfo(context)
        assertEquals(null, secondConsume.first)
        assertEquals(null, secondConsume.second)
    }

    @Test
    fun `device session id is deterministic per user and distinct across users`() {
        val s1 = AuthRateLimiter.computeDeviceSessionId(context, "user_a")
        val s2 = AuthRateLimiter.computeDeviceSessionId(context, "user_a")
        val s3 = AuthRateLimiter.computeDeviceSessionId(context, "user_b")

        assertTrue(s1.startsWith("android_"))
        assertEquals(s1, s2)
        assertNotEquals(s1, s3)
    }

    @Test
    fun `repository error mapper preserves readable messages and provides safe fallback`() {
        val blankMsg = toArabicErrorMessage(RuntimeException(""))
        assertTrue(blankMsg.contains("حدث خطأ"))

        val explicitMsg = toArabicErrorMessage(IllegalArgumentException("عنوان الميثاق مطلوب"))
        assertEquals("عنوان الميثاق مطلوب", explicitMsg)
    }

    @Test
    fun `local profile initializes without account and persists updates in Room`() = runTest {
        val initial = repository.ensureLocalUserProfile().getOrThrow()
        assertEquals(LOCAL_USER_ID, initial.userId)
        assertEquals(DEFAULT_LOCAL_NAME, initial.fullName)
        assertEquals(ThemePreference.SYSTEM, initial.themePreferenceEnum)

        repository.updateUserProfile("أحمد المنصور", "+967773429852").getOrThrow()
        repository.updateThemePreference(ThemePreference.DARK).getOrThrow()

        val observed = repository.observeUserProfile().first()
        assertEquals("أحمد المنصور", observed?.fullName)
        assertEquals("+967773429852", observed?.phone)
        assertEquals(ThemePreference.DARK, observed?.themePreferenceEnum)
    }

    @Test
    fun `offline agreement creation, multi-party signing, approval, payment, and vault persist in Room`() = runTest {
        val agreementId = repository.createOrUpdateAgreement(
            existingAgreement = null,
            title = "عقد توريد وشراكة محلي",
            type = AgreementType.PARTNERSHIP,
            description = "اتفاق توريد بضائع وتسوية الدفعات على دفعتين.",
            amount = 10_000.0,
            currency = CurrencyCode.SAR,
            paymentMethod = PaymentMethodType.BANK_TRANSFER,
            agreementDate = "2026-12-03",
            startDate = "2026-12-03",
            dueDate = "2027-01-30",
            rights = listOf("استلام البضاعة مطابقة للمواصفات"),
            obligations = listOf("سداد المبلغ في الموعد"),
            specialTerms = listOf("التحكيم الودي عند الخلاف"),
            invitedParties = listOf(
                Party(name = "طرف أول", phone = "", role = "الطرف الأول"),
                Party(name = "طرف ثاني", phone = "+966501234567", role = "الطرف الثاني")
            ),
            witnesses = listOf(
                Witness(name = "شاهد أول", phone = "+966551112223")
            ),
            attachments = emptyList(),
            submitAsPending = true
        ).getOrThrow()

        val created = repository.observeAgreementById(agreementId = agreementId).first()!!
        assertEquals(AgreementStatus.PENDING, created.statusEnum)

        val otpChallenge = repository.sendVerificationOtp(context, created, "التحقق المحلي").getOrThrow()
        val otpCheck = repository.verifyVerificationOtp(context, created, otpChallenge.challengeId, otpChallenge.verificationCode).getOrThrow()
        assertTrue(otpCheck.verified)

        // Sign Party 1, Party 2, and Witness 1 locally
        repository.signAgreement(
            appContext = context,
            agreement = created,
            phoneVerified = true,
            biometricVerified = false,
            credentialId = null,
            verificationMethod = "OTP_LOCAL",
            signatureHex = null,
            targetRole = "PARTY",
            targetIndex = 0
        ).getOrThrow()

        val afterP1 = repository.observeAgreementById(agreementId = agreementId).first()!!
        repository.signAgreement(
            appContext = context,
            agreement = afterP1,
            phoneVerified = false,
            biometricVerified = true,
            credentialId = "cred_p2",
            verificationMethod = "BIOMETRIC",
            signatureHex = null,
            targetRole = "PARTY",
            targetIndex = 1
        ).getOrThrow()

        val afterP2 = repository.observeAgreementById(agreementId = agreementId).first()!!
        repository.signAgreement(
            appContext = context,
            agreement = afterP2,
            phoneVerified = true,
            biometricVerified = false,
            credentialId = null,
            verificationMethod = "OTP_LOCAL",
            signatureHex = null,
            targetRole = "WITNESS",
            targetIndex = 0
        ).getOrThrow()

        val readyToLock = repository.observeAgreementById(agreementId = agreementId).first()!!
        assertTrue(readyToLock.allPartiesSigned)
        assertTrue(readyToLock.allWitnessesSigned)

        repository.approveAgreement(readyToLock, "اعتماد محلي مكتمل").getOrThrow()
        val approved = repository.observeAgreementById(agreementId = agreementId).first()!!
        assertEquals(AgreementStatus.APPROVED, approved.statusEnum)
        assertEquals(64, approved.approvedHash.length)

        // Payment recording & confirmation updates paidTotal
        repository.recordPayment(
            agreement = approved,
            amount = 4_000.0,
            method = PaymentMethodType.BANK_TRANSFER,
            receiptReference = "REF-1001",
            paymentDateText = "2026-12-03",
            attachment = null
        ).getOrThrow()
        val pendingPayment = repository.observeAgreementPayments(agreement = approved).first().single()
        repository.confirmPayment(
            agreement = approved,
            payment = pendingPayment,
            mode = PaymentConfirmationMode.FULL,
            confirmedAmountInput = 4_000.0,
            note = "تم الاستلام",
            witnessOtpChallengeId = null
        ).getOrThrow()
        val afterPayment = repository.observeAgreementById(agreementId = agreementId).first()!!
        assertEquals(4_000.0, afterPayment.paidTotal, 0.01)

        // Vault document persists locally
        repository.addVaultDocument(
            title = "صك وكالة",
            category = "وثيقة رسمية",
            referenceCode = "DOC-2026",
            notes = "نسخة أصلية"
        ).getOrThrow()
        val vaultDocs = repository.observeVaultDocuments().first()
        assertEquals(1, vaultDocs.size)
        assertEquals("صك وكالة", vaultDocs.first().title)
    }

    @Test
    fun `phone helper normalizes 00-prefix, Arabic digits, and detects country code`() {
        // Exact user scenario: 00967773429852 -> Yemen (+967) + 773429852
        val (country, local) = com.example.ui.components.PhoneNumberHelper.detectCountryAndLocal("00967773429852")
        assertEquals("YE", country.iso)
        assertEquals("+967", country.dialCode)
        assertEquals("773429852", local)

        val e164From00 = com.example.ui.components.PhoneNumberHelper.buildE164(country, "00967773429852")
        assertEquals("+967773429852", e164From00)
        assertTrue(com.example.ui.components.PhoneNumberHelper.isValidE164(e164From00))

        // Saudi local number with leading 0 and Arabic-Indic digits
        val sa = com.example.ui.components.PhoneNumberHelper.countries.first { it.iso == "SA" }
        val e164Sa = com.example.ui.components.PhoneNumberHelper.buildE164(sa, "٠٥٠١٢٣٤٥٦٧")
        assertEquals("+966501234567", e164Sa)
        assertTrue(com.example.ui.components.PhoneNumberHelper.isValidE164(e164Sa))
    }

    @Test
    fun `phone mask formats per country and maintains valid offset mapping bounds`() {
        val helper = com.example.ui.components.PhoneNumberHelper
        val sa = helper.countries.first { it.iso == "SA" }
        val ye = helper.countries.first { it.iso == "YE" }
        val eg = helper.countries.first { it.iso == "EG" }
        val kw = helper.countries.first { it.iso == "KW" }

        assertEquals("50 123 4567", helper.formatLocalWithMask("501234567", sa.maskGroups))
        assertEquals("773 429 852", helper.formatLocalWithMask("773429852", ye.maskGroups))
        assertEquals("101 234 5678", helper.formatLocalWithMask("1012345678", eg.maskGroups))
        assertEquals("5012 3456", helper.formatLocalWithMask("50123456", kw.maskGroups))

        val transform = com.example.ui.components.PhoneMaskVisualTransformation(sa.maskGroups)
        val raw = "501234567"
        val result = transform.filter(androidx.compose.ui.text.AnnotatedString(raw))
        assertEquals("50 123 4567", result.text.text)

        var prevTrans = 0
        for (origOffset in 0..raw.length) {
            val mapped = result.offsetMapping.originalToTransformed(origOffset)
            assertTrue("origToTrans must be in bounds", mapped in 0..result.text.text.length)
            assertTrue("origToTrans must be monotonic", mapped >= prevTrans)
            prevTrans = mapped
        }

        var prevOrig = 0
        for (transOffset in 0..result.text.text.length) {
            val mapped = result.offsetMapping.transformedToOriginal(transOffset)
            assertTrue("transToOrig must be in bounds", mapped in 0..raw.length)
            assertTrue("transToOrig must be monotonic", mapped >= prevOrig)
            prevOrig = mapped
        }
    }

    @Test
    fun `phone input processor strips trunk zero, clamps max length, and detects prefixes`() {
        val helper = com.example.ui.components.PhoneNumberHelper
        val sa = helper.countries.first { it.iso == "SA" }

        // Trunk zero followed by digit strips leading 0 and clamps to 9 digits for SA
        val (saRes, saLocal) = helper.processPhoneFieldInput("050123456789", sa)
        assertEquals("SA", saRes.iso)
        assertEquals("501234567", saLocal)
        assertTrue(helper.isCompleteForCountry(saRes, saLocal))

        // Incremental 00 prefix waits until 5th char, then detects Yemen (+967)
        val (midCountry, midLocal) = helper.processPhoneFieldInput("0096", sa)
        assertEquals("SA", midCountry.iso)
        assertEquals("0096", midLocal)
        assertFalse(helper.isCompleteForCountry(midCountry, midLocal))

        val (yeCountry, yeLocal) = helper.processPhoneFieldInput("00967773429852", sa)
        assertEquals("YE", yeCountry.iso)
        assertEquals("773429852", yeLocal)
        assertTrue(helper.isCompleteForCountry(yeCountry, yeLocal))

        // Partial input is not marked complete
        assertFalse(helper.isCompleteForCountry(yeCountry, "7734"))
    }
}
