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

    @Test
    fun parsesBalanceFirstWording() {
        val now = System.currentTimeMillis()
        val rec = FinanceExtractor.parseTransaction(
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Avl Bal: Rs. 87,304.50. Rs. 2,499.00 debited from A/c XX4821 at Amazon India via UPI.",
                now, 1L
            )
        )
        assertNotNull(rec)
        assertEquals(2499.0, rec!!.amount, 0.01)
        assertEquals(87304.5, rec.balance!!, 0.01)
        assertFalse(rec.isCredit)
    }

    @Test
    fun creditCardDebitIsNotIncome() {
        val now = System.currentTimeMillis()
        val rec = FinanceExtractor.parseTransaction(
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Rs 999 debited towards your credit card payment. Avl Bal: Rs 5,000.",
                now, 1L
            )
        )
        assertNotNull(rec)
        assertFalse(rec!!.isCredit)
    }

    @Test
    fun merchantNamesAreClean() {
        val now = System.currentTimeMillis()
        val amazon = FinanceExtractor.parseTransaction(
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Rs. 2,499.00 debited from A/c XX4821 at Amazon India via UPI. Avl Bal: Rs. 84,805.50.",
                now, 1L
            )
        )!!
        assertEquals("Amazon India", amazon.merchant)

        val swiggy = FinanceExtractor.parseTransaction(
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Rs. 485.00 debited from A/c XX4821 at Swiggy via UPI. Avl Bal: Rs. 84,320.50.",
                now, 1L
            )
        )!!
        assertEquals("Swiggy", swiggy.merchant)

        val indigo = FinanceExtractor.parseTransaction(
            FinanceExtractor.RawSms(
                "VM-SBIINB-S",
                "Rs. 1,250.00 debited from A/c XX9104 to IndiGo Airlines via UPI Ref 434219881. Avl Bal: Rs. 21,640.00.",
                now, 1L
            )
        )!!
        assertEquals("IndiGo Airlines", indigo.merchant)
    }

    @Test
    fun emptyMonthIsZeroNotAllTime() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JUNE, 15, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        cal.add(java.util.Calendar.MONTH, -1)
        val lastMonth = cal.timeInMillis
        val summary = FinanceExtractor.summarize(
            listOf(
                FinanceExtractor.RawSms(
                    "AD-HDFCBK-S",
                    "Rs. 485.00 debited from A/c XX4821 at Swiggy. Avl Bal: Rs. 84,320.50.",
                    lastMonth, 1L
                )
            ), now
        )
        assertEquals(0.0, summary.monthSpent, 0.01)
        assertEquals(1, summary.accounts.size)
    }

    @Test
    fun parsesUncommaAmounts() {
        val now = System.currentTimeMillis()
        val rec = FinanceExtractor.parseTransaction(
            FinanceExtractor.RawSms(
                "AD-HDFCBK-S",
                "Your A/c XX4821 is credited with INR 68500 towards Salary. Avl Bal: INR 87304.50.",
                now, 1L
            )
        )!!
        assertEquals(68500.0, rec.amount, 0.01)
    }

    @Test
    fun sameBankOnTwoSimsStaysTwoAccounts() {
        val now = System.currentTimeMillis()
        val summary = FinanceExtractor.summarize(
            listOf(
                FinanceExtractor.RawSms(
                    "AD-HDFCBK-S",
                    "Rs. 100 debited from A/c XX4821 at Store. Avl Bal: Rs. 900.",
                    now, 1L, subId = 1
                ),
                FinanceExtractor.RawSms(
                    "AD-HDFCBK-S",
                    "Rs. 200 debited from A/c XX4821 at Store. Avl Bal: Rs. 800.",
                    now, 2L, subId = 2
                )
            ), now
        )
        assertEquals(2, summary.accounts.size)
    }
}
