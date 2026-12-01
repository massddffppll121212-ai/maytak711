package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ميثاق", appName)
  }

  @Test
  fun `test arabic tafqeet for amounts and decimal rounding`() {
    val tafqeet5000 = com.example.util.ArabicTafqeet.tafqeet(5000.0, "ريال سعودي")
    assertEquals("فقط خمسة آلاف ريال سعودي لا غير", tafqeet5000)

    val tafqeet75000 = com.example.util.ArabicTafqeet.tafqeet(75000.0, "ريال يمني")
    assertEquals("فقط خمسة وسبعون ألف ريال يمني لا غير", tafqeet75000)

    // Verify 10.57 does not truncate down to 56 due to IEEE-754 representation
    val tafqeetDecimal = com.example.util.ArabicTafqeet.tafqeet(10.57, "ريال سعودي")
    assertEquals("فقط عشرة ريال سعودي وسبعة وخمسون هللة / فلس لا غير", tafqeetDecimal)

    // Verify 10.999 carries cleanly into 11 whole currency units
    val tafqeetCarry = com.example.util.ArabicTafqeet.tafqeet(10.999, "ريال سعودي")
    assertEquals("فقط أحد عشر ريال سعودي لا غير", tafqeetCarry)
  }

  @Test
  fun `draft autosave preserves agreementTime across reload`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val uid = "test_time_uid"
    com.example.data.DraftAutoSaveStore.clear(context, uid)

    val snapshot = com.example.data.LocalDraftSnapshot(
      title = "اتفاق سلف",
      agreementDate = "2026-12-01",
      agreementTime = "09:45 م",
      savedAtMillis = 1_700_000_000_000L
    )
    com.example.data.DraftAutoSaveStore.save(context, uid, snapshot)

    val reloaded = com.example.data.DraftAutoSaveStore.load(context, uid)
    assertEquals("2026-12-01", reloaded?.agreementDate)
    assertEquals("09:45 م", reloaded?.agreementTime)
    com.example.data.DraftAutoSaveStore.clear(context, uid)
  }

  @Test
  fun `agreement integrity verification fails on modified fields`() {
    val code = "MTH-2026-SEC001"
    val hash = com.example.crypto.AgreementHasher.computeContentHash(
      agreementCode = code,
      title = "سلف مالي",
      type = "LOAN",
      description = "قرض حسن يسدد بعد ثلاثة أشهر",
      amount = 5000.0,
      currency = "SAR",
      paymentMethod = "BANK_TRANSFER",
      startDate = "2026-12-01",
      dueDate = "2027-03-01",
      rights = emptyList(),
      obligations = emptyList(),
      specialTerms = emptyList(),
      ownerId = "uid_owner",
      participantEmails = listOf("owner@example.com")
    )
    val agreement = com.example.model.Agreement(
      id = "ag_sec_1",
      ownerId = "uid_owner",
      agreementCode = code,
      title = "سلف مالي",
      type = "LOAN",
      description = "قرض حسن يسدد بعد ثلاثة أشهر",
      currency = "SAR",
      amount = 5000.0,
      paymentMethod = "BANK_TRANSFER",
      startDate = "2026-12-01",
      dueDate = "2027-03-01",
      participantEmails = listOf("owner@example.com"),
      contentHash = hash
    )
    assertEquals(true, com.example.crypto.AgreementHasher.verifyAgreementIntegrity(agreement))
    assertEquals(false, com.example.crypto.AgreementHasher.verifyAgreementIntegrity(agreement.copy(amount = 9000.0)))
  }
}
