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
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package dev.octoshrimpy.quik.repository

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Telephony
import androidx.core.content.contentValuesOf
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.squareup.moshi.Moshi
import dev.octoshrimpy.quik.common.util.extensions.now
import dev.octoshrimpy.quik.model.BackupFile
import dev.octoshrimpy.quik.model.Conversation
import dev.octoshrimpy.quik.model.Message
import dev.octoshrimpy.quik.model.Reminder
import dev.octoshrimpy.quik.util.Preferences
import io.reactivex.Observable
import io.reactivex.subjects.BehaviorSubject
import io.reactivex.subjects.Subject
import io.realm.Realm
import okio.buffer
import okio.source
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Timer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.schedule

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val context: Context,
    private val moshi: Moshi,
    private val prefs: Preferences,
    private val syncRepo: SyncRepository
) : BackupRepository {

    data class Backup(
        val messageCount: Int = 0,
        val messages: List<BackupMessage> = listOf(),
        val version: Int = 2,
        val starredKeys: List<String> = listOf(),
        val categoryOverrides: List<BackupCategoryOverride> = listOf(),
        val reminders: List<BackupReminder> = listOf()
    )

    data class BackupCategoryOverride(
        val address: String,
        val category: Int
    )

    data class BackupReminder(
        val type: String,
        val title: String,
        val subtitle: String = "",
        val amount: String = "",
        val dueDate: Long = 0L,
        val dismissed: Boolean = false
    )

    /**
     * Simpler version of [Backup] which allows us to read certain fields from the backup without
     * needing to parse the entire file
     */
    data class BackupMetadata(
        val messageCount: Int = 0
    )

    data class BackupMessage(
        val type: Int,
        val address: String,
        val date: Long,
        val dateSent: Long,
        val read: Boolean,
        val status: Int,
        val body: String,
        val protocol: Int,
        val serviceCenter: String?,
        val locked: Boolean,
        val subId: Int
    )

    // Subjects to emit our progress events to
    private val backupProgress: Subject<BackupRepository.Progress> =
            BehaviorSubject.createDefault(BackupRepository.Progress.Idle())
    private val restoreProgress: Subject<BackupRepository.Progress> =
            BehaviorSubject.createDefault(BackupRepository.Progress.Idle())

    @Volatile private var stopFlag: Boolean = false

    override fun getDefaultBackupPath(): String {
        return "${Environment.getExternalStorageDirectory()}/QKSMS/Backups"
    }

    override fun getBackupDocumentTree(): DocumentFile? {
        return prefs.backupDirectory.get()
                .takeIf { uri -> uri != Uri.EMPTY }
                ?.let { uri -> DocumentFile.fromTreeUri(context, uri) }
                ?.takeIf { dir -> dir.exists() && dir.canRead() && dir.canWrite() }
    }

    override fun getBackupPathUriForPicker(): Uri {
        return prefs.backupDirectory.get().takeIf { uri -> uri != Uri.EMPTY }
                ?: getDefaultBackupPath().toUri()
    }

    override fun persistBackupDirectory(directory: Uri) {
        context.contentResolver.takePersistableUriPermission(directory,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs.backupDirectory.set(directory)

        Timber.v("Updated backup directory: $directory")
    }

    override fun performBackup() {
        // If a backup or restore is already running, don't do anything
        if (isBackupOrRestoreRunning()) return

        var messageCount: Int
        var starredKeys: List<String> = emptyList()
        var categoryOverrides: List<BackupCategoryOverride> = emptyList()
        var backupReminders: List<BackupReminder> = emptyList()

        // Map all real messages + organizer state (starred, category rules, reminders) into JSON
        val backupMessages = Realm.getDefaultInstance().use { realm ->
            val messages = realm.where(Message::class.java)
                .greaterThan("id", DemoDataSeeder.DEMO_ID_THRESHOLD)
                .sort("date")
                .findAll()
                .createSnapshot()
            messageCount = messages.size

            starredKeys = messages
                .filter { it.starred }
                .map { "${it.address}|${it.date}|${it.body.hashCode()}" }

            categoryOverrides = realm.where(Conversation::class.java)
                .greaterThan("id", DemoDataSeeder.DEMO_ID_THRESHOLD)
                .isNotNull("categoryOverride")
                .findAll()
                .mapNotNull { conv ->
                    val addr = conv.recipients.firstOrNull()?.address?.takeIf { it.isNotBlank() }
                    val cat = conv.categoryOverride
                    if (addr != null && cat != null) BackupCategoryOverride(addr, cat) else null
                }

            backupReminders = realm.where(Reminder::class.java)
                .greaterThan("id", DemoDataSeeder.DEMO_ID_THRESHOLD)
                .equalTo("dismissed", false)
                .findAll()
                .map { rem ->
                    BackupReminder(
                        type = rem.type,
                        title = rem.title,
                        subtitle = rem.subtitle,
                        amount = rem.amount,
                        dueDate = rem.dueDate,
                        dismissed = rem.dismissed
                    )
                }

            messages.mapIndexed { index, message ->
                backupProgress.onNext(BackupRepository.Progress.Running(messageCount, index))
                messageToBackupMessage(message)
            }
        }

        // Update the status, and set the progress to be indeterminate since we can no longer calculate progress
        backupProgress.onNext(BackupRepository.Progress.Saving())

        // Convert the data to json
        val adapter = moshi.adapter(Backup::class.java).indent("\t")
        val json = adapter.toJson(
            Backup(
                messageCount = messageCount,
                messages = backupMessages,
                version = 2,
                starredKeys = starredKeys,
                categoryOverrides = categoryOverrides,
                reminders = backupReminders
            )
        ).toByteArray()

        try {
            val timestamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(now())
            val inputStream = getBackupDocumentTree()
                    ?.createFile("application/json", "backup-$timestamp.json")
                    ?.let { file -> context.contentResolver.openOutputStream(file.uri) }
                    ?: throw Exception("Failed to open output stream")

            inputStream.use { stream ->
                stream.write(json)
            }
            prefs.lastBackupTime.set(now())
        } catch (e: Exception) {
            Timber.w(e)
        }

        // Mark the task finished, and set it as Idle a second later
        backupProgress.onNext(BackupRepository.Progress.Finished())
        Timer().schedule(1000) { backupProgress.onNext(BackupRepository.Progress.Idle()) }
    }

    private fun messageToBackupMessage(message: Message): BackupMessage = BackupMessage(
            type = message.boxId,
            address = message.address,
            date = message.date,
            dateSent = message.dateSent,
            read = message.read,
            status = message.deliveryStatus,
            body = message.body,
            protocol = 0,
            serviceCenter = null,
            locked = message.locked,
            subId = message.subId
    )

    override fun getBackupProgress(): Observable<BackupRepository.Progress> = backupProgress

    @SuppressLint("Recycle") // InputStream is closed by Okio BufferedSource
    override fun parseBackup(uri: Uri): BackupFile {
        val adapter = moshi.adapter(BackupMetadata::class.java)

        val file = DocumentFile.fromSingleUri(context, uri)
                ?: throw IllegalArgumentException("Couldn't open backup file")

        val metadata = context.contentResolver.openInputStream(file.uri)
                ?.source()
                ?.buffer()
                ?.use(adapter::fromJson)
                ?: throw IllegalArgumentException("Couldn't parse backup file")

        return BackupFile(file.lastModified(), metadata.messageCount)
    }

    override fun performRestore(uri: Uri) {
        // If a backupFile or restore is already running, don't do anything
        if (isBackupOrRestoreRunning()) return

        restoreProgress.onNext(BackupRepository.Progress.Parsing())

        val adapter = moshi.adapter(Backup::class.java)
        val backup = DocumentFile.fromSingleUri(context, uri)
                ?.let { file -> context.contentResolver.openInputStream(file.uri) }
                ?.source()
                ?.buffer()
                ?.use(adapter::fromJson)

        val messageCount = backup?.messages?.size ?: 0
        var errorCount = 0

        backup?.messages?.forEachIndexed { index, message ->
            if (stopFlag) {
                stopFlag = false
                restoreProgress.onNext(BackupRepository.Progress.Idle())
                return
            }

            // Update the progress
            restoreProgress.onNext(BackupRepository.Progress.Running(messageCount, index))

            try {
                val values = contentValuesOf(
                        Telephony.Sms.TYPE to message.type,
                        Telephony.Sms.ADDRESS to message.address,
                        Telephony.Sms.DATE to message.date,
                        Telephony.Sms.DATE_SENT to message.dateSent,
                        Telephony.Sms.READ to message.read,
                        Telephony.Sms.SEEN to 1,
                        Telephony.Sms.STATUS to message.status,
                        Telephony.Sms.BODY to message.body,
                        Telephony.Sms.PROTOCOL to message.protocol,
                        Telephony.Sms.SERVICE_CENTER to message.serviceCenter,
                        Telephony.Sms.LOCKED to message.locked
                )

                if (prefs.canUseSubId.get()) {
                    values.put(Telephony.Sms.SUBSCRIPTION_ID, message.subId)
                }

                context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
            } catch (e: Exception) {
                Timber.w(e)
                errorCount++
            }
        }

        if (errorCount > 0) {
            Timber.w(Exception("Failed to backup $errorCount/$messageCount messages"))
        }

        // Sync the messages
        restoreProgress.onNext(BackupRepository.Progress.Syncing())
        syncRepo.syncMessages()

        // Restore organizer state: starred messages, Move-to category rules, and reminders
        if (backup != null && (backup.starredKeys.isNotEmpty() || backup.categoryOverrides.isNotEmpty() || backup.reminders.isNotEmpty())) {
            val starredSet = backup.starredKeys.toSet()
            val overrideMap = backup.categoryOverrides.associate { it.address to it.category }

            Realm.getDefaultInstance().use { realm ->
                realm.executeTransaction { r ->
                    if (starredSet.isNotEmpty()) {
                        r.where(Message::class.java).findAll().forEach { msg ->
                            val key = "${msg.address}|${msg.date}|${msg.body.hashCode()}"
                            if (key in starredSet) {
                                msg.starred = true
                            }
                        }
                    }

                    if (overrideMap.isNotEmpty()) {
                        r.where(Conversation::class.java).findAll().forEach { conv ->
                            val addr = conv.recipients.firstOrNull()?.address ?: return@forEach
                            val cat = overrideMap[addr] ?: return@forEach
                            conv.categoryOverride = cat
                            conv.category = cat
                        }
                    }

                    if (backup.reminders.isNotEmpty()) {
                        var nextId = (r.where(Reminder::class.java).max("id")?.toLong() ?: 0L).coerceAtLeast(0L) + 1L
                        backup.reminders.forEach { br ->
                            val exists = r.where(Reminder::class.java)
                                .equalTo("title", br.title)
                                .equalTo("dueDate", br.dueDate)
                                .findFirst() != null
                            if (!exists) {
                                r.copyToRealmOrUpdate(
                                    Reminder(
                                        id = nextId++,
                                        type = br.type,
                                        title = br.title,
                                        subtitle = br.subtitle,
                                        amount = br.amount,
                                        dueDate = br.dueDate,
                                        dismissed = br.dismissed
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mark the task finished, and set it as Idle a second later
        restoreProgress.onNext(BackupRepository.Progress.Finished())
        Timer().schedule(1000) { restoreProgress.onNext(BackupRepository.Progress.Idle()) }
    }

    override fun getRestoreProgress(): Observable<BackupRepository.Progress> = restoreProgress

    override fun stopRestore() {
        stopFlag = true
    }

    private fun isBackupOrRestoreRunning(): Boolean {
        return backupProgress.blockingFirst().running || restoreProgress.blockingFirst().running
    }

}
