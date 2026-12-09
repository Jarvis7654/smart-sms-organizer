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
import dev.octoshrimpy.quik.repository.BackupRepository
import dev.octoshrimpy.quik.util.Preferences
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Runs scheduled automatic SMS backups to the user's selected backup directory
 * (Daily / Weekly / Monthly), matching Microsoft SMS Organizer's auto-backup workflow.
 */
class AutoBackupWorker(appContext: Context, workerParams: WorkerParameters) :
    Worker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "AutoBackupWorker"

        fun schedule(frequency: Int) {
            val workManager = WorkManager.getInstance()
            val intervalDays = when (frequency) {
                Preferences.AUTO_BACKUP_DAILY -> 1L
                Preferences.AUTO_BACKUP_WEEKLY -> 7L
                Preferences.AUTO_BACKUP_MONTHLY -> 30L
                else -> {
                    workManager.cancelUniqueWork(WORK_NAME)
                    return
                }
            }
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.REPLACE,
                PeriodicWorkRequestBuilder<AutoBackupWorker>(intervalDays, TimeUnit.DAYS).build()
            )
        }
    }

    @Inject lateinit var prefs: Preferences
    @Inject lateinit var backupRepo: BackupRepository

    override fun doWork(): Result {
        if (prefs.autoBackupFrequency.get() == Preferences.AUTO_BACKUP_OFF) {
            return Result.success()
        }
        if (backupRepo.getBackupDocumentTree() == null) {
            Timber.w("AutoBackupWorker skipped: no backup directory configured")
            return Result.success()
        }
        try {
            backupRepo.performBackup()
        } catch (e: Exception) {
            Timber.w(e, "AutoBackupWorker failed")
            return Result.retry()
        }
        return Result.success()
    }
}
