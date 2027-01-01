package com.inknote.app.export

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.inknote.app.data.preferences.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Bağlı Google Drive / Bulut yedek dosyasına arka planda 24 saatte bir otomatik tam yedek
 * yazan WorkManager işçisi. Kalıcı SAF belge URI'si ile Google Cloud OAuth kurulumuna gerek
 * kalmadan her Android cihazda sorunsuz çalışır.
 */
class DriveAutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settingsStore = SettingsDataStore(applicationContext)
        val settings = settingsStore.settingsFlow.first()
        if (!settings.driveAutoDailyBackup) return Result.success()

        // 1. Kalıcı Google Drive / SAF belge URI'sine doğrudan otomatik senkronizasyon
        if (settings.driveSyncDocumentUri.isNotBlank()) {
            val targetUri = Uri.parse(settings.driveSyncDocumentUri)
            val res = syncBackupToDocumentUri(applicationContext, targetUri)
            return res.fold(
                onSuccess = { ts ->
                    settingsStore.setDriveLastBackupAt(ts)
                    Result.success()
                },
                onFailure = { Result.retry() }
            )
        }

        // 2. OAuth bağlıysa Drive v3 REST API üzerinden yükle
        if (!settings.driveAccountEmail.isNullOrBlank()) {
            val uploadResult = GoogleDriveBackupManager.uploadBackupToDrive(applicationContext)
            return uploadResult.fold(
                onSuccess = { ts ->
                    settingsStore.setDriveLastBackupAt(ts)
                    Result.success()
                },
                onFailure = { Result.retry() }
            )
        }

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "notera_daily_drive_backup"

        suspend fun syncBackupToDocumentUri(context: Context, targetUri: Uri): kotlin.Result<Long> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val zip = BackupManager.exportFullBackupZip(context.applicationContext).getOrThrow()
                    context.applicationContext.contentResolver
                        .openOutputStream(targetUri, "wt")
                        ?.use { out ->
                            zip.inputStream().use { input -> input.copyTo(out) }
                            out.flush()
                        } ?: error("Google Drive yedek dosyasına yazılamadı.")
                    System.currentTimeMillis()
                }
            }

        fun syncSchedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<DriveAutoBackupWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
