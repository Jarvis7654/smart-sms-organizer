/*
 * Copyright (C) 2026 Smart SMS Organizer Contributors
 *
 * This file is part of Smart SMS Organizer.
 *
 * Smart SMS Organizer is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package dev.octoshrimpy.quik.util

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pure, on-device financial SMS parser that powers the Finance / Passbook dashboard.
 * Extracts bank/card account masks, credit/debit amounts, available balances, merchants,
 * and spending categories from transactional SMS without ever leaving the device.
 */
object FinanceExtractor {

    data class RawSms(
        val sender: String,
        val body: String,
        val date: Long,
        val threadId: Long,
        val subId: Int = -1
    )

    data class TransactionRecord(
        val bankName: String,
        val accountMask: String,
        val merchant: String,
        val spendCategory: String,
        val amount: Double,
        val formattedAmount: String,
        val isCredit: Boolean,
        val balance: Double?,
        val formattedBalance: String?,
        val date: Long,
        val threadId: Long,
        val snippet: String,
        val subId: Int = -1
    )

    data class AccountSummary(
        val bankName: String,
        val accountMask: String,
        val latestBalance: Double?,
        val formattedBalance: String,
        val lastUpdated: Long,
        val transactionCount: Int
    )

    data class CategorySpend(
        val category: String,
        val total: Double,
        val formattedTotal: String,
        val percentage: Int
    )

    data class FinanceSummary(
        val accounts: List<AccountSummary>,
        val monthSpent: Double,
        val monthCredited: Double,
        val formattedMonthSpent: String,
        val formattedMonthCredited: String,
        val categoryBreakdown: List<CategorySpend>,
        val transactions: List<TransactionRecord>
    )

    private val ACCOUNT_MASK_REGEX = Regex(
        """(?i)(?:a/?c|acct|account|card|ending(?:\s+with|\s+in)?|no\.?)\s*(?:no\.?\s*)?(?:x{1,6}|\*{1,6}|xx|ending\s+)?(\d{3,4})\b"""
    )

    // INR only: mixing USD/EUR/GBP figures into a ₹ passbook total would corrupt the sums.
    private val AMOUNT_REGEX = Regex(
        """(?i)(?:rs\.?|inr|₹)\s*([\d,]+(?:\.\d{1,2})?)"""
    )

    private val BALANCE_AMOUNT_REGEX = Regex(
        """(?i)(?:avl\.?\s*bal(?:ance)?|available\s+bal(?:ance)?|a/c\s*bal(?:ance)?|bal(?:ance)?\s*(?:is|:)?|closing\s+bal(?:ance)?)\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([\d,]+(?:\.\d{1,2})?)"""
    )

    private val DEBIT_REGEX = Regex(
        """(?i)\b(debited|spent|paid|withdrawn|purchase|purchased|sent|dr\b|deducted|charged|upi\s+txn|payment\s+of)\b"""
    )

    private val CREDIT_REGEX = Regex(
        """(?i)\b(credited|received|deposited|refund|refunded|cashback|salary|cr\b)\b"""
    )

    // Merchant is whatever follows at/to/via — NOT "from" (that's the source account in
    // "debited from A/c XX4821 at Amazon..."). Capture is cut at the first stop-word.
    private val MERCHANT_REGEX = Regex(
        """(?i)\b(?:at|to|via|info[:\s]+(?:upi/)?)\s+([A-Za-z0-9&.\- ]{2,32})"""
    )
    private val MERCHANT_STOP = Regex(
        """(?i)\s+(?:via|upi|on|ref(?:erence)?|by|dated|avl|bal|for|towwards|using|with|info|txn).*$"""
    )

    private val BANK_MAP = mapOf(
        "HDFC" to "HDFC Bank",
        "SBI" to "SBI",
        "ICICI" to "ICICI Bank",
        "AXIS" to "Axis Bank",
        "KOTAK" to "Kotak Bank",
        "PNB" to "PNB",
        "BOB" to "Bank of Baroda",
        "CANARA" to "Canara Bank",
        "INDUS" to "IndusInd Bank",
        "YESB" to "Yes Bank",
        "IDFC" to "IDFC First",
        "FEDERAL" to "Federal Bank",
        "PAYTM" to "Paytm",
        "GPAY" to "Google Pay",
        "PHONEPE" to "PhonePe",
        "AMEX" to "Amex",
        "CITIBK" to "Citibank"
    )

