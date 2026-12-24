package com.puresms.app.core.permissions

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object MmsUnsupportedNoticeStore {
    private const val PREFERENCES = "mms_unsupported_notice"
    private const val KEY_COUNT = "pending_count"
    private const val KEY_LATEST = "latest_at"

    @Synchronized
    fun record(context: Context): Boolean {
        val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        return preferences.edit()
            .putInt(KEY_COUNT, (preferences.getInt(KEY_COUNT, 0) + 1).coerceAtMost(99))
            .putLong(KEY_LATEST, System.currentTimeMillis())
            .commit()
    }

    fun pendingCount(context: Context): Int = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        .getInt(KEY_COUNT, 0)

    fun acknowledge(context: Context) {
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit().remove(KEY_COUNT).remove(KEY_LATEST).apply()
    }
}

object MessagingUserNotice {
    private const val CHANNEL_ID = "messaging_status"
    private const val MMS_NOTICE_ID = 4_801
    private const val STATUS_NOTICE_ID = 4_802

    fun unsupportedMms(context: Context) {
        post(
            context,
            MMS_NOTICE_ID,
            "MMS could not be handled",
            "PureSMS does not support MMS. Content was not downloaded or saved; delivery to another app is not guaranteed."
        )
    }

    fun respondFailure(context: Context, detail: String) {
        post(context, STATUS_NOTICE_ID, "SMS reply not submitted", detail)
    }

    private fun post(context: Context, id: Int, title: String, message: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Messaging status", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
