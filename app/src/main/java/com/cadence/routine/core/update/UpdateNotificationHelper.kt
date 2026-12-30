package com.cadence.routine.core.update

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cadence.routine.MainActivity
import com.cadence.routine.R
import com.cadence.routine.core.alarm.NotificationChannels

object UpdateNotificationHelper {

    private const val NOTIFICATION_ID = 82_001

    fun showUpdateAvailableNotification(
        context: Context,
        release: GitHubReleaseInfo,
    ): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false

        NotificationChannels.ensureCreated(appContext)

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_UPDATE_SHEET, true)
            putExtra(MainActivity.EXTRA_UPDATE_SIMULATED, release.isSimulated)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snippet = extractFirstChangelogLine(release.changelogBody)
        val notification = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle("Cadence v${release.normalizedVersion} is available")
            .setContentText(snippet)
            .setStyle(NotificationCompat.BigTextStyle().bigText(snippet))
            .setContentIntent(tapPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            manager.notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun showMoveToInhabitNotification(
        context: Context,
        versionName: String,
    ): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false

        NotificationChannels.ensureCreated(appContext)

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_UPDATE_SHEET, true)
            putExtra(MainActivity.EXTRA_UPDATE_SIMULATED, false)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val text = "Cadence has moved to Inhabit v$versionName. Tap to read the developer note and install."
        val notification = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle("Cadence has moved to Inhabit")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tapPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            manager.notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun extractFirstChangelogLine(markdownBody: String): String {
        val lines = markdownBody.lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("#")
                    .removePrefix("##")
                    .removePrefix("###")
                    .trim()
                    .trimStart('-', '*', '•', ' ')
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
            }
            .filter { line ->
                line.isNotBlank() &&
                    !line.startsWith("Cadence v", ignoreCase = true) &&
                    !line.startsWith("What's New", ignoreCase = true) &&
                    !line.startsWith("Highlights", ignoreCase = true)
            }
            .toList()
        return lines.firstOrNull()?.take(140) ?: "Tap to view changelog and install in-app."
    }
}
