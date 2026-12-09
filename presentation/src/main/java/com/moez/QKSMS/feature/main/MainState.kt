/*
 * Copyright (C) 2017 Moez Bhatti <moez.bhatti@gmail.com>
 *
 * This file is part of QKSMS.
 *
 * QKSMS is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * QKSMS is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with QKSMS.  If not, see <http://www.gnu.org/licenses/>.
 */
package dev.octoshrimpy.quik.feature.main

import dev.octoshrimpy.quik.model.Conversation
import dev.octoshrimpy.quik.model.Reminder
import dev.octoshrimpy.quik.model.SearchResult
import dev.octoshrimpy.quik.repository.SyncRepository
import dev.octoshrimpy.quik.util.FinanceExtractor
import dev.octoshrimpy.quik.util.MessageClassifier
import io.realm.RealmResults

data class MainState(
    val hasError: Boolean = false,
    val page: MainPage = Inbox(),
    val drawerOpen: Boolean = false,
    val showRating: Boolean = false,
    val syncing: SyncRepository.SyncProgress = SyncRepository.SyncProgress.Idle,
    val defaultSms: Boolean = true,
    val smsPermission: Boolean = true,
    val contactPermission: Boolean = true,
    val notificationPermission: Boolean = true,
    val scheduledConversationIds: Set<Long> = emptySet(),
    /** Unread conversation count per organizer tab (classifier category) */
    val tabCounts: Map<Int, Int> = emptyMap(),
    /** Active reminders for the Upcoming tab */
    val reminders: List<Reminder> = emptyList(),
    /** Quick unread-only inbox filter */
    val unreadOnly: Boolean = false,
    /** On-device Finance / Passbook summary */
    val financeSummary: FinanceExtractor.FinanceSummary = FinanceExtractor.FinanceSummary(
        accounts = emptyList(),
        monthSpent = 0.0,
        monthCredited = 0.0,
        formattedMonthSpent = "₹0",
        formattedMonthCredited = "₹0",
        categoryBreakdown = emptyList(),
        transactions = emptyList()
    )
)

sealed class MainPage

data class Inbox(
    val addContact: Boolean = false,
    val markPinned: Boolean = true,
    val markRead: Boolean = false,
    val data: RealmResults<Conversation>? = null,
    val selected: Int = 0,
    val category: Int = MessageClassifier.CATEGORY_ALL
) : MainPage()

data class Searching(
    val loading: Boolean = false,
    val data: List<SearchResult>? = null
) : MainPage()

data class Archived(
    val addContact: Boolean = false,
    val markPinned: Boolean = true,
    val markRead: Boolean = false,
    val data: RealmResults<Conversation>? = null,
    val selected: Int = 0,
    val category: Int = MessageClassifier.CATEGORY_ALL
) : MainPage()

/** SMS Organizer's Upcoming tab: reminders extracted from messages + custom reminders */
class Upcoming : MainPage()

/** Conversations containing starred messages */
data class Starred(
    val data: RealmResults<Conversation>? = null,
    val selected: Int = 0
) : MainPage()

/** On-device Finance / Passbook dashboard */
class Finance : MainPage()
