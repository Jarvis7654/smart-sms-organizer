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
}
