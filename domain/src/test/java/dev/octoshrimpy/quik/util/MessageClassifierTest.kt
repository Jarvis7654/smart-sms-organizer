package dev.octoshrimpy.quik.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageClassifierTest {

    @Test
    fun classifiesIndianDltPromotionalSuffixAsOffers() {
        assertEquals(
            MessageClassifier.CATEGORY_OFFERS,
            MessageClassifier.classify("VM-MYNTRA-P", "Season styles are here for you")
        )
    }

    @Test
    fun classifiesIndianDltTransactionalBankSms() {
        val body = "Rs 1,250.00 debited from A/c XX4321 via UPI. Avl Bal Rs 14,500.50"
        assertEquals(
            MessageClassifier.CATEGORY_TRANSACTION,
            MessageClassifier.classify("JD-HDFCBK-S", body)
        )
        assertTrue(MessageClassifier.isDebit(body))
        assertEquals("Rs 1,250.00", MessageClassifier.extractAmount(body))
        assertEquals("Rs 14,500.50", MessageClassifier.extractBalance(body))
    }

    @Test
    fun extractsOtpAndClassifiesAsOtp() {
        val body = "482910 is your OTP for login to HDFC Bank. Valid for 5 mins."
        assertEquals(
            MessageClassifier.CATEGORY_OTP,
            MessageClassifier.classify("AD-HDFCBK-T", body)
        )
        assertEquals("482910", MessageClassifier.extractOtp(body))
    }

    @Test
    fun extractsOfferCode() {
        val body = "Flat 40% off on your order! Use code: SAVE40 at checkout."
        assertEquals(
            MessageClassifier.CATEGORY_OFFERS,
            MessageClassifier.classify("VM-SWIGGY-P", body)
        )
        assertEquals("SAVE40", MessageClassifier.extractOfferCode(body))
        assertNull(MessageClassifier.extractOtp(body))
    }

    @Test
    fun otpExtractionSkipsTheTransactionAmount() {
        // Regression: the amount used to be returned as the "OTP".
        val body = "Your OTP for payment of Rs 2499 is 482916. Valid for 10 mins."
        assertEquals("482916", MessageClassifier.extractOtp(body))
        val body2 = "verification code for transaction of Rs 1500 is 123456"
        assertEquals("123456", MessageClassifier.extractOtp(body2))
    }

    @Test
    fun extractsUncommaAmountsInFull() {
        assertEquals("Rs 25000", MessageClassifier.extractAmount("debited Rs 25000 from your account"))
        assertEquals("INR 68500.00", MessageClassifier.extractAmount("INR 68500.00 credited"))
    }

    @Test
    fun amountExtractionSkipsBalanceFigure() {
        val body = "Avl Bal Rs 14,500.50. Rs 500 debited at Store."
        assertEquals("Rs 500", MessageClassifier.extractAmount(body))
    }

    @Test
    fun extractsBareBalanceWithoutCurrency() {
        assertTrue(MessageClassifier.extractBalance("Avl Bal: 14,500.50")!!.contains("14,500"))
    }

    @Test
    fun personalKeywordsStayPersonal() {
        assertEquals(
            MessageClassifier.CATEGORY_PERSONAL,
            MessageClassifier.classify("+919830011223", "I'll pay you back tomorrow, thanks!")
        )
        assertEquals(
            MessageClassifier.CATEGORY_PERSONAL,
            MessageClassifier.classify("+919830011223", "Dr. Sharma's appointment is fixed for tomorrow")
        )
    }

    @Test
    fun strongBankSignalFromNumericSenderIsTransaction() {
        assertEquals(
            MessageClassifier.CATEGORY_TRANSACTION,
            MessageClassifier.classify("+919876543210", "Rs 500 debited from your account. Avl Bal Rs 9,500")
        )
    }

    @Test
    fun dltPromoSuffixWinsEvenWhenBodyMentionsPay() {
        assertEquals(
            MessageClassifier.CATEGORY_OFFERS,
            MessageClassifier.classify("VM-SWIGGY-P", "Pay with code FOO for discounts")
        )
    }
}
