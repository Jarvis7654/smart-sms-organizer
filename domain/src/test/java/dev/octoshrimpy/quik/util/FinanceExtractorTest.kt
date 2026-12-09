package dev.octoshrimpy.quik.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceExtractorTest {

    @Test
    fun parsesDebitWithBalanceAndMerchant() {
        val sms = FinanceExtractor.RawSms(
            sender = "AD-HDFCBK-S",
            body = "Rs. 485.00 debited from A/c XX4821 on 08-Dec at Swiggy via UPI. Avl Bal: Rs. 84,320.50.",
            date = System.currentTimeMillis(),
            threadId = 10L
        )
        val rec = FinanceExtractor.parseTransaction(sms)
        assertNotNull(rec)
        assertEquals("HDFC Bank", rec!!.bankName)
        assertEquals("••4821", rec.accountMask)
        assertEquals("Food & Dining", rec.spendCategory)
        assertEquals(485.0, rec.amount, 0.01)
        assertEquals(84320.5, rec.balance!!, 0.01)
        assertFalse(rec.isCredit)
    }

    @Test
    fun parsesSalaryCredit() {
        val sms = FinanceExtractor.RawSms(
            sender = "AD-HDFCBK-S",
            body = "Your A/c XX4821 is credited with INR 68,500.00 towards Salary. Avl Bal: INR 87,304.50.",
            date = System.currentTimeMillis(),
            threadId = 10L
        )
        val rec = FinanceExtractor.parseTransaction(sms)
        assertNotNull(rec)
        assertTrue(rec!!.isCredit)
        assertEquals("Salary Credit", rec.merchant)
        assertEquals(68500.0, rec.amount, 0.01)
    }

    @Test
    fun ignoresOtpMessages() {
        val sms = FinanceExtractor.RawSms(
            sender = "AD-HDFCBK-T",
            body = "Your HDFC Bank OTP for transaction of Rs. 2,499 is 482916. Valid for 10 mins.",
            date = System.currentTimeMillis(),
            threadId = 11L
        )
        assertNull(FinanceExtractor.parseTransaction(sms))
    }

    @Test
    fun summarizesMultipleAccountsAndCategories() {
        val now = System.currentTimeMillis()
        val messages = listOf(
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Your A/c XX4821 is credited with INR 68,500.00 towards Salary. Avl Bal: INR 87,304.50.",
                now - 3600_000,
                1L
            ),
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Rs. 485.00 debited from A/c XX4821 at Swiggy. Avl Bal: Rs. 86,819.50.",
                now - 1800_000,
                1L
            ),
            FinanceExtractor.RawSms(
                "VM-SBIINB-S",
                "Rs. 1,250.00 debited from A/c XX9104 to IndiGo Airlines. Avl Bal: Rs. 21,640.00.",
                now - 900_000,
                2L
            )
        )
        val summary = FinanceExtractor.summarize(messages, now)
        assertEquals(2, summary.accounts.size)
        assertEquals(1735.0, summary.monthSpent, 0.01)
        assertEquals(68500.0, summary.monthCredited, 0.01)
        assertEquals(2, summary.categoryBreakdown.size)
    }
}
