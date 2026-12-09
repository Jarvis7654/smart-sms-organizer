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
package dev.octoshrimpy.quik.feature.main

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import dev.octoshrimpy.quik.R
import dev.octoshrimpy.quik.common.Navigator
import dev.octoshrimpy.quik.common.util.DateFormatter
import dev.octoshrimpy.quik.util.FinanceExtractor
import javax.inject.Inject

/**
 * RecyclerView adapter for the SMS Organizer-style Finance / Passbook tab:
 *   1. Monthly Spent vs. Total Credited card + spending category bars
 *   2. Bank / Card account balance cards
 *   3. Recent transactions ledger (tapping opens the source SMS conversation)
 */
class FinanceAdapter @Inject constructor(
    private val context: Context,
    private val dateFormatter: DateFormatter,
    private val navigator: Navigator
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_SUMMARY = 0
        private const val TYPE_ACCOUNT = 1
        private const val TYPE_HEADER = 2
        private const val TYPE_TRANSACTION = 3
    }

    private sealed class Row {
        data class Summary(val summary: FinanceExtractor.FinanceSummary) : Row()
        data class Account(val account: FinanceExtractor.AccountSummary) : Row()
        data class SectionHeader(val title: String) : Row()
        data class Transaction(val record: FinanceExtractor.TransactionRecord) : Row()
    }

    private var rows: List<Row> = emptyList()
    var emptyView: View? = null

    fun submitSummary(summary: FinanceExtractor.FinanceSummary) {
        val list = mutableListOf<Row>()
        if (summary.transactions.isNotEmpty() || summary.accounts.isNotEmpty()) {
            list += Row.Summary(summary)
            summary.accounts.forEach { list += Row.Account(it) }
            if (summary.transactions.isNotEmpty()) {
                list += Row.SectionHeader(context.getString(R.string.finance_transactions_header))
                summary.transactions.forEach { list += Row.Transaction(it) }
            }
        }
        rows = list
        emptyView?.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = rows.size

    override fun getItemViewType(position: Int): Int = when (rows[position]) {
        is Row.Summary -> TYPE_SUMMARY
        is Row.Account -> TYPE_ACCOUNT
        is Row.SectionHeader -> TYPE_HEADER
        is Row.Transaction -> TYPE_TRANSACTION
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_SUMMARY -> SummaryVH(inflater.inflate(R.layout.finance_summary_item, parent, false))
            TYPE_ACCOUNT -> AccountVH(inflater.inflate(R.layout.finance_account_item, parent, false))
            TYPE_HEADER -> {
                val tv = TextView(parent.context).apply {
                    layoutParams = RecyclerView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    val padH = (16 * resources.displayMetrics.density).toInt()
                    val padTop = (16 * resources.displayMetrics.density).toInt()
                    val padBottom = (6 * resources.displayMetrics.density).toInt()
                    setPadding(padH, padTop, padH, padBottom)
                    textSize = 14f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                HeaderVH(tv)
            }
            else -> TransactionVH(inflater.inflate(R.layout.finance_transaction_item, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.Summary -> (holder as SummaryVH).bind(row.summary)
            is Row.Account -> (holder as AccountVH).bind(row.account)
            is Row.SectionHeader -> (holder as HeaderVH).bind(row.title)
            is Row.Transaction -> (holder as TransactionVH).bind(row.record)
        }
    }

    private inner class SummaryVH(view: View) : RecyclerView.ViewHolder(view) {
        private val monthSpent: TextView = view.findViewById(R.id.monthSpent)
        private val monthCredited: TextView = view.findViewById(R.id.monthCredited)
        private val breakdownHeader: TextView = view.findViewById(R.id.breakdownHeader)
        private val breakdownContainer: LinearLayout = view.findViewById(R.id.categoryBreakdownContainer)
        private val accountsHeader: TextView = view.findViewById(R.id.accountsHeader)

        fun bind(summary: FinanceExtractor.FinanceSummary) {
            monthSpent.text = summary.formattedMonthSpent
            monthCredited.text = summary.formattedMonthCredited
            accountsHeader.visibility = if (summary.accounts.isNotEmpty()) View.VISIBLE else View.GONE

            breakdownContainer.removeAllViews()
            if (summary.categoryBreakdown.isEmpty()) {
                breakdownHeader.visibility = View.GONE
            } else {
                breakdownHeader.visibility = View.VISIBLE
                val density = itemView.resources.displayMetrics.density
                summary.categoryBreakdown.take(5).forEach { cat ->
                    val rowLayout = LinearLayout(itemView.context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
                    }
                    val labelRow = LinearLayout(itemView.context).apply {
                        orientation = LinearLayout.HORIZONTAL
                    }
                    val nameTv = TextView(itemView.context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        text = "${cat.category} (${cat.percentage}%)"
                        textSize = 12f
                    }
                    val amtTv = TextView(itemView.context).apply {
                        text = cat.formattedTotal
                        textSize = 12f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                    }
                    labelRow.addView(nameTv)
                    labelRow.addView(amtTv)

                    val bar = ProgressBar(itemView.context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            (6 * density).toInt()
                        ).apply { topMargin = (3 * density).toInt() }
                        max = 100
                        progress = cat.percentage
                        progressTintList = android.content.res.ColorStateList.valueOf(
                            ContextCompat.getColor(itemView.context, R.color.organizerPrimary)
                        )
                    }

                    rowLayout.addView(labelRow)
                    rowLayout.addView(bar)
                    breakdownContainer.addView(rowLayout)
                }
            }
        }
    }

    private inner class AccountVH(view: View) : RecyclerView.ViewHolder(view) {
        private val bank: TextView = view.findViewById(R.id.accountBank)
        private val meta: TextView = view.findViewById(R.id.accountMeta)
        private val balance: TextView = view.findViewById(R.id.accountBalance)

        fun bind(acc: FinanceExtractor.AccountSummary) {
            bank.text = "${acc.bankName}  ${acc.accountMask}"
            val updated = dateFormatter.getConversationTimestamp(acc.lastUpdated)
            val txLabel = context.getString(R.string.finance_tx_count, acc.transactionCount)
            meta.text = "$txLabel · $updated"
            balance.text = acc.formattedBalance
        }
    }

    private inner class HeaderVH(private val tv: TextView) : RecyclerView.ViewHolder(tv) {
        fun bind(title: String) {
            tv.text = title
        }
    }

    private inner class TransactionVH(view: View) : RecyclerView.ViewHolder(view) {
        private val merchant: TextView = view.findViewById(R.id.txMerchant)
        private val meta: TextView = view.findViewById(R.id.txMeta)
        private val amount: TextView = view.findViewById(R.id.txAmount)
        private val balance: TextView = view.findViewById(R.id.txBalance)

        fun bind(rec: FinanceExtractor.TransactionRecord) {
            merchant.text = rec.merchant
            val dateStr = dateFormatter.getConversationTimestamp(rec.date)
            meta.text = "${rec.spendCategory} · ${rec.bankName} ${rec.accountMask} · $dateStr"

            val prefix = if (rec.isCredit) "+" else "-"
            amount.text = "$prefix${rec.formattedAmount}"
            amount.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (rec.isCredit) R.color.amountCredit else R.color.amountDebit
                )
            )

            if (rec.formattedBalance != null) {
                balance.visibility = View.VISIBLE
                balance.text = "Bal ${rec.formattedBalance}"
            } else {
                balance.visibility = View.GONE
            }

            itemView.setOnClickListener {
                if (rec.threadId != 0L) {
                    navigator.showConversation(rec.threadId)
                }
            }
        }
    }
}