    fun parseTransaction(sms: RawSms): TransactionRecord? {
        val body = sms.body.trim()
        if (body.isEmpty()) return null

        // Skip OTPs and promotional messages
        if (MessageClassifier.extractOtp(body) != null) return null

        // Mask "credit card" so the word "credit" in it never counts as a credit signal
        // (applies to the tie-break below too — previously a "Rs 999 debited towards your
        // credit card payment" was counted as income).
        val maskedBody = body.replace(Regex("(?i)credit\\s+card")) { m ->
            // Same length as the match so character positions still line up with [body].
            "card" + " ".repeat((m.value.length - 4).coerceAtLeast(0))
        }
        val isCredit = CREDIT_REGEX.containsMatchIn(maskedBody)
        val isDebit = DEBIT_REGEX.containsMatchIn(maskedBody)
        if (!isCredit && !isDebit) return null

        // Extract balance first so we don't confuse balance with transaction amount
        val balanceMatch = BALANCE_AMOUNT_REGEX.find(body)
        val balanceVal = balanceMatch?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()

        // Candidate amounts: every currency figure except the balance figure itself,
        // wherever it appears (balance-first SMS wording must not lose the transaction).
        val candidates = AMOUNT_REGEX.findAll(body).filter { match ->
            balanceMatch == null ||
                match.range.last < balanceMatch.range.first ||
                match.range.first > balanceMatch.range.last
        }
        if (!candidates.iterator().hasNext()) return null

        // Prefer the candidate sitting next to a debit/credit keyword; else the first one.
        val keywordPositions = (DEBIT_REGEX.findAll(maskedBody) + CREDIT_REGEX.findAll(maskedBody))
            .map { it.range.first }.toList()
        val amountMatch = candidates.firstOrNull { match ->
            keywordPositions.any { pos -> match.range.first in (pos - 30)..(pos + 80) }
        } ?: candidates.first()

        val amountVal = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amountVal <= 0.0) return null

        val bankName = normalizeBankName(sms.sender)
        val accountMask = extractAccountMask(body) ?: "Primary"
        val creditFlag = if (isDebit && isCredit) {
            // Decide by whichever keyword appears first (on the credit-card-masked body)
            val dIdx = DEBIT_REGEX.find(maskedBody)?.range?.first ?: Int.MAX_VALUE
            val cIdx = CREDIT_REGEX.find(maskedBody)?.range?.first ?: Int.MAX_VALUE
            cIdx < dIdx
        } else {
            isCredit
        }

        val merchant = extractMerchant(body, bankName, creditFlag)
        val spendCategory = classifySpendCategory(body, merchant, creditFlag)

