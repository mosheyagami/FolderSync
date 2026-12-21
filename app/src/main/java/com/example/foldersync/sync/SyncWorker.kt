package com.example.foldersync.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.foldersync.R

class SyncWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(
            "folder_sync_preferences",
            Context.MODE_PRIVATE
        )
        val sourceUri = prefs.getString("source_folder", null)?.toUri()
            ?: return Result.failure()
        val destinationUri = prefs.getString("destination_folder", null)?.toUri()
            ?: return Result.failure()
        val mirrorMode = false

        setForeground(createForegroundInfo("Starting sync"))
        return try {
            val result = SyncEngine(applicationContext).sync(
                sourceUri = sourceUri,
                destinationUri = destinationUri,
                mirrorMode = mirrorMode
            ) { progress ->
                setForeground(
                    createForegroundInfo(
                        "${progress.currentFile.ifBlank { "Processing folders" }} · " +
                            "${progress.copied} copied · ${progress.replaced} replaced"
                    )
                )
            }
            if (result.failed == 0) {
                Result.success()
            } else {
                val permanent = result.errors.any {
                    it.contains("permission", ignoreCase = true) ||
                        it.contains("available", ignoreCase = true) ||
                        it.contains("access", ignoreCase = true)
                }
                if (permanent) Result.failure() else Result.retry()
            }
        } catch (_: IllegalArgumentException) {
            Result.failure()
        } catch (_: SecurityException) {
            Result.failure()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun createForegroundInfo(progress: String): ForegroundInfo {
        val channelId = "folder_sync_channel"
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.getNotificationChannel(channelId) == null
        ) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "FolderSync",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("FolderSync")
            .setContentText(progress)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                SYNC_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(SYNC_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val SYNC_NOTIFICATION_ID = 1001
    }
}
