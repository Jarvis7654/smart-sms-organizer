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
package dev.octoshrimpy.quik.repository

import android.provider.Telephony.Sms
import dev.octoshrimpy.quik.model.Conversation
import dev.octoshrimpy.quik.model.Message
import dev.octoshrimpy.quik.model.Recipient
import dev.octoshrimpy.quik.model.Reminder
import dev.octoshrimpy.quik.util.MessageClassifier
import dev.octoshrimpy.quik.util.Preferences
import io.realm.Realm
import io.realm.RealmList
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Seeds and removes isolated tutorial / demo SMS threads directly in Realm using negative IDs
 * (<= -9000L), so Android's system SMS ContentProvider is never modified. Users can remove all
 * demo SMS and demo reminders in one tap from Settings at any time.
 */
@Singleton
class DemoDataSeeder @Inject constructor(
    private val prefs: Preferences
) {
    companion object {
        const val DEMO_ID_THRESHOLD = -9000L
        private const val THREAD_BASE = -9001L
        private const val RECIPIENT_BASE = -9501L
        private const val MESSAGE_BASE = -90001L
        private const val REMINDER_BASE = -9801L

        fun isDemoId(id: Long): Boolean = id <= DEMO_ID_THRESHOLD
    }

    private data class DemoMsg(
        val body: String,
        val offsetMillis: Long,
        val read: Boolean = true,
        val starred: Boolean = false
    )

    private data class DemoThread(
        val address: String,
        val displayName: String,
        val category: Int,
        val messages: List<DemoMsg>
    )

    fun hasDemoData(): Boolean {
        if (prefs.demoSmsSeeded.get()) return true
        return Realm.getDefaultInstance().use { realm ->
            realm.where(Conversation::class.java)
                .lessThanOrEqualTo("id", DEMO_ID_THRESHOLD)
                .count() > 0L
        }
    }

    fun seedDemoData() {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val day = 24 * hour

        val threads = listOf(
            // 1. Personal (unread)
            DemoThread(
                address = "+919830011223",
                displayName = "Mom (Demo)",
                category = MessageClassifier.CATEGORY_PERSONAL,
                messages = listOf(
                    DemoMsg(
                        body = "Hey! Are you coming home for dinner tonight? Made your favorite biryani.",
                        offsetMillis = -18 * 60_000L,
                        read = false
                    )
                )
            ),
            // 2. OTP (unread — showcases inline Copy OTP pill)
            DemoThread(
                address = "AD-HDFCBK-T",
                displayName = "AD-HDFCBK-T",
                category = MessageClassifier.CATEGORY_OTP,
                messages = listOf(
                    DemoMsg(
                        body = "Your HDFC Bank OTP for online payment of Rs. 2,499 is 482916. Valid for 10 mins. Do not share with anyone.",
                        offsetMillis = -7 * 60_000L,
                        read = false
                    )
                )
            ),
            // 3. HDFC Bank Transactions (multiple SMS to populate Finance Passbook & balance badge)
            DemoThread(
                address = "AD-HDFCBK-S",
                displayName = "AD-HDFCBK-S",
                category = MessageClassifier.CATEGORY_TRANSACTION,
                messages = listOf(
                    DemoMsg(
                        body = "Your A/c XX4821 is credited with INR 68,500.00 towards Salary on 01-Dec. Avl Bal: INR 87,304.50.",
                        offsetMillis = -4 * day,
                        read = true,
                        starred = true
                    ),
                    DemoMsg(
                        body = "Rs. 2,499.00 debited from A/c XX4821 at Amazon India via UPI. Avl Bal: Rs. 84,805.50.",
                        offsetMillis = -2 * day,
                        read = true
                    ),
                    DemoMsg(
                        body = "Rs. 485.00 debited from A/c XX4821 at Swiggy via UPI. Avl Bal: Rs. 84,320.50.",
                        offsetMillis = -2 * hour,
                        read = false
                    )
                )
            ),
            // 4. SBI Bank Transaction (2nd bank account card in Finance Passbook)
            DemoThread(
                address = "VM-SBIINB-S",
                displayName = "VM-SBIINB-S",
                category = MessageClassifier.CATEGORY_TRANSACTION,
                messages = listOf(
                    DemoMsg(
                        body = "Dear Customer, Rs. 1,250.00 debited from A/c XX9104 to IndiGo Airlines via UPI Ref 434219881. Avl Bal: Rs. 21,640.00.",
                        offsetMillis = -6 * hour,
                        read = true
                    )
                )
            ),
            // 5. Offers (with coupon code)
            DemoThread(
                address = "DM-ZOMATO-P",
                displayName = "DM-ZOMATO-P",
                category = MessageClassifier.CATEGORY_OFFERS,
                messages = listOf(
                    DemoMsg(
                        body = "Weekend Treat! Flat 50% OFF up to Rs. 150 on your next order. Use coupon code SAVE50 before midnight!",
                        offsetMillis = -3 * hour,
                        read = false
                    )
                )
            ),
            // 6. Flight / Travel (triggers Upcoming Reminder)
            DemoThread(
                address = "AX-INDIGO-S",
                displayName = "AX-INDIGO-S",
                category = MessageClassifier.CATEGORY_TRANSACTION,
                messages = listOf(
                    DemoMsg(
                        body = "IndiGo Flight 6E-214 (CCU to DEL) confirmed. PNR: K7X9PQ. Departure in 2 days at 07:40 AM from Terminal 2.",
                        offsetMillis = -1 * day,
                        read = true
                    )
                )
            ),
            // 7. Utility Bill (triggers Bill Due Reminder)
            DemoThread(
                address = "VM-WBSEDC-S",
                displayName = "VM-WBSEDC-S",
                category = MessageClassifier.CATEGORY_TRANSACTION,
                messages = listOf(
                    DemoMsg(
                        body = "Electricity bill of Rs. 1,840.00 for Consumer ID 50291844 is due in 4 days. Pay on time to avoid late fee.",
                        offsetMillis = -18 * hour,
                        read = false
                    )
                )
            ),
            // 8. Spam (showcases Spam tab & muted promo notifications)
            DemoThread(
                address = "TM-LOANFZ-P",
                displayName = "TM-LOANFZ-P",
                category = MessageClassifier.CATEGORY_SPAM,
                messages = listOf(
                    DemoMsg(
                        body = "CONGRATULATIONS! You are pre-approved for Rs. 5,00,000 instant cash loan with 0% processing. Claim now!",
                        offsetMillis = -5 * hour,
                        read = false
                    )
                )
            )
        )

        Realm.getDefaultInstance().use { realm ->
            realm.executeTransaction { r ->
                // Clean any previous demo records first to keep seeding idempotent
                clearInTransaction(r)

                var msgCounter = 0L
                threads.forEachIndexed { idx, thread ->
                    val threadId = THREAD_BASE - idx
                    val recipientId = RECIPIENT_BASE - idx

                    val recipient = Recipient(
                        id = recipientId,
                        address = thread.address,
                        contact = null,
                        lastUpdate = now
                    )
                    val managedRecipient = r.copyToRealmOrUpdate(recipient)

                    var lastManagedMsg: Message? = null
                    thread.messages.forEach { dm ->
                        val msgId = MESSAGE_BASE - msgCounter
                        msgCounter++
                        val msgDate = now + dm.offsetMillis
                        val msg = Message().apply {
                            id = msgId
                            this.threadId = threadId
                            contentId = 0L // Not in system Telephony.Sms provider
                            address = thread.address
                            boxId = Sms.MESSAGE_TYPE_INBOX
                            type = Message.TYPE_SMS
                            date = msgDate
                            dateSent = msgDate
                            seen = true
                            read = dm.read
                            locked = false
                            subId = -1
                            body = dm.body
                            starred = dm.starred
                        }
                        lastManagedMsg = r.copyToRealmOrUpdate(msg)
                    }

                    val conversation = Conversation(
                        id = threadId,
                        archived = false,
                        blocked = false,
                        pinned = false,
                        recipients = RealmList(managedRecipient),
                        lastMessage = lastManagedMsg,
                        name = thread.displayName,
                        category = thread.category
                    )
                    r.copyToRealmOrUpdate(conversation)
                }

                // Seed 3 realistic Upcoming Reminders linked to demo threads
                val demoReminders = listOf(
                    Reminder(
                        id = REMINDER_BASE,
                        type = Reminder.TYPE_FLIGHT,
                        title = "IndiGo Flight 6E-214 (CCU → DEL)",
                        subtitle = "PNR K7X9PQ · Terminal 2 · Demo Reminder",
                        amount = "",
                        dueDate = now + 2 * day,
                        threadId = THREAD_BASE - 5,
                        messageId = 0L,
                        dismissed = false,
                        notified = false,
                        createdAt = now
                    ),
                    Reminder(
                        id = REMINDER_BASE - 1,
                        type = Reminder.TYPE_BILL,
                        title = "Electricity Bill Due (WBSEDCL)",
                        subtitle = "Consumer ID 50291844 · Demo Reminder",
                        amount = "₹1,840",
                        dueDate = now + 4 * day,
                        threadId = THREAD_BASE - 6,
                        messageId = 0L,
                        dismissed = false,
                        notified = false,
                        createdAt = now
                    ),
                    Reminder(
                        id = REMINDER_BASE - 2,
                        type = Reminder.TYPE_ORDER,
                        title = "Amazon Order Delivery",
                        subtitle = "Arriving tomorrow by 6 PM · Demo Reminder",
                        amount = "₹2,499",
                        dueDate = now + 1 * day,
                        threadId = THREAD_BASE - 2,
                        messageId = 0L,
                        dismissed = false,
                        notified = false,
                        createdAt = now
                    )
                )
                demoReminders.forEach { r.copyToRealmOrUpdate(it) }
            }
        }
        prefs.demoSmsSeeded.set(true)
    }

    fun clearDemoData() {
        Realm.getDefaultInstance().use { realm ->
            realm.executeTransaction { r ->
                clearInTransaction(r)
            }
        }
        prefs.demoSmsSeeded.set(false)
    }

    private fun clearInTransaction(r: Realm) {
        r.where(Conversation::class.java).lessThanOrEqualTo("id", DEMO_ID_THRESHOLD).findAll().deleteAllFromRealm()
        r.where(Message::class.java).lessThanOrEqualTo("id", DEMO_ID_THRESHOLD).findAll().deleteAllFromRealm()
        r.where(Recipient::class.java).lessThanOrEqualTo("id", DEMO_ID_THRESHOLD).findAll().deleteAllFromRealm()
        r.where(Reminder::class.java).lessThanOrEqualTo("id", DEMO_ID_THRESHOLD).findAll().deleteAllFromRealm()
    }
}