        return TransactionRecord(
            bankName = bankName,
            accountMask = accountMask,
            merchant = merchant,
            spendCategory = spendCategory,
            amount = amountVal,
            formattedAmount = formatInr(amountVal),
            isCredit = creditFlag,
            balance = balanceVal,
            formattedBalance = balanceVal?.let { formatInr(it) },
            date = sms.date,
            threadId = sms.threadId,
            snippet = body.take(96),
            subId = sms.subId
        )
    }

    fun summarize(messages: List<RawSms>, nowMillis: Long = System.currentTimeMillis()): FinanceSummary {
        val records = messages
            .mapNotNull { parseTransaction(it) }
            .sortedByDescending { it.date }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStart = cal.timeInMillis

        val monthRecords = records.filter { it.date >= monthStart }
        // Never substitute all-time totals for this month: an empty month is ₹0, honestly.
        // (Accounts and the transaction list below still cover full history.)
        val activeRecords = monthRecords

        val monthSpent = activeRecords.filter { !it.isCredit }.sumOf { it.amount }
        val monthCredited = activeRecords.filter { it.isCredit }.sumOf { it.amount }

        // Group accounts by (bankName, accountMask, SIM) and take the newest available balance.
        // The same bank used on two SIMs must not merge into one phantom balance.
        val accounts = records
            .groupBy { Triple(it.bankName, it.accountMask, it.subId) }
            .map { (key, list) ->
                val newest = list.first()
                val latestWithBal = list.firstOrNull { it.balance != null }
                AccountSummary(
                    bankName = key.first,
                    accountMask = key.second,
                    latestBalance = latestWithBal?.balance,
                    formattedBalance = latestWithBal?.formattedBalance ?: "—",
                    lastUpdated = newest.date,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.lastUpdated }

        // Category spend breakdown (debits only)
        val spendByCategory = activeRecords
            .filter { !it.isCredit }
            .groupBy { it.spendCategory }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { (cat, total) ->
                val pct = if (monthSpent > 0) ((total / monthSpent) * 100.0).toInt().coerceIn(1, 100) else 0
                CategorySpend(
                    category = cat,
                    total = total,
                    formattedTotal = formatInr(total),
                    percentage = pct
                )
            }

        return FinanceSummary(
            accounts = accounts,
            monthSpent = monthSpent,
            monthCredited = monthCredited,
            formattedMonthSpent = formatInr(monthSpent),
            formattedMonthCredited = formatInr(monthCredited),
            categoryBreakdown = spendByCategory,
            transactions = records.take(60)
        )
    }

    fun normalizeBankName(sender: String): String {
        val cleaned = sender.uppercase(Locale.US)
            .replace(Regex("^[A-Z]{2}-"), "")
            .replace(Regex("-[PTSG]$"), "")
            .trim()
        for ((token, display) in BANK_MAP) {
            if (cleaned.contains(token)) return display
        }
        return cleaned.ifEmpty { sender }
    }

    fun extractAccountMask(body: String): String? {
        val m = ACCOUNT_MASK_REGEX.find(body) ?: return null
        return "••${m.groupValues[1]}"
    }

    private fun extractMerchant(body: String, fallback: String, isCredit: Boolean): String {
        if (isCredit && body.contains("salary", ignoreCase = true)) return "Salary Credit"
        if (isCredit && body.contains("refund", ignoreCase = true)) return "Refund"
        if (isCredit && body.contains("cashback", ignoreCase = true)) return "Cashback"

        val match = MERCHANT_REGEX.find(body)
        val raw = match?.groupValues?.get(1)
            ?.replace(MERCHANT_STOP, "")
            ?.trim(' ', '.', '-', ',', ':')
        return if (!raw.isNullOrBlank() && raw.length >= 2) raw else fallback
    }

    private fun classifySpendCategory(body: String, merchant: String, isCredit: Boolean): String {
        if (isCredit) return "Income & Credits"
        val text = "$body $merchant".lowercase(Locale.US)
        return when {
            Regex("""\b(swiggy|zomato|blinkit|zepto|dominos|kfc|mcdonald|starbucks|cafe|restaurant|food|dining|grocery|bigbasket)\b""").containsMatchIn(text) -> "Food & Dining"
            Regex("""\b(amazon|flipkart|myntra|ajio|nykaa|meesho|croma|reliance|mall|mart|store|shop)\b""").containsMatchIn(text) -> "Shopping"
            Regex("""\b(indigo|air india|vistara|spicejet|irctc|uber|ola|rapido|makemytrip|redbus|metro|fuel|petrol|hpcl|iocl)\b""").containsMatchIn(text) -> "Travel"
            Regex("""\b(electricity|bescom|cesc|wbsedcl|airtel|jio|vi|broadband|wifi|recharge|bill|gas|water|insurance|emi|rent)\b""").containsMatchIn(text) -> "Bills & Utilities"
            Regex("""\b(upi|imps|neft|rtgs|vpa|transfer)\b""").containsMatchIn(text) -> "UPI & Transfers"
            else -> "Other"
        }
    }

    fun formatInr(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        }
        return "₹${nf.format(amount)}"
    }
}
