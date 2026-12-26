package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.CreatorApp
import com.example.MainActivity
import com.example.R
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker for Auto Pilot.
 * Prepares daily drafts locally from offline templates and queues them for EXPLICIT APPROVAL.
 * Never publishes automatically.
 */
class AutoPilotWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as CreatorApp
            val count = app.container.repository.prepareAutoPilotDailyQueue()
            postReminderNotification(applicationContext, count)
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    private fun postReminderNotification(context: Context, createdCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.autopilot_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.autopilot_channel_desc)
        }
        manager.createNotificationChannel(channel)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Auto Pilot Ready for Approval")
            .setContentText("$createdCount draft(s) prepared locally. Review & approve before sharing.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val UNIQUE_DAILY_WORK = "auto_pilot_daily_queue"
        const val CHANNEL_ID = "auto_pilot_reminders"
        private const val NOTIFICATION_ID = 2001

        fun scheduleDaily(context: Context) {
            val request = PeriodicWorkRequestBuilder<AutoPilotWorker>(24, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_DAILY_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancelDaily(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_DAILY_WORK)
        }

        fun runOnceNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<AutoPilotWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
