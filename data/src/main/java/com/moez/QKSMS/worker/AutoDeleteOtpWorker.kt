/*
 * Copyright (C) 2026 Smart SMS Organizer contributors
 *
 * This file is part of Smart SMS Organizer, based on QUIK/QKSMS.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package dev.octoshrimpy.quik.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import dev.octoshrimpy.quik.model.Conversation
import dev.octoshrimpy.quik.repository.ConversationRepository
import dev.octoshrimpy.quik.repository.MessageRepository
import dev.octoshrimpy.quik.util.MessageClassifier
import dev.octoshrimpy.quik.util.Preferences
import io.realm.Realm
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Deletes OTP-category messages that are older than 24 hours, like the SMS Organizer
 * "auto-delete OTPs" feature. Runs once per day; exits immediately when disabled.
 */
class AutoDeleteOtpWorker(appContext: Context, workerParams: WorkerParameters) :
    Worker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "AutoDeleteOtpWorker"
        private const val OTP_MAX_AGE_MILLIS = 24L * 60 * 60 * 1000
        private const val PROMO_MAX_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000

        fun schedule() {
            WorkManager.getInstance().enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<AutoDeleteOtpWorker>(1, TimeUnit.DAYS).build()
            )
        }
    }

    @Inject lateinit var prefs: Preferences
    @Inject lateinit var conversationRepo: ConversationRepository
    @Inject lateinit var messageRepo: MessageRepository

    override fun doWork(): Result {
        val deleteOtps = prefs.autoDeleteOtps.get()
        val deletePromos = prefs.autoDeletePromotions.get()
        if (!deleteOtps && !deletePromos) return Result.success()

        val now = System.currentTimeMillis()
        if (deleteOtps) {
            pruneCategory(MessageClassifier.CATEGORY_OTP, now - OTP_MAX_AGE_MILLIS)
        }
        if (deletePromos) {
            pruneCategory(MessageClassifier.CATEGORY_OFFERS, now - PROMO_MAX_AGE_MILLIS)
            pruneCategory(MessageClassifier.CATEGORY_SPAM, now - PROMO_MAX_AGE_MILLIS)
        }

        return Result.success()
    }

    private fun pruneCategory(category: Int, cutoff: Long) {
        Realm.getDefaultInstance().use { realm ->
            // NOTE: deliberately NOT filtered by conversation.category. A thread's category
            // follows its latest message, so trusting it deleted whole mixed threads (e.g. a
            // bank thread whose newest SMS was an OTP lost its transaction history).
            // Every stale candidate is now classified on its own first.
            val conversations = realm.copyFromRealm(
                realm.where(Conversation::class.java)
                    .equalTo("archived", false)
                    .equalTo("blocked", false)
                    .equalTo("pinned", false)
                    .greaterThan("id", 0L)
                    .findAll()
            )

            for (conversation in conversations) {
                val messages = messageRepo.getMessagesSync(conversation.id)
                val staleIds = messages
                    .filter { msg ->
                        msg.date < cutoff && !msg.starred && !msg.locked &&
                            msg.isSms() && !msg.isMe() &&
                            (conversation.categoryOverride == category ||
                                MessageClassifier.classify(msg.address, msg.body) == category)
                    }
                    .map { it.id }

                when {
                    staleIds.isEmpty() -> Unit
                    staleIds.size == messages.size && messages.all { it.id in staleIds } ->
                        conversationRepo.deleteConversations(conversation.id)
                    else -> {
                        messageRepo.deleteMessages(staleIds)
                        // Relink lastMessage (deleteMessages does not) or the thread can
                        // vanish from the inbox despite having remaining messages.
                        conversationRepo.updateConversations(listOf(conversation.id))
                    }
                }
            }
        }
    }
}
